package pl.czytacz.ui
import pl.malcerz.ebookaudioreader.UiLanguage.tr

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalView
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import pl.czytacz.CzytaczApp
import pl.czytacz.book.Book
import pl.czytacz.book.BookPos
import pl.czytacz.book.Chapter
import pl.czytacz.tts.ModelCatalog
import pl.czytacz.tts.ModelVariant
import pl.czytacz.tts.TtsSettings

private const val SAMPLE = "Dzień dobry. To jest próbka głosu: czytam po polsku, z podświetlaniem każdego słowa."

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VoiceSettingsScreen(app: CzytaczApp, embedded: Boolean = false, onBack: () -> Unit) {
    var settings by remember { mutableStateOf(TtsSettings.load(app)) }
    fun update(s: TtsSettings) { settings = s; s.save(app) }
    val progress by app.models.progress.collectAsState()
    val installedTick by app.models.revision.collectAsState()
    val error by app.models.error.collectAsState()
    val importResult by app.models.importResult.collectAsState()
    val speech by app.speech.state.collectAsState()
    val voiceCreation by app.voices.status.collectAsState()
    val benchmark by app.speech.bench.collectAsState()
    val hostView = LocalView.current
    DisposableEffect(hostView,benchmark.running) {
        val previous = hostView.keepScreenOn
        if (benchmark.running) hostView.keepScreenOn = true
        onDispose { hostView.keepScreenOn = previous }
    }

    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    fun download(v: ModelVariant) { app.models.download(v) }
    val importModels = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) {
            uris.forEach { uri -> runCatching { app.contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) } }
            app.speech.releaseEngine()
            app.models.importArchives(uris)
        }
    }

    Scaffold(topBar = {
        if(!embedded) TopAppBar(title = { Text(tr("Głosy i czytanie","Voices and reading")) }, navigationIcon = {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, tr("Wstecz","Back")) }
        })
    }) { pad ->
        Column(Modifier.fillMaxSize().padding(pad).verticalScroll(rememberScrollState()).padding(16.dp)) {
            Text("eBookAudioReader ${pl.malcerz.ebookaudioreader.BuildConfig.VERSION_NAME} · ${pl.malcerz.ebookaudioreader.BuildConfig.BUILD_COMMIT} · ET ${pl.malcerz.ebookaudioreader.BuildConfig.ET_VERSION}", style = MaterialTheme.typography.labelSmall)
            Text(tr("Modele: Pobrane/Czytacz/Modele","Models: Downloads/Czytacz/Modele"), style = MaterialTheme.typography.titleSmall)
            Text(tr("Pobierz wariant Reverb albo użyj przycisku Wskaż pliki. Pliki nie muszą mieć oryginalnych nazw.","Download a Reverb variant or use Select files. Files do not need their original names."), style = MaterialTheme.typography.bodySmall)
            if (android.os.Build.VERSION.SDK_INT >= 33 && androidx.core.content.ContextCompat.checkSelfPermission(app, android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                TextButton(onClick = { notificationPermission.launch(android.Manifest.permission.POST_NOTIFICATIONS) }) { Text(tr("Zezwól na powiadomienia o pobieraniu","Allow download notifications")) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(enabled = progress == null && !voiceCreation.busy, onClick = { importModels.launch(arrayOf("application/zip", "application/octet-stream", "application/x-zip-compressed")) }) { Text(tr("Przywróć kopie ZIP","Restore ZIP backups")) }
                OutlinedButton(enabled = progress == null && !voiceCreation.busy, onClick = { app.models.backupInstalled() }) { Text(tr("Zapisz kopie","Save backups")) }
            }
            progress?.let {
                LinearProgressIndicator(progress = { if (it.total > 0) (it.bytes.toFloat()/it.total).coerceIn(0f,1f) else 0f }, modifier = Modifier.fillMaxWidth())
                Text(pl.malcerz.ebookaudioreader.UiLanguage.catalog(it.stage))
            }
            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            Text(tr("Silnik mowy: Reverb (CPU / Vulkan)","Speech engine: Reverb (CPU / Vulkan)"), style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            Text(tr("Tempo: ","Speed: ") + "${"%.2f".format(settings.speed)}×")
            Slider(value = settings.speed, onValueChange = { update(settings.copy(speed = it)) }, valueRange = 0.5f..2.5f)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(enabled = !voiceCreation.busy && !benchmark.running, onClick = {
                    val book = Book(tr("Próbka","Sample"), "", listOf(Chapter(tr("Próbka","Sample"), SAMPLE, false)))
                    app.speech.start(book, BookPos(0, 0))
                }) { Text(if (speech.loading) tr("Ładowanie…","Loading…") else tr("Odsłuchaj próbkę","Play sample")) }
                OutlinedButton(onClick = { app.speech.stop() }) { Text("Stop") }
            }
            run {
                if(!settings.isVulkan()) {
                Text(tr("Wątki CPU: ","CPU threads: ")+(if(settings.threads()==0) "auto" else settings.threads().toString()))
                Slider(value=settings.threads().toFloat(), onValueChange={update(settings.withThreads(it.toInt()))}, valueRange=0f..8f, steps=7, enabled=!benchmark.running && !speech.speaking && !speech.loading)
                }
                Text(tr("Benchmark energii · ta sama próbka, tempo 1,00×, bez odtwarzania","Energy benchmark · same sample, speed 1.00×, no playback"), style = MaterialTheme.typography.bodySmall)
                Text(tr("Odłącz ładowarkę, zachowaj tę samą jasność ekranu. Rozgrzewka, 10 s pomiaru spoczynkowego, min. 45 s syntezy (do 30 cykli).","Unplug charger, keep brightness constant. Warm-up, 10 s idle measurement, at least 45 s synthesis (up to 30 cycles)."), style = MaterialTheme.typography.bodySmall)
                if (benchmark.running) {
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                    Text("Test: " + benchmark.label)
                    TextButton(onClick = { app.speech.cancelBenchmark() }) { Text(tr("Anuluj test","Cancel test")) }
                } else {
                    OutlinedButton(enabled = !voiceCreation.busy && progress == null && !speech.speaking && !speech.loading,
                        onClick = { app.speech.startBenchmark() }) { Text(tr("Benchmark modelu","Model benchmark")) }
                    if(!settings.isVulkan()) OutlinedButton(enabled = !voiceCreation.busy && progress == null && !speech.speaking && !speech.loading,
                        onClick = { app.speech.startThreadBenchmark() }) { Text(tr("Benchmark wątków: 1, 2, 3, 4, 6, 8","Thread benchmark: 1, 2, 3, 4, 6, 8")) }
                }
                benchmark.recommendedThreads?.takeIf{!settings.isVulkan() && benchmark.recommendationKey==settings.withThreads(4).engineKey()}?.let{ n ->
                    Text(tr("Najmniej energii netto na cykl przy ≥1,5× realtime: $n wątków","Lowest net energy per cycle at ≥1.5× realtime: $n threads"))
                    TextButton(onClick={update(settings.withThreads(n))}){Text(tr("Zastosuj $n wątków","Apply $n threads"))}
                }
                benchmark.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                benchmark.results.forEach { result ->
                    Text(result.report(), style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(vertical = 6.dp))
                }
                if (benchmark.results.isNotEmpty()) TextButton(onClick = {
                    (app.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager)
                        .setPrimaryClip(android.content.ClipData.newPlainText("Benchmark TTS", benchmark.results.joinToString("\n\n") { it.report() }))
                }) { Text(tr("Kopiuj wyniki benchmarku","Copy benchmark results")) }
            }
            speech.error?.let {
                Text(it, color = MaterialTheme.colorScheme.error)
                TextButton(onClick = { (app.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager).setPrimaryClip(android.content.ClipData.newPlainText("TTS", it)) }) { Text(tr("Kopiuj błąd","Copy error")) }
            }
            run {
                val diagnosticScope = rememberCoroutineScope()
                TextButton(onClick = {
                    diagnosticScope.launch {
                        val report = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                            pl.czytacz.tts.BackendReport.latest(app) + "\n\n" + pl.czytacz.tts.NativeCrashReport.latest(app)
                        }
                        (app.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager)
                            .setPrimaryClip(android.content.ClipData.newPlainText("Reverb crash", report))
                    }
                }) { Text(tr("Kopiuj raport backendu Reverb","Copy Reverb backend report")) }
            }
            HorizontalDivider(Modifier.padding(vertical = 12.dp))

            run {
                    Text(tr("Reverb INT8 CPU XNNPACK lub INT4 GPU Vulkan. Polski głos wbudowany lub własny z WAV. Licencja wag: tylko użytek niekomercyjny (CC BY-NC 4.0).","Reverb INT8 CPU XNNPACK or INT4 GPU Vulkan. Built-in Polish voice or custom WAV voice. Weights license: non-commercial use only (CC BY-NC 4.0)."), style = MaterialTheme.typography.bodySmall)
                    Text(tr("Dekoder dźwięku: ","Audio decoder: ") + "Built with Higgs Materials licensed from Boson AI USA, Inc., Copyright Boson AI USA, Inc., " +
                        "All Rights Reserved and Meta Llama 3 licensed under the Meta Llama 3 Community License, Copyright Meta Platforms, Inc., All Rights Reserved.",
                        style = MaterialTheme.typography.labelSmall)
                    val variants = ModelCatalog.reverb
                    variants.forEach { v ->
                        ModelRow(app, v, installedTick, progress?.takeIf { it.id == v.id }, busy = progress != null, selected = settings.reverbModel == v.id,
                            onSelect = { update(settings.copy(reverbModel = v.id)) }, onDownload = { download(v) },
                            onDelete = { app.speech.releaseEngine(); app.models.delete(v) })
                    }
                    HorizontalDivider(Modifier.padding(vertical = 8.dp))
                    ReverbVoiceSection(app, settings, ::update)
            }
        }
    }
    importResult?.let { result ->
        if (error == null) AlertDialog(onDismissRequest = { app.models.clearImportResult() }, confirmButton = { TextButton(onClick = { app.models.clearImportResult() }) { Text("OK") } }, title = { Text(tr("Import modeli","Import models")) }, text = { Text(result, modifier = Modifier.verticalScroll(rememberScrollState())) })
    }
    error?.let { e ->
        AlertDialog(onDismissRequest = { app.models.clearError() }, confirmButton = { TextButton(onClick = { app.models.clearError() }) { Text("OK") } }, text = { Text(e) })
    }
}

