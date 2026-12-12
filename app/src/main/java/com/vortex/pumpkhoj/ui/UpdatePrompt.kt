package com.vortex.pumpkhoj.ui

import android.app.Activity
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.pm.PackageInfoCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.google.android.play.core.appupdate.AppUpdateInfo
import com.google.android.play.core.appupdate.AppUpdateManager
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import com.google.android.play.core.appupdate.AppUpdateOptions
import com.google.android.play.core.appupdate.testing.FakeAppUpdateManager
import com.google.android.play.core.install.InstallStateUpdatedListener
import com.google.android.play.core.install.model.AppUpdateType
import com.google.android.play.core.install.model.InstallStatus
import com.google.android.play.core.install.model.UpdateAvailability
import com.google.android.play.core.ktx.requestAppUpdateInfo
import com.vortex.pumpkhoj.data.AppStore
import com.vortex.pumpkhoj.data.Telemetry
import com.vortex.pumpkhoj.ui.theme.LocalBrand
import com.vortex.pumpkhoj.ui.theme.sdp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Google Play in-app updates with our own UI.
 *
 * 1. On every resume we ask Play whether a newer build is published for this install.
 * 2. If so, a custom dialog appears on the home screen (Explore tab, nothing pushed on top).
 *    "Later" snoozes this version for [SNOOZE_DAYS]; a *required* update (Play priority ≥ 4, set
 *    via the Play Developer API, or the installed version is ≥ [STALE_DAYS] days old) has no "Later".
 * 3. "Update now" starts a FLEXIBLE update (downloads in the background with our progress banner),
 *    or IMMEDIATE (Play's full-screen flow) for required updates or when flexible isn't allowed.
 * 4. When the download finishes, a "Restart to finish" card calls completeUpdate().
 *
 * Only works for installs from Google Play (internal testing/internal app sharing count).
 * Debug QA: `--ez d_update true` swaps in FakeAppUpdateManager and simulates the whole flow.
 */
object AppUpdates {
    const val SNOOZE_DAYS = 2
    const val STALE_DAYS = 30
    /** Debug builds only (MainActivity d_update). */
    var fakeForQa by mutableStateOf(false)
}

private fun versionCode(ctx: Context): Long =
    runCatching { PackageInfoCompat.getLongVersionCode(ctx.packageManager.getPackageInfo(ctx.packageName, 0)) }.getOrDefault(0)

@Composable
fun UpdatePrompt(onHome: Boolean) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val fake = AppUpdates.fakeForQa
    val manager: AppUpdateManager = remember(fake) {
        if (fake) FakeAppUpdateManager(ctx).apply { setUpdateAvailable((versionCode(ctx) + 1).toInt()); setUpdatePriority(2) }
        else AppUpdateManagerFactory.create(ctx)
    }
    var info by remember { mutableStateOf<AppUpdateInfo?>(null) }
    var required by remember { mutableStateOf(false) }
    var showDialog by remember { mutableStateOf(false) }
    var progress by remember { mutableStateOf<Float?>(null) }
    var downloaded by remember { mutableStateOf(false) }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { res ->
        Telemetry.event(if (res.resultCode == Activity.RESULT_OK) "update_play_accepted" else "update_play_declined")
    }

    DisposableEffect(manager) {
        val listener = InstallStateUpdatedListener { st ->
            when (st.installStatus()) {
                InstallStatus.DOWNLOADING -> {
                    val total = st.totalBytesToDownload()
                    progress = if (total > 0) st.bytesDownloaded().toFloat() / total else 0f
                }
                InstallStatus.DOWNLOADED -> { progress = null; downloaded = true; Telemetry.event("update_downloaded") }
                InstallStatus.INSTALLED, InstallStatus.FAILED, InstallStatus.CANCELED -> { progress = null }
                else -> {}
            }
        }
        manager.registerListener(listener)
        onDispose { manager.unregisterListener(listener) }
    }

    suspend fun check() {
        val i = runCatching { manager.requestAppUpdateInfo() }.getOrNull() ?: return
        when {
            i.installStatus() == InstallStatus.DOWNLOADED -> downloaded = true
            i.updateAvailability() == UpdateAvailability.DEVELOPER_TRIGGERED_UPDATE_IN_PROGRESS ->
                // an IMMEDIATE update was interrupted: resume Play's flow
                runCatching { manager.startUpdateFlowForResult(i, launcher, AppUpdateOptions.defaultOptions(AppUpdateType.IMMEDIATE)) }
            i.updateAvailability() == UpdateAvailability.UPDATE_AVAILABLE && progress == null -> {
                info = i
                required = i.updatePriority() >= 4 || (i.clientVersionStalenessDays() ?: 0) >= AppUpdates.STALE_DAYS
                val snoozedAt = AppStore.number("update_snooze_${i.availableVersionCode()}")
                val snoozed = System.currentTimeMillis() - snoozedAt < AppUpdates.SNOOZE_DAYS * 86_400_000L
                if (required || !snoozed) {
                    if (!showDialog) Telemetry.event("update_prompt_shown", "required" to required)
                    showDialog = true
                }
            }
        }
    }

    LaunchedEffect(manager) { check() }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { scope.launch { check() } }

    fun startUpdate() {
        val i = info ?: return
        showDialog = false
        val type = if (!required && i.isUpdateTypeAllowed(AppUpdateType.FLEXIBLE)) AppUpdateType.FLEXIBLE else AppUpdateType.IMMEDIATE
        Telemetry.event("update_now", "type" to if (type == AppUpdateType.FLEXIBLE) "flexible" else "immediate")
        runCatching { manager.startUpdateFlowForResult(i, launcher, AppUpdateOptions.newBuilder(type).build()) }
        if (manager is FakeAppUpdateManager) scope.launch {
            // QA simulation of Play: accept, download in steps, finish.
            manager.userAcceptsUpdate(); manager.downloadStarts()
            manager.setTotalBytesToDownload(100)
            for (b in 10..100 step 15) { delay(450); manager.setBytesDownloaded(b.toLong()) }
            delay(400); manager.downloadCompletes()
        }
    }

    // ---- 1) custom "update available" dialog, home screen only
    if (showDialog && onHome && info != null) {
        UpdateDialog(
            required = required,
            onUpdate = ::startUpdate,
            onLater = {
                showDialog = false
                AppStore.setNumber("update_snooze_${info!!.availableVersionCode()}", System.currentTimeMillis())
                Telemetry.event("update_later")
            },
        )
    }

    // ---- 2) download progress + 3) restart card
    // Same offset the tabs use: system nav bar + our floating bottom bar.
    val bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 92.sdp
    Box(Modifier.fillMaxSize().padding(bottom = bottom + 8.sdp), contentAlignment = Alignment.BottomCenter) {
        AnimatedVisibility(onHome && (progress != null || downloaded), enter = slideInVertically { it } + fadeIn(), exit = slideOutVertically { it } + fadeOut()) {
            UpdateStatusCard(
                progress = progress,
                downloaded = downloaded,
                onRestart = {
                    Telemetry.event("update_restart")
                    manager.completeUpdate()
                    if (manager is FakeAppUpdateManager) { manager.installCompletes(); downloaded = false; AppUpdates.fakeForQa = false }
                },
            )
        }
    }
}

