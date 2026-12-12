package com.vortex.pumpkhoj.ui.screens

import android.content.ClipData
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import com.vortex.pumpkhoj.data.OfflineStations
import com.vortex.pumpkhoj.ui.LocalNav
import com.vortex.pumpkhoj.ui.Screen
import com.vortex.pumpkhoj.ui.components.*
import com.vortex.pumpkhoj.ui.theme.sdp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

const val LICENSES_ASSET = "open_source_licenses.html"

private data class Component(val name: String, val use: String, val licence: String)

private val components = listOf(
    Component("OpenStreetMap data", "Station locations, names and map content", "ODbL 1.0"),
    Component("osmdroid", "Map display", "Apache 2.0"),
    Component("Android Jetpack", "AndroidX, Compose, Material 3, icons, WorkManager", "Apache 2.0"),
    Component("Kotlin & kotlinx.coroutines", "Language and runtime", "Apache 2.0"),
    Component("Intuit sdp / ssp", "Responsive size and text units", "MIT"),
    Component("Plus Jakarta Sans", "App typeface", "SIL OFL 1.1"),
    Component("Firebase Crashlytics & Cloud Messaging", "Crash reports and news notifications", "Apache 2.0"),
    Component("Firebase Analytics", "Anonymous usage statistics", "Android SDK License"),
    Component("Google Play In-App Updates", "Update prompt when a new version is out", "Play Core SDK Terms"),
)

/** Open-data attribution (ODbL), the downloadable station database, and third-party licences. */
@Composable
fun LicensesScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    val nav = LocalNav.current
    val scope = rememberCoroutineScope()
    var count by remember { mutableIntStateOf(OfflineStations.size) }
    LaunchedEffect(Unit) { OfflineStations.ensure(ctx); count = OfflineStations.size }

    SubScreen("Licences & open data", onBack) { pad ->
        Column(
            Modifier.padding(pad).verticalScroll(rememberScrollState()).padding(horizontal = 16.sdp).padding(bottom = 32.sdp),
            verticalArrangement = Arrangement.spacedBy(12.sdp),
        ) {
            AppCard(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    GradientIcon(Icons.Rounded.Public, size = 44.sdp)
                    Spacer(Modifier.width(12.sdp))
                    Column {
                        Text("© OpenStreetMap contributors", style = MaterialTheme.typography.titleMedium)
                        Text("Open Database License (ODbL) 1.0", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                    }
                }
                Spacer(Modifier.height(10.sdp))
                Text(
                    "Map images and station information come from OpenStreetMap, a free map built by volunteers. " +
                        "The offline station database in this app " + (if (count > 0) "(%,d stations".format(count) + (OfflineStations.packDate.takeIf { it.isNotBlank() }?.let { ", $it)" } ?: ")") else "") +
                        " is derived from it and is shared under the same ODbL 1.0 licence.",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            ActionRow(Icons.Rounded.Download, "Get the station database", "Gzip TSV file · ODbL 1.0 · share or save it") {
                scope.launch { shareStationPack(ctx) }
            }
            ActionRow(Icons.Rounded.Copyright, "OpenStreetMap copyright", "openstreetmap.org/copyright") {
                Launch.open(ctx, "https://www.openstreetmap.org/copyright")
            }
            ActionRow(Icons.Rounded.EditLocationAlt, "Fix the map", "Report or correct a wrong station") {
                Launch.open(ctx, "https://www.openstreetmap.org/fixthemap")
            }
            ActionRow(Icons.Rounded.Gavel, "ODbL 1.0 full text", "opendatacommons.org") {
                Launch.open(ctx, "https://opendatacommons.org/licenses/odbl/1-0/")
            }

            SectionTitle("Open-source software")
            AppCard(Modifier.fillMaxWidth()) {
                components.forEachIndexed { i, c ->
                    if (i > 0) HorizontalDivider(Modifier.padding(vertical = 8.sdp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(c.name, style = MaterialTheme.typography.titleSmall)
                            Text(c.use, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Spacer(Modifier.width(8.sdp))
                        Text(c.licence, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
            ActionRow(Icons.Rounded.Description, "Full licence texts", "Apache 2.0, MIT, SIL OFL 1.1") {
                nav.push(Screen.Doc(LICENSES_ASSET, "Open-source licences"))
            }
        }
    }
}

@Composable
private fun ActionRow(icon: ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    AppCard(Modifier.fillMaxWidth(), onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TintIcon(icon, MaterialTheme.colorScheme.primary, 40.sdp)
            Spacer(Modifier.width(12.sdp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.Rounded.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** ODbL 4.4/4.6: make the derived database available. Copies the bundled pack and opens the share sheet. */
private suspend fun shareStationPack(ctx: Context) {
    val file = withContext(Dispatchers.IO) {
        val dir = File(ctx.cacheDir, "exports").apply { mkdirs() }
        File(dir, "pumpkhoj-stations-india-odbl.tsv.gz").also { out ->
            ctx.assets.open(OfflineStations.ASSET).use { input -> out.outputStream().use { input.copyTo(it) } }
        }
    }
    val uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".files", file)
    val send = Intent(Intent.ACTION_SEND).setType("application/gzip")
        .putExtra(Intent.EXTRA_STREAM, uri)
        .putExtra(Intent.EXTRA_TEXT, "Fuel station database for India. Contains information from OpenStreetMap, © OpenStreetMap contributors, available under the Open Database License (ODbL) 1.0.")
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    send.clipData = ClipData.newUri(ctx.contentResolver, file.name, uri)
    ctx.startActivity(Intent.createChooser(send, "Station database (ODbL)").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}
