package com.vortex.pumpkhoj.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.zip.GZIPInputStream
import kotlin.math.cos

/**
 * Bundled offline station pack (all fuel & EV stations in India from OpenStreetMap,
 * exported at build time by tools/build_station_pack.py). Instant, offline, no server load.
 *
 * Row format (tab separated): id, lat, lon, name, brand, fuels(PDCEL letters), inferred(0/1), hours, phone, operator, address
 */
object OfflineStations {
    const val ASSET = "stations_in.dat"
    private val lock = Mutex()
    private var lats = FloatArray(0)
    private var lons = FloatArray(0)
    private var rows: Array<String> = emptyArray()
    var loaded = false
        private set
    var packDate: String = ""
        private set

    val size get() = rows.size

    suspend fun ensure(ctx: Context) = lock.withLock {
        if (loaded) return@withLock
        withContext(Dispatchers.IO) {
            runCatching {
                val la = ArrayList<Float>(40_000)
                val lo = ArrayList<Float>(40_000)
                val rs = ArrayList<String>(40_000)
                GZIPInputStream(ctx.assets.open(ASSET)).bufferedReader().useLines { lines ->
                    lines.forEach { line ->
                        if (line.startsWith("#")) {
                            if (line.startsWith("#date\t")) packDate = line.substringAfter('\t')
                            return@forEach
                        }
                        val t1 = line.indexOf('\t')
                        val t2 = line.indexOf('\t', t1 + 1)
                        val t3 = line.indexOf('\t', t2 + 1)
                        if (t1 < 0 || t2 < 0 || t3 < 0) return@forEach
                        la += line.substring(t1 + 1, t2).toFloat()
                        lo += line.substring(t2 + 1, t3).toFloat()
                        rs += line
                    }
                }
                lats = la.toFloatArray(); lons = lo.toFloatArray(); rows = rs.toTypedArray()
                android.util.Log.i("PumpKhoj", "Offline pack loaded: ${rows.size} stations ($packDate)")
            }.onFailure { android.util.Log.w("PumpKhoj", "Offline pack failed to load", it) }
            loaded = true
        }
    }

    suspend fun nearby(ctx: Context, lat: Double, lon: Double, radiusKm: Int, originLat: Double?, originLon: Double?, limit: Int = 200): List<Station> {
        ensure(ctx)
        if (rows.isEmpty()) return emptyList()
        return withContext(Dispatchers.Default) {
            val dLat = radiusKm / 111.0
            val dLon = radiusKm / (111.0 * cos(Math.toRadians(lat)).coerceAtLeast(0.1))
            val oLat = originLat ?: lat
            val oLon = originLon ?: lon
            val out = ArrayList<Station>()
            for (i in rows.indices) {
                val a = lats[i].toDouble()
                val b = lons[i].toDouble()
                if (a < lat - dLat || a > lat + dLat || b < lon - dLon || b > lon + dLon) continue
                if (StationApi.haversineKm(lat, lon, a, b) > radiusKm) continue
                parse(rows[i], StationApi.haversineKm(oLat, oLon, a, b))?.let { out += it }
            }
            out.sortedBy { it.distanceKm }.take(limit)
        }
    }

    /** Full-text search across the whole pack (name, brand, operator, address). All tokens must match. */
    suspend fun search(ctx: Context, query: String, originLat: Double, originLon: Double, limit: Int = 60): List<Station> {
        ensure(ctx)
        val tokens = query.lowercase().split(' ', ',').filter { it.length >= 2 }
        if (tokens.isEmpty() || rows.isEmpty()) return emptyList()
        return withContext(Dispatchers.Default) {
            val hits = ArrayList<Pair<Int, Double>>()
            for (i in rows.indices) {
                val text = rows[i].lowercase()
                // skip id/lat/lon columns
                val body = text.substring(text.indexOf('\t', text.indexOf('\t', text.indexOf('\t') + 1) + 1) + 1)
                if (tokens.all { body.contains(it) }) {
                    hits += i to StationApi.haversineKm(originLat, originLon, lats[i].toDouble(), lons[i].toDouble())
                }
            }
            hits.sortedBy { it.second }.take(limit).mapNotNull { (i, d) -> parse(rows[i], d) }
        }
    }

    private fun parse(line: String, dist: Double): Station? {
        val p = line.split('\t')
        if (p.size < 7) return null
        val fuels = p[5].mapNotNull {
            when (it) {
                'P' -> FuelType.PETROL; 'D' -> FuelType.DIESEL; 'C' -> FuelType.CNG
                'E' -> FuelType.EV; 'L' -> FuelType.LPG; else -> null
            }
        }.ifEmpty { listOf(FuelType.PETROL, FuelType.DIESEL) }
        return Station(
            id = p[0], name = p[3], brand = p[4], lat = p[1].toDouble(), lon = p[2].toDouble(),
            fuels = fuels, inferred = p[6] == "1",
            hours = p.getOrElse(7) { "" }, phone = p.getOrElse(8) { "" },
            operator = p.getOrElse(9) { "" }, address = p.getOrElse(10) { "" }, distanceKm = dist,
        )
    }
}
