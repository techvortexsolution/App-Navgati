package com.vortex.pumpkhoj.ui.screens

import com.vortex.pumpkhoj.ui.theme.sdp
import android.Manifest
import android.content.Intent
import android.net.Uri
import android.provider.Settings as AndroidSettings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.List
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.vortex.pumpkhoj.data.*
import com.vortex.pumpkhoj.ui.DebugLaunch
import com.vortex.pumpkhoj.ui.LocalNav
import com.vortex.pumpkhoj.ui.Screen
import com.vortex.pumpkhoj.ui.components.*
import com.vortex.pumpkhoj.ui.theme.LocalBrand
import kotlinx.coroutines.launch
import java.util.Calendar

/** Survives tab switches so the map and results are not lost. */
class ExploreState {
    var stations by mutableStateOf<List<Station>>(emptyList())
    var loading by mutableStateOf(false)
    var error by mutableStateOf<String?>(null)
    var myLat by mutableStateOf<Double?>(null)
    var myLon by mutableStateOf<Double?>(null)
    var centerLat by mutableDoubleStateOf(22.9734)   // centre of India until we know better
    var centerLon by mutableDoubleStateOf(78.6569)
    var zoom by mutableDoubleStateOf(5.0)
    var searchLat by mutableDoubleStateOf(0.0)
    var searchLon by mutableDoubleStateOf(0.0)
    var hasSearched by mutableStateOf(false)
    var movedAway by mutableStateOf(false)
    var filter by mutableStateOf(AppStore.settings.defaultFuel)
    var appliedDefault: FuelType? = AppStore.settings.defaultFuel
    var selected by mutableStateOf<Station?>(null)
    var listMode by mutableStateOf(false)
    var cameraTarget by mutableStateOf<Triple<Double, Double, Double>?>(null)
    var cameraTick by mutableIntStateOf(0)
    var askedPermission by mutableStateOf(false)
    var locationOff by mutableStateOf(false)
    /** One-off message (e.g. refresh failed while offline results are still shown). */
    var notice by mutableStateOf<String?>(null)
    var selectFirstAfterSearch = false
    var source by mutableStateOf("")

    fun moveCamera(lat: Double, lon: Double, zoom: Double) {
        cameraTarget = Triple(lat, lon, zoom); cameraTick++
    }

