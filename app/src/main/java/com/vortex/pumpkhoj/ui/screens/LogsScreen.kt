package com.vortex.pumpkhoj.ui.screens

import com.vortex.pumpkhoj.ui.theme.sdp
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.vortex.pumpkhoj.data.*
import com.vortex.pumpkhoj.ui.LocalNav
import com.vortex.pumpkhoj.ui.Screen
import com.vortex.pumpkhoj.ui.components.*
import com.vortex.pumpkhoj.ui.theme.LocalBrand
import java.io.File

@Composable
fun LogsScreen() {
    val nav = LocalNav.current
    val ctx = LocalContext.current
    val bottom = LocalBottomInset.current
    val brand = LocalBrand.current
    var vehicleFilter by rememberSaveable { mutableStateOf<String?>(null) }

    val logs = AppStore.logs.filter { vehicleFilter == null || it.vehicleId == vehicleFilter }
    val stats = computeStats(logs)
    val months = monthlySpend(logs)
    val thisMonth = months.last().second
    val lastMonth = months[months.size - 2].second
    val mainFuel = logs.groupingBy { it.fuel }.eachCount().maxByOrNull { it.value }?.key ?: AppStore.activeVehicle?.fuel ?: FuelType.PETROL
    val dist = AppStore.settings.distUnit

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.sdp, end = 16.sdp, bottom = bottom + 80.sdp),
        ) {
            item {
                Row(Modifier.statusBarsPadding().padding(top = 12.sdp, bottom = 8.sdp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Fuel Logs", style = MaterialTheme.typography.headlineMedium)
                        Text("${AppStore.logs.size} entries · stored on this phone", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = { exportCsv(ctx) }) { Icon(Icons.Rounded.IosShare, "Export CSV") }
                }
            }
            if (AppStore.vehicles.size > 1) item {
                ChoiceChips(
                    options = listOf<String?>(null) + AppStore.vehicles.map { it.id },
                    selected = vehicleFilter,
                    label = { id -> id?.let { AppStore.vehicle(it)?.name } ?: "All vehicles" },
                    onSelect = { vehicleFilter = it },
                    modifier = Modifier.padding(bottom = 8.sdp),
                )
            }
            item {
                // Hero spend card
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(28.sdp)).background(brand.gradient).padding(20.sdp),
                ) {
                    Text("THIS MONTH'S SPEND", style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.85f))
                    Text(money(thisMonth), style = MaterialTheme.typography.displaySmall, color = Color.White)
                    val delta = thisMonth - lastMonth
                    if (lastMonth > 0) {
                        Text(
                            (if (delta >= 0) "▲ " else "▼ ") + money(kotlin.math.abs(delta)) + " vs last month",
                            style = MaterialTheme.typography.labelLarge, color = Color.White.copy(alpha = 0.9f),
                        )
                    } else {
                        Text("${logs.count { monthKey(it.time) == monthKey(System.currentTimeMillis()) }} fill-ups this month", style = MaterialTheme.typography.labelLarge, color = Color.White.copy(alpha = 0.9f))
                    }
                }
                Spacer(Modifier.height(12.sdp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.sdp)) {
                    StatTile(
                        "Avg $dist/${mainFuel.unit}", stats.avgEfficiency?.let { num(it, 1) } ?: "-", Modifier.weight(1f), Icons.Rounded.Speed,
                    )
                    StatTile("Cost / $dist", stats.costPerDist?.let { money(it, 2) } ?: "-", Modifier.weight(1f), Icons.Rounded.Route)
                    StatTile("Total spend", money(stats.totalSpend), Modifier.weight(1f), Icons.Rounded.Savings)
                }
                if (stats.avgEfficiency == null && logs.isNotEmpty()) {
                    Text(
                        "Tip: add odometer readings on two full-tank fills to unlock real mileage.",
                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 8.sdp, start = 4.sdp),
                    )
                }
            }
            if (logs.isNotEmpty()) item {
                SectionTitle("Last 6 months")
                AppCard(Modifier.fillMaxWidth()) { BarChart(months) }
                SectionTitle("Fuel mix")
                FuelMix(logs)
                SectionTitle("Eco footprint")
                EcoCard(logs, stats.avgEfficiency, mainFuel)
            }
            if (logs.isEmpty()) item {
                EmptyState(
                    Icons.Rounded.LocalGasStation, "No fill-ups yet",
                    "Log your first fill-up to see spend, mileage and cost per km.",
                    Modifier.padding(top = 24.sdp),
                )
            } else {
                val grouped = logs.groupBy { fmtDate(it.time, "MMMM yyyy") }
                grouped.forEach { (month, list) ->
                    item(key = "h$month") { SectionTitle("$month · ${money(list.sumOf { it.total })}") }
                    items(list, key = { it.id }) { l ->
                        LogRow(l) { nav.push(Screen.AddLog(editId = l.id)) }
                        Spacer(Modifier.height(8.sdp))
                    }
                }
            }
        }
        ExtendedFloatingActionButton(
            onClick = { nav.push(Screen.AddLog()) },
            icon = { Icon(Icons.Rounded.Add, null) },
            text = { Text("Log fuel", fontWeight = FontWeight.Bold) },
            shape = RoundedCornerShape(20.sdp),
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.align(Alignment.BottomEnd).padding(end = 18.sdp, bottom = bottom + 8.sdp),
        )
    }
}

