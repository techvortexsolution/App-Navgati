package com.vortex.pumpkhoj.data

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import java.util.Calendar

/**
 * Local "tip of the day" notifications at 9:30 am and 6:30 pm, with a different message for each
 * day of the week (14 messages, repeating weekly). Fully on-device: AlarmManager + a receiver.
 *
 * Only the NEXT slot is ever scheduled; when it fires, the receiver posts that slot's tip and
 * schedules the following one. App start, boot, time/zone changes and app updates re-schedule.
 *
 * Timing: `setWindow` with a 10-minute window (the minimum Android 12+ allows), so a tip arrives
 * between 9:30–9:40 / 18:30–18:40. Exact alarms would need SCHEDULE_EXACT_ALARM, which users must
 * grant by hand on Android 13+ and Play restricts, so it is deliberately not used. In deep Doze
 * (phone idle and unplugged for hours) Android may hold it until the next maintenance window.
 */
object DailyTips {
    private const val TAG = "PumpKhoj"
    private const val REQ = 930
    private const val WINDOW_MS = 10 * 60_000L
    /** Post a late tip only if it is at most this late (e.g. phone was off at 9:30). */
    private const val MAX_LATE_MS = 2 * 60 * 60_000L
    const val EXTRA_SLOT_TIME = "slot_time"
    val SLOTS = listOf(9 to 30, 18 to 30)

    data class Tip(val title: String, val text: String, val target: Map<String, String>)

    private fun tab(i: Int) = mapOf(LaunchKeys.TAB to i.toString())
    private fun screen(s: String) = mapOf(LaunchKeys.SCREEN to s)

    /** [Calendar.DAY_OF_WEEK] (1 = Sunday) → (morning, evening). */
    private val tips: Map<Int, Pair<Tip, Tip>> = mapOf(
        Calendar.SUNDAY to (Tip("Sunday drive?", "Check the nearest CNG and petrol pumps before you head out.", tab(0))
            to Tip("Your week in fuel", "See what you spent on fuel this week and your average mileage.", tab(1))),
        Calendar.MONDAY to (Tip("Fresh week, full tank", "Find the closest pump on your way in one tap.", tab(0))
            to Tip("Filled up today?", "Log it in 10 seconds to keep your mileage accurate.", screen("addlog"))),
        Calendar.TUESDAY to (Tip("Check your tyre pressure", "Under-inflated tyres quietly eat fuel. Check them at your next fill-up.", screen("tool:TIPS"))
            to Tip("CNG or petrol?", "See how much a CNG kit could save you every month.", screen("tool:CNG"))),
        Calendar.WEDNESDAY to (Tip("Skip the CNG queue", "Leave a quick note after a visit and see the best time to go next time.", tab(0))
            to Tip("Planning a trip?", "Estimate the fuel cost and split it with friends in the Trip planner.", screen("tool:TRIP"))),
        Calendar.THURSDAY to (Tip("Drive smooth, save fuel", "Gentle starts and a steady speed are the easiest way to better mileage.", screen("tool:TIPS"))
            to Tip("Renewals coming up?", "Keep PUC, insurance and service dates in one place and get reminded on time.", tab(3))),
        Calendar.FRIDAY to (Tip("Weekend plans?", "See how far your tank can take you with Range & refuel.", screen("tool:RANGE"))
            to Tip("Filled up this week?", "Add your fill-ups to see your real cost per km.", screen("addlog"))),
        Calendar.SATURDAY to (Tip("EV chargers nearby", "Find charging points around you and compare the cost with petrol.", tab(0) + (LaunchKeys.FUEL to "EV"))
            to Tip("Your weekly summary", "Your spend, mileage and fuel mix are ready in Logs.", tab(1))),
    )

