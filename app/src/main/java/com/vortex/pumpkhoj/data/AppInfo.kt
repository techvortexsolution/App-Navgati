package com.vortex.pumpkhoj.data

import android.content.Context
import android.os.Build

/** App identity used in network requests and legal pages. */
object AppInfo {
    /** TODO before release: replace with the real support address (also shown in Settings and legal pages). */
    const val SUPPORT_EMAIL = "support@example.com"

    fun versionName(ctx: Context): String = runCatching {
        ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName
    }.getOrNull() ?: "1.0"

    /**
     * OpenStreetMap's tile and Overpass usage policies require a User-Agent that clearly identifies the app.
     * The contact address is added automatically once [SUPPORT_EMAIL] is a real address.
     */
    fun userAgent(ctx: Context): String {
        val contact = SUPPORT_EMAIL.takeUnless { it.endsWith("@example.com") }?.let { "; $it" } ?: ""
        return "PumpKhoj/${versionName(ctx)} (Android ${Build.VERSION.RELEASE}; ${ctx.packageName}$contact)"
    }
}
