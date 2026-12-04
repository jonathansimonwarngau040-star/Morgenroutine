package de.morgenroutine.app.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import de.morgenroutine.app.data.Store

/** Nach Neustart, Update oder Zeitänderung die Wecker neu planen. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        Store.init(context)
        AlarmScheduler.scheduleAlarm1(context)
        RoutineController.sanitize(context, afterReboot = intent.action == Intent.ACTION_BOOT_COMPLETED)
    }
}
