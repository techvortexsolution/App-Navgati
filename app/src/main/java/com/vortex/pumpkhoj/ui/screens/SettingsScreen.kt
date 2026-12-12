package com.vortex.pumpkhoj.ui.screens

import com.vortex.pumpkhoj.ui.theme.sdp
import android.Manifest
import android.annotation.SuppressLint
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.content.Context
import android.os.Build
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForwardIos
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.vortex.pumpkhoj.R
import com.vortex.pumpkhoj.data.AppStore
import com.vortex.pumpkhoj.data.FuelType
import com.vortex.pumpkhoj.data.ThemeMode
import com.vortex.pumpkhoj.data.RenewalAlerts
import com.vortex.pumpkhoj.data.DailyTips
import com.vortex.pumpkhoj.data.PushTopics
import com.vortex.pumpkhoj.data.Telemetry
import com.vortex.pumpkhoj.data.fmtDate
import com.vortex.pumpkhoj.ui.LocalNav
import com.vortex.pumpkhoj.ui.Screen
import com.vortex.pumpkhoj.ui.components.*
import com.vortex.pumpkhoj.ui.theme.LocalBrand
import com.vortex.pumpkhoj.ui.theme.Palettes
import com.vortex.pumpkhoj.ui.theme.palette

/** TODO(owner): replace with your real support address before publishing. */
const val SUPPORT_EMAIL = com.vortex.pumpkhoj.data.AppInfo.SUPPORT_EMAIL

const val PRIVACY_ASSET = "privacy_policy.html"
const val TERMS_ASSET = "terms_conditions.html"

fun appVersion(ctx: Context): String = runCatching {
    val pi = ctx.packageManager.getPackageInfo(ctx.packageName, 0)
    val code = if (Build.VERSION.SDK_INT >= 28) pi.longVersionCode else @Suppress("DEPRECATION") pi.versionCode.toLong()
    "${pi.versionName} ($code)"
}.getOrDefault("1.0.0")

