package de.morgenroutine.app.ui

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.Ringtone
import android.media.RingtoneManager
import android.net.Uri
import android.provider.Settings as AndroidSettings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.IntentCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import de.morgenroutine.app.R
import de.morgenroutine.app.alarm.AlarmScheduler
import de.morgenroutine.app.alarm.Notifications
import de.morgenroutine.app.alarm.RoutineController
import de.morgenroutine.app.data.Settings
import de.morgenroutine.app.data.Video
import java.time.Duration
import java.time.LocalDate
import java.time.ZonedDateTime

fun ringtoneTitle(ctx: Context, uri: String?): String = try {
    if (uri == null) "Standard-Weckton"
    else RingtoneManager.getRingtone(ctx, Uri.parse(uri))?.getTitle(ctx) ?: "Unbekannt"
} catch (e: Exception) {
    "Unbekannt"
}

private fun nextAlarmText(s: Settings): String {
    val t = AlarmScheduler.nextAlarm1(s)
    val today = LocalDate.now()
    val day = when (t.toLocalDate()) {
        today -> "heute"
        today.plusDays(1) -> "morgen"
        else -> t.toLocalDate().toString()
    }
    val mins = Duration.between(ZonedDateTime.now(), t).toMinutes()
    return "Nächster Wecker $day um ${formatHm(s.hour, s.minute)} – in ${mins / 60} Std. ${mins % 60} Min."
}

