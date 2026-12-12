package com.vortex.pumpkhoj.ui.screens

import com.vortex.pumpkhoj.ui.theme.sdp
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.vortex.pumpkhoj.data.*
import com.vortex.pumpkhoj.ui.LocalNav
import com.vortex.pumpkhoj.ui.Screen
import com.vortex.pumpkhoj.ui.components.*
import java.util.Calendar

val VehicleColors = listOf(
    0xFF0EA5E9 to 0xFF6366F1, 0xFF10B981 to 0xFF0D9488, 0xFFF97316 to 0xFFE11D48,
    0xFF8B5CF6 to 0xFFEC4899, 0xFF334155 to 0xFF0F172A, 0xFFEAB308 to 0xFFF97316,
)

fun vehicleBrush(idx: Int): Brush = VehicleColors[idx.mod(VehicleColors.size)].let { (a, b) -> Brush.linearGradient(listOf(Color(a), Color(b))) }

@Composable
fun GarageScreen() {
    val nav = LocalNav.current
    val bottom = LocalBottomInset.current
    val ctx = LocalContext.current
    var section by rememberSaveable { mutableIntStateOf(0) }
    val sections = listOf("Vehicles", "Renewals", "Saved")

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.sdp, end = 16.sdp, bottom = bottom + 80.sdp),
            verticalArrangement = Arrangement.spacedBy(12.sdp),
        ) {
            item {
                Column(Modifier.statusBarsPadding().padding(top = 12.sdp)) {
                    Text("My Garage", style = MaterialTheme.typography.headlineMedium)
                    Text("Vehicles, renewals and favourite stations", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(14.sdp))
                    SegmentedTabs(sections, section) { section = it }
                }
            }
            when (section) {
                0 -> {
                    if (AppStore.vehicles.isEmpty()) item {
                        EmptyState(Icons.Rounded.DirectionsCar, "Add your first vehicle", "Track fuel per vehicle, get personal mileage and set renewal reminders.")
                    }
                    items(AppStore.vehicles, key = { it.id }) { v -> VehicleCard(v) { nav.push(Screen.EditVehicle(v.id)) } }
                }
                1 -> {
                    if (AppStore.reminders.isEmpty()) item {
                        EmptyState(Icons.Rounded.EventAvailable, "No renewals yet", "Never miss PUC, insurance, service or CNG hydrotest dates again.")
                    }
                    items(AppStore.reminders, key = { it.id }) { r -> ReminderRow(r) { nav.push(Screen.EditReminder(r.id)) } }
                }
                else -> {
                    if (AppStore.saved.isEmpty()) item {
                        EmptyState(Icons.Rounded.FavoriteBorder, "No saved stations", "Tap the heart on any station in Explore to keep it here.")
                    }
                    items(AppStore.saved, key = { it.id }) { s ->
                        AppCard(Modifier.fillMaxWidth()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                TintIcon(if (FuelType.EV in s.fuels) Icons.Rounded.EvStation else Icons.Rounded.LocalGasStation, s.fuels.firstOrNull()?.tint ?: Color.Gray)
                                Spacer(Modifier.width(12.sdp))
                                Column(Modifier.weight(1f)) {
                                    Text(s.name, style = MaterialTheme.typography.titleSmall, maxLines = 1)
                                    Text(s.fuels.joinToString(" · ") { it.label }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                IconButton(onClick = { Launch.navigate(ctx, s.lat, s.lon, s.name) }) { Icon(Icons.Rounded.Navigation, "Navigate", tint = MaterialTheme.colorScheme.primary) }
                                IconButton(onClick = { AppStore.toggleSaved(s) }) { Icon(Icons.Rounded.Favorite, "Remove", tint = Color(0xFFE11D48)) }
                            }
                        }
                    }
                }
            }
        }
        if (section < 2) ExtendedFloatingActionButton(
            onClick = { nav.push(if (section == 0) Screen.EditVehicle() else Screen.EditReminder()) },
            icon = { Icon(Icons.Rounded.Add, null) },
            text = { Text(if (section == 0) "Add vehicle" else "Add renewal", fontWeight = FontWeight.Bold) },
            shape = RoundedCornerShape(20.sdp),
            containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.align(Alignment.BottomEnd).padding(end = 18.sdp, bottom = bottom + 8.sdp),
        )
    }
}