@Composable
fun SettingsScreen() {
    val ctx = LocalContext.current
    val nav = LocalNav.current
    val bottom = LocalBottomInset.current
    val s = AppStore.settings
    val appName = stringResource(R.string.app_name)
    var confirmClear by remember { mutableStateOf(false) }
    var pickCurrency by remember { mutableStateOf(false) }
    var pickFuel by remember { mutableStateOf(false) }
    var restoreMsg by remember { mutableStateOf<String?>(null) }

    val backupLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) restoreMsg = runCatching {
            ctx.contentResolver.openOutputStream(uri)!!.use { it.write(AppStore.backupJson().toByteArray()) }
            "Backup saved. Keep it somewhere safe, like Drive or your email."
        }.getOrElse { "Couldn't save the backup: ${it.message}" }
    }
    val restoreLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) restoreMsg = runCatching {
            val text = ctx.contentResolver.openInputStream(uri)!!.use { it.readBytes().decodeToString() }
            "Restored: " + AppStore.restore(text)
        }.getOrElse { "Couldn't restore: ${it.message ?: "invalid file"}" }
    }
    // Which notification switch asked for the Android 13+ permission.
    var notifFor by remember { mutableStateOf("") }
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        when (notifFor) {
            "renewals" -> { AppStore.updateSettings { it.copy(renewalAlerts = granted) }; if (granted) RenewalAlerts.check(ctx) }
            "tips" -> { AppStore.updateSettings { it.copy(dailyTips = granted) }; DailyTips.schedule(ctx) }
            "news" -> { AppStore.updateSettings { it.copy(pushNews = granted) }; PushTopics.sync(ctx) }
        }
    }
    /** Turns a notification switch on (asking for permission first if needed) or off. */
    fun notifToggle(key: String, on: Boolean, apply: (Boolean) -> Unit) {
        if (on && !RenewalAlerts.canNotify(ctx) && Build.VERSION.SDK_INT >= 33) {
            notifFor = key; notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else apply(on)
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding()
            .padding(horizontal = 16.sdp).padding(top = 12.sdp, bottom = bottom + 16.sdp),
    ) {
        Text("Settings", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(14.sdp))

        // Brand card
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(26.sdp)).background(LocalBrand.current.gradient).padding(18.sdp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(54.sdp).clip(RoundedCornerShape(18.sdp)).background(Color.White.copy(alpha = 0.2f)), contentAlignment = Alignment.Center) {
                Image(painterResource(R.drawable.ic_logo), null, Modifier.size(34.sdp), colorFilter = ColorFilter.tint(Color.White))
            }
            Spacer(Modifier.width(14.sdp))
            Column(Modifier.weight(1f)) {
                Text(appName, style = MaterialTheme.typography.titleLarge, color = Color.White)
                Text("Free forever · No ads · No sign-in", style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.9f))
            }
        }

        SectionTitle("Appearance")
        Group {
            Row(
                Modifier.fillMaxWidth().clickable { nav.push(Screen.ThemeStore) }.padding(16.sdp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TintIcon(Icons.Rounded.Palette, MaterialTheme.colorScheme.primary, 40.sdp)
                Spacer(Modifier.width(14.sdp))
                Column(Modifier.weight(1f)) {
                    Text("Theme Store", style = MaterialTheme.typography.titleSmall)
                    Text(if (s.dynamicColor) "Wallpaper colours" else palette(s.paletteId).name, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Row(horizontalArrangement = Arrangement.spacedBy((-8).sdp)) {
                    Palettes.take(4).forEach { p ->
                        Box(Modifier.size(22.sdp).clip(CircleShape).border(2.sdp, MaterialTheme.colorScheme.surfaceContainerLowest, CircleShape).background(Brush.linearGradient(listOf(p.primary, p.secondary))))
                    }
                }
                Spacer(Modifier.width(8.sdp))
                Icon(Icons.AutoMirrored.Rounded.ArrowForwardIos, null, Modifier.size(14.sdp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Divider()
            Column(Modifier.padding(16.sdp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TintIcon(Icons.Rounded.DarkMode, MaterialTheme.colorScheme.primary, 40.sdp)
                    Spacer(Modifier.width(14.sdp))
                    Text("Mode", style = MaterialTheme.typography.titleSmall)
                }
                Spacer(Modifier.height(12.sdp))
                SegmentedTabs(ThemeMode.entries.map { it.label }, s.mode.ordinal) { i -> AppStore.updateSettings { it.copy(mode = ThemeMode.entries[i]) } }
            }
            Divider()
            ToggleRow(Icons.Rounded.Contrast, "AMOLED black", "Pure black backgrounds in dark mode", s.amoled) { v -> AppStore.updateSettings { it.copy(amoled = v) } }
        }

        SectionTitle("Preferences")
        Group {
            NavRow(Icons.Rounded.LocalGasStation, "Default fuel filter", s.defaultFuel?.label ?: "All fuels") { pickFuel = true }
            Divider()
            Column(Modifier.padding(16.sdp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TintIcon(Icons.Rounded.Radar, MaterialTheme.colorScheme.primary, 40.sdp)
                    Spacer(Modifier.width(14.sdp))
                    Text("Search radius", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                    Text("${s.radiusKm} km", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                }
                Slider(
                    value = s.radiusKm.toFloat(), onValueChange = { v -> AppStore.updateSettings { it.copy(radiusKm = v.toInt()) } },
                    valueRange = 2f..25f,
                )
            }
            Divider()
            ToggleRow(Icons.Rounded.Straighten, "Use miles", "Distances in miles instead of km", s.useMiles) { v -> AppStore.updateSettings { it.copy(useMiles = v) } }
            Divider()
            NavRow(Icons.Rounded.Payments, "Currency symbol", s.currency) { pickCurrency = true }
            Divider()
            ToggleRow(Icons.Rounded.Vibration, "Haptic feedback", "Subtle vibration on taps", s.haptics) { v -> AppStore.updateSettings { it.copy(haptics = v) } }
            Divider()
            ToggleRow(
                Icons.Rounded.NotificationsActive, "Renewal alerts",
                "PUC, insurance, hydrotest: 7 days, 1 day and on the due date",
                s.renewalAlerts && RenewalAlerts.canNotify(ctx),
            ) { v -> notifToggle("renewals", v) { on -> AppStore.updateSettings { it.copy(renewalAlerts = on) } } }
            Divider()
            ToggleRow(
                Icons.Rounded.Lightbulb, "Daily tips",
                "A short fuel-saving tip at 9:30 am and 6:30 pm",
                s.dailyTips && RenewalAlerts.canNotify(ctx),
            ) { v -> notifToggle("tips", v) { on -> AppStore.updateSettings { it.copy(dailyTips = on) }; DailyTips.schedule(ctx) } }
            Divider()
            ToggleRow(
                Icons.Rounded.Campaign, "News & updates",
                "Occasional announcements from PumpKhoj",
                s.pushNews && RenewalAlerts.canNotify(ctx),
            ) { v -> notifToggle("news", v) { on -> AppStore.updateSettings { it.copy(pushNews = on) }; PushTopics.sync(ctx) } }
            Divider()
            ToggleRow(
                Icons.Rounded.Insights, "Share usage & crash reports",
                "Anonymous app usage and crash data help us fix bugs. No ads, no location, no personal data.",
                s.shareDiagnostics,
            ) { v -> AppStore.updateSettings { it.copy(shareDiagnostics = v) }; Telemetry.apply(v) }
        }

        SectionTitle("Your data")
        Group {
            NavRow(Icons.Rounded.Backup, "Back up everything", "One JSON file you own: vehicles, logs, renewals, notes") {
                backupLauncher.launch("pumpkhoj-backup-${fmtDate(System.currentTimeMillis(), "yyyy-MM-dd")}.json")
            }
            Divider()
            NavRow(Icons.Rounded.SettingsBackupRestore, "Restore from backup", "Replaces the data on this phone") {
                restoreLauncher.launch(arrayOf("application/json", "text/plain", "application/octet-stream"))
            }
            Divider()
            NavRow(Icons.Rounded.IosShare, "Export fuel logs (CSV)", "${AppStore.logs.size} entries, opens in Sheets or Excel") { exportCsv(ctx) }
            Divider()
            NavRow(Icons.Rounded.DeleteSweep, "Clear all data", "Vehicles, logs, renewals, saved stations, notes", danger = true) { confirmClear = true }
        }

        SectionTitle("Support")
        Group {
            NavRow(Icons.Rounded.StarRate, "Rate the app", "Love it? A review helps a lot") {
                Launch.open(ctx, "market://details?id=${ctx.packageName}")
            }
            Divider()
            NavRow(Icons.Rounded.Share, "Share with friends", "Free, no ads, no sign-in") {
                Launch.shareText(ctx, "$appName: find CNG, petrol and EV stations and track fuel spend. Free, no ads:\nhttps://play.google.com/store/apps/details?id=${ctx.packageName}")
            }
            Divider()
            NavRow(Icons.Rounded.MailOutline, "Send feedback", "Ideas, bugs, station data issues") {
                Launch.email(ctx, SUPPORT_EMAIL, "$appName feedback (v${appVersion(ctx)})")
            }
        }

        SectionTitle("Legal")
        Group {
            NavRow(Icons.Rounded.PrivacyTip, "Privacy Policy", "What stays on your phone and what is shared") {
                nav.push(Screen.Doc(PRIVACY_ASSET, "Privacy Policy"))
            }
            Divider()
            NavRow(Icons.Rounded.Gavel, "Terms & Conditions", "Rules for using the app") {
                nav.push(Screen.Doc(TERMS_ASSET, "Terms & Conditions"))
            }
            Divider()
            NavRow(Icons.Rounded.Public, "Open-source licences & data", "© OpenStreetMap contributors (ODbL) · libraries") {
                nav.push(Screen.Licenses)
            }
        }

        SectionTitle("About")
        Group {
            NavRow(Icons.Rounded.Info, "App version", appVersion(ctx), showArrow = false) {}
        }
        Text(
            "Made with care in India · $appName",
            style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth().padding(top = 20.sdp), textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
    }

    restoreMsg?.let { m ->
        AlertDialog(
            onDismissRequest = { restoreMsg = null },
            icon = { Icon(Icons.Rounded.Backup, null) },
            title = { Text("Backup") },
            text = { Text(m) },
            confirmButton = { TextButton(onClick = { restoreMsg = null }) { Text("OK") } },
        )
    }
    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            icon = { Icon(Icons.Rounded.DeleteSweep, null) },
            title = { Text("Clear all data?") },
            text = { Text("This permanently deletes all vehicles, fuel logs, renewals and saved stations on this phone. Your theme settings are kept. This can't be undone.") },
            confirmButton = { TextButton(onClick = { AppStore.clearAllData(); confirmClear = false }) { Text("Delete everything", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("Cancel") } },
        )
    }
    if (pickCurrency) {
        PickerDialog("Currency symbol", listOf("₹", "$", "€", "£", "AED", "Rs", "৳", "₨", "SAR"), s.currency, { it }, { c ->
            AppStore.updateSettings { it.copy(currency = c) }; pickCurrency = false
        }) { pickCurrency = false }
    }
    if (pickFuel) {
        PickerDialog("Default fuel filter", listOf<FuelType?>(null) + FuelType.entries, s.defaultFuel, { it?.label ?: "All fuels" }, { f ->
            AppStore.updateSettings { it.copy(defaultFuel = f) }; pickFuel = false
        }) { pickFuel = false }
    }
}

@Composable
private fun Group(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(24.sdp)).background(MaterialTheme.colorScheme.surfaceContainerLowest)
            .border(1.sdp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f), RoundedCornerShape(24.sdp)),
        content = content,
    )
}

@Composable
private fun Divider() = HorizontalDivider(Modifier.padding(start = 70.sdp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

@Composable
private fun NavRow(icon: ImageVector, title: String, subtitle: String, danger: Boolean = false, showArrow: Boolean = true, onClick: () -> Unit) {
    val tint = if (danger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(16.sdp), verticalAlignment = Alignment.CenterVertically) {
        TintIcon(icon, tint, 40.sdp)
        Spacer(Modifier.width(14.sdp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = if (danger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (showArrow) Icon(Icons.AutoMirrored.Rounded.ArrowForwardIos, null, Modifier.size(14.sdp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun ToggleRow(icon: ImageVector, title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val haptic = rememberHaptic()
    Row(Modifier.fillMaxWidth().clickable { haptic(); onChange(!checked) }.padding(16.sdp), verticalAlignment = Alignment.CenterVertically) {
        TintIcon(icon, MaterialTheme.colorScheme.primary, 40.sdp)
        Spacer(Modifier.width(14.sdp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked, { haptic(); onChange(it) })
    }
}

@Composable
private fun <T> PickerDialog(title: String, options: List<T>, selected: T, label: (T) -> String, onPick: (T) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                options.forEach { o ->
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.sdp)).clickable { onPick(o) }.padding(vertical = 10.sdp), verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(o == selected, { onPick(o) })
                        Text(label(o), style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}

// ---------------------------------------------------------------- Theme Store

@Composable
fun ThemeStoreScreen(onBack: () -> Unit) {
    val s = AppStore.settings
    val haptic = rememberHaptic()
    SubScreen("Theme Store", onBack) { pad ->
        Column(
            Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.sdp).navigationBarsPadding(),
        ) {
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(26.sdp)).background(LocalBrand.current.gradient).padding(20.sdp)) {
                Icon(Icons.Rounded.AutoAwesome, null, tint = Color.White)
                Spacer(Modifier.height(8.sdp))
                Text("Every theme is free", style = MaterialTheme.typography.titleLarge, color = Color.White)
                Text("Tap a theme to apply it instantly across the app.", style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.9f))
            }
            SectionTitle("Mode")
            SegmentedTabs(ThemeMode.entries.map { it.label }, s.mode.ordinal) { i -> AppStore.updateSettings { it.copy(mode = ThemeMode.entries[i]) } }
            Spacer(Modifier.height(10.sdp))
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.sdp)).background(MaterialTheme.colorScheme.surfaceContainerLowest).padding(14.sdp), verticalAlignment = Alignment.CenterVertically) {
                Text("AMOLED black in dark mode", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                Switch(s.amoled, { v -> AppStore.updateSettings { it.copy(amoled = v) } })
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                Spacer(Modifier.height(10.sdp))
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.sdp)).background(MaterialTheme.colorScheme.surfaceContainerLowest).padding(14.sdp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Wallpaper colours", style = MaterialTheme.typography.titleSmall)
                        Text("Match your phone's wallpaper (Material You)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(s.dynamicColor, { v -> AppStore.updateSettings { it.copy(dynamicColor = v) } })
                }
            }
            SectionTitle("Palettes")
            Palettes.chunked(2).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(12.sdp), modifier = Modifier.padding(bottom = 12.sdp)) {
                    row.forEach { p ->
                        val applied = !s.dynamicColor && s.paletteId == p.id
                        Column(
                            Modifier.weight(1f).clip(RoundedCornerShape(24.sdp)).background(MaterialTheme.colorScheme.surfaceContainerLowest)
                                .border(if (applied) 2.5.sdp else 1.sdp, if (applied) p.primary else MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(24.sdp))
                                .clickable { haptic(); AppStore.updateSettings { it.copy(paletteId = p.id, dynamicColor = false) }; Telemetry.event("theme_applied", "palette" to p.id) }
                                .padding(10.sdp),
                        ) {
                            // mini phone mock-up
                            Column(Modifier.fillMaxWidth().height(130.sdp).clip(RoundedCornerShape(16.sdp)).background(Color(0xFFF7F8F8))) {
                                Box(Modifier.fillMaxWidth().height(52.sdp).background(Brush.linearGradient(listOf(p.primary, p.secondary))).padding(10.sdp)) {
                                    Box(Modifier.size(width = 50.sdp, height = 8.sdp).clip(CircleShape).background(Color.White.copy(alpha = 0.85f)))
                                    Box(Modifier.align(Alignment.BottomStart).size(width = 80.sdp, height = 12.sdp).clip(CircleShape).background(Color.White))
                                }
                                Row(Modifier.padding(8.sdp), horizontalArrangement = Arrangement.spacedBy(5.sdp)) {
                                    Box(Modifier.size(width = 30.sdp, height = 14.sdp).clip(CircleShape).background(p.primary))
                                    Box(Modifier.size(width = 30.sdp, height = 14.sdp).clip(CircleShape).background(p.primary.copy(alpha = 0.18f)))
                                    Box(Modifier.size(width = 22.sdp, height = 14.sdp).clip(CircleShape).background(p.tertiary.copy(alpha = 0.3f)))
                                }
                                Box(Modifier.padding(horizontal = 8.sdp).fillMaxWidth().height(28.sdp).clip(RoundedCornerShape(8.sdp)).background(Color.White))
                                Spacer(Modifier.weight(1f))
                                Box(Modifier.padding(8.sdp).align(Alignment.End).size(width = 44.sdp, height = 16.sdp).clip(RoundedCornerShape(6.sdp)).background(p.primary))
                            }
                            Spacer(Modifier.height(10.sdp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(p.name, style = MaterialTheme.typography.titleSmall)
                                    Text(p.tagline, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                                }
                                if (applied) Icon(Icons.Rounded.CheckCircle, "Applied", tint = p.primary)
                            }
                            Spacer(Modifier.height(4.sdp))
                            Text(
                                if (applied) "Applied" else "Free · Apply",
                                style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold,
                                color = if (applied) p.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.sdp))
        }
    }
}

// ---------------------------------------------------------------- themed HTML documents

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun WebDocScreen(asset: String, title: String, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val brand = LocalBrand.current
    val appName = stringResource(R.string.app_name)
    fun hex(c: Color) = String.format("#%06X", 0xFFFFFF and c.toArgb())
    val html = remember(asset, cs, brand) {
        val raw = runCatching { ctx.assets.open(asset).bufferedReader().use { it.readText() } }.getOrDefault("<p>Document not found.</p>")
        mapOf(
            "{{BG}}" to hex(cs.background), "{{SURFACE}}" to hex(cs.surfaceContainerLowest), "{{TEXT}}" to hex(cs.onSurface),
            "{{MUTED}}" to hex(cs.onSurfaceVariant), "{{PRIMARY}}" to hex(cs.primary), "{{ON_PRIMARY}}" to hex(cs.onPrimary),
            "{{ACCENT}}" to hex(brand.end), "{{BORDER}}" to hex(cs.outlineVariant), "{{CHIP}}" to hex(cs.primaryContainer),
            "{{ON_CHIP}}" to hex(cs.onPrimaryContainer), "{{SCHEME}}" to if (brand.isDark) "dark" else "light",
            "{{APP_NAME}}" to appName, "{{EMAIL}}" to SUPPORT_EMAIL, "{{VERSION}}" to appVersion(ctx),
        ).entries.fold(raw) { acc, (k, v) -> acc.replace(k, v) }
    }
    SubScreen(title, onBack) { pad ->
        AndroidView(
            factory = { c ->
                WebView(c).apply {
                    setBackgroundColor(cs.background.toArgb())
                    settings.javaScriptEnabled = false
                    settings.allowFileAccess = false
                    webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                            Launch.open(c, request.url.toString()); return true
                        }
                    }
                }
            },
            update = { w ->
                if (w.tag != html) {
                    w.tag = html
                    w.setBackgroundColor(cs.background.toArgb())
                    w.loadDataWithBaseURL("file:///android_asset/", html, "text/html", "utf-8", null)
                }
            },
            modifier = Modifier.padding(pad).fillMaxSize(),
        )
    }
}
