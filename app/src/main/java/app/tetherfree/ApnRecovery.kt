package app.tetherfree

internal data class ApnRow(
    val id: Long,
    val identity: String,
    val type: String?,
    val edited: Int?,
)

internal data class ApnBackup(
    val original: ApnRow, val appliedType: String,
    val verified: Boolean = false, val appliedEdited: Int? = null, val legacy: Boolean = false,
    val owner: Int? = null,
)

internal interface ApnRows {
    fun read(id: Long): ApnRow?
    fun write(expected: ApnRow, type: String?, original: ApnRow? = null)
}

internal interface ApnJournal {
    fun entries(): List<ApnBackup>
    fun save(backup: ApnBackup)
    fun remove(id: Long)
}

internal class ApnConflict : IllegalStateException()

/** 기록을 디스크에 먼저 남기고, 실제 APN을 다시 읽어서 작업 결과를 확인한다. */
internal class ApnRecovery(private val rows: ApnRows, private val journal: ApnJournal) {
    fun apply(row: ApnRow, owner: Int? = null): ApnRow {
        val current = readSameRow(row)
        if (current != row) throw ApnConflict()
        val existing = journal.entries().firstOrNull { it.original.id == row.id }
        if (existing?.owner != null && existing.owner != owner) throw ApnConflict()
        if (existing != null && current != existing.original) {
            if (!matchesApplied(current, existing)) throw ApnConflict()
            return current
        }
        if (supportsDun(current.type)) return current
        if (!supportsInternet(current.type) || !wellFormed(current.type)) throw ApnConflict()

        val pending = ApnBackup(current, current.type + ",dun", owner = owner)
        journal.save(pending)
        // A failed provider call can still have modified the row. Don't claim an unverified write.
        rows.write(current, pending.appliedType)
        val applied = readSameRow(row)
        if (applied.type != pending.appliedType) throw ApnConflict()
        journal.save(pending.copy(verified = true, appliedEdited = applied.edited))
        return applied
    }

    fun restore(allowed: (ApnBackup) -> Boolean = { true }): List<Exception> =
        journal.entries().mapNotNull { backup ->
            try {
                val original = backup.original
                val current = readSameRow(original)
                if (current != original) {
                    if (!allowed(backup) || !matchesApplied(current, backup)) throw ApnConflict()
                    // Old records did not save the post-write edited flag. Never reset it speculatively.
                    rows.write(current, original.type, if (backup.legacy) current else original)
                    val expected = if (backup.legacy) original.copy(edited = current.edited) else original
                    if (readSameRow(original) != expected) throw ApnConflict()
                }
                journal.remove(original.id)
                null
            } catch (error: Exception) {
                error
            }
        }

    private fun matchesApplied(row: ApnRow, backup: ApnBackup): Boolean =
        row.identity == backup.original.identity && row.type == backup.appliedType &&
            (if (backup.legacy) row.edited == backup.original.edited || row.edited == 4
             else backup.verified && row.edited == backup.appliedEdited)

    private fun readSameRow(expected: ApnRow): ApnRow = rows.read(expected.id)
        ?.takeIf { it.identity == expected.identity } ?: throw ApnConflict()
}

internal fun wellFormed(raw: String?) = raw.isNullOrEmpty() ||
    raw.split(",").all { it.isNotEmpty() && it == it.trim() }

internal fun types(raw: String?) = if (raw.isNullOrEmpty()) emptyList() else raw.split(",")

internal fun supportsDun(raw: String?) = types(raw).let { it.isEmpty() || it.any { type -> type == "*" || type.equals("dun", true) } }
internal fun supportsInternet(raw: String?) = types(raw).let { it.isEmpty() || it.any { type -> type == "*" || type.equals("default", true) } }
