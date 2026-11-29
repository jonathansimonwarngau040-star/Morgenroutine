package de.morgenroutine.app.alarm

import android.content.Context
import de.morgenroutine.app.call.CallChecker
import de.morgenroutine.app.data.Phase
import de.morgenroutine.app.data.RoutineState
import de.morgenroutine.app.data.Settings
import de.morgenroutine.app.data.Store

/**
 * Ablauf: Wecker 1 -> Yoga -> Ruhephase -> Wecker 2 -> fertig.
 * Wecker 2 wird schon beim Klingeln von Wecker 1 fest geplant
 * (Yoga-Dauer + Ruhezeit), egal ob Yoga gemacht oder übersprungen wird.
 */
object RoutineController {

    fun updateSettings(ctx: Context, transform: (Settings) -> Settings) {
        Store.updateSettings(transform)
        AlarmScheduler.scheduleAlarm1(ctx)
    }

    fun onAlarm1(ctx: Context, isTest: Boolean) {
        val s = Store.settings.value
        if (!isTest) AlarmScheduler.scheduleAlarm1(ctx) // nächster Tag
        if (Store.routine.value.phase.isActive) return // läuft schon

        val alarm2At = System.currentTimeMillis() + s.alarm2OffsetMinutes * 60_000L
        AlarmScheduler.scheduleAlarm2(ctx, alarm2At)

        if (CallChecker.shouldSkipRoutine(ctx, s)) {
            Store.updateRoutine { RoutineState(Phase.SKIPPED_BY_CALL, alarm2At, 0L) }
            Notifications.showSkipped(ctx, alarm2At)
        } else {
            Store.updateRoutine { RoutineState(Phase.ALARM1_RINGING, alarm2At, 0L) }
            AlarmService.start(ctx, 1)
        }
    }

    fun onAlarm2(ctx: Context) {
        Notifications.cancelStatus(ctx)
        Store.updateRoutine { it.copy(phase = Phase.ALARM2_RINGING) }
        AlarmService.start(ctx, 2)
    }

    fun dismissCurrent(ctx: Context) {
        when (Store.routine.value.phase) {
            Phase.ALARM1_RINGING -> startYoga(ctx)
            Phase.ALARM2_RINGING -> finish(ctx)
            else -> AlarmService.stop(ctx)
        }
    }

    fun startYoga(ctx: Context) {
        AlarmService.stop(ctx)
        Store.updateRoutine { it.copy(phase = Phase.YOGA, yogaStartedAt = System.currentTimeMillis()) }
    }

    /** Nach dem Yoga oder beim Überspringen: Ruhephase bis Wecker 2. */
    fun startRest(ctx: Context) {
        AlarmService.stop(ctx)
        Store.updateRoutine { it.copy(phase = Phase.REST) }
        Notifications.showRestStatus(ctx, Store.routine.value.alarm2At)
    }

    fun finish(ctx: Context) {
        AlarmService.stop(ctx)
        Notifications.cancelStatus(ctx)
        Store.updateRoutine { it.copy(phase = Phase.DONE) }
    }

    fun reset() {
        Store.updateRoutine { RoutineState() }
    }

    fun cancelRoutine(ctx: Context) {
        AlarmService.stop(ctx)
        AlarmScheduler.cancelAlarm2(ctx)
        Notifications.cancelStatus(ctx)
        Store.updateRoutine { RoutineState() }
    }

    /** Eingehender Anruf: Routine überspringen, nur Wecker 2 bleibt. */
    fun onIncomingCall(ctx: Context) {
        val r = Store.routine.value
        when (r.phase) {
            Phase.ALARM1_RINGING, Phase.YOGA, Phase.REST -> {
                AlarmService.stop(ctx)
                Store.updateRoutine { it.copy(phase = Phase.SKIPPED_BY_CALL) }
                Notifications.showSkipped(ctx, r.alarm2At)
            }
            else -> Unit
        }
    }

    fun onAlarmTimeout(ctx: Context, which: Int) {
        val phase = Store.routine.value.phase
        if (which == 1 && phase == Phase.ALARM1_RINGING) {
            // Nicht reagiert: direkt in die Ruhephase, Wecker 2 kommt trotzdem.
            Store.updateRoutine { it.copy(phase = Phase.REST) }
            Notifications.showRestStatus(ctx, Store.routine.value.alarm2At)
        } else if (which == 2 && phase == Phase.ALARM2_RINGING) {
            Store.updateRoutine { it.copy(phase = Phase.DONE) }
        }
    }

    /** Aufräumen nach Neustart oder wenn ein Zustand hängen geblieben ist. */
    fun sanitize(ctx: Context, afterReboot: Boolean = false) {
        val r = Store.routine.value
        if (!r.phase.isActive) return
        val now = System.currentTimeMillis()
        when {
            r.phase == Phase.ALARM2_RINGING && (afterReboot || now - r.alarm2At > 30 * 60_000L) ->
                Store.updateRoutine { RoutineState() }
            r.phase != Phase.ALARM2_RINGING && r.alarm2At > now -> {
                AlarmScheduler.scheduleAlarm2(ctx, r.alarm2At)
                if (afterReboot && r.phase == Phase.ALARM1_RINGING) {
                    Store.updateRoutine { it.copy(phase = Phase.REST) }
                }
            }
            r.phase != Phase.ALARM2_RINGING && r.alarm2At <= now - 60_000L ->
                Store.updateRoutine { RoutineState() }
        }
    }
}
