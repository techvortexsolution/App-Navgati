package com.vortex.pumpkhoj.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.vortex.pumpkhoj.data.*
import com.vortex.pumpkhoj.ui.screens.ToolId
import java.util.Calendar

/** A navigation request from outside the UI: app shortcut, notification tap or (debug) adb. */
data class LaunchRequest(val tab: Int? = null, val screen: Screen? = null, val fuel: FuelType? = null, val select: Boolean = false)

object LaunchTarget {
    var pending by mutableStateOf<LaunchRequest?>(null)

    fun screenFor(s: String?): Screen? = when {
        s == null -> null
        s == "theme" -> Screen.ThemeStore
        s == "privacy" -> Screen.Doc("privacy_policy.html", "Privacy Policy")
        s == "terms" -> Screen.Doc("terms_conditions.html", "Terms & Conditions")
        s == "addlog" -> Screen.AddLog()
        s == "vehicle" -> Screen.EditVehicle()
        s == "reminder" -> Screen.EditReminder()
        s == "search" -> Screen.Search
        s == "licenses" -> Screen.Licenses
        s.startsWith("tool:") -> runCatching { Screen.Tool(ToolId.valueOf(s.removePrefix("tool:"))) }.getOrNull()
        else -> null
    }
}

/** QA hooks, only populated in debuggable builds (see MainActivity). */
object DebugLaunch {
    var searchAt: Pair<Double, Double>? = null
    /** Store screenshots: initial map zoom for d_search, and a fixed hour for the greeting. */
    var zoom: Double? = null
    var hour: Int? = null
    /** Store screenshots: seed a few past station notes after the first d_search. */
    var seedNotes = false

    /** Realistic note history (morning/afternoon/evening) for the nearest stations. Debug builds only. */
    fun seedNotes(stations: List<Station>) {
        seedNotes = false
        if (AppStore.notes.isNotEmpty()) return
        fun at(daysAgo: Int, h: Int, m: Int) = Calendar.getInstance().apply {
            add(Calendar.DAY_OF_YEAR, -daysAgo); set(Calendar.HOUR_OF_DAY, h); set(Calendar.MINUTE, m)
        }.timeInMillis
        val cng = stations.filter { FuelType.CNG in it.fuels }
        cng.getOrNull(0)?.let { s ->
            AppStore.addNote(StationNote(stationId = s.id, stationName = s.name, status = NoteStatus.QUEUE, waitMin = 20, time = at(3, 8, 30)))
            AppStore.addNote(StationNote(stationId = s.id, stationName = s.name, status = NoteStatus.AVAILABLE, waitMin = 5, time = at(2, 14, 10)))
            AppStore.addNote(StationNote(stationId = s.id, stationName = s.name, status = NoteStatus.QUEUE, waitMin = 15, time = at(1, 18, 40)))
            AppStore.addNote(StationNote(stationId = s.id, stationName = s.name, status = NoteStatus.QUEUE, waitMin = 10, text = "Shorter line after 11 am", time = at(0, 8, 50)))
        }
        cng.getOrNull(1)?.let { AppStore.addNote(StationNote(stationId = it.id, stationName = it.name, status = NoteStatus.DRY, time = at(1, 19, 15))) }
        cng.getOrNull(2)?.let { AppStore.addNote(StationNote(stationId = it.id, stationName = it.name, status = NoteStatus.GREAT, waitMin = 5, time = at(4, 11, 0))) }
    }

    fun seedDemo() {
        if (AppStore.vehicles.isNotEmpty()) return
        val car = Vehicle(name = "City Car", type = VehicleType.CAR, fuel = FuelType.CNG, regNo = "GJ03AB1234", colorIdx = 1, tankCapacity = 12.0)
        val bike = Vehicle(name = "Weekend Bike", type = VehicleType.BIKE, fuel = FuelType.PETROL, colorIdx = 2, tankCapacity = 13.0)
        AppStore.upsertVehicle(bike); AppStore.upsertVehicle(car)
        AppStore.updateSettings { it.copy(activeVehicleId = car.id) }
        var odo = 12000.0
        val cal = Calendar.getInstance()
        for (i in 0 until 16) {
            val t = cal.timeInMillis - ((16 - i) * 11L - 8L) * 86_400_000L // newest fill-up 3 days ago
            odo += 230 + (i % 3) * 25
            val q = 9.5 + (i % 4)
            AppStore.upsertLog(FuelLog(vehicleId = car.id, time = t, fuel = FuelType.CNG, quantity = q, price = 79.5, total = q * 79.5, odometer = odo, fullTank = true, station = listOf("Gujarat Gas CNG", "Adani Total Gas", "HP CNG Mavdi")[i % 3]))
            if (i % 3 == 0) AppStore.upsertLog(FuelLog(vehicleId = bike.id, time = t + 3_600_000, fuel = FuelType.PETROL, quantity = 4.0, price = 94.7, total = 378.8, station = "Indian Oil"))
        }
        AppStore.upsertReminder(Reminder(kind = ReminderKind.PUC, title = "PUC certificate", due = startOfToday() + 9L * 86_400_000L, vehicleId = car.id))
        AppStore.upsertReminder(Reminder(kind = ReminderKind.HYDROTEST, title = "CNG cylinder hydrotest", due = startOfToday() + 120L * 86_400_000L, vehicleId = car.id))
        AppStore.upsertReminder(Reminder(kind = ReminderKind.INSURANCE, title = "Insurance renewal", due = startOfToday() - 2L * 86_400_000L, vehicleId = bike.id))
        AppStore.upsertReminder(Reminder(kind = ReminderKind.SERVICE, title = "Vehicle service", due = startOfToday() + 24L * 86_400_000L, vehicleId = car.id))
        AppStore.upsertReminder(Reminder(kind = ReminderKind.INSURANCE, title = "Insurance renewal", due = startOfToday() + 52L * 86_400_000L, vehicleId = car.id))
        AppStore.upsertReminder(Reminder(kind = ReminderKind.TYRES, title = "Tyre rotation", due = startOfToday() + 75L * 86_400_000L, vehicleId = bike.id))
    }
}
