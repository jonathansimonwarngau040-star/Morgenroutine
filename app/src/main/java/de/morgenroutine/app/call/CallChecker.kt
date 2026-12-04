package de.morgenroutine.app.call

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CallLog
import android.telecom.TelecomManager
import de.morgenroutine.app.data.Settings
import de.morgenroutine.app.data.Store

object CallChecker {

    /**
     * Routine überspringen, wenn gerade telefoniert wird oder kurz vor
     * Wecker 1 ein Anruf angenommen wurde (Zeitfenster einstellbar).
     */
    fun shouldSkipRoutine(ctx: Context, s: Settings): Boolean {
        if (isInCall(ctx)) return true
        if (s.callWindowMinutes <= 0) return false
        val since = System.currentTimeMillis() - s.callWindowMinutes * 60_000L
        if (Store.lastAnsweredCall >= since) return true
        return answeredCallInLog(ctx, since)
    }

    private fun granted(ctx: Context, perm: String) =
        ctx.checkSelfPermission(perm) == PackageManager.PERMISSION_GRANTED

    private fun isInCall(ctx: Context): Boolean = try {
        granted(ctx, Manifest.permission.READ_PHONE_STATE) &&
            ctx.getSystemService(TelecomManager::class.java).isInCall
    } catch (e: SecurityException) {
        false
    }

    private fun answeredCallInLog(ctx: Context, since: Long): Boolean {
        if (!granted(ctx, Manifest.permission.READ_CALL_LOG)) return false
        return try {
            ctx.contentResolver.query(
                CallLog.Calls.CONTENT_URI,
                arrayOf(CallLog.Calls._ID),
                "${CallLog.Calls.TYPE} = ? AND ${CallLog.Calls.DATE} >= ?",
                arrayOf(CallLog.Calls.INCOMING_TYPE.toString(), since.toString()),
                null,
            )?.use { it.count > 0 } ?: false
        } catch (e: Exception) {
            false
        }
    }
}