@Composable
private fun UpdateDialog(required: Boolean, onUpdate: () -> Unit, onLater: () -> Unit) {
    val brand = LocalBrand.current
    Dialog(
        onDismissRequest = { if (!required) onLater() },
        properties = DialogProperties(dismissOnBackPress = !required, dismissOnClickOutside = !required, usePlatformDefaultWidth = false),
    ) {
        Surface(
            Modifier.padding(horizontal = 24.sdp).widthIn(max = 420.sdp).fillMaxWidth(),
            shape = RoundedCornerShape(28.sdp),
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            tonalElevation = 2.dp,
        ) {
            Column {
                // gradient hero
                Box(
                    Modifier.fillMaxWidth().height(132.sdp).background(Brush.linearGradient(listOf(brand.start, brand.end))),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(Modifier.size(132.sdp).clip(CircleShape).background(Color.White.copy(alpha = 0.10f)))
                    Box(Modifier.size(86.sdp).clip(CircleShape).background(Color.White.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.SystemUpdate, null, tint = Color.White, modifier = Modifier.size(42.sdp))
                    }
                }
                Column(Modifier.padding(horizontal = 22.sdp, vertical = 20.sdp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        if (required) "Update required" else "A new version is ready",
                        style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(8.sdp))
                    Text(
                        if (required) "This version of PumpKhoj is out of date. Update now to keep station data and features working."
                        else "Get the latest improvements and fixes. It downloads in the background while you keep using the app.",
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(14.sdp))
                    Row(horizontalArrangement = Arrangement.spacedBy(14.sdp)) {
                        Perk(Icons.Rounded.Bolt, "Faster")
                        Perk(Icons.Rounded.CheckCircle, "Fixes")
                        Perk(Icons.Rounded.Download, "Small download")
                    }
                    Spacer(Modifier.height(20.sdp))
                    Button(onClick = onUpdate, modifier = Modifier.fillMaxWidth().height(50.sdp), shape = RoundedCornerShape(16.sdp)) {
                        Text("Update now", style = MaterialTheme.typography.titleSmall)
                    }
                    if (!required) {
                        TextButton(onClick = onLater, modifier = Modifier.fillMaxWidth()) { Text("Later") }
                    }
                }
            }
        }
    }
}

