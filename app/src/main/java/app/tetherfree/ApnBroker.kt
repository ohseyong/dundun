package app.tetherfree

import android.Manifest
import android.app.Instrumentation
import android.app.UiAutomation
import android.os.Bundle
import android.telephony.SubscriptionManager
import java.util.UUID
import java.util.concurrent.atomic.AtomicReference

internal data class SimPreview(
    val sub: Int, val slot: Int, val carrier: String, val data: Boolean,
    val apn: TelephonyApns.Selection?, val separate: Boolean, val shared: Boolean,
    val unreadable: Boolean, val blocked: Boolean,
) {
    val canWrite get() = apn != null && !shared && !blocked &&
        wellFormed(apn.row.type) && !supportsDun(apn.row.type)
}

internal sealed interface Operation {
    data object Inspect : Operation
    data object Restore : Operation
    data class Apply(val selected: SimPreview, val snapshot: List<SimPreview>) : Operation
}

// --no-restart runs in the existing app process. No APN contents or command parameters
// are accepted from the shell. Only a single in-flight UI request can be consumed.
internal class BrokerRequest(val operation: Operation) {
    val id = UUID.randomUUID().toString()
    @Volatile var preview: List<SimPreview>? = null
    @Volatile var error = R.string.err_apply_failed
    @Volatile var complete = false
    companion object {
        private val pending = AtomicReference<BrokerRequest?>()
        fun take(id: String?): BrokerRequest? {
            val request = pending.get() ?: return null
            return request.takeIf { it.id == id && pending.compareAndSet(it, null) }
        }
    }

    fun execute(client: AdbManager, pkg: String) {
        check(pending.compareAndSet(null, this))
        try {
            client.exec("am instrument -w --no-restart -e request $id $pkg/.ApnBroker", 12_000)
        } catch (failure: Exception) {
            // A closed transport cannot undo a committed and verified operation.
            if (!complete) throw failure
        } finally {
            pending.compareAndSet(this, null)
        }
    }
}

class ApnBroker : Instrumentation() {
    override fun onCreate(arguments: Bundle?) {
        super.onCreate(arguments)
        val request = BrokerRequest.take(arguments?.getString("request"))
        if (request == null) {
            finish(0, Bundle())
            return
        }
        var automation: UiAutomation? = null
        try {
            automation = getUiAutomation(UiAutomation.FLAG_DONT_USE_ACCESSIBILITY)
            automation.adoptShellPermissionIdentity(
                Manifest.permission.WRITE_APN_SETTINGS, "android.permission.READ_PRIVILEGED_PHONE_STATE"
            )
            val rows = TelephonyApns(targetContext)
            val store = Store(targetContext)
            val recovery = ApnRecovery(rows, ApnJournalStore(targetContext))
            when (val op = request.operation) {
                Operation.Inspect -> {
                    request.error = R.string.broker_read_failed
                    request.preview = preview(rows)
                }
                is Operation.Apply -> {
                    request.error = R.string.broker_conflict
                    check(store.legacyResult.isEmpty())
                    val now = preview(rows)
                    check(now == op.snapshot)
                    val sim = now.single { it == op.selected && it.canWrite }
                    val selected = checkNotNull(sim.apn)
                    val changed = recovery.apply(selected.row, sim.sub)
                    val result = Bundle()
                    rows.describe(selected, changed, result)
                    result.putString("sim_slot", sim.slot.toString())
                    result.putString("sim_carrier", sim.carrier)
                    result.putString("status", "ok")
                    val sub = sim.sub
                    store.saveResult(mapOf("format" to "2", "subs" to sub.toString()) +
                        result.keySet().associate { "$sub.$it" to result.getString(it).orEmpty() })
                }
                Operation.Restore -> {
                    request.error = R.string.broker_restore_incomplete
                    val active = activeSims().map { it.subscriptionId }
                    if (store.legacyResult.isNotEmpty()) LegacyApnRestore(rows).restore(store.legacyResult, active)
                    check(recovery.restore { record ->
                        val owners = active.filter { rows.belongsTo(it, record.original.id) }
                        if (record.owner == null) owners.size == 1 else owners == listOf(record.owner)
                    }.isEmpty())
                    store.clearResult()
                }
            }
            request.complete = true
        } catch (_: SecurityException) {
            request.error = R.string.broker_write_denied
        } catch (_: Exception) {
            // Return only the operation-specific message. Provider exceptions may include row data.
        } finally {
            runCatching { automation?.dropShellPermissionIdentity() }
            finish(0, Bundle())
        }
    }

    private fun activeSims() = targetContext.getSystemService(SubscriptionManager::class.java)
        .activeSubscriptionInfoList.orEmpty().filter { it.simSlotIndex >= 0 }
        .sortedBy { it.simSlotIndex }.distinctBy { it.subscriptionId }.also { check(it.isNotEmpty()) }

    private fun preview(rows: TelephonyApns): List<SimPreview> {
        val sub = SubscriptionManager.getActiveDataSubscriptionId()
        val sims = activeSims()
        val matches = sims.associate { sim ->
            sim.subscriptionId to runCatching { rows.current(sim.subscriptionId) }.getOrNull()
        }
        check(sub == SubscriptionManager.getActiveDataSubscriptionId())
        val blocked = matches.values.any { it == null }
        return sims.map { sim ->
            val id = sim.subscriptionId
            val candidate = matches[id]
            val selected = candidate?.selected
            val shared = selected != null && matches.any { (other, rows) ->
                id != other && selected.row.id in rows?.ids.orEmpty()
            }
            SimPreview(id, sim.simSlotIndex + 1, sim.carrierName?.toString().orEmpty(),
                sub == id, selected, candidate?.separateDun == true, shared, candidate == null, blocked)
        }
    }
}
