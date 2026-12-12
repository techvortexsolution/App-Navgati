package com.vortex.pumpkhoj.ui.screens

import com.vortex.pumpkhoj.ui.theme.sdp
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.vortex.pumpkhoj.data.*
import com.vortex.pumpkhoj.ui.components.*
import java.util.Locale

private fun Double.clean(d: Int = 2): String =
    if (this == 0.0) "" else String.format(Locale.US, "%.${d}f", this).trimEnd('0').trimEnd('.')

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddLogScreen(station: String?, editId: String?, onBack: () -> Unit) {
    val existing = remember(editId) { AppStore.logs.firstOrNull { it.id == editId } }
    val active = AppStore.activeVehicle
    var vehicleId by remember { mutableStateOf(existing?.vehicleId ?: active?.id) }
    var fuel by remember { mutableStateOf(existing?.fuel ?: active?.fuel ?: AppStore.settings.defaultFuel ?: FuelType.PETROL) }
    var time by remember { mutableLongStateOf(existing?.time ?: System.currentTimeMillis()) }
    var qty by remember { mutableStateOf(existing?.quantity?.clean() ?: "") }
    var price by remember { mutableStateOf(existing?.price?.clean() ?: lastPrice(fuel)?.clean() ?: "") }
    var total by remember { mutableStateOf(existing?.total?.clean() ?: "") }
    var odo by remember { mutableStateOf(existing?.odometer?.clean(1) ?: "") }
    var full by remember { mutableStateOf(existing?.fullTank ?: true) }
    var stationName by remember { mutableStateOf(existing?.station ?: station ?: "") }
    var note by remember { mutableStateOf(existing?.note ?: "") }
    var showDate by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    val cur = AppStore.settings.currency

    val valid = qty.dbl() > 0 && total.dbl() > 0

    SubScreen(
        title = if (existing != null) "Edit fill-up" else "New fill-up",
        onBack = onBack,
        actions = {
            if (existing != null) IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Rounded.DeleteOutline, "Delete") }
        },
        bottomBar = {
            Surface(color = MaterialTheme.colorScheme.background) {
                Button(
                    onClick = {
                        AppStore.upsertLog(
                            FuelLog(
                                id = existing?.id ?: newId(), vehicleId = vehicleId, time = time, fuel = fuel,
                                quantity = qty.dbl(), price = price.dbl().takeIf { it > 0 } ?: (total.dbl() / qty.dbl()),
                                total = total.dbl(), odometer = odo.toDoubleOrNull(), fullTank = full,
                                station = stationName.trim(), note = note.trim(),
                            ),
                        )
                        onBack()
                    },
                    enabled = valid,
                    modifier = Modifier.fillMaxWidth().navigationBarsPadding().imePadding().padding(16.sdp).height(56.sdp),
                    shape = RoundedCornerShape(18.sdp),
                ) { Text(if (existing != null) "Save changes" else "Save fill-up", fontWeight = FontWeight.Bold) }
            }
        },
    ) { pad ->
        Column(
            Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.sdp),
            verticalArrangement = Arrangement.spacedBy(12.sdp),
        ) {
            if (AppStore.vehicles.isNotEmpty()) {
                SectionTitle("Vehicle")
                ChoiceChips(AppStore.vehicles.map { it.id }, vehicleId, { id -> AppStore.vehicle(id)?.name ?: "" }, { id ->
                    vehicleId = id; AppStore.vehicle(id)?.let { fuel = it.fuel }
                })
            }
            SectionTitle("Fuel")
            ChoiceChips(FuelType.entries, fuel, { it.label }, {
                fuel = it
                if (existing == null) lastPrice(it)?.let { p -> price = p.clean() }
            }, dot = { it.tint })

            OutlinedCard(onClick = { showDate = true }, shape = RoundedCornerShape(16.sdp), modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.padding(16.sdp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.CalendarMonth, null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(12.sdp))
                    Column {
                        Text("Date", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(fmtDate(time, "EEE, dd MMM yyyy"), style = MaterialTheme.typography.titleSmall)
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.sdp)) {
                NumField("Quantity", qty, { v ->
                    qty = v
                    if (v.dbl() > 0 && price.dbl() > 0) total = (v.dbl() * price.dbl()).clean()
                }, Modifier.weight(1f), suffix = fuel.unit)
                NumField("Price / ${fuel.unit}", price, { v ->
                    price = v
                    if (qty.dbl() > 0 && v.dbl() > 0) total = (qty.dbl() * v.dbl()).clean()
                }, Modifier.weight(1f), prefix = cur)
            }
            NumField("Total paid", total, { v ->
                total = v
                if (price.dbl() > 0 && v.dbl() > 0) qty = (v.dbl() / price.dbl()).clean(3)
            }, prefix = cur)
            NumField("Odometer (optional)", odo, { odo = it }, suffix = AppStore.settings.distUnit)

            AppCard(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Full tank", style = MaterialTheme.typography.titleSmall)
                        Text("Needed for accurate mileage", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(full, { full = it })
                }
            }
            OutlinedTextField(
                stationName, { stationName = it }, label = { Text("Station (optional)") }, singleLine = true,
                shape = RoundedCornerShape(16.sdp), modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                note, { note = it }, label = { Text("Note (optional)") }, minLines = 2,
                shape = RoundedCornerShape(16.sdp), modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(12.sdp))
        }
    }

    if (showDate) {
        val st = rememberDatePickerState(initialSelectedDateMillis = localToPickerUtc(time))
        DatePickerDialog(
            onDismissRequest = { showDate = false },
            confirmButton = { TextButton(onClick = { st.selectedDateMillis?.let { time = pickerUtcToLocal(it, keepTimeOf = time) }; showDate = false }) { Text("OK") } },
            dismissButton = { TextButton(onClick = { showDate = false }) { Text("Cancel") } },
        ) { DatePicker(st) }
    }
    if (confirmDelete && existing != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete this fill-up?") },
            text = { Text("This entry will be removed from your logs and stats.") },
            confirmButton = { TextButton(onClick = { AppStore.deleteLog(existing.id); confirmDelete = false; onBack() }) { Text("Delete") } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
        )
    }
}

private fun lastPrice(f: FuelType): Double? = AppStore.logs.firstOrNull { it.fuel == f }?.price