@Composable
private fun Perk(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.sdp))
        Spacer(Modifier.width(4.sdp))
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
    }
}

@Composable
private fun UpdateStatusCard(progress: Float?, downloaded: Boolean, onRestart: () -> Unit) {
    Surface(
        Modifier.padding(horizontal = 16.sdp).widthIn(max = 480.sdp).fillMaxWidth(),
        shape = RoundedCornerShape(20.sdp),
        color = MaterialTheme.colorScheme.inverseSurface,
        shadowElevation = 8.dp,
    ) {
        Row(Modifier.padding(horizontal = 16.sdp, vertical = 12.sdp), verticalAlignment = Alignment.CenterVertically) {
            Icon(
                if (downloaded) Icons.Rounded.CheckCircle else Icons.Rounded.Download, null,
                tint = MaterialTheme.colorScheme.inversePrimary, modifier = Modifier.size(24.sdp),
            )
            Spacer(Modifier.width(12.sdp))
            Column(Modifier.weight(1f)) {
                Text(
                    if (downloaded) "Update ready" else "Downloading update… ${((progress ?: 0f) * 100).toInt()}%",
                    style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.inverseOnSurface,
                )
                if (downloaded) {
                    Text("Restart PumpKhoj to finish", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.inverseOnSurface.copy(alpha = 0.75f))
                } else {
                    Spacer(Modifier.height(6.sdp))
                    LinearProgressIndicator(
                        progress = { progress ?: 0f },
                        modifier = Modifier.fillMaxWidth().clip(CircleShape),
                        color = MaterialTheme.colorScheme.inversePrimary,
                        trackColor = MaterialTheme.colorScheme.inverseOnSurface.copy(alpha = 0.2f),
                    )
                }
            }
            if (downloaded) {
                Spacer(Modifier.width(10.sdp))
                Button(
                    onClick = onRestart, shape = RoundedCornerShape(12.sdp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.inversePrimary, contentColor = MaterialTheme.colorScheme.onPrimaryContainer),
                ) {
                    Icon(Icons.Rounded.RestartAlt, null, Modifier.size(18.sdp)); Spacer(Modifier.width(6.sdp)); Text("Restart")
                }
            }
        }
    }
}