    /**
     * Offline pack first (instant, no network). The public OpenStreetMap Overpass service is only
     * asked when the user taps refresh ([live]) or the pack has nothing for this area, keeping us
     * within its fair-use limits (see StationApi).
     */
    suspend fun search(ctx: android.content.Context, lat: Double, lon: Double, live: Boolean = false) {
        loading = true; error = null
        val r = AppStore.settings.radiusKm
        val local = runCatching { OfflineStations.nearby(ctx, lat, lon, r, myLat, myLon) }.getOrDefault(emptyList())
        if (local.isNotEmpty()) {
            stations = local
            source = "Offline pack"
            searchLat = lat; searchLon = lon; hasSearched = true; movedAway = false
            if (selectFirstAfterSearch) { selected = local.first(); selectFirstAfterSearch = false }
        }
        if (!live && local.isNotEmpty()) { loading = false; return }
        try {
            val online = kotlinx.coroutines.withTimeout(45_000) { StationApi.fetch(ctx, lat, lon, r, myLat, myLon) }
            val merged = LinkedHashMap<String, Station>()
            local.forEach { merged[it.id] = it }
            online.forEach { merged[it.id] = it }
            stations = merged.values.sortedBy { it.distanceKm }
            source = "Updated from OSM"
            if (live) notice = "Updated ${online.size} stations from OpenStreetMap"
            searchLat = lat; searchLon = lon; hasSearched = true; movedAway = false
        } catch (e: Exception) {
            android.util.Log.w("PumpKhoj", "Online station refresh failed: ${e.message}")
            if (local.isEmpty()) error = "Couldn't reach the station service. Check your internet and try again."
            else if (live) notice = "Couldn't refresh from OpenStreetMap right now. Showing the offline station list."
        } finally {
            loading = false
        }
        if (error == null && stations.isEmpty()) error = "No stations mapped within $r km. Try a bigger radius in Settings."
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExploreScreen(state: ExploreState, onOpenGarage: () -> Unit) {
    val ctx = LocalContext.current
    val nav = LocalNav.current
    val scope = rememberCoroutineScope()
    val brand = LocalBrand.current
    val bottomInset = LocalBottomInset.current
    val haptic = rememberHaptic()
    val density = LocalDensity.current
    var hasPerm by remember { mutableStateOf(LocationHelper.hasPermission(ctx)) }
    val headerDefault = 170.sdp
    var headerHeight by remember { mutableStateOf(headerDefault) }

    // Follow the "default fuel" setting when it changes.
    val defaultFuel = AppStore.settings.defaultFuel
    LaunchedEffect(defaultFuel) {
        if (defaultFuel != state.appliedDefault) { state.filter = defaultFuel; state.appliedDefault = defaultFuel }
    }

    suspend fun locateAndSearch() {
        state.loading = true; state.error = null
        when (val r = LocationHelper.locate(ctx)) {
            is LocationResult.Found -> {
                val loc = r.location
                state.locationOff = false
                state.myLat = loc.latitude; state.myLon = loc.longitude
                state.moveCamera(loc.latitude, loc.longitude, 14.0)
                state.search(ctx, loc.latitude, loc.longitude)
            }
            LocationResult.Disabled -> { state.loading = false; state.locationOff = true }
            LocationResult.NoPermission -> { state.loading = false; hasPerm = false }
            LocationResult.Unavailable -> {
                state.loading = false
                state.error = "Couldn't get a location fix. Move near a window or outdoors and retry, or pan the map and tap “Search this area”."
            }
        }
    }

    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { r ->
        hasPerm = r.values.any { it }
        state.askedPermission = true
        if (hasPerm) scope.launch { locateAndSearch() }
    }
    fun askPermission() {
        if (state.askedPermission && !hasPerm) {
            // Permanently denied: the system dialog won't show again, so open App info.
            ctx.startActivity(
                Intent(AndroidSettings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", ctx.packageName, null))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        } else {
            permLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
        }
    }

    // Re-check permission and the Location switch when returning from system settings.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        val now = LocationHelper.hasPermission(ctx)
        if (now && !hasPerm) {
            hasPerm = true
            if (!state.hasSearched) scope.launch { locateAndSearch() }
        } else if (now && state.locationOff && LocationHelper.isEnabled(ctx)) {
            state.locationOff = false
            scope.launch { locateAndSearch() }
        }
    }

    LaunchedEffect(Unit) {
        val dbg = DebugLaunch.searchAt
        if (dbg != null) {
            DebugLaunch.searchAt = null
            state.myLat = dbg.first; state.myLon = dbg.second
            state.moveCamera(dbg.first, dbg.second, DebugLaunch.zoom ?: 14.0)
            state.search(ctx, dbg.first, dbg.second)
            if (DebugLaunch.seedNotes) DebugLaunch.seedNotes(state.stations)
        } else if (!state.hasSearched && hasPerm) locateAndSearch()
    }

    val filtered = remember(state.stations, state.filter) {
        state.filter?.let { f -> state.stations.filter { f in it.fuels } } ?: state.stations
    }
    LaunchedEffect(state.notice) {
        state.notice?.let { android.widget.Toast.makeText(ctx, it, android.widget.Toast.LENGTH_LONG).show(); state.notice = null }
    }
    val dueSoon = AppStore.reminders.count { daysUntil(it.due) <= 15 }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        // Landscape phones / short windows: header left, rail top-right, cards bottom-right.
        val compact = maxHeight < 480.dp && maxWidth > maxHeight
        val half = maxWidth * 0.5f
        // Keep overlays clear of a side navigation bar or camera cutout in landscape.
        val sideSafe = Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
        if (state.listMode) {
            StationList(filtered, state, headerHeight, Modifier.fillMaxSize())
        } else {
            OsmMap(
                state, filtered, dark = brand.isDark, accent = MaterialTheme.colorScheme.primary,
                onSelect = { haptic(); state.selected = it },
                modifier = Modifier.fillMaxSize(),
            )
        }

        // ---------- top overlay
        Column(
            (if (compact) Modifier.align(Alignment.TopStart).width(half) else Modifier.fillMaxWidth())
                // Measure first, so the height includes the status bar and padding (list mode starts below it).
                .onSizeChanged { headerHeight = with(density) { it.height.toDp() } }
                .background(
                    Brush.verticalGradient(
                        listOf(MaterialTheme.colorScheme.background, MaterialTheme.colorScheme.background.copy(alpha = 0.88f), Color.Transparent),
                    ),
                )
                .then(sideSafe).statusBarsPadding().padding(top = 8.sdp, bottom = 16.sdp),
        ) {
            Row(Modifier.padding(horizontal = 16.sdp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(greeting(), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (state.hasSearched && state.source.isNotBlank()) {
                            Spacer(Modifier.width(8.sdp))
                            SourceChip(state.source, live = state.source.startsWith("Live"), loading = state.loading)
                        }
                    }
                    Text(
                        when {
                            state.loading && state.stations.isEmpty() -> "Finding stations…"
                            state.hasSearched -> "${filtered.size} station${if (filtered.size == 1) "" else "s"} nearby"
                            else -> "Find fuel nearby"
                        },
                        style = MaterialTheme.typography.headlineSmall,
                    )
                }
                val v = AppStore.activeVehicle
                Surface(
                    shape = RoundedCornerShape(18.sdp), color = MaterialTheme.colorScheme.surfaceContainerLowest, shadowElevation = 4.sdp,
                    onClick = onOpenGarage,
                ) {
                    Row(Modifier.padding(start = 6.sdp, end = 12.sdp, top = 6.sdp, bottom = 6.sdp), verticalAlignment = Alignment.CenterVertically) {
                        GradientIcon(vehicleIcon(v?.type), size = 32.sdp)
                        Spacer(Modifier.width(8.sdp))
                        Column {
                            Text(v?.name ?: "Add vehicle", style = MaterialTheme.typography.labelLarge, maxLines = 1)
                            Text(v?.fuel?.label ?: "Garage", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.sdp))
            // Search pill: offline search across every station in the pack
            Surface(
                onClick = { haptic(); nav.push(Screen.Search) },
                modifier = Modifier.padding(horizontal = 16.sdp).fillMaxWidth(),
                shape = RoundedCornerShape(18.sdp), color = MaterialTheme.colorScheme.surfaceContainerLowest, shadowElevation = 3.sdp,
            ) {
                Row(Modifier.padding(horizontal = 16.sdp, vertical = 13.sdp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Search, null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(10.sdp))
                    Text(
                        "Search stations, brands or areas", style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f),
                    )
                    Text(
                        "OFFLINE", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.clip(RoundedCornerShape(6.sdp)).background(MaterialTheme.colorScheme.primaryContainer)
                            .padding(horizontal = 6.sdp, vertical = 2.sdp),
                    )
                }
            }
            Spacer(Modifier.height(10.sdp))
            val options: List<FuelType?> = listOf(null) + FuelType.entries
            ChoiceChips(
                options = options, selected = state.filter,
                label = { f ->
                    val n = if (f == null) state.stations.size else state.stations.count { f in it.fuels }
                    (f?.label ?: "All") + if (state.hasSearched) " · $n" else ""
                },
                onSelect = { state.filter = it },
                dot = { it?.tint },
                modifier = Modifier.padding(horizontal = 16.sdp),
            )
            if (dueSoon > 0) {
                Spacer(Modifier.height(10.sdp))
                Row(
                    Modifier.padding(horizontal = 16.sdp).clip(RoundedCornerShape(14.sdp))
                        .background(MaterialTheme.colorScheme.tertiaryContainer).clickable(onClick = onOpenGarage)
                        .padding(horizontal = 12.sdp, vertical = 8.sdp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.NotificationsActive, null, tint = MaterialTheme.colorScheme.onTertiaryContainer, modifier = Modifier.size(18.sdp))
                    Spacer(Modifier.width(8.sdp))
                    Text(
                        "$dueSoon renewal${if (dueSoon > 1) "s" else ""} due soon · View",
                        style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onTertiaryContainer,
                    )
                }
            }
            AnimatedVisibility(
                state.movedAway && !state.listMode && !state.loading, enter = scaleIn() + fadeIn(), exit = scaleOut() + fadeOut(),
                modifier = Modifier.align(Alignment.CenterHorizontally),
            ) {
                Button(
                    onClick = { haptic(); scope.launch { state.search(ctx, state.centerLat, state.centerLon) } },
                    modifier = Modifier.padding(top = 10.sdp), shape = RoundedCornerShape(50),
                ) {
                    Icon(Icons.Rounded.Search, null, Modifier.size(18.sdp)); Spacer(Modifier.width(6.sdp)); Text("Search this area")
                }
            }
        }

        // ---------- right rail buttons (a row at the top-right in landscape)
        val rail: @Composable () -> Unit = {
            RailButton(if (state.listMode) Icons.Rounded.Map else Icons.AutoMirrored.Rounded.List, if (state.listMode) "Map view" else "List view") {
                haptic(); state.listMode = !state.listMode
            }
            RailButton(Icons.Rounded.Sync, "Refresh from OpenStreetMap") {
                haptic(); Telemetry.event("osm_refresh")
                scope.launch {
                    val lat = if (state.hasSearched && !state.movedAway) state.searchLat else state.centerLat
                    val lon = if (state.hasSearched && !state.movedAway) state.searchLon else state.centerLon
                    state.search(ctx, lat, lon, live = true)
                }
            }
            RailButton(Icons.Rounded.MyLocation, "My location") {
                haptic()
                if (hasPerm) scope.launch { locateAndSearch() } else askPermission()
            }
        }
        if (compact) {
            Row(
                Modifier.align(Alignment.TopEnd).then(sideSafe).statusBarsPadding().padding(end = 14.sdp, top = 8.sdp),
                horizontalArrangement = Arrangement.spacedBy(10.sdp),
            ) { rail() }
        }

        // ---------- bottom area
        Column(
            (if (compact) Modifier.align(Alignment.BottomEnd).width(half) else Modifier.align(Alignment.BottomCenter).fillMaxWidth())
                .then(sideSafe).padding(bottom = bottomInset),
        ) {
            // Attribution (left) and, in portrait, the rail (right) sit just above the cards, so they never overlap.
            Row(Modifier.fillMaxWidth().padding(start = 16.sdp, end = 14.sdp, bottom = 8.sdp), verticalAlignment = Alignment.Bottom) {
                if (!state.listMode) {
                    Text(
                        "© OpenStreetMap contributors",
                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.clip(RoundedCornerShape(6.sdp))
                            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.82f))
                            .clickable { Launch.open(ctx, "https://www.openstreetmap.org/copyright") }
                            .padding(horizontal = 6.sdp, vertical = 2.sdp),
                    )
                }
                Spacer(Modifier.weight(1f))
                if (!compact && !state.listMode) Column(verticalArrangement = Arrangement.spacedBy(10.sdp)) { rail() }
            }
            // List mode: one centred "Map" pill instead of the rail, so no button sits on the cards'
            // Go buttons; the list reserves bottom space so its last card can scroll clear of it.
            if (!compact && state.listMode) {
                Box(Modifier.fillMaxWidth().padding(bottom = 10.sdp), contentAlignment = Alignment.Center) {
                    Button(
                        onClick = { haptic(); state.listMode = false },
                        shape = CircleShape,
                        elevation = ButtonDefaults.buttonElevation(defaultElevation = 6.dp),
                        contentPadding = PaddingValues(horizontal = 20.sdp, vertical = 10.sdp),
                    ) {
                        Icon(Icons.Rounded.Map, null, Modifier.size(18.sdp)); Spacer(Modifier.width(8.sdp)); Text("Map")
                    }
                }
            }
            if (state.loading && state.stations.isEmpty()) {
                LinearProgressIndicator(Modifier.padding(horizontal = 32.sdp).fillMaxWidth().clip(CircleShape))
                Spacer(Modifier.height(10.sdp))
            }
            when {
                state.locationOff && !state.loading && hasPerm -> InfoCard(
                    Icons.Rounded.LocationOff, "Location is turned off",
                    "Turn on your phone's Location to find stations around you. You can also pan the map and search any area.",
                    primary = "Turn on location" to {
                        ctx.startActivity(Intent(AndroidSettings.ACTION_LOCATION_SOURCE_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    },
                    secondary = "Search map" to { state.locationOff = false; scope.launch { state.search(ctx, state.centerLat, state.centerLon) } },
                )
                state.error != null && !state.loading -> InfoCard(
                    Icons.Rounded.CloudOff, "Nothing to show yet", state.error!!,
                    primary = "Retry" to {
                        scope.launch { if (hasPerm && !state.hasSearched) locateAndSearch() else state.search(ctx, state.centerLat, state.centerLon) }
                    },
                    secondary = null,
                )
                !hasPerm && !state.hasSearched && !state.loading -> InfoCard(
                    Icons.Rounded.LocationOn, "See stations around you",
                    "Allow location to find fuel nearby, or pan the map and search any area. Station search runs on your phone.",
                    primary = (if (state.askedPermission) "Open settings" else "Allow location") to { askPermission() },
                    secondary = "Search map" to { scope.launch { state.search(ctx, state.centerLat, state.centerLon) } },
                )
                !state.listMode && filtered.isNotEmpty() -> {
                    val listState = rememberLazyListState()
                    LaunchedEffect(state.selected?.id) {
                        val i = filtered.indexOfFirst { it.id == state.selected?.id }
                        if (i >= 0) listState.animateScrollToItem(i)
                    }
                    LazyRow(
                        state = listState,
                        contentPadding = PaddingValues(horizontal = 16.sdp),
                        horizontalArrangement = Arrangement.spacedBy(12.sdp),
                    ) {
                        items(filtered, key = { it.id }) { s ->
                            StationCard(s, selected = s.id == state.selected?.id, modifier = Modifier.width(304.sdp)) {
                                state.selected = s
                                state.moveCamera(s.lat, s.lon, maxOf(state.zoom, 15.5))
                            }
                        }
                    }
                    Spacer(Modifier.height(8.sdp))
                }
            }
        }
    }

    // The sheet is its own window, so hide it while another screen is on top (e.g. opened from a
    // shortcut or notification); it comes back when the user returns to Explore.
    LaunchedEffect(state.selected?.id) {
        state.selected?.let { s -> Telemetry.event("station_open", "fuels" to s.fuels.joinToString(",") { it.name }, "has_note" to (AppStore.latestNote(s.id) != null)) }
    }
    if (nav.stack.isEmpty()) state.selected?.let { s ->
        StationSheet(s, onDismiss = { state.selected = null })
    }
}

@Composable
private fun SourceChip(text: String, live: Boolean, loading: Boolean) {
    val c = if (live) Color(0xFF10B981) else MaterialTheme.colorScheme.primary
    Row(
        Modifier.clip(RoundedCornerShape(8.sdp)).background(c.copy(alpha = 0.13f)).padding(horizontal = 7.sdp, vertical = 2.sdp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (loading) CircularProgressIndicator(Modifier.size(9.sdp), strokeWidth = 1.5.sdp, color = c)
        else Box(Modifier.size(6.sdp).clip(CircleShape).background(c))
        Spacer(Modifier.width(5.sdp))
        Text(if (loading) "Updating…" else text, style = MaterialTheme.typography.labelSmall, color = c)
    }
}

@Composable
private fun RailButton(icon: ImageVector, label: String, onClick: () -> Unit) {
    Surface(onClick = onClick, shape = CircleShape, color = MaterialTheme.colorScheme.surfaceContainerLowest, shadowElevation = 6.sdp) {
        Box(Modifier.size(48.sdp), contentAlignment = Alignment.Center) {
            Icon(icon, label, tint = MaterialTheme.colorScheme.primary)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun InfoCard(
    icon: ImageVector, title: String, body: String,
    primary: Pair<String, () -> Unit>, secondary: Pair<String, () -> Unit>?,
) {
    Surface(
        Modifier.padding(horizontal = 16.sdp, vertical = 8.sdp).widthIn(max = 480.sdp).fillMaxWidth(),
        shape = RoundedCornerShape(26.sdp), color = MaterialTheme.colorScheme.surfaceContainerLowest, shadowElevation = 10.sdp,
    ) {
        Column(Modifier.padding(18.sdp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                GradientIcon(icon, size = 40.sdp)
                Spacer(Modifier.width(12.sdp))
                Text(title, style = MaterialTheme.typography.titleMedium)
            }
            Spacer(Modifier.height(8.sdp))
            Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(14.sdp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(10.sdp), verticalArrangement = Arrangement.spacedBy(8.sdp)) {
                Button(onClick = primary.second, shape = RoundedCornerShape(14.sdp)) { Text(primary.first, maxLines = 1) }
                if (secondary != null) OutlinedButton(onClick = secondary.second, shape = RoundedCornerShape(14.sdp)) { Text(secondary.first, maxLines = 1) }
            }
        }
    }
}

@Composable
fun StationCard(s: Station, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val ctx = LocalContext.current
    val saved = AppStore.isSaved(s.id)
    val note = AppStore.latestNote(s.id)
    Surface(
        modifier = modifier, onClick = onClick, shape = RoundedCornerShape(24.sdp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest, shadowElevation = if (selected) 12.sdp else 6.sdp,
        border = if (selected) androidx.compose.foundation.BorderStroke(2.sdp, MaterialTheme.colorScheme.primary) else null,
    ) {
        Column(Modifier.padding(16.sdp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TintIcon(if (FuelType.EV in s.fuels) Icons.Rounded.EvStation else Icons.Rounded.LocalGasStation, s.fuels.first().tint)
                Spacer(Modifier.width(12.sdp))
                Column(Modifier.weight(1f)) {
                    Text(s.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        listOfNotNull(distanceLabel(s.distanceKm), s.brand.takeIf { it.isNotBlank() && it != s.name }).joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1,
                    )
                }
                IconButton(onClick = { AppStore.toggleSaved(s) }) {
                    Icon(
                        if (saved) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, if (saved) "Unsave" else "Save",
                        tint = if (saved) Color(0xFFE11D48) else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (note != null) {
                Spacer(Modifier.height(8.sdp))
                NoteChip(note)
            }
            Spacer(Modifier.height(10.sdp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                // Badges take the remaining width (scrolling if needed) so the Go button is never squeezed.
                Row(
                    Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.sdp), verticalAlignment = Alignment.CenterVertically,
                ) {
                    s.fuels.take(3).forEach { FuelBadge(it, small = true) }
                    if (s.inferred && s.fuels.size < 3) Text("likely", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                }
                Spacer(Modifier.width(8.sdp))
                FilledTonalButton(
                    onClick = { Launch.navigate(ctx, s.lat, s.lon, s.name) },
                    contentPadding = PaddingValues(horizontal = 14.sdp, vertical = 6.sdp), shape = RoundedCornerShape(12.sdp),
                ) {
                    Icon(Icons.Rounded.Navigation, null, Modifier.size(16.sdp)); Spacer(Modifier.width(4.sdp)); Text("Go", maxLines = 1, softWrap = false)
                }
            }
        }
    }
}

@Composable
fun NoteChip(note: StationNote) {
    Row(
        Modifier.clip(RoundedCornerShape(10.sdp)).background(note.status.tint.copy(alpha = 0.12f)).padding(horizontal = 8.sdp, vertical = 4.sdp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.StickyNote2, null, tint = note.status.tint, modifier = Modifier.size(14.sdp))
        Spacer(Modifier.width(5.sdp))
        Text(
            "You: ${note.status.short}" + (if (note.waitMin > 0) " · ${note.waitMin} min wait" else "") + " · ${timeAgo(note.time)}",
            style = MaterialTheme.typography.labelSmall, color = note.status.tint, maxLines = 1,
        )
    }
}

@Composable
private fun StationList(list: List<Station>, state: ExploreState, top: androidx.compose.ui.unit.Dp, modifier: Modifier) {
    val bottom = LocalBottomInset.current
    Box(modifier.background(MaterialTheme.colorScheme.background), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            Modifier.widthIn(max = com.vortex.pumpkhoj.ui.MaxContentWidth).fillMaxSize(),
            contentPadding = PaddingValues(start = 16.sdp, end = 16.sdp, top = top + 4.sdp, bottom = bottom + 80.sdp),
            verticalArrangement = Arrangement.spacedBy(12.sdp),
        ) {
            if (list.isEmpty() && !state.loading) {
                item { EmptyState(Icons.Rounded.LocalGasStation, "No stations yet", "Search an area on the map or allow location access.") }
            }
            items(list, key = { it.id }) { s ->
                StationCard(s, selected = false, modifier = Modifier.fillMaxWidth()) { state.selected = s }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun StationSheet(s: Station, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val nav = LocalNav.current
    val saved = AppStore.isSaved(s.id)
    var addNote by remember { mutableStateOf(false) }
    val notes = AppStore.notesFor(s.id)
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = MaterialTheme.colorScheme.surfaceContainerLowest) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.sdp).padding(bottom = 28.sdp).widthIn(max = 560.sdp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TintIcon(if (FuelType.EV in s.fuels) Icons.Rounded.EvStation else Icons.Rounded.LocalGasStation, s.fuels.first().tint, 52.sdp)
                Spacer(Modifier.width(14.sdp))
                Column(Modifier.weight(1f)) {
                    Text(s.name, style = MaterialTheme.typography.titleLarge)
                    Text(
                        "${distanceLabel(s.distanceKm)} away" + if (s.brand.isNotBlank()) " · ${s.brand}" else "",
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.height(14.sdp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.sdp), verticalArrangement = Arrangement.spacedBy(8.sdp)) {
                s.fuels.forEach { FuelBadge(it) }
            }
            if (s.inferred) {
                Spacer(Modifier.height(8.sdp))
                Text(
                    "Fuel types are inferred from the station's name or brand. Confirm at the pump.",
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(16.sdp))
            Button(
                onClick = { Launch.navigate(ctx, s.lat, s.lon, s.name) }, modifier = Modifier.fillMaxWidth().height(54.sdp),
                shape = RoundedCornerShape(16.sdp),
            ) { Icon(Icons.Rounded.Navigation, null); Spacer(Modifier.width(8.sdp)); Text("Navigate", fontWeight = FontWeight.Bold) }
            Spacer(Modifier.height(10.sdp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.sdp)) {
                SheetAction(if (saved) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, if (saved) "Saved" else "Save", Modifier.weight(1f)) {
                    AppStore.toggleSaved(s)
                }
                SheetAction(Icons.Rounded.AddCircle, "Log fuel", Modifier.weight(1f)) {
                    onDismiss(); nav.push(Screen.AddLog(station = s.name))
                }
                SheetAction(Icons.Rounded.EditNote, "Add note", Modifier.weight(1f)) { addNote = true }
                SheetAction(Icons.Rounded.Share, "Share", Modifier.weight(1f)) {
                    Launch.shareText(ctx, "${s.name}\nhttps://maps.google.com/?q=${s.lat},${s.lon}")
                }
            }

            // ---- private notes: your own memory of this station
            SectionTitle("Your notes · private")
            if (notes.isEmpty()) {
                Text(
                    "Leave a quick note after a visit (queue, fuel available, closed…). Only you can see it, and it shows on the map next time.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                val waits = notes.filter { it.waitMin > 0 }.groupBy { timeOfDayBucket(it.time) }.mapValues { e -> e.value.map { it.waitMin }.average() }
                if (waits.isNotEmpty()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.sdp), modifier = Modifier.padding(bottom = 8.sdp)) {
                        listOf("Morning", "Afternoon", "Evening", "Night").forEach { b ->
                            val w = waits[b]
                            Column(
                                Modifier.weight(1f).clip(RoundedCornerShape(12.sdp)).background(MaterialTheme.colorScheme.surfaceContainer).padding(8.sdp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text(w?.let { "${it.toInt()}m" } ?: "–", style = MaterialTheme.typography.titleSmall)
                                Text(b, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
                notes.take(5).forEach { n ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.sdp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(10.sdp).clip(CircleShape).background(n.status.tint))
                        Spacer(Modifier.width(10.sdp))
                        Column(Modifier.weight(1f)) {
                            Text(n.status.label + if (n.waitMin > 0) " · ${n.waitMin} min" else "", style = MaterialTheme.typography.titleSmall)
                            Text(
                                (if (n.text.isNotBlank()) n.text + " · " else "") + fmtDate(n.time, "dd MMM, h:mm a"),
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(onClick = { AppStore.deleteNote(n.id) }) {
                            Icon(Icons.Rounded.Close, "Delete note", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.sdp))
                        }
                    }
                }
            }

            Spacer(Modifier.height(8.sdp))
            if (s.hours.isNotBlank()) DetailRow(Icons.Rounded.Schedule, "Opening hours", s.hours)
            if (s.address.isNotBlank()) DetailRow(Icons.Rounded.Place, "Address", s.address)
            if (s.operator.isNotBlank()) DetailRow(Icons.Rounded.Business, "Operator", s.operator)
            if (s.phone.isNotBlank()) DetailRow(Icons.Rounded.Call, "Phone", s.phone) { Launch.dial(ctx, s.phone) }
            DetailRow(Icons.Rounded.EditLocationAlt, "Wrong or missing info?", "Fix it on OpenStreetMap so it improves for everyone") {
                Launch.open(ctx, s.osmUrl)
            }
        }
    }
    if (addNote) NoteDialog(s) { addNote = false }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NoteDialog(s: Station, onDone: () -> Unit) {
    val isEv = FuelType.EV in s.fuels
    var status by remember { mutableStateOf(NoteStatus.AVAILABLE) }
    var wait by remember { mutableIntStateOf(0) }
    var text by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDone,
        icon = { Icon(Icons.Rounded.EditNote, null) },
        title = { Text("How was it?") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.sdp), verticalArrangement = Arrangement.spacedBy(8.sdp)) {
                    NoteStatus.entries.filter { if (isEv) it != NoteStatus.DRY else it != NoteStatus.CHARGER_DOWN }.forEach { st ->
                        FilterChip(
                            selected = st == status, onClick = { status = st }, label = { Text(st.label) },
                            leadingIcon = { Box(Modifier.size(8.sdp).clip(CircleShape).background(st.tint)) },
                            shape = RoundedCornerShape(12.sdp),
                        )
                    }
                }
                Spacer(Modifier.height(14.sdp))
                Text("Wait time", style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(6.sdp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.sdp), verticalArrangement = Arrangement.spacedBy(8.sdp)) {
                    listOf(0 to "None", 5 to "5 min", 10 to "10 min", 20 to "20 min", 30 to "30+ min").forEach { (m, l) ->
                        FilterChip(selected = wait == m, onClick = { wait = m }, label = { Text(l) }, shape = RoundedCornerShape(12.sdp))
                    }
                }
                Spacer(Modifier.height(12.sdp))
                OutlinedTextField(text, { text = it.take(120) }, label = { Text("Note (optional)") }, shape = RoundedCornerShape(14.sdp), modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(onClick = {
                AppStore.addNote(StationNote(stationId = s.id, stationName = s.name, status = status, waitMin = wait, text = text.trim()))
                onDone()
            }, shape = RoundedCornerShape(12.sdp)) { Text("Save note") }
        },
        dismissButton = { TextButton(onClick = onDone) { Text("Cancel") } },
    )
}

@Composable
private fun SheetAction(icon: ImageVector, label: String, modifier: Modifier, onClick: () -> Unit) {
    Surface(onClick = onClick, modifier = modifier, shape = RoundedCornerShape(16.sdp), color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.padding(vertical = 12.sdp), horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(4.sdp))
            Text(label, style = MaterialTheme.typography.labelMedium, maxLines = 1)
        }
    }
}

@Composable
private fun DetailRow(icon: ImageVector, title: String, value: String, onClick: (() -> Unit)? = null) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.sdp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(vertical = 10.sdp, horizontal = 4.sdp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(14.sdp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

fun greeting(): String = when (DebugLaunch.hour ?: Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
    in 5..11 -> "Good morning"
    in 12..16 -> "Good afternoon"
    in 17..21 -> "Good evening"
    else -> "Driving late?"
}

fun vehicleIcon(t: VehicleType?): ImageVector = when (t) {
    VehicleType.BIKE -> Icons.Rounded.TwoWheeler
    VehicleType.SCOOTER -> Icons.Rounded.ElectricScooter
    VehicleType.AUTO -> Icons.Rounded.ElectricRickshaw
    VehicleType.TRUCK -> Icons.Rounded.LocalShipping
    else -> Icons.Rounded.DirectionsCar
}
