package de.morgenroutine.app

import android.app.KeyguardManager
import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.morgenroutine.app.alarm.RoutineController
import de.morgenroutine.app.data.Phase
import de.morgenroutine.app.data.Store
import de.morgenroutine.app.ui.MorgenTheme
import de.morgenroutine.app.ui.RingingScreen

/** Vollbild-Wecker, erscheint auch auf dem Sperrbildschirm. */
class AlarmActivity : ComponentActivity() {

    private var handled = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setShowWhenLocked(true)
        setTurnScreenOn(true)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        enableEdgeToEdge()
        Store.init(this)
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() { /* Wecker nicht versehentlich wegwischen */ }
        })

        setContent {
            MorgenTheme {
                val routine by Store.routine.collectAsStateWithLifecycle()
                val phase = routine.phase
                val ringing = phase == Phase.ALARM1_RINGING || phase == Phase.ALARM2_RINGING
                LaunchedEffect(ringing) { if (!ringing && !handled) finish() }
                val which = if (phase == Phase.ALARM2_RINGING) 2 else 1
                RingingScreen(
                    which = which,
                    onDismiss = {
                        handled = true
                        if (which == 1) {
                            RoutineController.startYoga(this)
                            openMainUnlocked()
                        } else {
                            RoutineController.finish(this)
                            openMainUnlocked()
                        }
                    },
                    onSkipYoga = {
                        handled = true
                        RoutineController.startRest(this)
                        finish()
                    },
                )
            }
        }
    }

    private fun openMainUnlocked() {
        val go = {
            startActivity(
                Intent(this, MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            )
            finish()
        }
        val km = getSystemService(KeyguardManager::class.java)
        if (km.isKeyguardLocked) {
            km.requestDismissKeyguard(this, object : KeyguardManager.KeyguardDismissCallback() {
                override fun onDismissSucceeded() { go() }
                override fun onDismissCancelled() { go() }
                override fun onDismissError() { go() }
            })
        } else {
            go()
        }
    }
}
