package app.tetherfree

import java.util.UUID

internal const val SKT_5G = "5g.sktelecom.com"
internal const val SKT_TYPES = "default,supl,rcs,dun"

internal fun useSeparateApn(samsung: Boolean, sdk: Int, operator: String, address: String) =
    samsung && sdk >= 36 && operator == "45005" && address == SKT_5G

internal fun supportedSource(type: String?): Boolean {
    val list = types(type).map { it.lowercase() }
    return list.size == list.distinct().size &&
        list.toSet() - "dun" == setOf("default", "supl", "rcs")
}

// A SIM list is a carrier-filtered view. Its metadata (and on One UI, the
// presence of dun) can differ from the stored row. Compare each view with
// itself over time and only join the two on an unambiguous SKT profile.
internal fun sktSource(
    selected: ApnRow, sim: ApnRow?, stored: ApnRow?,
    simValue: (String) -> String?, storedValue: (String) -> String?,
): ApnRow {
    if (sim == null || stored == null) throw ApnPrecondition(R.string.source_unavailable)
    if (sim != selected || stored.id != selected.id) throw ApnPrecondition(R.string.owner_record)
    if (storedValue("numeric") != "45005") throw ApnPrecondition(R.string.source_network)
    for (value in listOf(simValue, storedValue)) {
        if (value("apn") != SKT_5G || value("numeric").orEmpty() !in setOf("", "45005") ||
            value("mcc").orEmpty() !in setOf("", "450") || value("mnc").orEmpty() !in setOf("", "05") ||
            value("carrier_enabled") != "1") throw ApnPrecondition(R.string.source_network)
        if (value("protocol") != "IPV4V6" || value("roaming_protocol") !in setOf("IP", "IPV6", "IPV4V6"))
            throw ApnPrecondition(R.string.source_protocol)
        if (listOf("mvno_type", "user", "password", "proxy", "port", "mmsc", "mmsproxy", "mmsport")
                .any { !value(it).isNullOrEmpty() }) throw ApnPrecondition(R.string.source_custom)
    }
    if (simValue("roaming_protocol") != storedValue("roaming_protocol") ||
        !supportedSource(sim.type) || !supportedSource(stored.type)) throw ApnPrecondition(R.string.separate_source)
    return stored
}

internal data class ManagedRecord(
    val sub: Int, val carrier: Int, val original: ApnRow, val name: String,
    val created: ApnRow? = null,
)

internal interface ManagedJournal {
    var record: ManagedRecord?
}

internal interface ManagedRows {
    fun sourceFor(sub: Int, selected: ApnRow): ApnRow
    fun checkOwner(record: ManagedRecord, applying: Boolean)
    fun preferredId(sub: Int): Long?
    fun setPreferred(sub: Int, id: Long?)
    fun insertSeparate(record: ManagedRecord): Long
    fun findSeparate(record: ManagedRecord): ApnRow?
    fun removeSeparate(record: ManagedRecord, expected: ApnRow)
}

/** Only one active managed selection. Persist intent before insert and identity before selection. */
internal class ManagedApn(private val rows: ManagedRows, private val journal: ManagedJournal) {
    enum class Stage { OWNER, INSERT, SELECT }

    fun apply(sub: Int, carrier: Int, selected: ApnRow, stage: (Stage) -> Unit = {}): ApnRow {
        stage(Stage.OWNER)
        val existing = journal.record
        if (existing != null) {
            check(sub == existing.sub && carrier == existing.carrier && selected.id == existing.created?.id)
            return verify(existing)
        }
        check(carrier >= 0 && supportedSource(selected.type))
        val original = rows.sourceFor(sub, selected)
        check(original.id == selected.id && supportedSource(original.type))
        val pending = ManagedRecord(sub, carrier, original, "DunDun-${UUID.randomUUID()}")
        rows.checkOwner(pending, true)
        check(rows.preferredId(sub) == selected.id)
        journal.record = pending
        try {
            stage(Stage.INSERT)
            val id = rows.insertSeparate(pending)
            val created = checkNotNull(rows.findSeparate(pending))
            check(created.id == id && id != selected.id && created.type == SKT_TYPES)
            val saved = pending.copy(created = created)
            journal.record = saved
            stage(Stage.SELECT)
            rows.checkOwner(saved, true)
            check(rows.preferredId(sub) == selected.id)
            rows.setPreferred(sub, id)
            return verify(saved)
        } catch (failure: Exception) {
            // The provider may have committed before reporting an error.
            try { restore() } catch (incomplete: Exception) { failure.addSuppressed(incomplete) }
            throw failure
        }
    }

    private fun verify(saved: ManagedRecord): ApnRow {
        val target = checkNotNull(saved.created)
        rows.checkOwner(saved, true)
        check(rows.preferredId(saved.sub) == target.id && rows.findSeparate(saved) == target)
        return target
    }

    fun restore() {
        val saved = journal.record ?: return
        rows.checkOwner(saved, false)
        val target = rows.findSeparate(saved)
        // Never infer deletion rights from a name alone if interrupted before read-back.
        check(target == null || target == saved.created)
        val current = rows.preferredId(saved.sub)
        if (current != saved.original.id) {
            check(target != null && current == target.id)
            rows.setPreferred(saved.sub, saved.original.id)
        }
        if (target != null) {
            rows.checkOwner(saved, false)
            check(rows.preferredId(saved.sub) == saved.original.id)
            rows.removeSeparate(saved, target)
            check(rows.findSeparate(saved) == null)
        }
        check(rows.preferredId(saved.sub) == saved.original.id)
        journal.record = null
    }
}