@Composable
fun SegmentedTabs(items: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    val haptic = rememberHaptic()
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.sdp)).background(MaterialTheme.colorScheme.surfaceContainerHigh).padding(4.sdp),
    ) {
        items.forEachIndexed { i, s ->
            val sel = i == selected
            Box(
                Modifier.weight(1f).clip(RoundedCornerShape(14.sdp))
                    .background(if (sel) MaterialTheme.colorScheme.surfaceContainerLowest else Color.Transparent)
                    .clickable { haptic(); onSelect(i) }.padding(vertical = 10.sdp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    s, style = MaterialTheme.typography.labelLarge,
                    color = if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun VehicleCard(v: Vehicle, onEdit: () -> Unit) {
    val active = AppStore.activeVehicle?.id == v.id
    val logs = AppStore.logs.filter { it.vehicleId == v.id }
    val stats = computeStats(logs)
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(28.sdp)).background(vehicleBrush(v.colorIdx)).clickable(onClick = onEdit).padding(20.sdp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(52.sdp).clip(RoundedCornerShape(16.sdp)).background(Color.White.copy(alpha = 0.2f)), contentAlignment = Alignment.Center) {
                Icon(vehicleIcon(v.type), null, tint = Color.White, modifier = Modifier.size(30.sdp))
            }
            Spacer(Modifier.width(14.sdp))
            Column(Modifier.weight(1f)) {
                Text(v.name, style = MaterialTheme.typography.titleLarge, color = Color.White)
                Text(
                    listOf(v.type.label, v.fuel.label, v.regNo.ifBlank { null }).filterNotNull().joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.85f),
                )
            }
            if (active) {
                Text(
                    "ACTIVE", style = MaterialTheme.typography.labelSmall, color = Color.White, fontWeight = FontWeight.Bold,
                    modifier = Modifier.clip(RoundedCornerShape(8.sdp)).background(Color.White.copy(alpha = 0.25f)).padding(horizontal = 8.sdp, vertical = 4.sdp),
                )
            }
        }
        Spacer(Modifier.height(18.sdp))
        Row {
            MiniStat("Fill-ups", "${logs.size}", Modifier.weight(1f))
            MiniStat("Spent", money(stats.totalSpend), Modifier.weight(1f))
            MiniStat("Mileage", stats.avgEfficiency?.let { "${num(it, 1)} ${AppStore.settings.distUnit}/${v.fuel.unit}" } ?: "-", Modifier.weight(1.3f))
        }
        if (!active) {
            Spacer(Modifier.height(14.sdp))
            Text(
                "Set as active", color = Color.White, style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.clip(RoundedCornerShape(12.sdp)).border(1.sdp, Color.White.copy(alpha = 0.6f), RoundedCornerShape(12.sdp))
                    .clickable { AppStore.updateSettings { it.copy(activeVehicleId = v.id) } }.padding(horizontal = 14.sdp, vertical = 8.sdp),
            )
        }
    }
}

@Composable
private fun MiniStat(label: String, value: String, modifier: Modifier) {
    Column(modifier) {
        Text(value, style = MaterialTheme.typography.titleSmall, color = Color.White, fontWeight = FontWeight.ExtraBold, maxLines = 1)
        Text(label, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.8f))
    }
}

fun reminderIcon(k: ReminderKind): ImageVector = when (k) {
    ReminderKind.PUC -> Icons.Rounded.Co2
    ReminderKind.INSURANCE -> Icons.Rounded.Shield
    ReminderKind.SERVICE -> Icons.Rounded.Build
    ReminderKind.HYDROTEST -> Icons.Rounded.PropaneTank
    ReminderKind.FITNESS -> Icons.Rounded.VerifiedUser
    ReminderKind.TYRES -> Icons.Rounded.TireRepair
    ReminderKind.OTHER -> Icons.Rounded.Event
}

