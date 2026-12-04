package de.morgenroutine.app.alarm

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import de.morgenroutine.app.AlarmActivity
import de.morgenroutine.app.MainActivity
import de.morgenroutine.app.R
import de.morgenroutine.app.ui.formatTime

object Notifications {
    const val CH_ALARM = "alarm"
    const val CH_ROUTINE = "routine"
    const val ID_ALARM = 1
    const val ID_STATUS = 2

    fun createChannels(ctx: Context) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        val alarm = NotificationChannel(CH_ALARM, "Wecker", NotificationManager.IMPORTANCE_HIGH).apply {
            description = "Klingelnde Wecker der Morgenroutine"
            setSound(null, null) // Ton spielt der AlarmService selbst
            enableVibration(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        val routine = NotificationChannel(CH_ROUTINE, "Routine", NotificationManager.IMPORTANCE_LOW).apply {
            description = "Ruhephase und Hinweise"
        }
        nm.createNotificationChannels(listOf(alarm, routine))
    }

    fun alarmNotification(ctx: Context, which: Int): Notification {
        val full = PendingIntent.getActivity(
            ctx, 20 + which,
            Intent(ctx, AlarmActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_USER_ACTION),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val dismiss = PendingIntent.getBroadcast(
            ctx, 30 + which,
            Intent(ctx, AlarmReceiver::class.java).setAction(AlarmScheduler.ACTION_DISMISS),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(ctx, CH_ALARM)
            .setSmallIcon(R.drawable.ic_stat_sun)
            .setContentTitle(if (which == 1) "Guten Morgen" else "Die Ruhephase ist vorbei")
            .setContentText(if (which == 1) "Zeit für den Sonnengruß" else "Deine Morgenroutine ist geschafft")
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setFullScreenIntent(full, true)
            .setContentIntent(full)
            .addAction(0, if (which == 1) "Aufstehen" else "Routine beenden", dismiss)
            .build()
    }

    private fun openApp(ctx: Context) = PendingIntent.getActivity(
        ctx, 40, Intent(ctx, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
    )

    fun showRestStatus(ctx: Context, alarm2At: Long) {
        val n = NotificationCompat.Builder(ctx, CH_ROUTINE)
            .setSmallIcon(R.drawable.ic_stat_sun)
            .setContentTitle("Ruhephase")
            .setContentText("Wecker 2 klingelt um ${formatTime(alarm2At)}")
            .setWhen(alarm2At)
            .setShowWhen(true)
            .setUsesChronometer(true)
            .setChronometerCountDown(true)
            .setOngoing(true)
            .setSilent(true)
            .setContentIntent(openApp(ctx))
            .build()
        notify(ctx, ID_STATUS, n)
    }

    fun showSkipped(ctx: Context, alarm2At: Long) {
        val n = NotificationCompat.Builder(ctx, CH_ROUTINE)
            .setSmallIcon(R.drawable.ic_stat_sun)
            .setContentTitle("Anruf erkannt – Routine übersprungen")
            .setContentText("Nur der letzte Wecker klingelt um ${formatTime(alarm2At)}")
            .setSilent(true)
            .setContentIntent(openApp(ctx))
            .build()
        notify(ctx, ID_STATUS, n)
    }

    fun cancelStatus(ctx: Context) {
        ctx.getSystemService(NotificationManager::class.java).cancel(ID_STATUS)
    }

    private fun notify(ctx: Context, id: Int, n: Notification) {
        try {
            ctx.getSystemService(NotificationManager::class.java).notify(id, n)
        } catch (e: SecurityException) {
            // Benachrichtigungen nicht erlaubt
        }
    }

    fun canUseFullScreen(ctx: Context): Boolean {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        return if (android.os.Build.VERSION.SDK_INT >= 34) nm.canUseFullScreenIntent() else true
    }
}
