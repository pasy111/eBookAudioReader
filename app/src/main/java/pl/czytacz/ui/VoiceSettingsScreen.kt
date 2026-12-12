package pl.czytacz.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import pl.czytacz.CzytaczApp
import pl.czytacz.book.Book
import pl.czytacz.book.BookPos
import pl.czytacz.book.Chapter
import pl.czytacz.tts.ModelCatalog
import pl.czytacz.tts.TtsSettings
import pl.malcerz.ebookaudioreader.UiLanguage.catalog
import pl.malcerz.ebookaudioreader.UiLanguage.tr
import java.util.Locale

private const val SAMPLE = "Dzień dobry. — To jest próbka głosu — powiedział lektor. Czytam po polsku, z podświetlaniem każdego słowa."

/** Reverb INT8 on CPU is the only voice: download it, set the speed, listen. */
@Composable
fun VoiceSettingsScreen(app: CzytaczApp) {
    val variant = remember { ModelCatalog.byId(TtsSettings.MODEL)!! }
    var settings by remember { mutableStateOf(TtsSettings.load(app)) }
    fun update(s: TtsSettings) { settings = s; s.save(app) }
    val progress by app.models.progress.collectAsState()
    val revision by app.models.revision.collectAsState()
    val error by app.models.error.collectAsState()
    val speech by app.speech.state.collectAsState()
    val installed = remember(revision, progress) { app.models.isInstalled(variant) }
    var manual by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    val notifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Card(shape = RoundedCornerShape(16.dp)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.RecordVoiceOver, null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(tr("Polski lektor Reverb", "Reverb Polish voice"), style = MaterialTheme.typography.titleMedium)
                        Text(tr("Działa offline na procesorze · ", "Runs offline on the CPU · ") + "${variant.sizeBytes / 1_000_000} MB", style = MaterialTheme.typography.bodySmall)
                    }
                    if (installed) Icon(Icons.Default.CheckCircle, tr("Pobrany", "Downloaded"), tint = MaterialTheme.colorScheme.primary)
                }
                val p = progress
                when {
                    p != null -> {
                        LinearProgressIndicator(progress = { if (p.total > 0) (p.bytes.toFloat() / p.total).coerceIn(0f, 1f) else 0f }, modifier = Modifier.fillMaxWidth())
                        Text(catalog(p.stage), style = MaterialTheme.typography.labelSmall)
                    }
                    installed -> TextButton(onClick = { confirmDelete = true }) { Text(tr("Usuń model z telefonu", "Remove model from phone")) }
                    else -> {
                        Button(onClick = {
                            if (android.os.Build.VERSION.SDK_INT >= 33) notifications.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                            app.models.download(variant)
                        }, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Default.Download, null); Spacer(Modifier.width(8.dp)); Text(tr("Pobierz głos", "Download voice"))
                        }
                        TextButton(onClick = { manual = true }) { Text(tr("Mam już pliki modelu – wskaż je", "I already have the model files – select them")) }
                    }
                }
            }
        }

        Column {
            Row(Modifier.fillMaxWidth()) {
                Text(tr("Tempo czytania", "Reading speed"), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                Text(String.format(Locale.ROOT, "%.2f×", settings.speed), style = MaterialTheme.typography.labelLarge)
            }
            Slider(value = settings.speed, onValueChange = { update(settings.copy(speed = (Math.round(it * 20) / 20f))) }, valueRange = 0.5f..2.5f)
        }

        val busy = speech.speaking || speech.loading
        Button(enabled = installed, onClick = {
            if (busy) app.speech.stop()
            else app.speech.start(Book(tr("Próbka", "Sample"), "", listOf(Chapter(tr("Próbka", "Sample"), SAMPLE, false))), BookPos(0, 0))
        }, modifier = Modifier.fillMaxWidth()) {
            Icon(if (busy) Icons.Default.Stop else Icons.Default.PlayArrow, null); Spacer(Modifier.width(8.dp))
            Text(when { speech.loading -> tr("Ładowanie modelu…", "Loading model…"); busy -> tr("Zatrzymaj", "Stop"); else -> tr("Odsłuchaj próbkę", "Play sample") })
        }
        speech.error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }

        Text(tr("Czytanie książki włączysz przyciskiem ▶ obok numeru strony. Myślniki w dialogach są czytane jako pauzy.",
            "Start reading the book with the ▶ button next to the page number. Dialogue dashes are read as pauses."),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(tr("Wagi Reverb: tylko użytek niekomercyjny (CC BY-NC 4.0). ", "Reverb weights: non-commercial use only (CC BY-NC 4.0). ") +
            "Built with Higgs Materials licensed from Boson AI USA, Inc., Copyright Boson AI USA, Inc., All Rights Reserved and Meta Llama 3 licensed under the Meta Llama 3 Community License, Copyright Meta Platforms, Inc., All Rights Reserved.",
            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }

    if (manual) ManualModelDialog(app, variant, onDismiss = { manual = false }, onInstall = { manual = false })
    if (confirmDelete) AlertDialog(onDismissRequest = { confirmDelete = false },
        confirmButton = { TextButton(onClick = { confirmDelete = false; app.speech.releaseEngine(); app.models.delete(variant) }) { Text(tr("Usuń", "Remove")) } },
        dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(tr("Anuluj", "Cancel")) } },
        text = { Text(tr("Usunąć model głosu? Trzeba go będzie pobrać ponownie.", "Remove the voice model? It will need to be downloaded again.")) })
    error?.let { e -> AlertDialog(onDismissRequest = { app.models.clearError() }, confirmButton = { TextButton(onClick = { app.models.clearError() }) { Text("OK") } }, text = { Text(e) }) }
}
