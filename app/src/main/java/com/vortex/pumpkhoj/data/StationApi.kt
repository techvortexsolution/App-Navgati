package com.vortex.pumpkhoj.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Live station data from the public OpenStreetMap Overpass API.
 *
 * Fair use (https://wiki.openstreetmap.org/wiki/Overpass_API): the public servers allow roughly
 * 10,000 queries/day *for all users of an app combined*. So this client:
 *  - is only called when the user taps refresh (the bundled offline pack is the primary source),
 *  - asks one server at a time (fallback only on failure, never parallel races),
 *  - caches each area's answer on the phone for 24 h,
 *  - leaves at least [MIN_GAP_MS] between network requests,
 *  - sends an identifying User-Agent (AppInfo.userAgent).
 * Only the search coordinates and radius are sent; nothing identifies the user.
 * For large-scale use, point [endpoints] at a paid or self-hosted Overpass instance.
 */
object StationApi {
    private val endpoints = listOf(
        "https://overpass-api.de/api/interpreter",          // main instance
        "https://overpass.private.coffee/api/interpreter",  // fallback only if the main one fails
    )
    private const val CACHE_TTL_MS = 24 * 60 * 60_000L
    private const val MIN_GAP_MS = 10_000L
    private val netLock = Mutex()
    @Volatile private var lastNetworkAt = 0L

    private val cngBrands = listOf(
        "cng", "igl", "indraprastha gas", "mgl", "mahanagar gas", "adani", "gujarat gas", "gail",
        "torrent gas", "think gas", "megha", "agp", "hpcl cng", "green gas", "bhagyanagar", "aavantika",
    )

    private val oilBrands = listOf(
        "petrol", "pump", "indian oil", "iocl", "ioc", "hindustan petroleum", "hpcl", "hp ", "bharat petroleum",
        "bpcl", "reliance", "jio-bp", "jio bp", "nayara", "essar", "shell",
    )

    suspend fun fetch(ctx: Context, lat: Double, lon: Double, radiusKm: Int, originLat: Double?, originLon: Double?): List<Station> =
        withContext(Dispatchers.IO) {
            val r = radiusKm.coerceIn(1, 30)
            val oLat = originLat ?: lat
            val oLon = originLon ?: lon
            val dir = File(ctx.cacheDir, "overpass").apply { mkdirs() }
            // ~1 km grid key, so nearby taps reuse the same answer
            val cache = File(dir, String.format(Locale.US, "%.2f_%.2f_%d.json", lat, lon, r))
            if (cache.exists() && System.currentTimeMillis() - cache.lastModified() < CACHE_TTL_MS) {
                runCatching { return@withContext parse(cache.readText(), oLat, oLon).sortedBy { it.distanceKm } }
            }
            dir.listFiles()?.filter { System.currentTimeMillis() - it.lastModified() > 7 * CACHE_TTL_MS }?.forEach { it.delete() }

            val query = """
                [out:json][timeout:25];
                (
                  node["amenity"="fuel"](around:${r * 1000},$lat,$lon);
                  way["amenity"="fuel"](around:${r * 1000},$lat,$lon);
                  node["amenity"="charging_station"](around:${r * 1000},$lat,$lon);
                );
                out center tags 200;
            """.trimIndent()
            val form = "data=" + URLEncoder.encode(query, "UTF-8")
            val ua = AppInfo.userAgent(ctx)
            netLock.withLock {
                var lastError: Throwable? = null
                for (ep in endpoints) {
                    val wait = MIN_GAP_MS - (System.currentTimeMillis() - lastNetworkAt)
                    if (wait > 0) delay(wait)
                    lastNetworkAt = System.currentTimeMillis()
                    val body = runCatching {
                        runInterruptible { post(ep, form, ua) }.also {
                            check(it.trimStart().startsWith("{") && it.contains("\"elements\"")) { "Bad response from $ep" }
                        }
                    }.onFailure {
                        lastError = it
                        android.util.Log.w("PumpKhoj", "Overpass $ep failed: ${it.message}")
                    }.getOrNull() ?: continue
                    runCatching { cache.writeText(body) }
                    return@withContext parse(body, oLat, oLon).sortedBy { it.distanceKm }
                }
                throw lastError ?: IllegalStateException("Station service unavailable")
            }
        }

    private fun post(endpoint: String, form: String, userAgent: String): String {
        val c = URL(endpoint).openConnection() as HttpURLConnection
        try {
            c.requestMethod = "POST"
            c.connectTimeout = 12_000
            c.readTimeout = 35_000
            c.doOutput = true
            c.setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
            c.setRequestProperty("User-Agent", userAgent)
            c.outputStream.use { it.write(form.toByteArray()) }
            if (c.responseCode == 429) throw IllegalStateException("Rate limited (HTTP 429)")
            if (c.responseCode !in 200..299) throw IllegalStateException("HTTP ${c.responseCode}")
            return c.inputStream.bufferedReader().use { it.readText() }
        } finally {
            c.disconnect()
        }
    }

    private fun parse(json: String, oLat: Double, oLon: Double): List<Station> {
        val els = JSONObject(json).optJSONArray("elements") ?: return emptyList()
        val out = ArrayList<Station>(els.length())
        for (i in 0 until els.length()) {
            val e = els.getJSONObject(i)
            val tags = e.optJSONObject("tags") ?: JSONObject()
            val lat = if (e.has("lat")) e.getDouble("lat") else e.optJSONObject("center")?.optDouble("lat") ?: continue
            val lon = if (e.has("lon")) e.getDouble("lon") else e.optJSONObject("center")?.optDouble("lon") ?: continue
            val amenity = tags.optString("amenity")
            val name = tags.optString("name").ifBlank { tags.optString("name:en") }
            val brand = tags.optString("brand").ifBlank { tags.optString("operator") }
            val (fuels, inferred) = inferFuels(amenity, tags, "$name $brand".lowercase())
            val address = listOf("addr:housenumber", "addr:street", "addr:suburb", "addr:city")
                .map { tags.optString(it) }.filter { it.isNotBlank() }.joinToString(", ")
            out += Station(
                id = "${e.optString("type")}:${e.optLong("id")}",
                name = name.ifBlank { if (amenity == "charging_station") "EV charging point" else brand.ifBlank { "Fuel station" } },
                brand = brand,
                lat = lat, lon = lon,
                fuels = fuels,
                inferred = inferred,
                hours = tags.optString("opening_hours"),
                phone = tags.optString("phone").ifBlank { tags.optString("contact:phone") },
                address = address,
                operator = tags.optString("operator"),
                distanceKm = haversineKm(oLat, oLon, lat, lon),
            )
        }
        return out
    }

    private fun inferFuels(amenity: String, tags: JSONObject, text: String): Pair<List<FuelType>, Boolean> {
        if (amenity == "charging_station") return listOf(FuelType.EV) to false
        val set = LinkedHashSet<FuelType>()
        val keys = tags.keys().asSequence().toList()
        fun yes(k: String) = tags.optString(k).let { it == "yes" || it.isNotBlank() && it != "no" }
        if (keys.any { it.startsWith("fuel:octane") || it == "fuel:petrol" || it == "fuel:e10" || it == "fuel:e20" } &&
            keys.filter { it.startsWith("fuel:octane") || it == "fuel:petrol" || it == "fuel:e10" || it == "fuel:e20" }.any { yes(it) }
        ) set += FuelType.PETROL
        if (keys.filter { it.startsWith("fuel:diesel") || it == "fuel:HGV_diesel" }.any { yes(it) }) set += FuelType.DIESEL
        if (yes("fuel:cng") || yes("fuel:biogas")) set += FuelType.CNG
        if (yes("fuel:lpg")) set += FuelType.LPG
        if (yes("fuel:electricity")) set += FuelType.EV
        if (set.isNotEmpty()) return set.toList() to false
        // No fuel:* tags; infer from the name and brand (common in India).
        if (cngBrands.any { text.contains(it) }) {
            return (if (oilBrands.any { text.contains(it) }) listOf(FuelType.PETROL, FuelType.DIESEL, FuelType.CNG) else listOf(FuelType.CNG)) to true
        }
        if (text.contains("lpg") || text.contains("auto gas") || text.contains("autogas")) return listOf(FuelType.LPG) to true
        return listOf(FuelType.PETROL, FuelType.DIESEL) to true
    }

    fun haversineKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val r = 6371.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2) * sin(dLat / 2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2) * sin(dLon / 2)
        return 2 * r * atan2(sqrt(a), sqrt(1 - a))
    }
}
