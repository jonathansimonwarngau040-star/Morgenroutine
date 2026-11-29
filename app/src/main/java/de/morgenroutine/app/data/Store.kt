package de.morgenroutine.app.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject

/** Ein Sonnengruß-Video. [minutes] bestimmt, wann Wecker 2 klingelt. */
data class Video(val title: String, val url: String, val minutes: Int)

enum class Phase {
    IDLE, ALARM1_RINGING, YOGA, REST, SKIPPED_BY_CALL, ALARM2_RINGING, DONE;

    val isActive: Boolean get() = this != IDLE && this != DONE
}

val DEFAULT_VIDEOS = listOf(
    Video("Sonnengruß Schritt für Schritt (Ergotopia, Anfänger)", "https://www.youtube.com/watch?v=quzynd7X1AY", 10),
    Video("Sonnengruß A langsam und exakt", "https://www.youtube.com/watch?v=0Nr0g_mnOzI", 12),
    Video("15 Min. Sonnengruß B, 3 Runden", "https://www.youtube.com/watch?v=Og9HEE4BrAA", 15),
    Video("Sun Salutations Every Morning (8 Min., Englisch)", "https://www.youtube.com/watch?v=zU0anGxQvUc", 8),
    Video("Yoga With Adriene: 10 Min. Sun Salutation (Englisch)", "https://www.youtube.com/watch?v=8AakYeM23sI", 10),
    Video("Brett Larkin: Surya Namaskar A & B (Englisch)", "https://www.youtube.com/watch?v=OCAnb1RkXvE", 15),
)

data class Settings(
    val enabled: Boolean = false,
    val hour: Int = 6,
    val minute: Int = 30,
    val restMinutes: Int = 20,
    val ringtone1: String? = null,
    val ringtone2: String? = null,
    val videos: List<Video> = DEFAULT_VIDEOS,
    val selectedVideo: Int = 0,
    /** Ein angenommener Anruf so viele Minuten vor Wecker 1 überspringt die Routine auch. */
    val callWindowMinutes: Int = 30,
) {
    val selected: Video? get() = videos.getOrNull(selectedVideo) ?: videos.firstOrNull()
    val yogaMinutes: Int get() = selected?.minutes ?: 10
    /** Wecker 2 hängt fest an Wecker 1: Yoga-Dauer + Ruhezeit. */
    val alarm2OffsetMinutes: Int get() = yogaMinutes + restMinutes
}

data class RoutineState(
    val phase: Phase = Phase.IDLE,
    val alarm2At: Long = 0L,
    val yogaStartedAt: Long = 0L,
)

object Store {
    private lateinit var prefs: SharedPreferences

    private val _settings = MutableStateFlow(Settings())
    val settings: StateFlow<Settings> = _settings

    private val _routine = MutableStateFlow(RoutineState())
    val routine: StateFlow<RoutineState> = _routine

    fun init(context: Context) {
        if (::prefs.isInitialized) return
        prefs = context.applicationContext.getSharedPreferences("morgenroutine", Context.MODE_PRIVATE)
        _settings.value = loadSettings()
        _routine.value = loadRoutine()
    }

    @Synchronized
    fun updateSettings(transform: (Settings) -> Settings) {
        val s = transform(_settings.value)
        _settings.value = s
        saveSettings(s)
    }

    @Synchronized
    fun updateRoutine(transform: (RoutineState) -> RoutineState) {
        val r = transform(_routine.value)
        _routine.value = r
        prefs.edit()
            .putString("phase", r.phase.name)
            .putLong("alarm2At", r.alarm2At)
            .putLong("yogaStartedAt", r.yogaStartedAt)
            .commit()
    }

    var lastCallState: String?
        get() = prefs.getString("lastCallState", null)
        set(value) { prefs.edit().putString("lastCallState", value).commit() }

    var lastAnsweredCall: Long
        get() = prefs.getLong("lastAnsweredCall", 0L)
        set(value) { prefs.edit().putLong("lastAnsweredCall", value).commit() }

    private fun loadSettings(): Settings {
        val d = Settings()
        val videos = prefs.getString("videos", null)?.let { parseVideos(it) } ?: d.videos
        return Settings(
            enabled = prefs.getBoolean("enabled", d.enabled),
            hour = prefs.getInt("hour", d.hour),
            minute = prefs.getInt("minute", d.minute),
            restMinutes = prefs.getInt("restMinutes", d.restMinutes),
            ringtone1 = prefs.getString("ringtone1", null),
            ringtone2 = prefs.getString("ringtone2", null),
            videos = videos,
            selectedVideo = prefs.getInt("selectedVideo", 0),
            callWindowMinutes = prefs.getInt("callWindowMinutes", d.callWindowMinutes),
        )
    }

    private fun saveSettings(s: Settings) {
        val arr = JSONArray()
        s.videos.forEach {
            arr.put(JSONObject().put("title", it.title).put("url", it.url).put("minutes", it.minutes))
        }
        prefs.edit()
            .putBoolean("enabled", s.enabled)
            .putInt("hour", s.hour)
            .putInt("minute", s.minute)
            .putInt("restMinutes", s.restMinutes)
            .putString("ringtone1", s.ringtone1)
            .putString("ringtone2", s.ringtone2)
            .putString("videos", arr.toString())
            .putInt("selectedVideo", s.selectedVideo)
            .putInt("callWindowMinutes", s.callWindowMinutes)
            .apply()
    }

    private fun parseVideos(json: String): List<Video>? = try {
        val arr = JSONArray(json)
        (0 until arr.length()).map {
            val o = arr.getJSONObject(it)
            Video(o.getString("title"), o.getString("url"), o.optInt("minutes", 10))
        }
    } catch (e: Exception) {
        null
    }

    private fun loadRoutine(): RoutineState = RoutineState(
        phase = runCatching { Phase.valueOf(prefs.getString("phase", "IDLE")!!) }.getOrDefault(Phase.IDLE),
        alarm2At = prefs.getLong("alarm2At", 0L),
        yogaStartedAt = prefs.getLong("yogaStartedAt", 0L),
    )
}
