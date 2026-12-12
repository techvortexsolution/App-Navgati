package com.vortex.pumpkhoj.ui

import com.vortex.pumpkhoj.ui.theme.sdp
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Handyman
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Handyman
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import com.vortex.pumpkhoj.data.AppStore
import com.vortex.pumpkhoj.data.RenewalAlerts
import com.vortex.pumpkhoj.data.Telemetry
import kotlinx.coroutines.delay
import com.vortex.pumpkhoj.ui.components.FloatingBottomBar
import com.vortex.pumpkhoj.ui.components.LocalBottomInset
import com.vortex.pumpkhoj.ui.components.TabItem
import com.vortex.pumpkhoj.ui.screens.*
import com.vortex.pumpkhoj.ui.theme.PumpKhojTheme

sealed interface Screen {
    data class AddLog(val station: String? = null, val editId: String? = null) : Screen
    data object ThemeStore : Screen
    data object Search : Screen
    data object Licenses : Screen
    data class Doc(val asset: String, val title: String) : Screen
    data class Tool(val id: ToolId) : Screen
    data class EditVehicle(val id: String? = null) : Screen
    data class EditReminder(val id: String? = null) : Screen
}

class Navigator {
    val stack = mutableStateListOf<Screen>()
    fun push(s: Screen) { stack.add(s) }
    fun pop() { if (stack.isNotEmpty()) stack.removeAt(stack.lastIndex) }
}

val LocalNav = staticCompositionLocalOf<Navigator> { error("Navigator not provided") }

/**
 * Readable content column on landscape phones, foldables and tablets (Android 16+/17 ignore orientation locks).
 * Scales with sdp, so a tablet gets a proportionally wider column, not a stretched phone layout.
 */
val MaxContentWidth: androidx.compose.ui.unit.Dp @Composable get() = 600.sdp

@Composable
fun PumpKhojApp() {
    PumpKhojTheme(AppStore.settings) {
        val skipSplash = LaunchTarget.pending != null && AppStore.settings.onboarded
        var stage by rememberSaveable { mutableIntStateOf(if (skipSplash) 2 else 0) }
        // Surface (not a plain Box) so every Text without an explicit colour gets onBackground;
        // otherwise it falls back to black, which was invisible on the dark map.
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            AnimatedContent(
                targetState = stage,
                transitionSpec = { fadeIn(tween(450)) togetherWith fadeOut(tween(300)) },
                label = "stage",
            ) { s ->
                when (s) {
                    0 -> SplashScreen { stage = if (AppStore.settings.onboarded) 2 else 1 }
                    1 -> OnboardingScreen {
                        AppStore.updateSettings { it.copy(onboarded = true) }
                        stage = 2
                    }
                    else -> MainShell()
                }
            }
        }
    }
}

private val tabs = listOf(
    TabItem("Explore", Icons.Outlined.Explore, Icons.Rounded.Explore),
    TabItem("Logs", Icons.Outlined.ReceiptLong, Icons.Rounded.ReceiptLong),
    TabItem("Tools", Icons.Outlined.Handyman, Icons.Rounded.Handyman),
    TabItem("Garage", Icons.Outlined.DirectionsCar, Icons.Rounded.DirectionsCar),
    TabItem("Settings", Icons.Outlined.Settings, Icons.Rounded.Settings),
)

const val TAB_EXPLORE = 0
const val TAB_GARAGE = 3

