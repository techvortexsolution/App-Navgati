package com.vortex.pumpkhoj.data

import androidx.compose.ui.graphics.Color
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

fun newId(): String = UUID.randomUUID().toString()

enum class FuelType(val label: String, val unit: String, val argb: Long, val glyph: String) {
    PETROL("Petrol", "L", 0xFFF59E0B, "P"),
    DIESEL("Diesel", "L", 0xFF64748B, "D"),
    CNG("CNG", "kg", 0xFF10B981, "C"),
    EV("EV", "kWh", 0xFF3B82F6, "⚡"),
    LPG("LPG", "L", 0xFFEC4899, "L");

    val tint: Color get() = Color(argb)

    companion object {
        fun of(name: String?): FuelType? = entries.firstOrNull { it.name == name }
    }
}

enum class VehicleType(val label: String) {
    CAR("Car"), BIKE("Bike"), SCOOTER("Scooter"), AUTO("Auto"), TRUCK("Truck");

    companion object {
        fun of(name: String?) = entries.firstOrNull { it.name == name } ?: CAR
    }
}

enum class ReminderKind(val label: String, val defaultMonths: Int) {
    PUC("PUC certificate", 6),
    INSURANCE("Insurance renewal", 12),
    SERVICE("Vehicle service", 6),
    HYDROTEST("CNG cylinder hydrotest", 36),
    FITNESS("Fitness certificate", 24),
    TYRES("Tyre rotation", 6),
    OTHER("Custom", 1);

    companion object {
        fun of(name: String?) = entries.firstOrNull { it.name == name } ?: OTHER
    }
}

enum class ThemeMode(val label: String) {
    SYSTEM("System"), LIGHT("Light"), DARK("Dark");

    companion object {
        fun of(name: String?) = entries.firstOrNull { it.name == name } ?: SYSTEM
    }
}

data class Settings(
    val paletteId: String = "mint",
    val mode: ThemeMode = ThemeMode.SYSTEM,
    val amoled: Boolean = false,
    val dynamicColor: Boolean = false,
    val onboarded: Boolean = false,
    val useMiles: Boolean = false,
    val currency: String = "₹",
    val defaultFuel: FuelType? = null,
    val radiusKm: Int = 10,
    val haptics: Boolean = true,
    val activeVehicleId: String? = null,
    val renewalAlerts: Boolean = true,
    /** Twice-daily tips at 9:30 am and 6:30 pm (DailyTips). */
    val dailyTips: Boolean = true,
    /** Firebase push messages sent to the "all" topic (news, updates). */
    val pushNews: Boolean = true,
    /** Firebase Analytics + Crashlytics (Telemetry). */
    val shareDiagnostics: Boolean = true,
) {
    val distUnit get() = if (useMiles) "mi" else "km"

    fun toJson(): JSONObject = JSONObject()
        .put("paletteId", paletteId).put("mode", mode.name).put("amoled", amoled)
        .put("dynamicColor", dynamicColor).put("onboarded", onboarded).put("useMiles", useMiles)
        .put("currency", currency).put("defaultFuel", defaultFuel?.name ?: "")
        .put("radiusKm", radiusKm).put("haptics", haptics).put("activeVehicleId", activeVehicleId ?: "")
        .put("renewalAlerts", renewalAlerts).put("dailyTips", dailyTips).put("pushNews", pushNews)
        .put("shareDiagnostics", shareDiagnostics)

    companion object {
        fun from(o: JSONObject) = Settings(
            paletteId = o.optString("paletteId", "mint"),
            mode = ThemeMode.of(o.optString("mode")),
            amoled = o.optBoolean("amoled"),
            dynamicColor = o.optBoolean("dynamicColor"),
            onboarded = o.optBoolean("onboarded"),
            useMiles = o.optBoolean("useMiles"),
            currency = o.optString("currency", "₹"),
            defaultFuel = FuelType.of(o.optString("defaultFuel")),
            radiusKm = o.optInt("radiusKm", 10),
            haptics = o.optBoolean("haptics", true),
            activeVehicleId = o.optString("activeVehicleId").ifBlank { null },
            renewalAlerts = o.optBoolean("renewalAlerts", true),
            dailyTips = o.optBoolean("dailyTips", true),
            pushNews = o.optBoolean("pushNews", true),
            shareDiagnostics = o.optBoolean("shareDiagnostics", true),
        )
    }
}

data class Vehicle(
    val id: String = newId(),
    val name: String,
    val type: VehicleType = VehicleType.CAR,
    val fuel: FuelType = FuelType.PETROL,
    val regNo: String = "",
    val tankCapacity: Double? = null,
    val colorIdx: Int = 0,
) {
    fun toJson(): JSONObject = JSONObject().put("id", id).put("name", name).put("type", type.name)
        .put("fuel", fuel.name).put("regNo", regNo).put("tank", tankCapacity ?: -1.0).put("color", colorIdx)

    companion object {
        fun from(o: JSONObject) = Vehicle(
            id = o.getString("id"), name = o.optString("name"), type = VehicleType.of(o.optString("type")),
            fuel = FuelType.of(o.optString("fuel")) ?: FuelType.PETROL, regNo = o.optString("regNo"),
            tankCapacity = o.optDouble("tank", -1.0).takeIf { it > 0 }, colorIdx = o.optInt("color"),
        )
    }
}