@Composable
private fun FuelMix(logs: List<FuelLog>) {
    val total = logs.sumOf { it.total }.coerceAtLeast(0.01)
    val parts = logs.groupBy { it.fuel }.mapValues { e -> e.value.sumOf { it.total } }.entries.sortedByDescending { it.value }
    AppCard(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().height(14.sdp).clip(RoundedCornerShape(7.sdp))) {
            parts.forEach { (f, v) -> Box(Modifier.weight((v / total).toFloat().coerceAtLeast(0.01f)).fillMaxHeight().background(f.tint)) }
        }
        Spacer(Modifier.height(12.sdp))
        parts.forEach { (f, v) ->
            Row(Modifier.padding(vertical = 3.sdp), verticalAlignment = Alignment.CenterVertically) {
                FuelBadge(f, small = true)
                Spacer(Modifier.weight(1f))
                Text("${money(v)}  ·  ${(v / total * 100).toInt()}%", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun LogRow(l: FuelLog, onClick: () -> Unit) {
    AppCard(Modifier.fillMaxWidth(), onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TintIcon(if (l.fuel == FuelType.EV) Icons.Rounded.EvStation else Icons.Rounded.LocalGasStation, l.fuel.tint)
            Spacer(Modifier.width(12.sdp))
            Column(Modifier.weight(1f)) {
                Text(
                    l.station.ifBlank { "${l.fuel.label} fill-up" }, style = MaterialTheme.typography.titleSmall,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                Text(
                    "${fmtDate(l.time, "dd MMM")} · ${num(l.quantity, 2)} ${l.fuel.unit} @ ${money(l.price, 2)}" +
                        (AppStore.vehicle(l.vehicleId)?.let { " · ${it.name}" } ?: ""),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(money(l.total, 0), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                Text(if (l.fullTank) "Full" else "Partial", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

fun exportCsv(ctx: Context) {
    if (AppStore.logs.isEmpty()) {
        Toast.makeText(ctx, "No fuel logs to export yet", Toast.LENGTH_SHORT).show(); return
    }
    val sb = StringBuilder("date,vehicle,fuel,quantity,unit,price_per_unit,total,odometer,full_tank,station,note\n")
    fun q(s: String) = "\"" + s.replace("\"", "\"\"") + "\""
    AppStore.logs.forEach { l ->
        sb.append(fmtDate(l.time, "yyyy-MM-dd")).append(',')
            .append(q(AppStore.vehicle(l.vehicleId)?.name ?: "")).append(',')
            .append(l.fuel.label).append(',').append(l.quantity).append(',').append(l.fuel.unit).append(',')
            .append(l.price).append(',').append(l.total).append(',').append(l.odometer ?: "").append(',')
            .append(l.fullTank).append(',').append(q(l.station)).append(',').append(q(l.note)).append('\n')
    }
    val dir = File(ctx.cacheDir, "exports").apply { mkdirs() }
    val file = File(dir, "fuel_logs.csv").apply { writeText(sb.toString()) }
    val uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".files", file)
    val send = Intent(Intent.ACTION_SEND).setType("text/csv").putExtra(Intent.EXTRA_STREAM, uri)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    // Explicit ClipData grant: implicit EXTRA_STREAM grants are going away (Android 17 → 18).
    send.clipData = android.content.ClipData.newUri(ctx.contentResolver, "fuel_logs.csv", uri)
    ctx.startActivity(Intent.createChooser(send, "Export fuel logs"))
}

/** Tailpipe/grid CO2 from what you actually bought, plus a simple A+…D grade from your real mileage. */
@Composable
private fun EcoCard(logs: List<FuelLog>, efficiency: Double?, fuel: FuelType) {
    val total = co2Kg(logs)
    val cal = java.util.Calendar.getInstance()
    val month = monthKey(cal.timeInMillis)
    val thisMonth = co2Kg(logs.filter { monthKey(it.time) == month })
    val kmPerUnit = efficiency?.let { if (AppStore.settings.useMiles) it * 1.609344 else it }
    val gpk = gramsPerKm(fuel, kmPerUnit)
    val trees = total / 21.0 // a mature tree absorbs roughly 21 kg CO2 a year
    AppCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (gpk != null) {
                val (grade, argb) = ecoGrade(gpk)
                Box(
                    Modifier.size(64.sdp).clip(RoundedCornerShape(20.sdp)).background(Color(argb).copy(alpha = 0.15f)),
                    contentAlignment = Alignment.Center,
                ) { Text(grade, style = MaterialTheme.typography.headlineMedium, color = Color(argb)) }
            } else {
                TintIcon(Icons.Rounded.Eco, Color(0xFF22C55E), 64.sdp)
            }
            Spacer(Modifier.width(14.sdp))
            Column(Modifier.weight(1f)) {
                Text("${num(total, 0)} kg CO₂", style = MaterialTheme.typography.titleLarge)
                Text(
                    "${num(thisMonth, 0)} kg this month" + (gpk?.let { " · ${num(it, 0)} g/km" } ?: ""),
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.height(12.sdp))
        Text(
            "≈ ${num(trees, 1)} tree-years to absorb. " + when {
                fuel == FuelType.EV -> "EVs emit nothing at the tailpipe; this is the grid's share."
                fuel == FuelType.CNG -> "CNG cuts particulates sharply versus petrol and diesel."
                gpk != null && gpk > 140 -> "Smooth throttle and correct tyre pressure can cut this by 10–15%."
                else -> "Keep logging full tanks for an accurate grade."
            },
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