@Composable
private fun ReminderRow(r: Reminder, onClick: () -> Unit) {
    val days = daysUntil(r.due)
    val (color, label) = when {
        days < 0 -> Color(0xFFDC2626) to "Overdue ${-days}d"
        days == 0L -> Color(0xFFDC2626) to "Today"
        days <= 15 -> Color(0xFFF59E0B) to "In $days days"
        else -> Color(0xFF10B981) to "In $days days"
    }
    AppCard(Modifier.fillMaxWidth(), onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TintIcon(reminderIcon(r.kind), color)
            Spacer(Modifier.width(12.sdp))
            Column(Modifier.weight(1f)) {
                Text(r.title, style = MaterialTheme.typography.titleSmall)
                Text(
                    fmtDate(r.due) + (AppStore.vehicle(r.vehicleId)?.let { " · ${it.name}" } ?: ""),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                label, style = MaterialTheme.typography.labelMedium, color = color, fontWeight = FontWeight.Bold,
                modifier = Modifier.clip(RoundedCornerShape(10.sdp)).background(color.copy(alpha = 0.12f)).padding(horizontal = 10.sdp, vertical = 5.sdp),
            )
        }
    }
}

// ---------------------------------------------------------------- edit vehicle

@Composable
fun EditVehicleScreen(id: String?, onBack: () -> Unit) {
    val existing = remember(id) { AppStore.vehicle(id) }
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var type by remember { mutableStateOf(existing?.type ?: VehicleType.CAR) }
    var fuel by remember { mutableStateOf(existing?.fuel ?: FuelType.PETROL) }
    var reg by remember { mutableStateOf(existing?.regNo ?: "") }
    var tank by remember { mutableStateOf(plain(existing?.tankCapacity, 1)) }
    var color by remember { mutableIntStateOf(existing?.colorIdx ?: AppStore.vehicles.size % VehicleColors.size) }
    var confirmDelete by remember { mutableStateOf(false) }

    SubScreen(
        if (existing == null) "Add vehicle" else "Edit vehicle", onBack,
        actions = { if (existing != null) IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Rounded.DeleteOutline, "Delete") } },
        bottomBar = {
            Button(
                onClick = {
                    AppStore.upsertVehicle(
                        Vehicle(existing?.id ?: newId(), name.trim(), type, fuel, reg.trim().uppercase(), tank.toDoubleOrNull(), color),
                    ); onBack()
                },
                enabled = name.isNotBlank(),
                modifier = Modifier.fillMaxWidth().navigationBarsPadding().imePadding().padding(16.sdp).height(56.sdp),
                shape = RoundedCornerShape(18.sdp),
            ) { Text("Save vehicle", fontWeight = FontWeight.Bold) }
        },
    ) { pad ->
        Column(
            Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.sdp),
            verticalArrangement = Arrangement.spacedBy(12.sdp),
        ) {
            // live preview
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(28.sdp)).background(vehicleBrush(color)).padding(20.sdp)) {
                Icon(vehicleIcon(type), null, tint = Color.White, modifier = Modifier.size(40.sdp))
                Spacer(Modifier.height(10.sdp))
                Text(name.ifBlank { "My ${type.label}" }, style = MaterialTheme.typography.titleLarge, color = Color.White)
                Text("${fuel.label}${if (reg.isNotBlank()) " · ${reg.uppercase()}" else ""}", color = Color.White.copy(alpha = 0.85f))
            }
            OutlinedTextField(
                name, { name = it.take(30) }, label = { Text("Nickname (e.g. City Car)") }, singleLine = true,
                shape = RoundedCornerShape(16.sdp), modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
            )
            SectionTitle("Type")
            ChoiceChips(VehicleType.entries, type, { it.label }, { type = it })
            SectionTitle("Fuel")
            ChoiceChips(FuelType.entries, fuel, { it.label }, { fuel = it }, dot = { it.tint })
            OutlinedTextField(
                reg, { reg = it.take(14) }, label = { Text("Registration no. (optional)") }, singleLine = true,
                shape = RoundedCornerShape(16.sdp), modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
            )
            NumField("Tank / battery capacity (optional)", tank, { tank = it }, suffix = fuel.unit)
            SectionTitle("Card colour")
            Row(horizontalArrangement = Arrangement.spacedBy(12.sdp)) {
                VehicleColors.indices.forEach { i ->
                    Box(
                        Modifier.size(42.sdp).clip(CircleShape).background(vehicleBrush(i))
                            .border(if (i == color) 3.sdp else 0.sdp, MaterialTheme.colorScheme.onSurface, CircleShape)
                            .clickable { color = i },
                    )
                }
            }
            Spacer(Modifier.height(16.sdp))
        }
    }
    if (confirmDelete && existing != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete ${existing.name}?") },
            text = { Text("Fuel logs stay, but they will no longer be linked to this vehicle.") },
            confirmButton = { TextButton(onClick = { AppStore.deleteVehicle(existing.id); confirmDelete = false; onBack() }) { Text("Delete") } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
        )
    }
}

