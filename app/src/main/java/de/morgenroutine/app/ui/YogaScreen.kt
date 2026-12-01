package de.morgenroutine.app.ui

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.content.pm.ActivityInfo
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import de.morgenroutine.app.alarm.RoutineController
import de.morgenroutine.app.data.RoutineState
import de.morgenroutine.app.data.Settings
import kotlinx.coroutines.delay

/**
 * YouTube verlangt seit 2025 von WebView-Apps eine echte https-Herkunft
 * (sonst Fehler 152/153 und schwarzes Bild). Deshalb wird der Player über
 * die offizielle IFrame-API mit dieser Herkunft geladen.
 */
private const val APP_ORIGIN = "https://de.morgenroutine.app"

private val ytPatterns = listOf(
    Regex("youtu\\.be/([A-Za-z0-9_-]{11})"),
    Regex("[?&]v=([A-Za-z0-9_-]{11})"),
    Regex("/(?:embed|shorts|live)/([A-Za-z0-9_-]{11})"),
)

fun youtubeId(url: String): String? {
    for (p in ytPatterns) p.find(url)?.let { return it.groupValues[1] }
    return null
}

private fun playerHtml(id: String): String = """
<!DOCTYPE html><html><head>
<meta name="viewport" content="width=device-width, initial-scale=1, maximum-scale=1">
<style>
html,body{margin:0;padding:0;width:100%;height:100%;background:#000;overflow:hidden}
#player{position:absolute;top:0;left:0;width:100%;height:100%}
</style>
</head><body>
<div id="player"></div>
<script>
var tag = document.createElement('script');
tag.src = 'https://www.youtube.com/iframe_api';
tag.onerror = function(){ Android.onError(-1); };
document.head.appendChild(tag);
function onYouTubeIframeAPIReady() {
  new YT.Player('player', {
    width: '100%', height: '100%', videoId: '$id',
    playerVars: { autoplay: 1, playsinline: 1, rel: 0, fs: 0, modestbranding: 1,
                  origin: '$APP_ORIGIN', widget_referrer: '$APP_ORIGIN' },
    events: {
      onReady: function(e) { e.target.playVideo(); },
      onStateChange: function(e) { Android.onState(e.data); },
      onError: function(e) { Android.onError(e.data); }
    }
  });
}
</script>
</body></html>
"""

/** Meldungen aus dem YouTube-Player (laufen auf einem Hintergrund-Thread). */
private class PlayerBridge(
    private val onPlaying: (Boolean) -> Unit,
    private val onError: (Int) -> Unit,
) {
    private val main = Handler(Looper.getMainLooper())

    @JavascriptInterface
    fun onState(state: Int) {
        // 1 = läuft, 2 = Pause, 0 = Ende, 3 = lädt
        main.post { onPlaying(state == 1 || state == 3) }
    }

    @JavascriptInterface
    fun onError(code: Int) {
        main.post { onError(code) }
    }
}

/** Querformat + ausgeblendete Systemleisten, solange das Video läuft. */
@Composable
private fun FullscreenLandscape() {
    val activity = LocalContext.current as? Activity ?: return
    DisposableEffect(activity) {
        val previous = activity.requestedOrientation
        activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        val ctrl = WindowCompat.getInsetsController(activity.window, activity.window.decorView)
        ctrl.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        ctrl.hide(WindowInsetsCompat.Type.systemBars())
        onDispose {
            activity.requestedOrientation = previous
            ctrl.show(WindowInsetsCompat.Type.systemBars())
        }
    }
}

@Composable
private fun KeepOn() {
    val view = androidx.compose.ui.platform.LocalView.current
    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun YogaScreen(settings: Settings, routine: RoutineState) {
    KeepOn()
    FullscreenLandscape()
    val ctx = LocalContext.current
    val now = rememberNow()
    val video = settings.selected

    var playing by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<Int?>(null) }
    var showControls by remember { mutableStateOf(true) }

    // Knöpfe nach ein paar Sekunden ausblenden, solange das Video läuft.
    LaunchedEffect(playing, showControls) {
        if (playing && showControls) {
            delay(4000)
            showControls = false
        }
    }

    fun openInYouTube() {
        val url = video?.url ?: return
        runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
    }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        if (video != null) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { c ->
                    WebView(c).apply {
                        setBackgroundColor(android.graphics.Color.BLACK)
                        this.settings.javaScriptEnabled = true
                        this.settings.domStorageEnabled = true
                        this.settings.mediaPlaybackRequiresUserGesture = false
                        webChromeClient = WebChromeClient()
                        webViewClient = WebViewClient()
                        addJavascriptInterface(
                            PlayerBridge(
                                onPlaying = { playing = it },
                                onError = { error = it },
                            ),
                            "Android",
                        )
                    }
                },
                update = { wv ->
                    if (wv.tag != video.url) {
                        wv.tag = video.url
                        playing = false
                        error = null
                        val id = youtubeId(video.url)
                        if (id != null) {
                            wv.loadDataWithBaseURL("$APP_ORIGIN/", playerHtml(id), "text/html", "utf-8", null)
                        } else {
                            wv.loadUrl(video.url)
                        }
                    }
                },
                onRelease = { it.destroy() },
            )
        }

        // Fehler: YouTube erlaubt das Abspielen hier nicht -> Ausweg anbieten
        if (video == null || error != null) {
            Surface(
                modifier = Modifier.align(Alignment.Center).padding(24.dp).widthIn(max = 460.dp),
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
            ) {
                Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        if (video == null) "Noch kein Video ausgewählt."
                        else "Dieses Video lässt sich in der App nicht abspielen.",
                        style = MaterialTheme.typography.titleMedium,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(16.dp))
                    if (video != null) {
                        Button(onClick = { openInYouTube() }) { Text("In der YouTube-App öffnen") }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = showControls || !playing,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.75f))))
                    .safeDrawingPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Column(Modifier.weight(1f)) {
                    Text(video?.title ?: "Sonnengruß", color = Morgen.Cream, maxLines = 1)
                    Text(
                        "Yoga ${formatCountdown(now - routine.yogaStartedAt)} · Wecker 2 um ${formatTime(routine.alarm2At)}",
                        color = Morgen.Cream.copy(alpha = 0.7f),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                TextButton(onClick = { openInYouTube() }) { Text("YouTube", color = Morgen.Cream) }
                OutlinedButton(onClick = { RoutineController.startRest(ctx) }) {
                    Text("Überspringen", color = Morgen.Cream)
                }
                Button(
                    onClick = { RoutineController.startRest(ctx) },
                    colors = ButtonDefaults.buttonColors(containerColor = Morgen.Cream, contentColor = Morgen.Dusk),
                ) { Text("Fertig") }
            }
        }

        // Kleiner Knopf, um die ausgeblendeten Knöpfe zurückzuholen
        if (!showControls && playing) {
            TextButton(
                onClick = { showControls = true },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .safeDrawingPadding()
                    .padding(8.dp),
            ) { Text("Menü", color = Morgen.Cream.copy(alpha = 0.6f)) }
        }
    }
}