@Composable
fun MainShell() {
    val nav = remember { Navigator() }
    var tab by rememberSaveable { mutableIntStateOf(TAB_EXPLORE) }
    val explore = remember { ExploreState() }

    // Shortcuts, notification taps and QA hooks arrive here.
    val req = LaunchTarget.pending
    LaunchedEffect(req) {
        if (req == null) return@LaunchedEffect
        // A notification/shortcut target replaces whatever was open: clear pushed screens first.
        if (req.tab != null || req.screen != null) nav.stack.clear()
        req.tab?.let { tab = it }
        req.fuel?.let { explore.filter = it }
        if (req.select) explore.selectFirstAfterSearch = true
        req.screen?.let { s -> nav.push(s) }
        LaunchTarget.pending = null
    }

    val topScreen = nav.stack.lastOrNull()
    LaunchedEffect(tab, topScreen) { Telemetry.screen(screenName(tab, topScreen)) }

    // Ask once for notification permission (Android 13+) so tips, renewals and news can be shown.
    val ctx = LocalContext.current
    val notifAsk = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        Telemetry.event("notification_permission", "granted" to granted)
    }
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33 && !RenewalAlerts.canNotify(ctx) && !AppStore.flag("notif_asked")) {
            delay(1200)
            AppStore.setFlag("notif_asked")
            notifAsk.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    BackHandler(enabled = nav.stack.isNotEmpty() || tab != TAB_EXPLORE) {
        if (nav.stack.isNotEmpty()) nav.pop() else tab = TAB_EXPLORE
    }

    CompositionLocalProvider(LocalNav provides nav) {
        Box(Modifier.fillMaxSize()) {
            val inset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 92.sdp
            CompositionLocalProvider(LocalBottomInset provides inset) {
                Crossfade(targetState = tab, animationSpec = tween(220), label = "tabs") { t ->
                    if (t == TAB_EXPLORE) {
                        ExploreScreen(explore, onOpenGarage = { tab = TAB_GARAGE })
                    } else {
                        Box(
                            Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)),
                            contentAlignment = Alignment.TopCenter,
                        ) {
                            Box(Modifier.widthIn(max = MaxContentWidth).fillMaxSize()) {
                                when (t) {
                                    1 -> LogsScreen()
                                    2 -> ToolsScreen()
                                    3 -> GarageScreen()
                                    else -> SettingsScreen()
                                }
                            }
                        }
                    }
                }
            }
            if (tab != TAB_EXPLORE) {
                Box(
                    Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(inset)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, MaterialTheme.colorScheme.background.copy(alpha = 0.92f), MaterialTheme.colorScheme.background),
                            ),
                        ),
                )
            }
            FloatingBottomBar(tabs, tab, { tab = it }, Modifier.align(Alignment.BottomCenter).widthIn(max = 480.sdp))

            val top = nav.stack.lastOrNull()
            AnimatedContent(
                targetState = top to nav.stack.size,
                transitionSpec = {
                    if (targetState.second > initialState.second) {
                        (slideInHorizontally(tween(320)) { it } + fadeIn(tween(200))) togetherWith
                            (slideOutHorizontally(tween(320)) { -it / 5 } + fadeOut(tween(250)))
                    } else {
                        (slideInHorizontally(tween(320)) { -it / 5 } + fadeIn(tween(200))) togetherWith
                            (slideOutHorizontally(tween(320)) { it } + fadeOut(tween(250)))
                    }
                },
                contentKey = { it.second },
                label = "overlay",
            ) { (screen, _) ->
                if (screen != null) {
                    Box(
                        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
                            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)),
                        contentAlignment = Alignment.TopCenter,
                    ) {
                        Box(Modifier.widthIn(max = MaxContentWidth).fillMaxSize()) {
                            val back = { nav.pop() }
                            when (screen) {
                                is Screen.AddLog -> AddLogScreen(screen.station, screen.editId, back)
                                Screen.ThemeStore -> ThemeStoreScreen(back)
                                Screen.Licenses -> LicensesScreen(back)
                                Screen.Search -> StationSearchScreen(explore, back) { tab = TAB_EXPLORE }
                                is Screen.Doc -> WebDocScreen(screen.asset, screen.title, back)
                                is Screen.Tool -> ToolScreen(screen.id, back)
                                is Screen.EditVehicle -> EditVehicleScreen(screen.id, back)
                                is Screen.EditReminder -> EditReminderScreen(screen.id, back)
                            }
                        }
                    }
                }
            }

            // Play in-app update: custom dialog on the home screen, progress / restart card above the bar.
            UpdatePrompt(onHome = tab == TAB_EXPLORE && nav.stack.isEmpty())
        }
    }
}

/** Analytics screen name for the current tab / pushed screen (no personal data in names). */
private fun screenName(tab: Int, top: Screen?): String = when (top) {
    null -> listOf("explore", "logs", "tools", "garage", "settings").getOrElse(tab) { "tab_$tab" }
    is Screen.Tool -> "tool_" + top.id.name.lowercase()
    is Screen.Doc -> "doc_" + top.asset.substringBefore('.')
    else -> top::class.simpleName.orEmpty().replace(Regex("([a-z])([A-Z])"), "$1_$2").lowercase()
}
