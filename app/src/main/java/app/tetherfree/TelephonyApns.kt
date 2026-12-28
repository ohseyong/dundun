package app.tetherfree

import android.content.ContentUris
import android.content.ContentValues
import android.telephony.SubscriptionManager
import android.telephony.TelephonyManager
import android.content.Context
import android.database.DatabaseUtils
import android.net.Uri
import android.os.Bundle
import android.provider.Telephony
import java.security.MessageDigest

internal class TelephonyApns(private val context: Context) : ApnRows, ManagedRows {
    private val resolver = context.contentResolver
    private val carriers = Telephony.Carriers.CONTENT_URI

    override fun read(id: Long): ApnRow? = row(id)?.let(::snapshot)

    override fun write(expected: ApnRow, type: String?, original: ApnRow?) {
        val row = row(expected.id)?.takeIf { snapshot(it) == expected } ?: throw ApnConflict()
        val (where, args) = guard(row)
        val values = ContentValues().apply {
            if (type == null) putNull("type") else put("type", type)
            if (original != null && row.containsKey("edited")) {
                if (original.edited == null) putNull("edited") else put("edited", original.edited)
            }
        }
        if (resolver.update(carriers, values, where, args) != 1) throw ApnConflict()
    }

    data class Selection(val row: ApnRow, val preferred: Boolean, val details: Map<String, String>)

    data class Candidates(val selected: Selection?, val ids: Set<Long>, val separateDun: Boolean)

    fun current(sub: Int): Candidates {
        val preferred = preferredId(sub)
        val enabled = forSub(sub).filter {
            it.getAsInteger("carrier_enabled") != 0 && !it.getAsString("apn").isNullOrBlank()
        }
        val matches = enabled.filter { supportsInternet(it.getAsString("type")) }
        val separateDun = enabled.any {
            val type = it.getAsString("type")
            supportsDun(type) && !supportsInternet(type)
        }
        val selected = if (preferred == null) matches.singleOrNull() else matches.firstOrNull { it.getAsLong("_id") == preferred }
        val selection = selected?.let { values ->
            Selection(snapshot(values), preferred != null, DISPLAY_FIELDS.associateWith { values.getAsString(it).orEmpty() })
        }
        return Candidates(selection, matches.map { it.getAsLong("_id") }.toSet(), separateDun)
    }

    fun describe(selection: Selection, result: ApnRow, out: Bundle) {
        for ((key, value) in selection.details) out.putString(key, value)
        out.putString("type", result.type.orEmpty())
        out.putString("orig", selection.row.type.orEmpty())
        out.putString("mode", if (selection.row.type == result.type) "already" else "update")
        out.putString("preferred", selection.preferred.toString())
    }

    fun row(id: Long): ContentValues? = query(carriers, "_id=?", arrayOf(id.toString())).singleOrNull()

    override fun preferredId(sub: Int): Long? = query(preferredUri(sub), columns = arrayOf("_id"))
        .singleOrNull()?.getAsLong("_id")

    override fun setPreferred(sub: Int, id: Long?) {
        resolver.update(preferredUri(sub), ContentValues().apply { put("apn_id", id ?: -1L) }, null, null)
        check(preferredId(sub) == id)
    }

    fun phone(sub: Int): TelephonyManager =
        context.getSystemService(TelephonyManager::class.java).createForSubscriptionId(sub)

    // Use the same storage view for the journal, all pre-write checks and restore.
    // Some providers only expose the record through the item URI.
    private fun storedSource(id: Long): ContentValues? {
        val found = query(carriers, "_id=?", arrayOf(id.toString()))
        val rows = if (found.isEmpty()) query(ContentUris.withAppendedId(carriers, id)) else found
        return rows.singleOrNull()?.takeIf { it.getAsLong("_id") == id }
    }

    override fun sourceFor(sub: Int, selected: ApnRow): ApnRow {
        val sim = forSub(sub).singleOrNull { it.getAsLong("_id") == selected.id }
            ?: throw ApnPrecondition(R.string.source_unavailable)
        val stored = storedSource(selected.id) ?: throw ApnPrecondition(R.string.source_unavailable)
        return sktSource(selected, snapshot(sim), snapshot(stored), sim::getAsString, stored::getAsString)
    }

    override fun checkOwner(record: ManagedRecord, applying: Boolean) {
        // Only describe pre-insert failures as unchanged. Keep recovery errors intact.
        fun verify(condition: Boolean, message: Int) {
            if (!condition && applying && record.created == null) throw ApnPrecondition(message)
            check(condition)
        }
        val sim = phone(record.sub)
        verify(sim.simOperator == "45005" && sim.simSpecificCarrierId == record.carrier, R.string.owner_switched)
        val active = context.getSystemService(SubscriptionManager::class.java)
            .activeSubscriptionInfoList.orEmpty().map { it.subscriptionId }
        verify(record.sub in active, R.string.owner_switched)
        val stored = storedSource(record.original.id)
        verify(stored != null, R.string.source_unavailable)
        verify(stored?.let(::snapshot) == record.original, R.string.owner_record)
        val owned = forSub(record.sub).map { it.getAsLong("_id") }
        verify(record.original.id in owned, R.string.owner_missing)
        val target = record.created?.id
        if (applying && target != null) check(target in owned)
        for (other in active.filter { it != record.sub }) {
            verify(forSub(other).none {
                val id = it.getAsLong("_id")
                id == record.original.id || id == target
            }, R.string.owner_shared)
            if (target != null) check(preferredId(other) != target)
        }
        if (applying) verify(SubscriptionManager.getActiveDataSubscriptionId() == record.sub, R.string.owner_switched)
    }

