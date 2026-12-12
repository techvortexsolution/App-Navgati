package com.vortex.pumpkhoj.data

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.vortex.pumpkhoj.MainActivity
import com.vortex.pumpkhoj.R

/** Notification channels and a shared builder for tips (DailyTips) and push messages (PushService). */
object Notifications {
    const val TIPS = "tips"
    const val NEWS = "news" // also the FCM default channel (AndroidManifest meta-data)

    /** Creates every channel; cheap and idempotent, called at app start. */
    fun ensureChannels(ctx: Context) {
        if (Build.VERSION.SDK_INT < 26) return
        val nm = ctx.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannels(
            listOf(
                NotificationChannel(RenewalAlerts.CHANNEL, ctx.getString(R.string.channel_renewals), NotificationManager.IMPORTANCE_DEFAULT)
                    .apply { description = ctx.getString(R.string.channel_renewals_desc) },
                NotificationChannel(TIPS, ctx.getString(R.string.channel_tips), NotificationManager.IMPORTANCE_DEFAULT)
                    .apply { description = ctx.getString(R.string.channel_tips_desc) },
                NotificationChannel(NEWS, ctx.getString(R.string.channel_news), NotificationManager.IMPORTANCE_DEFAULT)
                    .apply { description = ctx.getString(R.string.channel_news_desc) },
            ),
        )
    }

    /**
     * Posts a notification that opens the app at [target]: `nav_tab` (0–4), `nav_screen`
     * (e.g. "addlog", "tool:CNG", see LaunchTarget.screenFor) and/or `nav_fuel`, plus `source` for analytics.
     */
    fun post(ctx: Context, id: Int, channel: String, title: String, text: String, target: Map<String, String>) {
        if (!RenewalAlerts.canNotify(ctx)) return
        ensureChannels(ctx)
        val open = Intent(ctx, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        target.forEach { (k, v) -> open.putExtra(k, v) }
        val pi = PendingIntent.getActivity(ctx, id, open, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val n = NotificationCompat.Builder(ctx, channel)
            .setSmallIcon(R.drawable.ic_stat_pumpkhoj)
            .setColor(0xFF00A884.toInt())
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(pi)
            .setAutoCancel(true)
            .build()
        runCatching { NotificationManagerCompat.from(ctx).notify(id, n) }
    }
}