private fun granted(ctx: Context, perm: String) =
    ctx.checkSelfPermission(perm) == PackageManager.PERMISSION_GRANTED

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(settings: Settings) {
    val ctx = LocalContext.current
    var showTime by remember { mutableStateOf(false) }
    var showAddVideo by remember { mutableStateOf(false) }
    var editVideo by remember { mutableStateOf<Int?>(null) }
    var resumeTick by remember { mutableIntStateOf(0) }
    var testInfo by remember { mutableStateOf(false) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { resumeTick++ }

    fun update(f: (Settings) -> Settings) = RoutineController.updateSettings(ctx, f)

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .safeDrawingPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Kopf mit Einhorn auf der Blumenwiese
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Image(
                painterResource(R.drawable.unicorn),
                contentDescription = "Einhorn auf einer Blumenwiese",
                modifier = Modifier.size(180.dp),
            )
            Text("Morgenroutine", style = MaterialTheme.typography.headlineMedium)
            Text(
                "Wecker · Sonnengruß · Ruhe · Wecker",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )
        }

        // Weckzeit
        SectionCard("Weckzeit") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    formatHm(settings.hour, settings.minute),
                    fontSize = 56.sp,
                    fontWeight = FontWeight.Light,
                    modifier = Modifier
                        .weight(1f)
                        .clickable { showTime = true },
                )
                Switch(checked = settings.enabled, onCheckedChange = { on -> update { it.copy(enabled = on) } })
            }
            val alarm2 = (settings.hour * 60 + settings.minute + settings.alarm2OffsetMinutes) % (24 * 60)
            Text(
                "Wecker 2 klingelt um ${formatHm(alarm2 / 60, alarm2 % 60)} " +
                    "(Yoga ${settings.yogaMinutes} Min. + Ruhe ${settings.restMinutes} Min.)",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                if (settings.enabled) nextAlarmText(settings) else "Wecker ist ausgeschaltet.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        // Berechtigungen (nur wenn etwas fehlt)
        PermissionsCard(resumeTick)

        // Ablauf
        SectionCard("Ablauf") {
            Stepper("Ruhephase", settings.restMinutes, "Min.", 5..60, step = 5) { v -> update { it.copy(restMinutes = v) } }
            Text(
                "Die Yoga-Dauer kommt vom gewählten Video. Überspringst du Yoga, ruhst du entsprechend länger – Wecker 2 bleibt gleich.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        // Klingeltöne
        SectionCard("Klingeltöne") {
            RingtoneRow("Wecker 1 (Aufstehen)", settings.ringtone1) { uri -> update { it.copy(ringtone1 = uri) } }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            RingtoneRow("Wecker 2 (nach der Ruhe)", settings.ringtone2) { uri -> update { it.copy(ringtone2 = uri) } }
        }

        // Videos
        SectionCard("Sonnengruß-Videos") {
            settings.videos.forEachIndexed { i, v ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(
                        selected = i == settings.selectedVideo,
                        onClick = { update { it.copy(selectedVideo = i) } },
                    )
                    Column(
                        Modifier
                            .weight(1f)
                            .clickable { editVideo = i },
                    ) {
                        Text(v.title, style = MaterialTheme.typography.bodyLarge)
                        Text(
                            "${v.minutes} Min. · antippen zum Bearbeiten",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(onClick = {
                        update {
                            val list = it.videos.toMutableList().apply { removeAt(i) }
                            val sel = when {
                                it.selectedVideo > i -> it.selectedVideo - 1
                                it.selectedVideo == i -> 0
                                else -> it.selectedVideo
                            }
                            it.copy(videos = list, selectedVideo = sel.coerceAtLeast(0))
                        }
                    }) {
                        Icon(Icons.Filled.Delete, contentDescription = "Video löschen", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            OutlinedButton(onClick = { showAddVideo = true }) {
                Icon(Icons.Filled.Add, contentDescription = null)
                Spacer(Modifier.size(8.dp))
                Text("Video hinzufügen")
            }
        }

        // Anruf
        SectionCard("Wenn morgens jemand anruft") {
            Text(
                "Klingelt das Telefon während der Routine, wird alles bis zum letzten Wecker übersprungen. " +
                    "Das gilt auch, wenn du kurz vor Wecker 1 schon telefoniert hast:",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Stepper("Zeitfenster davor", settings.callWindowMinutes, "Min.", 0..120, step = 5) { v ->
                update { it.copy(callWindowMinutes = v) }
            }
        }

        // Test
        SectionCard("Ausprobieren") {
            Text(
                "Startet die ganze Routine in 10 Sekunden, damit du Ton und Ablauf testen kannst. " +
                    "Am besten das Handy danach gleich sperren.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(onClick = { AlarmScheduler.scheduleTest(ctx); testInfo = true }) { Text("Routine testen") }
            if (testInfo) Text("Test läuft – in 10 Sekunden klingelt Wecker 1.", color = MaterialTheme.colorScheme.primary)
        }
        Spacer(Modifier.height(24.dp))
    }

    if (showTime) {
        val state = rememberTimePickerState(initialHour = settings.hour, initialMinute = settings.minute, is24Hour = true)
        AlertDialog(
            onDismissRequest = { showTime = false },
            confirmButton = {
                TextButton(onClick = {
                    showTime = false
                    update { it.copy(hour = state.hour, minute = state.minute, enabled = true) }
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { showTime = false }) { Text("Abbrechen") } },
            text = { TimePicker(state = state) },
        )
    }

    if (showAddVideo) {
        VideoDialog(null, onDismiss = { showAddVideo = false }) { v ->
            showAddVideo = false
            update { it.copy(videos = it.videos + v) }
        }
    }

    editVideo?.let { idx ->
        val v = settings.videos.getOrNull(idx)
        if (v == null) {
            editVideo = null
        } else {
            VideoDialog(v, onDismiss = { editVideo = null }) { nv ->
                editVideo = null
                update { s -> s.copy(videos = s.videos.toMutableList().also { it[idx] = nv }) }
            }
        }
    }
}

@Composable
private fun VideoDialog(initial: Video?, onDismiss: () -> Unit, onSave: (Video) -> Unit) {
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var url by remember { mutableStateOf(initial?.url ?: "") }
    var minutes by remember { mutableStateOf((initial?.minutes ?: 10).toString()) }
    val valid = url.startsWith("http") && (minutes.toIntOrNull() ?: 0) in 1..120
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Video hinzufügen" else "Video bearbeiten") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Titel") }, singleLine = true)
                OutlinedTextField(value = url, onValueChange = { url = it.trim() }, label = { Text("YouTube-Link") }, singleLine = true)
                OutlinedTextField(
                    value = minutes,
                    onValueChange = { minutes = it.filter(Char::isDigit).take(3) },
                    label = { Text("Dauer in Minuten") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
            }
        },
        confirmButton = {
            TextButton(enabled = valid, onClick = {
                onSave(Video(title.ifBlank { "Sonnengruß" }, url, minutes.toInt()))
            }) { Text("Speichern") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Abbrechen") } },
    )
}

@Composable
private fun RingtoneRow(label: String, uri: String?, onPicked: (String?) -> Unit) {
    val ctx = LocalContext.current
    var preview by remember { mutableStateOf<Ringtone?>(null) }
    DisposableEffect(Unit) { onDispose { preview?.stop() } }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            val picked = res.data?.let {
                IntentCompat.getParcelableExtra(it, RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java)
            }
            onPicked(picked?.toString())
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = MaterialTheme.typography.bodyLarge)
        Text(ringtoneTitle(ctx, uri), color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = {
                preview?.stop()
                preview = null
                val intent = Intent(RingtoneManager.ACTION_RINGTONE_PICKER)
                    .putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALARM or RingtoneManager.TYPE_RINGTONE)
                    .putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, label)
                    .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
                    .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
                    .putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, uri?.let { Uri.parse(it) })
                picker.launch(intent)
            }) { Text("Ändern") }
            TextButton(onClick = {
                val p = preview
                if (p != null && p.isPlaying) {
                    p.stop()
                    preview = null
                } else {
                    val u = uri?.let { Uri.parse(it) } ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                    preview = RingtoneManager.getRingtone(ctx, u)?.apply {
                        audioAttributes = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build()
                        play()
                    }
                }
            }) { Text(if (preview?.isPlaying == true) "Stopp" else "Anhören") }
        }
    }
}

@Composable
private fun PermissionsCard(resumeTick: Int) {
    val ctx = LocalContext.current
    var tick by remember { mutableIntStateOf(0) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { tick++ }

    // resumeTick/tick sorgen dafür, dass nach Rückkehr aus den Einstellungen neu geprüft wird
    val key = resumeTick + tick
    val notif = remember(key) { granted(ctx, Manifest.permission.POST_NOTIFICATIONS) }
    val phone = remember(key) {
        granted(ctx, Manifest.permission.READ_PHONE_STATE) && granted(ctx, Manifest.permission.READ_CALL_LOG)
    }
    val fullScreen = remember(key) { Notifications.canUseFullScreen(ctx) }
    val exact = remember(key) { AlarmScheduler.canScheduleExact(ctx) }
    if (notif && phone && fullScreen && exact) return

    SectionCard("Noch kurz einrichten") {
        if (!notif || !phone) {
            Text(
                "Die App braucht Benachrichtigungen (für den Wecker) und Zugriff auf Telefon und Anrufliste (um Anrufe zu erkennen).",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(onClick = {
                launcher.launch(
                    arrayOf(
                        Manifest.permission.POST_NOTIFICATIONS,
                        Manifest.permission.READ_PHONE_STATE,
                        Manifest.permission.READ_CALL_LOG,
                    )
                )
            }) { Text("Berechtigungen erlauben") }
        }
        if (!fullScreen) {
            Text(
                "Damit der Wecker auf dem Sperrbildschirm erscheint, bitte „Vollbild-Benachrichtigungen“ erlauben.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedButton(onClick = {
                runCatching {
                    ctx.startActivity(
                        Intent(AndroidSettings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, Uri.parse("package:${ctx.packageName}"))
                    )
                }
            }) { Text("Vollbild erlauben") }
        }
        if (!exact) {
            Text("Bitte „Wecker und Erinnerungen“ erlauben, damit der Wecker pünktlich klingelt.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            OutlinedButton(onClick = {
                runCatching {
                    ctx.startActivity(
                        Intent(AndroidSettings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${ctx.packageName}"))
                    )
                }
            }) { Text("Wecker erlauben") }
        }
    }
}