    fun tipFor(slotTime: Long): Pair<Tip, Boolean> {
        val c = Calendar.getInstance().apply { timeInMillis = slotTime }
        val morning = c.get(Calendar.HOUR_OF_DAY) < 12
        val pair = tips.getValue(c.get(Calendar.DAY_OF_WEEK))
        return (if (morning) pair.first else pair.second) to morning
    }

    /** Next 9:30 / 18:30 strictly after [now]. */
    fun nextSlot(now: Long = System.currentTimeMillis()): Long {
        val c = Calendar.getInstance()
        for (day in 0..1) for ((h, m) in SLOTS) {
            c.timeInMillis = now
            c.add(Calendar.DAY_OF_YEAR, day)
            c.set(Calendar.HOUR_OF_DAY, h); c.set(Calendar.MINUTE, m); c.set(Calendar.SECOND, 0); c.set(Calendar.MILLISECOND, 0)
            if (c.timeInMillis > now + 1_000) return c.timeInMillis
        }
        error("unreachable")
    }

    private fun pending(ctx: Context, slotTime: Long, flags: Int = PendingIntent.FLAG_UPDATE_CURRENT): PendingIntent? =
        PendingIntent.getBroadcast(
            ctx, REQ,
            Intent(ctx, TipReceiver::class.java).putExtra(EXTRA_SLOT_TIME, slotTime),
            flags or PendingIntent.FLAG_IMMUTABLE,
        )

    /** (Re)schedules the next tip, or cancels it when tips are turned off. */
    fun schedule(ctx: Context) {
        AppStore.init(ctx)
        val am = ctx.getSystemService(AlarmManager::class.java) ?: return
        if (!AppStore.settings.dailyTips) {
            pending(ctx, 0, PendingIntent.FLAG_NO_CREATE)?.let { am.cancel(it) }
            return
        }
        val t = nextSlot()
        am.setWindow(AlarmManager.RTC_WAKEUP, t, WINDOW_MS, pending(ctx, t)!!)
        Log.d(TAG, "Daily tip scheduled for ${java.util.Date(t)}")
    }

    /** Debug QA: fire the real alarm path in [seconds] (the tip shown is the one for that time of day). */
    fun scheduleTest(ctx: Context, seconds: Int) {
        val am = ctx.getSystemService(AlarmManager::class.java) ?: return
        val t = System.currentTimeMillis() + seconds * 1000L
        am.setWindow(AlarmManager.RTC_WAKEUP, t, WINDOW_MS, pending(ctx, t)!!)
        Log.d(TAG, "Test tip alarm in ${seconds}s (window 10 min)")
    }

    fun post(ctx: Context, slotTime: Long) {
        val (tip, morning) = tipFor(slotTime)
        val day = Calendar.getInstance().apply { timeInMillis = slotTime }.get(Calendar.DAY_OF_WEEK)
        val source = "tip_${day}_${if (morning) "am" else "pm"}"
        Notifications.post(ctx, 9_000 + (if (morning) 1 else 2), Notifications.TIPS, tip.title, tip.text, tip.target + ("source" to source))
        Telemetry.event("tip_posted", "slot" to source)
    }

    fun onAlarm(ctx: Context, slotTime: Long) {
        AppStore.init(ctx)
        Telemetry.init(ctx)
        val late = System.currentTimeMillis() - slotTime
        if (AppStore.settings.dailyTips && late <= MAX_LATE_MS) post(ctx, slotTime)
        else Log.d(TAG, "Daily tip skipped (enabled=${AppStore.settings.dailyTips}, late=${late / 60_000} min)")
        schedule(ctx)
    }
}

/** Alarm target (explicit, not exported). */
class TipReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        DailyTips.onAlarm(ctx, intent.getLongExtra(DailyTips.EXTRA_SLOT_TIME, System.currentTimeMillis()))
    }
}

/** Re-schedules local alarms after reboot, clock/time-zone changes and app updates. */
class RescheduleReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        DailyTips.schedule(ctx)
        RenewalAlerts.schedule(ctx)
    }
}
