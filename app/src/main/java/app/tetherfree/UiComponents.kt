package app.tetherfree

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun TopBar(title: String, onBack: (() -> Unit)?, onSettings: (() -> Unit)?) {
    val colors = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
        if (onBack == null) {
            Box(Modifier.size(36.dp).background(Color(0xFF315FE3), RoundedCornerShape(11.dp)), contentAlignment = Alignment.Center) {
                Icon(painterResource(R.drawable.ic_notify), null, tint = Color.White, modifier = Modifier.size(26.dp))
            }
            Spacer(Modifier.width(10.dp))
        } else IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.go_back))
        }
        Text(title, Modifier.weight(1f), fontSize = 23.sp, lineHeight = 30.sp, fontWeight = FontWeight.Bold)
        if (onSettings != null) IconButton(onClick = onSettings) {
            Icon(Icons.Rounded.Settings, stringResource(R.string.app_settings), tint = colors.onSurface)
        }
    }
}

@Composable
internal fun Card(content: @Composable ColumnScope.() -> Unit) {
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surface) {
        Column(content = content)
    }
}

@Composable
internal fun Panel(content: @Composable ColumnScope.() -> Unit) {
    Card { Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp), content = content) }
}

@Composable
internal fun Heading(text: String) {
    Text(text, fontSize = 21.sp, lineHeight = 29.sp, fontWeight = FontWeight.Bold)
}

@Composable
internal fun Hint(text: String) {
    Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp, lineHeight = 21.sp)
}

@Composable
internal fun Section(text: String) {
    Text(text, Modifier.padding(start = 4.dp, top = 6.dp), fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
internal fun Guide(step: Int, title: String, content: @Composable ColumnScope.() -> Unit) {
    Panel {
        Text(stringResource(R.string.guide_step, step), color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold, fontSize = 14.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            repeat(3) { i ->
                Spacer(Modifier.weight(1f).height(5.dp).background(
                    if (i < step) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                    CircleShape))
            }
        }
        Heading(title)
        content()
    }
}

@Composable
internal fun Instruction(index: Int, text: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        val primary = MaterialTheme.colorScheme.primary
        Box(Modifier.sizeIn(minWidth = 24.dp, minHeight = 24.dp).background(primary.copy(alpha = .12f), CircleShape),
            contentAlignment = Alignment.Center) {
            Text(index.toString(), color = primary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        }
        Text(text, Modifier.weight(1f), fontSize = 15.sp, lineHeight = 23.sp)
    }
}

@Composable
internal fun MenuItem(text: String, icon: ImageVector? = null, expanded: Boolean? = null, onClick: () -> Unit) {
    val anchor = remember { BringIntoViewRequester() }
    val density = LocalDensity.current
    LaunchedEffect(expanded) {
        if (expanded == true) {
            // Keep the toggle and the start of the expanded content together on short displays.
            androidx.compose.runtime.withFrameNanos { }
            anchor.bringIntoView(Rect(0f, 0f, 1f, with(density) { 264.dp.toPx() }))
        }
    }
    Row(Modifier.fillMaxWidth().bringIntoViewRequester(anchor).clickable(role = Role.Button, onClick = onClick)
        .heightIn(min = 56.dp).padding(horizontal = 18.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
        if (icon == null) Icon(painterResource(R.drawable.ic_notify), null, tint = MaterialTheme.colorScheme.primary)
        else Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
        Text(text, Modifier.weight(1f), fontSize = 15.sp, lineHeight = 22.sp, fontWeight = FontWeight.Medium)
        Icon(when (expanded) {
            true -> Icons.Rounded.KeyboardArrowUp
            false -> Icons.Rounded.KeyboardArrowDown
            null -> Icons.AutoMirrored.Rounded.KeyboardArrowRight
        }, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
internal fun Divider() = HorizontalDivider(Modifier.padding(start = 54.dp), color = MaterialTheme.colorScheme.outlineVariant)

@Composable
internal fun Primary(text: String, onClick: () -> Unit) {
    Button(onClick = onClick, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
        shape = RoundedCornerShape(14.dp), contentPadding = PaddingValues(12.dp)) {
        Text(text, fontSize = 16.sp, lineHeight = 22.sp, textAlign = TextAlign.Center, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
internal fun Secondary(text: String, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Button(onClick = onClick, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        colors = ButtonDefaults.buttonColors(containerColor = scheme.primary.copy(alpha = .105f), contentColor = scheme.primary),
        shape = RoundedCornerShape(14.dp), contentPadding = PaddingValues(12.dp)) {
        Text(text, fontSize = 15.sp, lineHeight = 22.sp, textAlign = TextAlign.Center, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
internal fun Status(text: String, busy: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        if (busy) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
        Text(text, fontSize = 15.sp, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
internal fun ErrorText(text: String) {
    Text(text, fontSize = 14.sp, lineHeight = 21.sp, color = MaterialTheme.colorScheme.error)
}
