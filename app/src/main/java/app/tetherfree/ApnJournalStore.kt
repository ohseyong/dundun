package app.tetherfree

import android.content.Context
import org.json.JSONObject

internal class ApnJournalStore(context: Context) : ApnJournal {
    private val prefs = context.applicationContext.getSharedPreferences("apn_recovery", Context.MODE_PRIVATE)

    val hasEntries: Boolean get() = prefs.all.isNotEmpty()

    override fun entries(): List<ApnBackup> = prefs.all.map { (key, value) ->
        val json = JSONObject(value as String)
        val row = ApnRow(
            key.toLong(), json.getString("identity"),
            if (json.isNull("type")) null else json.getString("type"),
            if (json.isNull("edited")) null else json.getInt("edited"),
        )
        ApnBackup(row, json.getString("applied"), json.optBoolean("verified"),
            if (json.isNull("after")) null else json.getInt("after"), legacy = !json.has("verified"),
            owner = if (json.isNull("owner")) null else json.getInt("owner"))
    }

    override fun save(backup: ApnBackup) {
        val row = backup.original
        val json = JSONObject()
            .put("identity", row.identity)
            .put("type", row.type ?: JSONObject.NULL)
            .put("edited", row.edited ?: JSONObject.NULL)
            .put("applied", backup.appliedType)
            .put("verified", backup.verified)
            .put("owner", backup.owner ?: JSONObject.NULL)
            .put("after", backup.appliedEdited ?: JSONObject.NULL)
        check(prefs.edit().putString(row.id.toString(), json.toString()).commit())
    }

    override fun remove(id: Long) {
        check(prefs.edit().remove(id.toString()).commit())
    }
}

internal class ManagedJournalStore(context: Context) : ManagedJournal {
    private val prefs = context.applicationContext.getSharedPreferences("managed_apn", Context.MODE_PRIVATE)
    val hasRecord get() = prefs.contains("selection")

    override var record: ManagedRecord?
        get() {
            val saved = JSONObject(prefs.getString("selection", null) ?: return null)
            return ManagedRecord(saved.getInt("sub"), saved.getInt("carrier"),
                saved.getJSONObject("original").toRow(), saved.getString("name"),
                saved.optJSONObject("created")?.toRow())
        }
        set(value) {
            val encoded = value?.let {
                JSONObject().put("sub", it.sub).put("carrier", it.carrier).put("name", it.name)
                    .put("original", it.original.encode()).put("created", it.created?.encode()).toString()
            }
            check(prefs.edit().putString("selection", encoded).commit())
        }

    private fun ApnRow.encode() = JSONObject().put("id", id).put("hash", identity)
        .put("type", type).put("edited", edited)

    private fun JSONObject.toRow() = ApnRow(getLong("id"), getString("hash"),
        getString("type"), if (isNull("edited")) null else getInt("edited"))
}
