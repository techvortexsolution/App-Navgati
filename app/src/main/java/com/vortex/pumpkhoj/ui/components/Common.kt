package com.vortex.pumpkhoj.ui.components

import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import com.vortex.pumpkhoj.ui.theme.sdp
import com.vortex.pumpkhoj.ui.theme.ssp
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vortex.pumpkhoj.data.AppStore
import com.vortex.pumpkhoj.data.FuelType
import com.vortex.pumpkhoj.ui.theme.LocalBrand

/** Space screens leave at the bottom so content clears the floating bottom bar. */
val LocalBottomInset = staticCompositionLocalOf { 0.dp }

@Composable
fun rememberHaptic(): () -> Unit {
    val h = LocalHapticFeedback.current
    return { if (AppStore.settings.haptics) h.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
}

// ---------------------------------------------------------------- bottom bar

data class TabItem(val label: String, val icon: ImageVector, val selectedIcon: ImageVector)

@Composable
fun FloatingBottomBar(tabs: List<TabItem>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val haptic = rememberHaptic()
    Surface(
        modifier = modifier
            .navigationBarsPadding()
            .padding(horizontal = 14.sdp, vertical = 10.sdp)
            .fillMaxWidth(),
        shape = RoundedCornerShape(30.sdp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        tonalElevation = 3.sdp,
        shadowElevation = 14.sdp,
    ) {
        Row(
            Modifier.padding(horizontal = 8.sdp, vertical = 8.sdp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            tabs.forEachIndexed { i, t ->
                val sel = i == selected
                val bg by animateColorAsState(
                    if (sel) MaterialTheme.colorScheme.primary else Color.Transparent,
                    spring(stiffness = Spring.StiffnessMediumLow), label = "tabBg",
                )
                val fg by animateColorAsState(
                    if (sel) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                    label = "tabFg",
                )
                Row(
                    Modifier
                        .clip(RoundedCornerShape(22.sdp))
                        .background(bg)
                        .clickable { haptic(); onSelect(i) }
                        .padding(horizontal = if (sel) 14.sdp else 12.sdp, vertical = 11.sdp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(if (sel) t.selectedIcon else t.icon, t.label, tint = fg, modifier = Modifier.size(22.sdp))
                    AnimatedVisibility(sel, enter = expandHorizontally() + fadeIn(), exit = shrinkHorizontally() + fadeOut()) {
                        Text(
                            t.label, color = fg, style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.padding(start = 6.sdp), maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------- building blocks

@Composable
fun GradientIcon(icon: ImageVector, size: Dp = 44.sdp, brush: Brush? = null, iconSize: Dp = size * 0.5f) {
    Box(
        Modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.32f))
            .background(brush ?: LocalBrand.current.gradient),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, null, tint = Color.White, modifier = Modifier.size(iconSize)) }
}

@Composable
fun TintIcon(icon: ImageVector, tint: Color, size: Dp = 42.sdp) {
    Box(
        Modifier.size(size).clip(RoundedCornerShape(size * 0.32f)).background(tint.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, null, tint = tint, modifier = Modifier.size(size * 0.52f)) }
}

@Composable
fun AppCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    color: Color = MaterialTheme.colorScheme.surfaceContainerLowest,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(24.sdp)
    val m = modifier
        .clip(shape)
        .background(color)
        .border(1.sdp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f), shape)
        .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
        .padding(16.sdp)
    Column(m, content = content)
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier, action: String? = null, onAction: (() -> Unit)? = null) {
    Row(modifier.fillMaxWidth().padding(top = 18.sdp, bottom = 8.sdp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text.uppercase(), style = MaterialTheme.typography.labelMedium, letterSpacing = 1.2.ssp,
            color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f),
        )
        if (action != null && onAction != null) {
            Text(
                action, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.clip(RoundedCornerShape(8.sdp)).clickable(onClick = onAction).padding(6.sdp),
            )
        }
    }
}

@Composable
fun FuelBadge(fuel: FuelType, small: Boolean = false) {
    Row(
        Modifier
            .clip(RoundedCornerShape(50))
            .background(fuel.tint.copy(alpha = 0.15f))
            .padding(horizontal = if (small) 8.sdp else 10.sdp, vertical = if (small) 3.sdp else 5.sdp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(6.sdp).clip(CircleShape).background(fuel.tint))
        Spacer(Modifier.width(5.sdp))
        Text(
            fuel.label, color = fuel.tint, fontWeight = FontWeight.Bold,
            fontSize = if (small) 11.ssp else 12.ssp,
        )
    }
}

@Composable
fun <T> ChoiceChips(
    options: List<T>,
    selected: T?,
    label: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    dot: ((T) -> Color?)? = null,
) {
    val haptic = rememberHaptic()
    val scroll = rememberScrollState()
    // Chip spans (x from..to, px) so the selected chip can be scrolled into view, e.g. when CNG
    // comes from a shortcut or the default-fuel setting and sits off-screen to the right.
    val spans = remember { mutableStateMapOf<Int, IntRange>() }
    val selIdx = options.indexOf(selected)
    val selSpan = spans[selIdx]
    LaunchedEffect(selIdx, selSpan, scroll.viewportSize) {
        val r = selSpan ?: return@LaunchedEffect
        val vw = scroll.viewportSize.takeIf { it > 0 } ?: return@LaunchedEffect
        when {
            r.last > scroll.value + vw -> scroll.animateScrollTo(r.last - vw)
            r.first < scroll.value -> scroll.animateScrollTo(r.first)
        }
    }
    Row(modifier.horizontalScroll(scroll), horizontalArrangement = Arrangement.spacedBy(8.sdp)) {
        options.forEachIndexed { i, o ->
            val sel = o == selected
            val c = dot?.invoke(o)
            FilterChip(
                modifier = Modifier.onPlaced { val x = it.positionInParent().x.toInt(); spans[i] = x..(x + it.size.width) },
                selected = sel,
                onClick = { haptic(); onSelect(o) },
                label = { Text(label(o)) },
                leadingIcon = c?.let { { Box(Modifier.size(8.sdp).clip(CircleShape).background(it)) } },
                shape = RoundedCornerShape(14.sdp),
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                ),
            )
        }
    }
}

@Composable
fun NumField(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    suffix: String? = null,
    prefix: String? = null,
    decimal: Boolean = true,
) {
    OutlinedTextField(
        value = value,
        onValueChange = { v -> if (v.isEmpty() || v.matches(Regex(if (decimal) "^\\d*\\.?\\d*$" else "^\\d*$"))) onChange(v) },
        label = { Text(label) },
        singleLine = true,
        suffix = suffix?.let { { Text(it) } },
        prefix = prefix?.let { { Text(it) } },
        keyboardOptions = KeyboardOptions(keyboardType = if (decimal) KeyboardType.Decimal else KeyboardType.Number),
        shape = RoundedCornerShape(16.sdp),
        modifier = modifier.fillMaxWidth(),
    )
}

fun String.dbl(): Double = toDoubleOrNull() ?: 0.0

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubScreen(
    title: String,
    onBack: () -> Unit,
    actions: @Composable RowScope.() -> Unit = {},
    bottomBar: @Composable () -> Unit = {},
    content: @Composable (PaddingValues) -> Unit,
) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") }
                },
                actions = actions,
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
        bottomBar = bottomBar,
        content = content,
    )
}

@Composable
fun ResultRow(label: String, value: String, highlight: Boolean = false) {
    Row(Modifier.fillMaxWidth().padding(vertical = 7.sdp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        Text(
            value,
            style = if (highlight) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleSmall,
            color = if (highlight) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
fun StatTile(label: String, value: String, modifier: Modifier = Modifier, icon: ImageVector? = null) {
    Column(
        modifier
            .clip(RoundedCornerShape(20.sdp))
            .background(MaterialTheme.colorScheme.surfaceContainerLowest)
            .border(1.sdp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f), RoundedCornerShape(20.sdp))
            .padding(14.sdp),
    ) {
        if (icon != null) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.sdp))
            Spacer(Modifier.height(8.sdp))
        }
        Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, maxLines = 1)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
    }
}

