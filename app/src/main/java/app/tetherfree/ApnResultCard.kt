package app.tetherfree

import android.content.Intent
import android.net.Uri
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.size
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun ApnResultCard(sims: List<Map<String, String>>, appliedAt: Long) {
    val scheme = MaterialTheme.colorScheme
    Hint(stringResource(R.string.sim_history))
    if (appliedAt > 0) Status(java.text.DateFormat.getDateTimeInstance(
        java.text.DateFormat.MEDIUM, java.text.DateFormat.SHORT).format(java.util.Date(appliedAt)), false)
    sims.forEachIndexed { index, result ->
        var expanded by rememberSaveable(index, appliedAt) { mutableStateOf(index == 0) }
        val sim = listOfNotNull(
            result["sim_carrier"]?.takeIf { it.isNotBlank() },
            result["sim_slot"]?.takeIf { it.isNotBlank() }?.let { stringResource(R.string.detail_sim_slot, it) },
        ).joinToString(" · ").ifBlank { stringResource(R.string.detail_sim) }
        Card {
            Row(Modifier.fillMaxWidth().clickable { expanded = !expanded }.padding(18.dp),
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(sim, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    if (result["status"] == "error") ErrorText(stringResource(R.string.detail_sim_failed, result["error"].orEmpty()))
                    else Hint(result["apn"].orEmpty())
                }
                Icon(if (expanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown, null)
            }
            if (expanded && result["status"] != "error") {
                HorizontalDivider(color = scheme.outlineVariant)
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Detail(stringResource(R.string.detail_name), result["name"].orEmpty())
                    val mcc = result["mcc"].orEmpty()
                    val mnc = result["mnc"].orEmpty()
                    if (mcc.isNotBlank()) Detail(stringResource(R.string.detail_mcc_mnc), "$mcc / $mnc")
                    DetailRow(stringResource(R.string.detail_type)) { TypeText(result["type"].orEmpty()) }
                    val orig = result["orig"].orEmpty()
                    if (result["mode"] != "already" && orig.isNotBlank()) DetailRow(stringResource(R.string.detail_old_type)) { TypeText(orig, highlight = false) }
                    val protocol = result["protocol"].orEmpty()
                    if (protocol.isNotBlank()) Detail(stringResource(R.string.detail_protocol), protocol)
                    Detail(stringResource(R.string.detail_mode), stringResource(modeLabel(result["mode"])))
                    Detail(stringResource(R.string.detail_preferred), stringResource(if (result["preferred"] == "false") R.string.detail_preferred_no else R.string.detail_preferred_yes))
                }
            }
        }
    }
}

@Composable
internal fun RelatedLink() {
    val scheme = MaterialTheme.colorScheme
    if (LocalConfiguration.current.locales[0].language == "ko") {
        val context = LocalContext.current
        Column(Modifier.clickable {
            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(EXCELKOSPI_URL))) }
        }.padding(vertical = 6.dp)) {
            Hint(stringResource(R.string.promo_question))
            Text(stringResource(R.string.promo_excelkospi) + " →", fontSize = 14.sp,
                fontWeight = FontWeight.Medium, color = scheme.primary)
        }
    }
}

private const val EXCELKOSPI_URL = "https://excelkospi.ai/?utm_source=dundun&utm_medium=app&utm_campaign=done"

@StringRes
private fun modeLabel(mode: String?): Int = when (mode) {
    "separate" -> R.string.mode_separate
    "copy" -> R.string.mode_copy
    "already" -> R.string.mode_already
    else -> R.string.mode_merge
}

@Composable
private fun Detail(label: String, value: String) {
    DetailRow(label) {
        Text(value.ifBlank { "-" }, fontSize = 14.sp, lineHeight = 20.sp, color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
private fun DetailRow(label: String, value: @Composable () -> Unit) {
    // 이름 칸 너비를 고정해 값이 한 줄로 맞춰지게 한다.
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val scale = LocalDensity.current.fontScale
        val width = maxOf(100.dp, dimensionResource(R.dimen.detail_label_width)) * scale.coerceAtLeast(1f)
        if (maxWidth - width < 178.dp * scale) {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) { Hint(label); value() }
        } else Row(Modifier.fillMaxWidth()) {
            Box(Modifier.width(width).padding(end = 8.dp)) { Hint(label) }
            Box(Modifier.weight(1f)) { value() }
        }
    }
}

/** APN 타입 목록에서 dun 만 강조한다. */
@Composable
private fun TypeText(types: String, highlight: Boolean = true) {
    val scheme = MaterialTheme.colorScheme
    val parts = types.split(",").map(String::trim).filter(String::isNotEmpty)
    val text = buildAnnotatedString {
        parts.forEachIndexed { i, t ->
            if (i > 0) append(", ")
            if (highlight && t.equals("dun", true)) withStyle(SpanStyle(color = scheme.primary, fontWeight = FontWeight.SemiBold)) { append(t) }
            else append(t)
        }
    }
    Text(if (parts.isEmpty()) AnnotatedString("-") else text, fontSize = 14.sp, lineHeight = 20.sp, color = scheme.onSurface)
}