data class FuelLog(
    val id: String = newId(),
    val vehicleId: String? = null,
    val time: Long,
    val fuel: FuelType,
    val quantity: Double,
    val price: Double,
    val total: Double,
    val odometer: Double? = null,
    val fullTank: Boolean = true,
    val station: String = "",
    val note: String = "",
) {
    fun toJson(): JSONObject = JSONObject().put("id", id).put("vehicleId", vehicleId ?: "").put("time", time)
        .put("fuel", fuel.name).put("qty", quantity).put("price", price).put("total", total)
        .put("odo", odometer ?: -1.0).put("full", fullTank).put("station", station).put("note", note)

    companion object {
        fun from(o: JSONObject) = FuelLog(
            id = o.getString("id"), vehicleId = o.optString("vehicleId").ifBlank { null }, time = o.optLong("time"),
            fuel = FuelType.of(o.optString("fuel")) ?: FuelType.PETROL, quantity = o.optDouble("qty"),
            price = o.optDouble("price"), total = o.optDouble("total"),
            odometer = o.optDouble("odo", -1.0).takeIf { it >= 0 }, fullTank = o.optBoolean("full", true),
            station = o.optString("station"), note = o.optString("note"),
        )
    }
}

data class Reminder(
    val id: String = newId(),
    val kind: ReminderKind,
    val title: String,
    val due: Long,
    val vehicleId: String? = null,
    val note: String = "",
) {
    fun toJson(): JSONObject = JSONObject().put("id", id).put("kind", kind.name).put("title", title)
        .put("due", due).put("vehicleId", vehicleId ?: "").put("note", note)

    companion object {
        fun from(o: JSONObject) = Reminder(
            id = o.getString("id"), kind = ReminderKind.of(o.optString("kind")), title = o.optString("title"),
            due = o.optLong("due"), vehicleId = o.optString("vehicleId").ifBlank { null }, note = o.optString("note"),
        )
    }
}

data class Station(
    val id: String,
    val name: String,
    val brand: String = "",
    val lat: Double,
    val lon: Double,
    val fuels: List<FuelType>,
    val inferred: Boolean = false,
    val hours: String = "",
    val phone: String = "",
    val address: String = "",
    val operator: String = "",
    val distanceKm: Double = 0.0,
) {
    val osmUrl: String
        get() = "https://www.openstreetmap.org/" + id.replace(":", "/")

    fun toJson(): JSONObject = JSONObject().put("id", id).put("name", name).put("brand", brand)
        .put("lat", lat).put("lon", lon).put("fuels", JSONArray(fuels.map { it.name }))
        .put("inferred", inferred).put("hours", hours).put("phone", phone).put("address", address)
        .put("operator", operator)

    companion object {
        fun from(o: JSONObject): Station {
            val arr = o.optJSONArray("fuels") ?: JSONArray()
            return Station(
                id = o.getString("id"), name = o.optString("name"), brand = o.optString("brand"),
                lat = o.optDouble("lat"), lon = o.optDouble("lon"),
                fuels = (0 until arr.length()).mapNotNull { FuelType.of(arr.optString(it)) },
                inferred = o.optBoolean("inferred"), hours = o.optString("hours"), phone = o.optString("phone"),
                address = o.optString("address"), operator = o.optString("operator"),
            )
        }
    }
}

/** Private, on-device station memory: what *you* saw at a station. */
enum class NoteStatus(val label: String, val short: String, val argb: Long) {
    AVAILABLE("Fuel available", "Available", 0xFF10B981),
    QUEUE("Long queue", "Queue", 0xFFF59E0B),
    DRY("No fuel / dry", "Dry", 0xFFEF4444),
    CHARGER_DOWN("Charger not working", "Down", 0xFFEF4444),
    CLOSED("Closed", "Closed", 0xFF64748B),
    GREAT("Great service", "Great", 0xFF3B82F6);

    val tint: Color get() = Color(argb)

    companion object {
        fun of(name: String?) = entries.firstOrNull { it.name == name } ?: AVAILABLE
    }
}

data class StationNote(
    val id: String = newId(),
    val stationId: String,
    val stationName: String,
    val status: NoteStatus,
    val waitMin: Int = 0,
    val text: String = "",
    val time: Long = System.currentTimeMillis(),
) {
    fun toJson(): JSONObject = JSONObject().put("id", id).put("stationId", stationId).put("stationName", stationName)
        .put("status", status.name).put("wait", waitMin).put("text", text).put("time", time)

    companion object {
        fun from(o: JSONObject) = StationNote(
            id = o.getString("id"), stationId = o.getString("stationId"), stationName = o.optString("stationName"),
            status = NoteStatus.of(o.optString("status")), waitMin = o.optInt("wait"), text = o.optString("text"),
            time = o.optLong("time"),
        )
    }
}
