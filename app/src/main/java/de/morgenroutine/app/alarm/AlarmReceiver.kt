package de.morgenroutine.app.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import de.morgenroutine.app.data.Store

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        Store.init(context)
        when (intent.action) {
            AlarmScheduler.ACTION_ALARM1 ->
                RoutineController.onAlarm1(context, intent.getBooleanExtra(AlarmScheduler.EXTRA_TEST, false))
            AlarmScheduler.ACTION_ALARM2 -> RoutineController.onAlarm2(context)
            AlarmScheduler.ACTION_DISMISS -> RoutineController.dismissCurrent(context)
        }
    }
}