// ---------------------------------------------------------------- edit reminder

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditReminderScreen(id: String?, onBack: () -> Unit) {
    val existing = remember(id) { AppStore.reminders.firstOrNull { it.id == id } }
    var kind by remember { mutableStateOf(existing?.kind ?: ReminderKind.PUC) }
    var title by remember { mutableStateOf(existing?.title ?: ReminderKind.PUC.label) }
    var vehicleId by remember { mutableStateOf(existing?.vehicleId ?: AppStore.activeVehicle?.id) }
    var due by remember { mutableLongStateOf(existing?.due ?: plusMonths(System.currentTimeMillis(), ReminderKind.PUC.defaultMonths)) }
    var note by remember { mutableStateOf(existing?.note ?: "") }
    var showDate by remember { mutableStateOf(false) }

    SubScreen(
        if (existing == null) "Add renewal" else "Edit renewal", onBack,
        actions = { if (existing != null) IconButton(onClick = { AppStore.deleteReminder(existing.id); onBack() }) { Icon(Icons.Rounded.DeleteOutline, "Delete") } },
        bottomBar = {
            Button(
                onClick = { AppStore.upsertReminder(Reminder(existing?.id ?: newId(), kind, title.trim(), due, vehicleId, note.trim())); onBack() },
                enabled = title.isNotBlank(),
                modifier = Modifier.fillMaxWidth().navigationBarsPadding().imePadding().padding(16.sdp).height(56.sdp),
                shape = RoundedCornerShape(18.sdp),
            ) { Text("Save renewal", fontWeight = FontWeight.Bold) }
        },
    ) { pad ->
        Column(
            Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.sdp),
            verticalArrangement = Arrangement.spacedBy(12.sdp),
        ) {
            SectionTitle("What to renew")
            ChoiceChips(ReminderKind.entries, kind, { it.label }, { k ->
                if (title.isBlank() || ReminderKind.entries.any { it.label == title }) title = if (k == ReminderKind.OTHER) "" else k.label
                if (existing == null) due = plusMonths(System.currentTimeMillis(), k.defaultMonths)
                kind = k
            })
            OutlinedTextField(title, { title = it.take(40) }, label = { Text("Title") }, singleLine = true, shape = RoundedCornerShape(16.sdp), modifier = Modifier.fillMaxWidth())
            if (AppStore.vehicles.isNotEmpty()) {
                SectionTitle("Vehicle")
                ChoiceChips(listOf<String?>(null) + AppStore.vehicles.map { it.id }, vehicleId, { v -> v?.let { AppStore.vehicle(it)?.name } ?: "None" }, { vehicleId = it })
            }
            SectionTitle("Due date")
            OutlinedCard(onClick = { showDate = true }, shape = RoundedCornerShape(16.sdp), modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.padding(16.sdp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.CalendarMonth, null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(12.sdp))
                    Text(fmtDate(due, "EEE, dd MMM yyyy"), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                    Text("${daysUntil(due)} days", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.sdp)) {
                listOf(1 to "+1 mo", 6 to "+6 mo", 12 to "+1 yr", 36 to "+3 yr").forEach { (m, l) ->
                    AssistChip(onClick = { due = plusMonths(System.currentTimeMillis(), m) }, label = { Text(l) }, shape = RoundedCornerShape(12.sdp))
                }
            }
            OutlinedTextField(note, { note = it }, label = { Text("Note (policy no., centre…)") }, minLines = 2, shape = RoundedCornerShape(16.sdp), modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(16.sdp))
        }
    }
    if (showDate) {
        val st = rememberDatePickerState(initialSelectedDateMillis = localToPickerUtc(due))
        DatePickerDialog(
            onDismissRequest = { showDate = false },
            confirmButton = { TextButton(onClick = { st.selectedDateMillis?.let { due = pickerUtcToLocal(it) }; showDate = false }) { Text("OK") } },
            dismissButton = { TextButton(onClick = { showDate = false }) { Text("Cancel") } },
        ) { DatePicker(st) }
    }
}

private fun plusMonths(from: Long, months: Int): Long =
    Calendar.getInstance().apply { timeInMillis = from; add(Calendar.MONTH, months) }.timeInMillis
