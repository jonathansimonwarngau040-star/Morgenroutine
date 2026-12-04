package de.morgenroutine.app.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import de.morgenroutine.app.R
import de.morgenroutine.app.alarm.RoutineController
import de.morgenroutine.app.data.RoutineState
import de.morgenroutine.app.data.Settings
import de.morgenroutine.app.data.Store
import de.morgenroutine.app.data.Video

private val ytPatterns = listOf(
    Regex("youtu\\.be/([A-Za-z0-9_-]{11})"),
    Regex("[?&]v=([A-Za-z0-9_-]{11})"),
    Regex("/(?:embed|shorts|live)/([A-Za-z0-9_-]{11})"),
)

fun youtubeId(url: String): String? {
    for (p in ytPatterns) p.find(url)?.let { return it.groupValues[1] }
    return null
}

/**
 * Spielt das Video in der YouTube-App im Vollbild ab. Das eingebettete
 * Abspielen in der App blieb auf dem Pixel schwarz (YouTube blockiert
 * eingebettete Player in Apps zunehmend), die YouTube-App klappt immer.
 */
fun playVideo(ctx: Context, video: Video) {
    val id = youtubeId(video.url)
    val web = Intent(Intent.ACTION_VIEW, Uri.parse(video.url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    if (id == null) {
        runCatching { ctx.startActivity(web) }
        return
    }
    val app = Intent(Intent.ACTION_VIEW, Uri.parse("vnd.youtube:$id"))
        .setPackage("com.google.android.youtube")
        .putExtra("force_fullscreen", true)
        .putExtra("finish_on_ended", true)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    try {
        ctx.startActivity(app)
    } catch (e: ActivityNotFoundException) {
        runCatching { ctx.startActivity(web) }
    }
}

@Composable
fun YogaScreen(settings: Settings, routine: RoutineState) {
    val ctx = LocalContext.current
    val now = rememberNow()
    val video = settings.selected

    // Beim Start der Yoga-Phase das Video einmal automatisch öffnen.
    var autoStarted by rememberSaveable(routine.yogaStartedAt) { mutableStateOfFalse() }
    LaunchedEffect(routine.yogaStartedAt) {
        if (!autoStarted && video != null) {
            autoStarted = true
            playVideo(ctx, video)
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Spacer(Modifier.height(8.dp))
        Image(painterResource(R.drawable.unicorn), contentDescription = null, Modifier.size(140.dp))
        Text("Sonnengruß", style = MaterialTheme.typography.headlineMedium)
        Text(
            "Yoga seit ${formatCountdown(now - routine.yogaStartedAt)} Min. · Wecker 2 um ${formatTime(routine.alarm2At)}",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        if (video != null) {
            Text(video.title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
            FilledTonalButton(
                onClick = { playVideo(ctx, video) },
                modifier = Modifier.fillMaxWidth().height(64.dp),
            ) { Text("▶  Video im Vollbild abspielen") }
            Text(
                "Das Video läuft in der YouTube-App. Danach einfach zurück in die Morgenroutine wechseln.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        } else {
            Text("Noch kein Video ausgewählt. Du kannst in den Einstellungen Videos hinzufügen.")
        }
        if (settings.videos.size > 1) {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                settings.videos.forEachIndexed { i, v ->
                    FilterChip(
                        selected = v == video,
                        onClick = { Store.updateSettings { it.copy(selectedVideo = i) } },
                        label = { Text(v.title.take(28)) },
                    )
                }
            }
        }
        Spacer(Modifier.weight(1f))
        Button(
            onClick = { RoutineController.startRest(ctx) },
            modifier = Modifier.fillMaxWidth().height(56.dp),
        ) { Text("Fertig – jetzt ausruhen") }
        OutlinedButton(
            onClick = { RoutineController.startRest(ctx) },
            modifier = Modifier.fillMaxWidth().height(52.dp),
        ) { Text("Überspringen") }
    }
}

private fun mutableStateOfFalse() = androidx.compose.runtime.mutableStateOf(false)
