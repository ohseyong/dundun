package app.tetherfree

import android.app.Notification
import android.content.Context

internal fun resultNotification(context: Context, builder: Notification.Builder, result: Work): Notification = with(context) {
    val (title, message) = when (result) {
        is Work.Done -> when {
            result.restored -> R.string.notif_restored_title to getString(R.string.notif_restored_text)
            result.partial -> R.string.result_partial to getString(R.string.result_partial_body)
            else -> R.string.applied_notice to getString(R.string.done_body)
        }
        is Work.Failed -> result.title to result.message
        is Work.Inspected -> when {
            result.problem != null -> R.string.result_failed to getString(result.problem)
            result.sims.singleOrNull { it.data } == null -> R.string.check_failed to getString(R.string.inspect_no_data_sim)
            else -> result.hotspotStatus().let { it.title to getString(it.body) }
        }
        Work.Cancelled -> R.string.notif_cancel to ""
        else -> R.string.app_name to ""
    }
    val lines = listOfNotNull(message.takeIf { it.isNotBlank() },
        getString(R.string.debug_shutdown_check).takeUnless { Sys.wirelessDebuggingOn(this) == false })
    builder
        .setContentTitle(getString(title))
        .setContentText(lines.joinToString(" "))
        .setStyle(Notification.BigTextStyle().bigText(lines.joinToString("\n")))
        .setAutoCancel(true)
        .build()
}
