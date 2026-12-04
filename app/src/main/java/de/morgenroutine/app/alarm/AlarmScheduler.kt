package de.morgenroutine.app.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import de.morgenroutine.app.MainActivity
import de.morgenroutine.app.data.Settings
import de.morgenroutine.app.data.Store
import java.time.ZonedDateTime

object AlarmScheduler {
    const val ACTION_ALARM1 = "de.morgenroutine.app.action.ALARM1"
    const val ACTION_ALARM2 = "de.morgenroutine.app.action.ALARM2"
    const val ACTION_DISMISS = "de.morgenroutine.app.action.DISMISS"
    const val EXTRA_TEST = "test"

    private const val RC_ALARM1 = 1
    private const val RC_ALARM2 = 2
    private const val RC_TEST = 3

    fun nextAlarm1(s: Settings, now: ZonedDateTime = ZonedDateTime.now()): ZonedDateTime {
        var t = now.withHour(s.hour).withMinute(s.minute).withSecond(0).withNano(0)
        if (!t.isAfter(now.plusSeconds(5))) t = t.plusDays(1)
        return t
    }

    private fun alarmManager(ctx: Context) = ctx.getSystemService(AlarmManager::class.java)

    private fun receiverIntent(ctx: Context, action: String, rc: Int, test: Boolean = false): PendingIntent =
        PendingIntent.getBroadcast(
            ctx, rc,
            Intent(ctx, AlarmReceiver::class.java).setAction(action).putExtra(EXTRA_TEST, test),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    private fun showIntent(ctx: Context): PendingIntent = PendingIntent.getActivity(
        ctx, 10, Intent(ctx, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
    )

    /** Plant den nächsten täglichen Wecker 1 (oder löscht ihn, wenn ausgeschaltet). */
    fun scheduleAlarm1(ctx: Context) {
        val s = Store.settings.value
        val pi = receiverIntent(ctx, ACTION_ALARM1, RC_ALARM1)
        if (!s.enabled) {
            alarmManager(ctx).cancel(pi)
            return
        }
        setExact(ctx, nextAlarm1(s).toInstant().toEpochMilli(), pi)
    }

    fun scheduleTest(ctx: Context, delayMs: Long = 10_000L) {
        setExact(ctx, System.currentTimeMillis() + delayMs, receiverIntent(ctx, ACTION_ALARM1, RC_TEST, test = true))
    }

    fun scheduleAlarm2(ctx: Context, at: Long) {
        setExact(ctx, at, receiverIntent(ctx, ACTION_ALARM2, RC_ALARM2))
    }

    fun cancelAlarm2(ctx: Context) {
        alarmManager(ctx).cancel(receiverIntent(ctx, ACTION_ALARM2, RC_ALARM2))
    }

    fun canScheduleExact(ctx: Context): Boolean = alarmManager(ctx).canScheduleExactAlarms()

    private fun setExact(ctx: Context, at: Long, pi: PendingIntent) {
        val am = alarmManager(ctx)
        try {
            if (am.canScheduleExactAlarms()) {
                // setAlarmClock: exakt, weckt aus dem Doze-Modus und zeigt das Wecker-Symbol.
                am.setAlarmClock(AlarmManager.AlarmClockInfo(at, showIntent(ctx)), pi)
            } else {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            }
        } catch (e: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        }
    }
}
