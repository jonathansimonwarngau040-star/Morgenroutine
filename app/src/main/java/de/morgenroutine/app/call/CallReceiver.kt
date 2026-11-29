package de.morgenroutine.app.call

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.telephony.TelephonyManager
import de.morgenroutine.app.alarm.RoutineController
import de.morgenroutine.app.data.Store

/** Reagiert auf eingehende Anrufe (braucht die Telefon-Berechtigung). */
class CallReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != TelephonyManager.ACTION_PHONE_STATE_CHANGED) return
        Store.init(context)
        val state = intent.getStringExtra(TelephonyManager.EXTRA_STATE) ?: return
        val previous = Store.lastCallState
        Store.lastCallState = state
        when (state) {
            TelephonyManager.EXTRA_STATE_RINGING -> RoutineController.onIncomingCall(context)
            TelephonyManager.EXTRA_STATE_OFFHOOK ->
                if (previous == TelephonyManager.EXTRA_STATE_RINGING) {
                    Store.lastAnsweredCall = System.currentTimeMillis()
                }
        }
    }
}