@Composable
fun BarChart(data: List<Pair<String, Double>>, modifier: Modifier = Modifier, barColor: Color = MaterialTheme.colorScheme.primary) {
    val max = (data.maxOfOrNull { it.second } ?: 0.0).coerceAtLeast(1.0)
    val track = MaterialTheme.colorScheme.surfaceContainerHigh
    val faded = barColor.copy(alpha = 0.45f)
    Column(modifier) {
        Canvas(Modifier.fillMaxWidth().height(120.sdp)) {
            val n = data.size
            val slot = size.width / n
            val bw = slot * 0.52f
            data.forEachIndexed { i, (_, v) ->
                val x = i * slot + (slot - bw) / 2
                drawRoundRect(track, Offset(x, 0f), Size(bw, size.height), CornerRadius(bw / 2.6f))
                val h = (v / max).toFloat() * size.height
                if (h > 0) drawRoundRect(
                    if (i == n - 1) barColor else faded, Offset(x, size.height - h), Size(bw, h), CornerRadius(bw / 2.6f),
                )
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 6.sdp)) {
            data.forEach { (l, _) ->
                Text(
                    l, modifier = Modifier.weight(1f), style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
            }
        }
    }
}

@Composable
fun EmptyState(icon: ImageVector, title: String, body: String, modifier: Modifier = Modifier, action: (@Composable () -> Unit)? = null) {
    Column(modifier.fillMaxWidth().padding(28.sdp), horizontalAlignment = Alignment.CenterHorizontally) {
        GradientIcon(icon, size = 76.sdp)
        Spacer(Modifier.height(16.sdp))
        Text(title, style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(6.sdp))
        Text(
            body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
        if (action != null) { Spacer(Modifier.height(16.sdp)); action() }
    }
}

// ---------------------------------------------------------------- intents

object Launch {
    fun navigate(ctx: Context, lat: Double, lon: Double, label: String) {
        com.vortex.pumpkhoj.data.Telemetry.event("navigate_start")
        val google = Intent(Intent.ACTION_VIEW, Uri.parse("google.navigation:q=$lat,$lon"))
            .setPackage("com.google.android.apps.maps")
        try {
            ctx.startActivity(google)
        } catch (_: ActivityNotFoundException) {
            open(ctx, "geo:$lat,$lon?q=$lat,$lon(${Uri.encode(label)})")
        }
    }

    fun open(ctx: Context, url: String) {
        try {
            ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(ctx, "No app found to open this", Toast.LENGTH_SHORT).show()
        }
    }

    fun dial(ctx: Context, number: String) = open(ctx, "tel:$number")

    fun shareText(ctx: Context, text: String, title: String = "Share") {
        val i = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
        ctx.startActivity(Intent.createChooser(i, title))
    }

    fun email(ctx: Context, to: String, subject: String) {
        val i = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:")).putExtra(Intent.EXTRA_EMAIL, arrayOf(to))
            .putExtra(Intent.EXTRA_SUBJECT, subject)
        try { ctx.startActivity(i) } catch (_: ActivityNotFoundException) {
            Toast.makeText(ctx, "No email app installed", Toast.LENGTH_SHORT).show()
        }
    }
}
