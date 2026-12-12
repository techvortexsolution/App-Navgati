package com.vortex.pumpkhoj.data

import android.content.Context
import android.content.pm.ApplicationInfo
import android.os.Bundle
import android.util.Log
import com.google.firebase.analytics.FirebaseAnalytics
import com.google.firebase.crashlytics.FirebaseCrashlytics

/**
 * Firebase Analytics + Crashlytics behind one switch (Settings → "Share usage & crash reports",
 * `Settings.shareDiagnostics`). No advertising ID is collected (see AndroidManifest), events carry no
 * personal data (no search text, no coordinates, no vehicle numbers).
 *
 * Crashlytics is off in debug builds (manifest placeholder) unless QA opts in with `--ez d_crash true`.
 */
object Telemetry {
    private const val TAG = "PumpKhoj"
    private var analytics: FirebaseAnalytics? = null
    private var debuggable = false
    private var debugCrashOptIn = false
    private const val DEBUG_CRASH_FLAG = "debug_crash_optin"

    fun init(ctx: Context) {
        if (analytics != null) return
        val app = ctx.applicationContext
        debuggable = app.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0
        analytics = runCatching { FirebaseAnalytics.getInstance(app) }.getOrNull()
        AppStore.init(app)
        debugCrashOptIn = debuggable && AppStore.flag(DEBUG_CRASH_FLAG)
        apply(AppStore.settings.shareDiagnostics)
        runCatching {
            FirebaseCrashlytics.getInstance().apply {
                setCustomKey("build", if (debuggable) "debug" else "release")
                setCustomKey("version", AppInfo.versionName(app))
            }
        }
    }

    /** Applies the user's choice to both SDKs (persisted by the SDKs across launches). */
    fun apply(enabled: Boolean) {
        analytics?.setAnalyticsCollectionEnabled(enabled)
        runCatching { FirebaseCrashlytics.getInstance().isCrashlyticsCollectionEnabled = enabled && (!debuggable || debugCrashOptIn) }
    }

    /**
     * Debug QA only: let Crashlytics report from this debug build. Persisted, because the crash report
     * is uploaded on the *next* launch. Cleared by `pm clear` / reinstall, or `--ez d_crash_off true`.
     */
    fun enableDebugCrashReports(on: Boolean = true) {
        debugCrashOptIn = on
        AppStore.setFlag(DEBUG_CRASH_FLAG, on)
        apply(AppStore.settings.shareDiagnostics)
    }

    fun screen(name: String) {
        event(FirebaseAnalytics.Event.SCREEN_VIEW, FirebaseAnalytics.Param.SCREEN_NAME to name, FirebaseAnalytics.Param.SCREEN_CLASS to "Compose")
        runCatching { FirebaseCrashlytics.getInstance().setCustomKey("screen", name) }
    }

    fun event(name: String, vararg params: Pair<String, Any?>) {
        val a = analytics ?: return
        val b = Bundle()
        params.forEach { (k, v) ->
            when (v) {
                null -> {}
                is Int -> b.putLong(k, v.toLong())
                is Long -> b.putLong(k, v)
                is Double -> b.putDouble(k, v)
                is Boolean -> b.putString(k, v.toString())
                else -> b.putString(k, v.toString().take(100))
            }
        }
        a.logEvent(name, b)
        if (debuggable) Log.d(TAG, "event $name $b")
    }

    /** Non-fatal for Crashlytics (e.g. a failed backup restore). */
    fun record(t: Throwable) {
        runCatching { FirebaseCrashlytics.getInstance().recordException(t) }
    }
}