@Composable
private fun ModelRow(
    app: CzytaczApp, v: ModelVariant, tick: Int, progress: pl.czytacz.tts.ModelManager.Progress?, selected: Boolean,
    busy: Boolean,
    onSelect: () -> Unit, onDownload: () -> Unit, onDelete: () -> Unit,
) {
    val installed = remember(tick, progress) { app.models.isInstalled(v) }
    var manual by remember(v.id) { mutableStateOf(false) }
    if (manual) ManualModelDialog(app, v, onDismiss = { manual = false }, onInstall = { onSelect(); manual = false })
    Row(Modifier.fillMaxWidth().clickable(onClick = onSelect).padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        RadioButton(selected = selected, onClick = onSelect)
        Column(Modifier.weight(1f)) {
            Text(pl.malcerz.ebookaudioreader.UiLanguage.catalog(v.title))
            Text("${pl.malcerz.ebookaudioreader.UiLanguage.catalog(v.detail)} · ${v.sizeBytes / 1_000_000} MB", style = MaterialTheme.typography.bodySmall)
            if (!installed) OutlinedButton(enabled = !busy, onClick = { manual = true }) { Text(tr("Wskaż pliki","Select files")) }
            if (progress != null) {
                LinearProgressIndicator(progress = { if (progress.total > 0) (progress.bytes.toFloat() / progress.total).coerceIn(0f, 1f) else 0f }, modifier = Modifier.fillMaxWidth())
                Text(pl.malcerz.ebookaudioreader.UiLanguage.catalog(progress.stage), style = MaterialTheme.typography.labelSmall)
            }
        }
        when {
            installed -> {
                Icon(Icons.Default.CheckCircle, tr("Pobrany","Downloaded"), tint = MaterialTheme.colorScheme.primary)
                IconButton(onClick = onDelete) { Icon(Icons.Default.Delete, tr("Usuń","Delete")) }
            }
            progress == null -> IconButton(onClick = onDownload, enabled = !busy) { Icon(Icons.Default.Download, tr("Pobierz","Download")) }
        }
    }
}