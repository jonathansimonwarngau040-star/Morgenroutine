package de.morgenroutine.app.alarm

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Log
import de.morgenroutine.app.data.Store

/** Spielt den Weckton (sanft lauter werdend) und vibriert, bis abgestellt wird. */
class AlarmService : Service() {

    companion object {
        private const val EXTRA_WHICH = "which"
        private const val TIMEOUT_MS = 10 * 60_000L

        fun start(ctx: Context, which: Int) {
            ctx.startForegroundService(Intent(ctx, AlarmService::class.java).putExtra(EXTRA_WHICH, which))
        }

        fun stop(ctx: Context) {
            ctx.stopService(Intent(ctx, AlarmService::class.java))
        }
    }

    private var player: MediaPlayer? = null
    private var vibrator: Vibrator? = null
    private val handler = Handler(Looper.getMainLooper())
    private var which = 1
    private var volume = 0f

    private val fadeIn = object : Runnable {
        override fun run() {
            val p = player ?: return
            volume = (volume + 0.04f).coerceAtMost(1f)
            p.setVolume(volume, volume)
            if (volume < 1f) handler.postDelayed(this, 1500)
        }
    }

    private val timeout = Runnable {
        RoutineController.onAlarmTimeout(this, which)
        stopSelf()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        Store.init(this)
        which = intent?.getIntExtra(EXTRA_WHICH, 1) ?: 1
        val n = Notifications.alarmNotification(this, which)
        try {
            if (Build.VERSION.SDK_INT >= 34) {
                startForeground(Notifications.ID_ALARM, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SYSTEM_EXEMPTED)
            } else {
                startForeground(Notifications.ID_ALARM, n)
            }
        } catch (e: Exception) {
            Log.w("AlarmService", "systemExempted nicht erlaubt, versuche mediaPlayback", e)
            try {
                startForeground(Notifications.ID_ALARM, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
            } catch (e2: Exception) {
                Log.e("AlarmService", "Vordergrunddienst konnte nicht starten", e2)
            }
        }
        releaseAll()
        startSound()
        startVibration()
        handler.removeCallbacks(timeout)
        handler.postDelayed(timeout, TIMEOUT_MS)
        return START_NOT_STICKY
    }

    private fun startSound() {
        val s = Store.settings.value
        val custom = (if (which == 1) s.ringtone1 else s.ringtone2)?.let { Uri.parse(it) }
        val candidates = listOfNotNull(
            custom,
            RingtoneManager.getActualDefaultRingtoneUri(this, RingtoneManager.TYPE_ALARM),
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM),
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE),
        )
        for (uri in candidates) {
            try {
                val mp = MediaPlayer()
                mp.setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                mp.setWakeMode(this, PowerManager.PARTIAL_WAKE_LOCK)
                mp.setDataSource(this, uri)
                mp.isLooping = true
                mp.prepare()
                volume = 0.08f
                mp.setVolume(volume, volume)
                mp.start()
                player = mp
                handler.postDelayed(fadeIn, 1500)
                return
            } catch (e: Exception) {
                Log.w("AlarmService", "Ton $uri nicht abspielbar", e)
            }
        }
    }

    private fun startVibration() {
        val v = getSystemService(VibratorManager::class.java)?.defaultVibrator ?: return
        vibrator = v
        val effect = VibrationEffect.createWaveform(longArrayOf(0, 500, 1500), 0)
        if (Build.VERSION.SDK_INT >= 33) {
            v.vibrate(effect, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_ALARM))
        } else {
            @Suppress("DEPRECATION")
            v.vibrate(
                effect,
                AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build(),
            )
        }
    }

    private fun releaseAll() {
        handler.removeCallbacks(fadeIn)
        player?.let {
            try { it.stop() } catch (_: Exception) {}
            it.release()
        }
        player = null
        vibrator?.cancel()
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        releaseAll()
        super.onDestroy()
    }
}
