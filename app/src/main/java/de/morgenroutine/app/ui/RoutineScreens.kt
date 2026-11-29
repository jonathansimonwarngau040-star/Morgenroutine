package de.morgenroutine.app.ui

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import de.morgenroutine.app.R
import de.morgenroutine.app.alarm.RoutineController
import de.morgenroutine.app.data.RoutineState
import de.morgenroutine.app.data.Settings
import de.morgenroutine.app.data.Store

@Composable
private fun KeepScreenOn() {
    val view = LocalView.current
    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }
}

/** Klingelnder Wecker – ruhiger Sonnenaufgangs-Verlauf, große Knöpfe. */
@Composable
fun RingingScreen(which: Int, onDismiss: () -> Unit, onSkipYoga: () -> Unit) {
    KeepScreenOn()
    val now = rememberNow()
    val pulse = rememberInfiniteTransition(label = "pulse")
    val scale by pulse.animateFloat(
        0.92f, 1.04f,
        infiniteRepeatable(tween(2600, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "scale",
    )
    Box(
        Modifier
            .fillMaxSize()
            .background(DawnGradient)
            .safeDrawingPadding()
            .padding(28.dp)
    ) {
        Column(
            Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Spacer(Modifier.height(48.dp))
                Text(formatTime(now), color = Morgen.Cream, fontSize = 76.sp, fontWeight = FontWeight.Light)
                Text(
                    if (which == 1) "Guten Morgen" else "Die Ruhephase ist vorbei",
                    color = Morgen.Cream.copy(alpha = 0.85f),
                    style = MaterialTheme.typography.headlineSmall,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    if (which == 1) "Langsam aufstehen, gleich kommt der Sonnengruß."
                    else "Schön gemacht. Deine Morgenroutine ist geschafft.",
                    color = Morgen.Cream.copy(alpha = 0.7f),
                    textAlign = TextAlign.Center,
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Button(
                    onClick = onDismiss,
                    modifier = Modifier.size(180.dp).scale(scale),
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = Morgen.Cream.copy(alpha = 0.92f), contentColor = Morgen.Dusk),
                ) {
                    Text(
                        if (which == 1) "Aufstehen" else "Routine\nbeenden",
                        style = MaterialTheme.typography.titleLarge,
                        textAlign = TextAlign.Center,
                    )
                }
                if (which == 1) {
                    TextButton(onClick = onSkipYoga) {
                        Text("Yoga überspringen, direkt ausruhen", color = Morgen.Cream)
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

private val ytPatterns = listOf(
    Regex("youtu\\.be/([A-Za-z0-9_-]{11})"),
    Regex("[?&]v=([A-Za-z0-9_-]{11})"),
    Regex("/(?:embed|shorts|live)/([A-Za-z0-9_-]{11})"),
)

fun youtubeId(url: String): String? {
    for (p in ytPatterns) p.find(url)?.let { return it.groupValues[1] }
    return null
}

private fun loadVideo(wv: WebView, url: String) {
    val id = youtubeId(url)
    if (id == null) {
        wv.loadUrl(url)
        return
    }
    val html = """
        <!DOCTYPE html><html><head>
        <meta name="viewport" content="width=device-width, initial-scale=1">
        <style>html,body{margin:0;padding:0;height:100%;background:#000}iframe{border:0;width:100%;height:100%}</style>
        </head><body>
        <iframe src="https://www.youtube-nocookie.com/embed/$id?autoplay=1&playsinline=1&rel=0"
          allow="autoplay; encrypted-media; picture-in-picture; fullscreen"
          referrerpolicy="strict-origin-when-cross-origin" allowfullscreen></iframe>
        </body></html>
    """.trimIndent()
    wv.loadDataWithBaseURL("https://morgenroutine.app/", html, "text/html", "utf-8", null)
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun VideoPlayer(url: String, modifier: Modifier = Modifier) {
    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            WebView(ctx).apply {
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.mediaPlaybackRequiresUserGesture = false
                webChromeClient = WebChromeClient()
                webViewClient = WebViewClient()
                setBackgroundColor(android.graphics.Color.BLACK)
            }
        },
        update = { wv ->
            if (wv.tag != url) {
                wv.tag = url
                loadVideo(wv, url)
            }
        },
        onRelease = { it.destroy() },
    )
}

@Composable
fun YogaScreen(settings: Settings, routine: RoutineState) {
    KeepScreenOn()
    val ctx = LocalContext.current
    val now = rememberNow()
    val video = settings.selected
    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("Sonnengruß", style = MaterialTheme.typography.headlineMedium)
        Text(
            "Seit ${formatCountdown(now - routine.yogaStartedAt)} Min. · Wecker 2 um ${formatTime(routine.alarm2At)}",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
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
        if (video != null) {
            VideoPlayer(
                video.url,
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(20.dp)),
            )
            Text(video.title, style = MaterialTheme.typography.titleMedium)
            TextButton(onClick = {
                runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(video.url))) }
            }) { Text("Lieber in der YouTube-App öffnen") }
        } else {
            Text("Noch kein Video ausgewählt. Du kannst in den Einstellungen Videos hinzufügen.")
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

@Composable
fun RestScreen(routine: RoutineState, skippedByCall: Boolean) {
    val ctx = LocalContext.current
    val now = rememberNow()
    var confirmCancel by remember { mutableStateOf(false) }
    val breathe = rememberInfiniteTransition(label = "breathe")
    val scale by breathe.animateFloat(
        0.8f, 1f,
        infiniteRepeatable(tween(5000, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "breath",
    )
    val dark = MaterialTheme.colorScheme.background
    Column(
        Modifier
            .fillMaxSize()
            .background(dark)
            .safeDrawingPadding()
            .padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.height(32.dp))
            Text(
                if (skippedByCall) "Anruf erkannt" else "Ruhephase",
                style = MaterialTheme.typography.headlineMedium,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                if (skippedByCall) "Die Routine wurde übersprungen. Nur der letzte Wecker klingelt noch."
                else "Leg dich noch einmal hin und komm zur Ruhe. Du kannst das Handy einfach sperren.",
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Box(contentAlignment = Alignment.Center) {
            Box(
                Modifier
                    .size(240.dp)
                    .scale(scale)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f))
            )
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    formatCountdown(routine.alarm2At - now),
                    fontSize = 52.sp,
                    fontWeight = FontWeight.Light,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                Text("bis ${formatTime(routine.alarm2At)}", color = MaterialTheme.colorScheme.onPrimaryContainer)
            }
        }
        TextButton(onClick = { confirmCancel = true }) {
            Text("Routine abbrechen", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    if (confirmCancel) {
        AlertDialog(
            onDismissRequest = { confirmCancel = false },
            title = { Text("Routine abbrechen?") },
            text = { Text("Dann klingelt heute auch der zweite Wecker nicht.") },
            confirmButton = {
                TextButton(onClick = { confirmCancel = false; RoutineController.cancelRoutine(ctx) }) { Text("Abbrechen") }
            },
            dismissButton = { TextButton(onClick = { confirmCancel = false }) { Text("Weiter ausruhen") } },
        )
    }
}

@Composable
fun DoneScreen(onClose: () -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
            .padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Image(painterResource(R.drawable.unicorn), contentDescription = "Einhorn", Modifier.size(200.dp))
        Spacer(Modifier.height(24.dp))
        Text("Guten Morgen!", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(8.dp))
        Text(
            "Deine Morgenroutine ist geschafft. Hab einen schönen Tag.",
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(32.dp))
        Button(onClick = onClose) { Text("Fertig") }
    }
}

