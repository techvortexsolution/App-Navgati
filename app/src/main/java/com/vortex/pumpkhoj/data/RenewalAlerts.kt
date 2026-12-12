package com.vortex.pumpkhoj.data

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.vortex.pumpkhoj.MainActivity
import com.vortex.pumpkhoj.R
import java.util.concurrent.TimeUnit

/** Fully on-device renewal alerts: a periodic WorkManager check, no server involved. */
object RenewalAlerts {
    const val CHANNEL = "renewals"
    private const val WORK = "renewal-check"

    fun schedule(ctx: Context) {
        val req = PeriodicWorkRequestBuilder<RenewalWorker>(12, TimeUnit.HOURS).build()
        WorkManager.getInstance(ctx).enqueueUniquePeriodicWork(WORK, ExistingPeriodicWorkPolicy.KEEP, req)
    }

    fun canNotify(ctx: Context): Boolean =
        Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    private fun ensureChannel(ctx: Context) {
        if (Build.VERSION.SDK_INT >= 26) {
            val nm = ctx.getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL, ctx.getString(R.string.channel_renewals), NotificationManager.IMPORTANCE_DEFAULT)
                    .apply { description = ctx.getString(R.string.channel_renewals_desc) },
            )
        }
    }

    /** Posts at most one alert per reminder per stage (7 days, 1 day, due, overdue). */
    fun check(ctx: Context) {
        AppStore.init(ctx)
        if (!AppStore.settings.renewalAlerts || !canNotify(ctx)) return
        ensureChannel(ctx)
        AppStore.reminders.forEach { r ->
            val d = daysUntil(r.due)
            val stage = when {
                d < 0 -> "overdue"
                d == 0L -> "due"
                d == 1L -> "1d"
                d in 2..7 -> "7d"
                else -> return@forEach
            }
            val key = "${r.id}_${r.due}_$stage"
            if (AppStore.alertShown(key)) return@forEach
            val vehicle = AppStore.vehicle(r.vehicleId)?.name
            val text = when (stage) {
                "overdue" -> "Overdue by ${-d} day${if (d < -1) "s" else ""}. Renew as soon as possible."
                "due" -> "Due today."
                "1d" -> "Due tomorrow, ${fmtDate(r.due)}."
                else -> "Due in $d days, on ${fmtDate(r.due)}."
            } + (vehicle?.let { " · $it" } ?: "")
            val open = Intent(ctx, MainActivity::class.java)
                .putExtra(LaunchKeys.TAB, 3).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            val pi = PendingIntent.getActivity(
                ctx, r.id.hashCode(), open, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            val n = NotificationCompat.Builder(ctx, CHANNEL)
                .setSmallIcon(R.drawable.ic_stat_pumpkhoj)
                .setColor(0xFF00A884.toInt())
                .setContentTitle(r.title)
                .setContentText(text)
                .setStyle(NotificationCompat.BigTextStyle().bigText(text + if (r.note.isNotBlank()) "\n${r.note}" else ""))
                .setContentIntent(pi)
                .setAutoCancel(true)
                .setCategory(NotificationCompat.CATEGORY_REMINDER)
                .build()
            runCatching { NotificationManagerCompat.from(ctx).notify(r.id.hashCode(), n) }
                .onSuccess { AppStore.markAlertShown(key) }
        }
    }
}

class RenewalWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        RenewalAlerts.check(applicationContext)
        return Result.success()
    }
}

/** Intent extras understood by MainActivity (shortcuts, notifications). */
object LaunchKeys {
    const val TAB = "nav_tab"
    const val SCREEN = "nav_screen"
    const val FUEL = "nav_fuel"
}
