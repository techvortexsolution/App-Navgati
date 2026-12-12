package com.vortex.pumpkhoj.data

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit
import kotlin.math.abs

data class LogStats(
    val avgEfficiency: Double?,
    val lastEfficiency: Double?,
    val costPerDist: Double?,
    val totalSpend: Double,
    val totalQty: Double,
    val trackedDistance: Double,
)

/**
 * Full-to-full method: efficiency is measured between two full-tank fills,
 * dividing the distance by all fuel added after the first full fill up to and including the second.
 */
fun computeStats(logs: List<FuelLog>): LogStats {
    val withOdo = logs.filter { it.odometer != null }.sortedBy { it.odometer }
    var dist = 0.0
    var qty = 0.0
    var cost = 0.0
    var last: Double? = null
    var prevFull = -1
    for (i in withOdo.indices) {
        val l = withOdo[i]
        if (!l.fullTank) continue
        if (prevFull >= 0) {
            val d = l.odometer!! - withOdo[prevFull].odometer!!
            val q = (prevFull + 1..i).sumOf { withOdo[it].quantity }
            val c = (prevFull + 1..i).sumOf { withOdo[it].total }
            if (d > 0 && q > 0) {
                dist += d; qty += q; cost += c; last = d / q
            }
        }
        prevFull = i
    }
    return LogStats(
        avgEfficiency = if (qty > 0) dist / qty else null,
        lastEfficiency = last,
        costPerDist = if (dist > 0) cost / dist else null,
        totalSpend = logs.sumOf { it.total },
        totalQty = logs.sumOf { it.quantity },
        trackedDistance = dist,
    )
}

fun monthKey(time: Long): Int {
    val c = Calendar.getInstance().apply { timeInMillis = time }
    return c.get(Calendar.YEAR) * 12 + c.get(Calendar.MONTH)
}

/** Spend for the last [n] months, oldest first, labelled with short month names. */
fun monthlySpend(logs: List<FuelLog>, n: Int = 6): List<Pair<String, Double>> {
    val now = Calendar.getInstance()
    val nowKey = now.get(Calendar.YEAR) * 12 + now.get(Calendar.MONTH)
    val fmt = SimpleDateFormat("MMM", Locale.getDefault())
    return (n - 1 downTo 0).map { back ->
        val key = nowKey - back
        val c = Calendar.getInstance().apply { set(key / 12, key % 12, 1) }
        fmt.format(c.time) to logs.filter { monthKey(it.time) == key }.sumOf { it.total }
    }
}

fun daysUntil(time: Long): Long {
    val today = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }.timeInMillis
    val diff = time - today
    return if (diff >= 0) TimeUnit.MILLISECONDS.toDays(diff) else -TimeUnit.MILLISECONDS.toDays(abs(diff) + 86_399_999)
}

fun fmtDate(time: Long, pattern: String = "dd MMM yyyy"): String =
    SimpleDateFormat(pattern, Locale.getDefault()).format(time)

fun money(v: Double, decimals: Int = 0): String {
    val c = AppStore.settings.currency
    return c + String.format(Locale.getDefault(), "%,.${decimals}f", v)
}

fun num(v: Double, decimals: Int = 1): String = String.format(Locale.getDefault(), "%,.${decimals}f", v)

fun distanceLabel(km: Double): String {
    val miles = AppStore.settings.useMiles
    val v = if (miles) km * 0.621371 else km
    return if (!miles && v < 1) "${(v * 1000).toInt()} m" else "${num(v, 1)} ${if (miles) "mi" else "km"}"
}

/** Plain, locale-independent number for editable fields ("12.5", never "12,5" or "1,234"). */
fun plain(v: Double?, decimals: Int = 2): String {
    if (v == null || v == 0.0) return ""
    return String.format(Locale.US, "%.${decimals}f", v).trimEnd('0').trimEnd('.')
}

// ---- Material DatePicker works in UTC midnights; the app stores local times.
fun localToPickerUtc(local: Long): Long {
    val c = Calendar.getInstance().apply { timeInMillis = local }
    return Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
        clear(); set(c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH))
    }.timeInMillis
}

fun pickerUtcToLocal(utc: Long, keepTimeOf: Long? = null): Long {
    val u = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { timeInMillis = utc }
    val t = keepTimeOf?.let { Calendar.getInstance().apply { timeInMillis = it } }
    return Calendar.getInstance().apply {
        clear()
        set(u.get(Calendar.YEAR), u.get(Calendar.MONTH), u.get(Calendar.DAY_OF_MONTH),
            t?.get(Calendar.HOUR_OF_DAY) ?: 0, t?.get(Calendar.MINUTE) ?: 0)
    }.timeInMillis
}

fun startOfToday(): Long = Calendar.getInstance().apply {
    set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
}.timeInMillis

// ---- Eco footprint (tailpipe / grid CO2 per unit of energy bought)
val FuelType.co2PerUnitKg: Double
    get() = when (this) {
        FuelType.PETROL -> 2.31
        FuelType.DIESEL -> 2.68
        FuelType.CNG -> 2.75
        FuelType.LPG -> 1.51
        FuelType.EV -> 0.71 // India grid average
    }

fun co2Kg(logs: List<FuelLog>): Double = logs.sumOf { it.quantity * it.fuel.co2PerUnitKg }

/** Grams of CO2 per km for a fuel at a given efficiency (km per unit). */
fun gramsPerKm(fuel: FuelType, efficiency: Double?): Double? =
    efficiency?.takeIf { it > 0 }?.let { fuel.co2PerUnitKg / it * 1000 }

fun ecoGrade(gPerKm: Double): Pair<String, Long> = when {
    gPerKm < 60 -> "A+" to 0xFF10B981
    gPerKm < 100 -> "A" to 0xFF22C55E
    gPerKm < 140 -> "B" to 0xFF84CC16
    gPerKm < 180 -> "C" to 0xFFF59E0B
    else -> "D" to 0xFFEF4444
}

fun timeAgo(t: Long): String {
    val m = (System.currentTimeMillis() - t) / 60_000
    return when {
        m < 1 -> "just now"
        m < 60 -> "${m}m ago"
        m < 60 * 24 -> "${m / 60}h ago"
        m < 60 * 24 * 30 -> "${m / 60 / 24}d ago"
        else -> fmtDate(t, "dd MMM")
    }
}

fun timeOfDayBucket(t: Long): String = when (Calendar.getInstance().apply { timeInMillis = t }.get(Calendar.HOUR_OF_DAY)) {
    in 5..11 -> "Morning"
    in 12..16 -> "Afternoon"
    in 17..21 -> "Evening"
    else -> "Night"
}
