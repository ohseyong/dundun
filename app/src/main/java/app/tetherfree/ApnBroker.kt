package app.tetherfree

import android.Manifest
import android.app.Instrumentation
import android.app.UiAutomation
import android.os.Bundle
import android.telephony.SubscriptionManager
import java.util.UUID
import java.util.concurrent.atomic.AtomicReference

internal class ApnPrecondition(val messageId: Int) : IllegalStateException()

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
    data object Auto : Operation
    data object Restore : Operation
    data class Apply(val selected: SimPreview, val snapshot: List<SimPreview>) : Operation
}

// --no-restart runs in the existing app process. No APN contents or command parameters
// are accepted from the shell. Only a single in-flight UI request can be consumed.
internal class BrokerRequest(val operation: Operation) {
    val id = UUID.randomUUID().toString()
    @Volatile var preview: List<SimPreview>? = null
    @Volatile var outcome: Int? = null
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
            val journal = ManagedJournalStore(targetContext)
            val managed = ManagedApn(rows, journal)
            when (val op = request.operation) {
                Operation.Inspect -> {
                    request.error = R.string.broker_read_failed
                    request.preview = preview(rows)
                }
                Operation.Auto, is Operation.Apply -> {
                    request.error = R.string.broker_conflict
                    val snapshot = if (op is Operation.Apply) op.snapshot else preview(rows)
                    val now = preview(rows)
                    check(now == snapshot)
                    val sim = if (op is Operation.Apply) {
                        check(!journal.hasRecord && store.legacyResult.isEmpty())
                        now.single { it == op.selected && it.canWrite }
                    } else {
                        request.error = R.string.inspect_no_data_sim
                        val active = now.single { it.data }
                        request.error = R.string.broker_other_sim_unreadable
                        check(!active.blocked)
                        request.error = R.string.shared_block
                        check(!active.shared)
                        active
                    }
                    request.error = R.string.broker_no_internet_apn
                    val selected = checkNotNull(sim.apn)
                    request.error = R.string.broker_conflict
                    check(wellFormed(selected.row.type))
                    val sub = sim.sub
                    val phone = rows.phone(sub)
                    val separate = op == Operation.Auto && (journal.hasRecord || useSeparateApn(
                        android.os.Build.MANUFACTURER.equals("samsung", true), android.os.Build.VERSION.SDK_INT,
                        phone.simOperator, selected.details.getValue("apn")))
                    val changed = when {
                        separate -> {
                            request.error = R.string.separate_source
                            val carrier = phone.simSpecificCarrierId
                            check(selected.preferred && carrier >= 0 && supportedSource(selected.row.type))
                            request.error = R.string.separate_failed
                            val target = try {
                                managed.apply(sub, carrier, selected.row) { stage ->
                                    request.error = when (stage) {
                                        ManagedApn.Stage.OWNER -> R.string.separate_owner
                                        ManagedApn.Stage.INSERT -> R.string.separate_insert
                                        ManagedApn.Stage.SELECT -> R.string.separate_select
                                    }
                                }
                            } catch (failure: Exception) {
                                if (journal.hasRecord) request.error = R.string.separate_pending
                                throw failure
                            }
                            request.outcome = if (target.id == selected.row.id) R.string.auto_existing else R.string.auto_created
                            target
                        }
                        supportsDun(selected.row.type) -> {
                            request.outcome = R.string.auto_existing
                            selected.row
                        }
                        else -> {
                            request.error = R.string.broker_restore_legacy_first
                            check(store.legacyResult.isEmpty())
                            request.error = R.string.broker_conflict
                            check(sim.canWrite && (op != Operation.Auto ||
                                SubscriptionManager.getActiveDataSubscriptionId() == sub))
                            request.outcome = R.string.auto_updated
                            recovery.apply(selected.row, sub)
                        }
                    }
                    request.error = R.string.auto_unverified
                    if (request.outcome != R.string.auto_existing) {
                        val result = Bundle()
                        rows.describe(selected, changed, result)
                        if (separate) {
                            result.putString("mode", "separate")
                            result.putString("name", checkNotNull(journal.record).name)
                        }
                        result.putString("sim_slot", sim.slot.toString())
                        result.putString("sim_carrier", sim.carrier)
                        result.putString("status", "ok")
                        store.saveResult(mapOf("format" to "2", "subs" to sub.toString()) +
                            result.keySet().associate { "$sub.$it" to result.getString(it).orEmpty() })
                    }
                    if (op == Operation.Auto) {
                        request.error = R.string.auto_unverified
                        val after = preview(rows)
                        val checked = checkNotNull(after.single { it.sub == sub && it.data && !it.shared && !it.blocked }.apn)
                        check(checked.row.id == changed.id && checked.row.type == changed.type &&
                            (!separate || checked.preferred))
                        request.preview = after
                    }
                }
                Operation.Restore -> {
                    request.error = R.string.broker_restore_incomplete
                    managed.restore()
                    val active = activeSims().map { it.subscriptionId }.also { check(it.isNotEmpty()) }
                    if (store.legacyResult.isNotEmpty()) LegacyApnRestore(rows).restore(store.legacyResult, active)
                    check(recovery.restore { record ->
                        val owners = active.filter { rows.belongsTo(it, record.original.id) }
                        if (record.owner == null) owners.size == 1 else owners == listOf(record.owner)
                    }.isEmpty())
                    store.clearResult()
                }
            }
            request.complete = true
        } catch (failure: ApnPrecondition) {
            if (request.error != R.string.separate_pending) request.error = failure.messageId
        } catch (_: SecurityException) {
            request.error = R.string.broker_write_denied
        } catch (_: Exception) {
            // Return only the operation-specific message. Provider exceptions may include row data.
        } finally {
            // Keep the failure as the primary result. A fresh read here saves a second debugging trip.
            if (!request.complete && request.operation == Operation.Auto && automation != null) {
                request.outcome = null
                request.preview = runCatching { preview(TelephonyApns(targetContext)) }.getOrNull()
            }
            runCatching { automation?.dropShellPermissionIdentity() }
            finish(0, Bundle())
        }
    }

    private fun activeSims() = targetContext.getSystemService(SubscriptionManager::class.java)
        .activeSubscriptionInfoList.orEmpty().filter { it.simSlotIndex >= 0 }
        .sortedBy { it.simSlotIndex }.distinctBy { it.subscriptionId }

    private fun preview(rows: TelephonyApns): List<SimPreview> {
        val sub = SubscriptionManager.getActiveDataSubscriptionId()
        val sims = activeSims()
        if (sims.isEmpty()) throw ApnPrecondition(R.string.inspect_no_data_sim)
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
