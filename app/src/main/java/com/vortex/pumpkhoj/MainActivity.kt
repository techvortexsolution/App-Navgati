package com.vortex.pumpkhoj

import android.content.Intent
import android.content.pm.ApplicationInfo
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import android.os.Handler
import android.os.Looper
import com.vortex.pumpkhoj.data.AppStore
import com.vortex.pumpkhoj.data.DailyTips
import com.vortex.pumpkhoj.data.Notifications
import com.vortex.pumpkhoj.data.PushTopics
import com.vortex.pumpkhoj.data.Telemetry
import com.vortex.pumpkhoj.ui.AppUpdates
import com.vortex.pumpkhoj.data.FuelType
import com.vortex.pumpkhoj.data.LaunchKeys
import com.vortex.pumpkhoj.data.RenewalAlerts
import com.vortex.pumpkhoj.data.Settings
import com.vortex.pumpkhoj.data.ThemeMode
import com.vortex.pumpkhoj.ui.DebugLaunch
import com.vortex.pumpkhoj.ui.LaunchRequest
import com.vortex.pumpkhoj.ui.LaunchTarget
import com.vortex.pumpkhoj.ui.PumpKhojApp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        AppStore.init(this)
        Telemetry.init(this)
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) handle(intent)
        Notifications.ensureChannels(this)
        RenewalAlerts.schedule(this)
        DailyTips.schedule(this)   // self-heals the 9:30 / 18:30 alarm on every launch
        PushTopics.sync(this)
        enableEdgeToEdge()
        setContent { PumpKhojApp() }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    private fun handle(i: Intent?) {
        if (i == null) return
        if (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0) readDebugExtras(i)
        // nav_tab arrives as an Int (shortcuts, renewals) or a String (tips, FCM "custom data").
        @Suppress("DEPRECATION")
        val tab = (i.extras?.get(LaunchKeys.TAB) ?: i.extras?.get("d_tab"))?.toString()?.toIntOrNull()
        i.getStringExtra("source")?.let { Telemetry.event("notification_open", "source" to it) }
        val screen = LaunchTarget.screenFor(i.getStringExtra(LaunchKeys.SCREEN) ?: i.getStringExtra("d_screen"))
        val fuel = FuelType.of(i.getStringExtra(LaunchKeys.FUEL))
        val select = i.getStringExtra("d_screen") == "select"
        if (tab != null || screen != null || fuel != null || select) {
            LaunchTarget.pending = LaunchRequest(tab = tab ?: if (fuel != null) 0 else null, screen = screen, fuel = fuel, select = select)
        }
    }

    /** Debug builds only: `adb shell am start -n com.vortex.pumpkhoj/.MainActivity --ez d_skip_intro true ...` */
    private fun readDebugExtras(i: Intent) {
        if (i.getBooleanExtra("d_reset", false)) {
            AppStore.clearAllData(); AppStore.updateSettings { Settings() }; return
        }
        if (i.getBooleanExtra("d_skip_intro", false)) AppStore.updateSettings { it.copy(onboarded = true) }
        if (i.getBooleanExtra("d_demo", false)) DebugLaunch.seedDemo()
        i.getStringExtra("d_search")?.split(",")?.takeIf { it.size == 2 }?.let { DebugLaunch.searchAt = it[0].toDouble() to it[1].toDouble() }
        if (i.hasExtra("d_zoom")) DebugLaunch.zoom = i.getFloatExtra("d_zoom", 14f).toDouble()
        if (i.getBooleanExtra("d_notes", false)) DebugLaunch.seedNotes = true
        if (i.hasExtra("d_hour")) DebugLaunch.hour = i.getIntExtra("d_hour", 9)
        i.getStringExtra("d_mode")?.let { m -> AppStore.updateSettings { it.copy(mode = ThemeMode.of(m)) } }
        i.getStringExtra("d_palette")?.let { p -> AppStore.updateSettings { it.copy(paletteId = p) } }
        if (i.getBooleanExtra("d_update", false)) AppUpdates.fakeForQa = true
        if (i.hasExtra("d_tip_in")) DailyTips.scheduleTest(this, i.getIntExtra("d_tip_in", 60))
        i.getStringExtra("d_tip_now")?.let { slot -> // "am" | "pm": post today's tip for that slot now
            val c = java.util.Calendar.getInstance().apply { set(java.util.Calendar.HOUR_OF_DAY, if (slot == "am") 9 else 18); set(java.util.Calendar.MINUTE, 30) }
            DailyTips.post(this, c.timeInMillis)
        }
        if (i.getBooleanExtra("d_crash_off", false)) Telemetry.enableDebugCrashReports(false)
        if (i.getBooleanExtra("d_crash", false)) {
            Telemetry.enableDebugCrashReports()
            Handler(Looper.getMainLooper()).postDelayed({ throw RuntimeException("PumpKhoj test crash (debug QA)") }, 3000)
        }
    }
}
