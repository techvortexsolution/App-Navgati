package com.vortex.pumpkhoj.ui.screens

import com.vortex.pumpkhoj.ui.theme.sdp
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vortex.pumpkhoj.data.*
import com.vortex.pumpkhoj.ui.components.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val suggestions = listOf("CNG", "Indian Oil", "HP", "Bharat Petroleum", "Reliance", "Nayara", "Tata Power", "Adani", "IGL", "Highway")

/** Offline full-text search across every station in the bundled pack, no internet needed. */
@Composable
fun StationSearchScreen(explore: ExploreState, onBack: () -> Unit, onShowExplore: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val keyboard = LocalSoftwareKeyboardController.current
    val focus = remember { FocusRequester() }
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<Station>>(emptyList()) }
    var searching by remember { mutableStateOf(false) }
    val oLat = explore.myLat ?: explore.centerLat
    val oLon = explore.myLon ?: explore.centerLon

    LaunchedEffect(Unit) { focus.requestFocus() }
    LaunchedEffect(query) {
        if (query.trim().length < 2) { results = emptyList(); return@LaunchedEffect }
        delay(220)
        searching = true
        results = OfflineStations.search(ctx, query, oLat, oLon)
        searching = false
    }

    fun open(s: Station) {
        keyboard?.hide()
        explore.selected = s
        com.vortex.pumpkhoj.data.Telemetry.event("search_result_open")
        explore.moveCamera(s.lat, s.lon, 15.5)
        explore.listMode = false
        scope.launch { explore.selectFirstAfterSearch = false; explore.search(ctx, s.lat, s.lon); explore.selected = s }
        onShowExplore()
        onBack()
    }

    Column(Modifier.fillMaxSize().statusBarsPadding().imePadding()) {
        Row(Modifier.padding(start = 4.sdp, end = 16.sdp, top = 8.sdp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") }
            OutlinedTextField(
                value = query, onValueChange = { query = it.take(60) },
                placeholder = { Text("Station, brand or area", maxLines = 1) },
                leadingIcon = { Icon(Icons.Rounded.Search, null) },
                trailingIcon = {
                    if (query.isNotEmpty()) IconButton(onClick = { query = "" }) { Icon(Icons.Rounded.Close, "Clear") }
                },
                singleLine = true, shape = RoundedCornerShape(18.sdp),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
                modifier = Modifier.weight(1f).focusRequester(focus),
            )
        }
        if (searching) LinearProgressIndicator(Modifier.fillMaxWidth().padding(horizontal = 16.sdp, vertical = 6.sdp))

        LazyColumn(
            contentPadding = PaddingValues(16.sdp),
            verticalArrangement = Arrangement.spacedBy(10.sdp),
            modifier = Modifier.fillMaxSize(),
        ) {
            if (query.trim().length < 2) {
                item {
                    Text(
                        "Searches ${if (OfflineStations.size > 0) "%,d".format(OfflineStations.size) + " " else ""}stations on your phone. Works without internet.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    SectionTitle("Try")
                    ChoiceChips(suggestions, null, { it }, { query = it })
                }
                if (AppStore.saved.isNotEmpty()) {
                    item { SectionTitle("Saved stations") }
                    items(AppStore.saved, key = { "s" + it.id }) { s ->
                        StationResultRow(s.copy(distanceKm = StationApi.haversineKm(oLat, oLon, s.lat, s.lon))) { open(it) }
                    }
                }
                val recent = AppStore.notes.distinctBy { it.stationId }.take(5)
                if (recent.isNotEmpty()) {
                    item { SectionTitle("Recently noted") }
                    items(recent, key = { "n" + it.id }) { n ->
                        AppCard(Modifier.fillMaxWidth()) {
                            Text(n.stationName, style = MaterialTheme.typography.titleSmall)
                            Spacer(Modifier.height(6.sdp))
                            NoteChip(n)
                        }
                    }
                }
            } else if (results.isEmpty() && !searching) {
                item {
                    EmptyState(
                        Icons.Rounded.SearchOff, "No matches",
                        "Try a brand (e.g. “HP”), an area name, or fewer words. Not every station is mapped yet.",
                    )
                }
            } else {
                item {
                    Text(
                        "${results.size} result${if (results.size == 1) "" else "s"} · nearest first",
                        style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                items(results, key = { it.id }) { s -> StationResultRow(s) { open(it) } }
            }
        }
    }
}

@Composable
private fun StationResultRow(s: Station, onClick: (Station) -> Unit) {
    AppCard(Modifier.fillMaxWidth(), onClick = { onClick(s) }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TintIcon(if (FuelType.EV in s.fuels) Icons.Rounded.EvStation else Icons.Rounded.LocalGasStation, s.fuels.first().tint)
            Spacer(Modifier.width(12.sdp))
            Column(Modifier.weight(1f)) {
                Text(s.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    listOfNotNull(s.address.ifBlank { null }, s.brand.ifBlank { null }).joinToString(" · ").ifBlank { s.fuels.joinToString(" · ") { it.label } },
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(8.sdp))
            Text(distanceLabel(s.distanceKm), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        }
    }
}
