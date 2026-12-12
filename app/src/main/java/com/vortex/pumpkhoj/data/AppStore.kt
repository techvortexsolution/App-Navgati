package com.vortex.pumpkhoj.data

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import org.json.JSONArray
import org.json.JSONObject

/** Single on-device store for user data (vehicles, logs, notes...): local only, no accounts, no servers. */
object AppStore {
    private lateinit var sp: SharedPreferences

    var settings by mutableStateOf(Settings())
        private set
    val vehicles = mutableStateListOf<Vehicle>()
    val logs = mutableStateListOf<FuelLog>()
    val reminders = mutableStateListOf<Reminder>()
    val saved = mutableStateListOf<Station>()
    val notes = mutableStateListOf<StationNote>()

    fun init(ctx: Context) {
        if (::sp.isInitialized) return
        sp = ctx.applicationContext.getSharedPreferences("pumpkhoj_store", Context.MODE_PRIVATE)
        settings = runCatching { Settings.from(JSONObject(sp.getString(K_SETTINGS, "{}")!!)) }.getOrDefault(Settings())
        loadList(K_VEHICLES, vehicles, Vehicle::from)
        loadList(K_LOGS, logs, FuelLog::from)
        loadList(K_REMINDERS, reminders, Reminder::from)
        loadList(K_SAVED, saved, Station::from)
        loadList(K_NOTES, notes, StationNote::from)
    }

    fun updateSettings(block: (Settings) -> Settings) {
        settings = block(settings)
        sp.edit().putString(K_SETTINGS, settings.toJson().toString()).apply()
    }

    val activeVehicle: Vehicle?
        get() = vehicles.firstOrNull { it.id == settings.activeVehicleId } ?: vehicles.firstOrNull()

    fun vehicle(id: String?) = vehicles.firstOrNull { it.id == id }

    // ---- vehicles
    fun upsertVehicle(v: Vehicle) {
        Telemetry.event("vehicle_saved", "type" to v.type.name, "fuel" to v.fuel.name)
        upsert(vehicles, v) { it.id == v.id }
        if (settings.activeVehicleId == null || vehicles.size == 1) updateSettings { it.copy(activeVehicleId = v.id) }
        saveList(K_VEHICLES, vehicles) { it.toJson() }
    }

    fun deleteVehicle(id: String) {
        vehicles.removeAll { it.id == id }
        saveList(K_VEHICLES, vehicles) { it.toJson() }
        if (settings.activeVehicleId == id) updateSettings { it.copy(activeVehicleId = vehicles.firstOrNull()?.id) }
    }

    // ---- logs
    fun upsertLog(l: FuelLog) {
        Telemetry.event("fuel_log_saved", "fuel" to l.fuel.name, "edit" to logs.any { it.id == l.id })
        upsert(logs, l) { it.id == l.id }
        logs.sortByDescending { it.time }
        saveList(K_LOGS, logs) { it.toJson() }
    }

    fun deleteLog(id: String) {
        logs.removeAll { it.id == id }
        saveList(K_LOGS, logs) { it.toJson() }
    }

    // ---- reminders
    fun upsertReminder(r: Reminder) {
        Telemetry.event("reminder_saved", "kind" to r.kind.name)
        upsert(reminders, r) { it.id == r.id }
        reminders.sortBy { it.due }
        saveList(K_REMINDERS, reminders) { it.toJson() }
    }

    fun deleteReminder(id: String) {
        reminders.removeAll { it.id == id }
        saveList(K_REMINDERS, reminders) { it.toJson() }
    }

    // ---- saved stations
    fun isSaved(id: String) = saved.any { it.id == id }

    fun toggleSaved(s: Station) {
        if (isSaved(s.id)) saved.removeAll { it.id == s.id } else saved.add(0, s)
        saveList(K_SAVED, saved) { it.toJson() }
    }

    // ---- private station notes
    fun notesFor(stationId: String) = notes.filter { it.stationId == stationId }
    fun latestNote(stationId: String) = notes.firstOrNull { it.stationId == stationId }

    fun addNote(n: StationNote) {
        Telemetry.event("station_note_added", "status" to n.status.name, "wait_min" to n.waitMin)
        notes.add(0, n)
        saveList(K_NOTES, notes) { it.toJson() }
    }

    fun deleteNote(id: String) {
        notes.removeAll { it.id == id }
        saveList(K_NOTES, notes) { it.toJson() }
    }

