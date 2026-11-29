package de.morgenroutine.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.morgenroutine.app.alarm.AlarmScheduler
import de.morgenroutine.app.alarm.RoutineController
import de.morgenroutine.app.data.Phase
import de.morgenroutine.app.data.Store
import de.morgenroutine.app.ui.DoneScreen
import de.morgenroutine.app.ui.HomeScreen
import de.morgenroutine.app.ui.MorgenTheme
import de.morgenroutine.app.ui.RestScreen
import de.morgenroutine.app.ui.RingingScreen
import de.morgenroutine.app.ui.YogaScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        Store.init(this)
        RoutineController.sanitize(this)
        AlarmScheduler.scheduleAlarm1(this)
        setContent { MorgenTheme { AppRoot() } }
    }
}

@Composable
private fun AppRoot() {
    val routine by Store.routine.collectAsStateWithLifecycle()
    val settings by Store.settings.collectAsStateWithLifecycle()
    val ctx = androidx.compose.ui.platform.LocalContext.current
    when (routine.phase) {
        Phase.ALARM1_RINGING -> RingingScreen(
            which = 1,
            onDismiss = { RoutineController.startYoga(ctx) },
            onSkipYoga = { RoutineController.startRest(ctx) },
        )
        Phase.ALARM2_RINGING -> RingingScreen(
            which = 2,
            onDismiss = { RoutineController.finish(ctx) },
            onSkipYoga = {},
        )
        Phase.YOGA -> YogaScreen(settings, routine)
        Phase.REST -> RestScreen(routine, skippedByCall = false)
        Phase.SKIPPED_BY_CALL -> RestScreen(routine, skippedByCall = true)
        Phase.DONE -> DoneScreen(onClose = { RoutineController.reset() })
        Phase.IDLE -> HomeScreen(settings)
    }
}
