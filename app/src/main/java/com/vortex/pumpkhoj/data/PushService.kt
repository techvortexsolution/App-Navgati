package com.vortex.pumpkhoj.data

import android.content.Context
import android.content.pm.ApplicationInfo
import android.util.Log
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

/**
 * Firebase Cloud Messaging.
 *
 * Sending from the Firebase console (Messaging → New campaign → Notifications):
 *  - Target: topic **`all`** (every user with "News & updates" on), or one device's token for testing
 *    (debug builds log it: `adb logcat -s PumpKhoj | grep FCM`).
 *  - Optional "Custom data" keys open a place in the app when tapped:
 *    `nav_tab` = 0 Explore · 1 Logs · 2 Tools · 3 Garage · 4 Settings,
 *    `nav_screen` = addlog | search | theme | reminder | vehicle | licenses | tool:CNG (any ToolId),
 *    `nav_fuel` = CNG | PETROL | DIESEL | EV | LPG.
 *
 * App in background: Android shows the notification itself (channel "news", icon/colour from the
 * manifest) and passes the custom data as launch-intent extras. App in foreground:
 * [onMessageReceived] shows the same notification through [Notifications.post].
 */
class PushService : FirebaseMessagingService() {
    override fun onNewToken(token: String) {
        logToken(applicationContext, token)
        PushTopics.sync(applicationContext)
    }

    override fun onMessageReceived(message: RemoteMessage) {
        AppStore.init(applicationContext)
        val title = message.notification?.title ?: message.data["title"] ?: return
        val body = message.notification?.body ?: message.data["body"] ?: ""
        val target = message.data.filterKeys { it == LaunchKeys.TAB || it == LaunchKeys.SCREEN || it == LaunchKeys.FUEL } +
            ("source" to "push")
        Notifications.post(applicationContext, (message.messageId ?: title).hashCode(), Notifications.NEWS, title, body, target)
    }

    companion object {
        fun logToken(ctx: Context, token: String) {
            if (ctx.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0) Log.d("PumpKhoj", "FCM token: $token")
        }
    }
}

/** Topic subscription follows Settings → "News & updates". */
object PushTopics {
    const val ALL = "all"

    fun sync(ctx: Context) {
        AppStore.init(ctx)
        val fm = runCatching { FirebaseMessaging.getInstance() }.getOrNull() ?: return
        val task = if (AppStore.settings.pushNews) fm.subscribeToTopic(ALL) else fm.unsubscribeFromTopic(ALL)
        task.addOnCompleteListener { Log.d("PumpKhoj", "FCM topic '$ALL' ${if (AppStore.settings.pushNews) "subscribe" else "unsubscribe"}: ${it.isSuccessful}") }
        fm.token.addOnSuccessListener { PushService.logToken(ctx, it) }
    }
}