    override fun insertSeparate(record: ManagedRecord): Long {
        val original = checkNotNull(storedSource(record.original.id))
        check(snapshot(original) == record.original && original.getAsString("apn") == SKT_5G)
        val roaming = original.getAsString("roaming_protocol")
        // Android may merge a conflicting insert even if it returns no URI. Names and
        // APN types are not unique keys. Reserve the carrier-ID-only entry exclusively.
        val duplicate = query(carriers, "apn=?", arrayOf(SKT_5G)).any {
            it.getAsString("numeric").isNullOrEmpty() || it.getAsString("name") == record.name
        }
        if (duplicate) throw ApnPrecondition(R.string.separate_duplicate)
        val values = ContentValues().apply {
            put("name", record.name)
            put("apn", SKT_5G)
            put("type", SKT_TYPES)
            put("mcc", "450")
            put("mnc", "05")
            put("carrier_id", record.carrier)
            put("sub_id", record.sub)
            put("protocol", "IPV4V6")
            put("roaming_protocol", roaming)
            put("authtype", 0)
            put("user_visible", 1)
            put("current", 1)
            put("always_on", 1)
        }
        checkOwner(record, true)
        check(preferredId(record.sub) == record.original.id)
        return ContentUris.parseId(checkNotNull(resolver.insert(carriers, values)))
    }

    override fun findSeparate(record: ManagedRecord): ApnRow? {
        val matches = query(carriers, "name=?", arrayOf(record.name))
        if (matches.isEmpty()) {
            check(record.created == null || read(record.created.id) == null)
            return null
        }
        val values = matches.single()
        check(values.getAsString("apn") == SKT_5G && values.getAsInteger("sub_id") == record.sub &&
            values.getAsInteger("carrier_id") == record.carrier && values.getAsString("numeric").isNullOrEmpty() &&
            values.getAsString("protocol") == "IPV4V6" && values.getAsInteger("carrier_enabled") == 1 &&
            values.getAsInteger("edited") in setOf(1, 4))
        return snapshot(values, MANAGED_FIELDS)
    }

    override fun removeSeparate(record: ManagedRecord, expected: ApnRow) {
        val item = checkNotNull(row(expected.id))
        check(item.getAsString("name") == record.name && expected == record.created &&
            expected.id != record.original.id && snapshot(item, MANAGED_FIELDS) == expected)
        val (where, args) = guard(item, MANAGED_FIELDS)
        check(preferredId(record.sub) == record.original.id)
        check(resolver.delete(carriers, where, args) == 1)
    }

    fun belongsTo(sub: Int, id: Long) = forSub(sub).any { it.getAsLong("_id") == id }

    private fun forSub(sub: Int) = query(Uri.withAppendedPath(Telephony.Carriers.SIM_APN_URI, sub.toString()))

    private fun guard(row: ContentValues, fields: List<String> = IDENTITY_FIELDS): Pair<String, Array<String>> {
        val args = mutableListOf<String>()
        val where = (listOf("_id", "type", "edited") + fields).filter(row::containsKey).joinToString(" AND ") { column ->
            val value = row.getAsString(column)
            if (value == null) "$column IS NULL" else {
                args.add(value)
                "$column=?"
            }
        }
        return where to args.toTypedArray()
    }

    private fun preferredUri(sub: Int): Uri = Uri.parse("content://telephony/carriers/preferapn/subId/$sub")

    private fun query(
        uri: Uri,
        selection: String? = null,
        args: Array<String>? = null,
        columns: Array<String>? = null,
    ): List<ContentValues> = checkNotNull(resolver.query(uri, columns, selection, args, null)).use { cursor ->
        buildList {
            while (cursor.moveToNext()) add(ContentValues().also { DatabaseUtils.cursorRowToContentValues(cursor, it) })
        }
    }

    private fun snapshot(values: ContentValues, fields: List<String> = IDENTITY_FIELDS): ApnRow {
        val digest = MessageDigest.getInstance("SHA-256")
        val identity = fields.joinToString("|") { key ->
            val value = values.getAsString(key)
            if (value == null) "-" else "${value.length}:$value"
        }
        return ApnRow(
            values.getAsLong("_id"), digest.digest(identity.toByteArray()).joinToString("") { "%02x".format(it) },
            values.getAsString("type"), values.getAsInteger("edited"),
        )
    }

    companion object {
        private val DISPLAY_FIELDS = listOf("name", "apn", "mcc", "mnc", "type", "protocol")
        private val IDENTITY_FIELDS = listOf(
            "name", "apn", "numeric", "mcc", "mnc", "carrier_id", "sub_id", "profile_id", "apn_set_id", "owned_by",
            "mvno_type", "mvno_match_data", "user", "password", "authtype", "protocol", "roaming_protocol", "carrier_enabled",
            "proxy", "port", "mmsc", "mmsproxy", "mmsport", "network_type_bitmask",
        )
        // Preserve hashes for existing in-place backups. Newly created rows use a stricter guard.
        private val MANAGED_FIELDS = IDENTITY_FIELDS + listOf(
            "user_editable", "user_visible", "always_on", "server", "bearer", "bearer_bitmask",
            "mtu", "mtu_v4", "mtu_v6", "modem_cognitive", "lingering_network_type_bitmask",
            "infrastructure_bitmask", "esim_bootstrap_provisioning", "max_conns", "wait_time", "max_conns_time",
        )
    }
}
