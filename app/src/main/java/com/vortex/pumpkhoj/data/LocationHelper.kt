package com.vortex.pumpkhoj.data

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import androidx.core.os.CancellationSignal
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

/** Why a location lookup failed, so the UI can offer the right fix. */
sealed interface LocationResult {
    data class Found(val location: Location) : LocationResult
    /** No location permission granted. */
    data object NoPermission : LocationResult
    /** The phone's main Location switch is off (common cause of "couldn't get your location"). */
    data object Disabled : LocationResult
    /** Location is on, but no provider produced a fix in time (e.g. indoors with GPS only). */
    data object Unavailable : LocationResult
}

/**
 * Location without Google Play Services, so it works on every Android phone.
 *
 * Android 12+ notes:
 *  - Users may grant only *approximate* location; GPS then throws SecurityException, so it is only
 *    used when FINE is granted.
 *  - The platform FUSED provider (API 31+) gives a fast fix indoors; it is asked first, in parallel
 *    with NETWORK and GPS, and the first fix wins.
 */
object LocationHelper {
    private const val FRESH_MS = 5 * 60_000L
    private const val STALE_OK_MS = 6 * 60 * 60_000L
    private const val TIMEOUT_MS = 20_000L

    fun hasPermission(ctx: Context): Boolean = hasFine(ctx) ||
        ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    private fun hasFine(ctx: Context) =
        ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

    fun isEnabled(ctx: Context): Boolean =
        LocationManagerCompat.isLocationEnabled(ctx.getSystemService(Context.LOCATION_SERVICE) as LocationManager)

    @SuppressLint("MissingPermission")
    suspend fun locate(ctx: Context): LocationResult {
        if (!hasPermission(ctx)) return LocationResult.NoPermission
        val lm = ctx.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        if (!LocationManagerCompat.isLocationEnabled(lm)) return LocationResult.Disabled

        val fine = hasFine(ctx)
        val enabled = runCatching { lm.getProviders(true) }.getOrDefault(emptyList())
        val candidates = buildList {
            if (Build.VERSION.SDK_INT >= 31 && LocationManager.FUSED_PROVIDER in enabled) add(LocationManager.FUSED_PROVIDER)
            if (LocationManager.NETWORK_PROVIDER in enabled) add(LocationManager.NETWORK_PROVIDER)
            if (fine && LocationManager.GPS_PROVIDER in enabled) add(LocationManager.GPS_PROVIDER)
        }

        val lastKnown = (enabled + LocationManager.PASSIVE_PROVIDER).distinct()
            .mapNotNull { p -> runCatching { lm.getLastKnownLocation(p) }.getOrNull() }
            .maxByOrNull { it.time }
        val age = lastKnown?.let { System.currentTimeMillis() - it.time } ?: Long.MAX_VALUE
        if (lastKnown != null && age < FRESH_MS) return LocationResult.Found(lastKnown)

        val live = if (candidates.isEmpty()) null else withTimeoutOrNull(TIMEOUT_MS) { firstFix(ctx, lm, candidates) }
        return when {
            live != null -> LocationResult.Found(live)
            lastKnown != null && age < STALE_OK_MS -> LocationResult.Found(lastKnown)
            else -> LocationResult.Unavailable
        }
    }

    /** Asks every provider at once; resumes with the first non-null fix, or null if all fail. */
    @SuppressLint("MissingPermission")
    private suspend fun firstFix(ctx: Context, lm: LocationManager, providers: List<String>): Location? =
        suspendCancellableCoroutine { cont ->
            val signals = providers.map { CancellationSignal() }
            var pending = providers.size
            cont.invokeOnCancellation { signals.forEach { it.cancel() } }
            fun done(loc: Location?) {
                synchronized(signals) {
                    if (!cont.isActive) return
                    pending--
                    if (loc != null) {
                        signals.forEach { it.cancel() }
                        cont.resume(loc)
                    } else if (pending == 0) {
                        cont.resume(null)
                    }
                }
            }
            providers.forEachIndexed { i, p ->
                runCatching {
                    LocationManagerCompat.getCurrentLocation(lm, p, signals[i], ContextCompat.getMainExecutor(ctx)) { done(it) }
                }.onFailure {
                    android.util.Log.w("PumpKhoj", "Location provider $p failed: ${it.message}")
                    done(null)
                }
            }
        }
}