    // ---- backup / restore (plain JSON the user owns)
    fun backupJson(): String = JSONObject()
        .put("app", "pumpkhoj").put("format", 1).put("exportedAt", System.currentTimeMillis())
        .put("settings", settings.toJson())
        .put("vehicles", JSONArray(vehicles.map { it.toJson() }))
        .put("logs", JSONArray(logs.map { it.toJson() }))
        .put("reminders", JSONArray(reminders.map { it.toJson() }))
        .put("saved", JSONArray(saved.map { it.toJson() }))
        .put("notes", JSONArray(notes.map { it.toJson() }))
        .toString(2)

    /** Returns a short summary on success, or throws on an invalid file. */
    fun restore(json: String): String {
        val o = JSONObject(json)
        require(o.optString("app") == "pumpkhoj") { "This isn't a backup from this app" }
        fun <T> arr(key: String, parse: (JSONObject) -> T): List<T> {
            val a = o.optJSONArray(key) ?: return emptyList()
            return (0 until a.length()).mapNotNull { runCatching { parse(a.getJSONObject(it)) }.getOrNull() }
        }
        val v = arr("vehicles", Vehicle::from); val l = arr("logs", FuelLog::from); val r = arr("reminders", Reminder::from)
        val sv = arr("saved", Station::from); val n = arr("notes", StationNote::from)
        vehicles.clear(); vehicles.addAll(v); logs.clear(); logs.addAll(l.sortedByDescending { it.time })
        reminders.clear(); reminders.addAll(r.sortedBy { it.due }); saved.clear(); saved.addAll(sv)
        notes.clear(); notes.addAll(n.sortedByDescending { it.time })
        saveList(K_VEHICLES, vehicles) { it.toJson() }; saveList(K_LOGS, logs) { it.toJson() }
        saveList(K_REMINDERS, reminders) { it.toJson() }; saveList(K_SAVED, saved) { it.toJson() }
        saveList(K_NOTES, notes) { it.toJson() }
        o.optJSONObject("settings")?.let { js -> updateSettings { Settings.from(js).copy(onboarded = true) } }
        return "${v.size} vehicles, ${l.size} fill-ups, ${r.size} renewals restored"
    }

    /** Remembers which (reminder, stage) alerts were already shown so we never double-notify. */
    // ---- small flags/values outside the backup (prompts shown, snoozes)
    fun flag(key: String): Boolean = sp.getBoolean("flag_$key", false)
    fun setFlag(key: String, v: Boolean = true) = sp.edit().putBoolean("flag_$key", v).apply()
    fun number(key: String): Long = sp.getLong("num_$key", 0L)
    fun setNumber(key: String, v: Long) = sp.edit().putLong("num_$key", v).apply()

    fun alertShown(key: String): Boolean = sp.getBoolean("alert_$key", false)
    fun markAlertShown(key: String) = sp.edit().putBoolean("alert_$key", true).apply()

    fun clearAllData() {
        vehicles.clear(); logs.clear(); reminders.clear(); saved.clear(); notes.clear()
        sp.edit().remove(K_VEHICLES).remove(K_LOGS).remove(K_REMINDERS).remove(K_SAVED).remove(K_NOTES).apply()
        updateSettings { it.copy(activeVehicleId = null) }
    }

    private fun <T> upsert(list: SnapshotStateList<T>, item: T, match: (T) -> Boolean) {
        val i = list.indexOfFirst(match)
        if (i >= 0) list[i] = item else list.add(0, item)
    }

    private fun <T> loadList(key: String, into: MutableList<T>, parse: (JSONObject) -> T) {
        into.clear()
        runCatching {
            val arr = JSONArray(sp.getString(key, "[]"))
            for (i in 0 until arr.length()) runCatching { into.add(parse(arr.getJSONObject(i))) }
        }
    }

    private fun <T> saveList(key: String, list: List<T>, toJson: (T) -> JSONObject) {
        val arr = JSONArray()
        list.forEach { arr.put(toJson(it)) }
        sp.edit().putString(key, arr.toString()).apply()
    }

    private const val K_SETTINGS = "settings"
    private const val K_VEHICLES = "vehicles"
    private const val K_LOGS = "logs"
    private const val K_REMINDERS = "reminders"
    private const val K_SAVED = "saved"
    private const val K_NOTES = "notes"
}
