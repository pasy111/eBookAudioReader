package pl.malcerz.ebookaudioreader

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import pl.czytacz.CzytaczApp
import pl.czytacz.ui.VoiceSettingsScreen
import pl.malcerz.ebookaudioreader.UiLanguage.tr
import java.util.Locale

/** What the settings screen needs from the reader activity. */
interface SettingsCallbacks {
    fun closeSettingsScreen()
    fun showGuideScreen()
    fun selectLanguage(english: Boolean)
    fun settingsTabChanged(tab: Int)
    // Reading
    fun activeProfile(): Int
    fun selectProfile(index: Int)
    fun loadProfile(index: Int): Profile
    fun applyProfile(index: Int, profile: Profile)
    fun cutoutSimulation(): Boolean
    fun setCutoutSimulation(on: Boolean)
    // Audiobook
    fun audiobook(): AudiobookService?
    fun chooseAudio()
    fun whisperStatus(): String
    fun whisperModelUri(): String
    fun useWhisperFile(path: String)
    fun chooseWhisperModel()
    fun syncAudio(toAudio: Boolean)
    fun calibrateAudio()
    fun showAudioCover()
}

object SettingsScreenHost {
    const val TAB_READING = 0
    const val TAB_VOICE = 1
    const val TAB_AUDIO = 2

    @JvmStatic fun create(context: Context, callbacks: SettingsCallbacks, tab: Int): ComposeView = ComposeView(context).apply {
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
        setContent {
            val dark = isSystemInDarkTheme()
            val colors = if (android.os.Build.VERSION.SDK_INT >= 31) {
                if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            } else if (dark) darkColorScheme() else lightColorScheme()
            MaterialTheme(colorScheme = colors) { SettingsScreen(context.applicationContext as CzytaczApp, callbacks, tab) }
        }
    }

    @JvmStatic fun close(context: Context) {
        val speech = (context.applicationContext as CzytaczApp).speech
        speech.cancelBenchmark(); speech.stop()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsScreen(app: CzytaczApp, host: SettingsCallbacks, initialTab: Int) {
    var tab by rememberSaveable { mutableIntStateOf(initialTab.coerceIn(0, 2)) }
    LaunchedEffect(tab) { host.settingsTabChanged(tab) }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(tr("Ustawienia", "Settings")) },
                navigationIcon = { IconButton(onClick = { host.closeSettingsScreen() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, tr("Wróć do książki", "Back to book")) } },
                actions = {
                    TextButton(onClick = { host.selectLanguage(!UiLanguage.english()) }) { Text(if (UiLanguage.english()) "PL" else "EN") }
                    IconButton(onClick = { host.showGuideScreen() }) { Icon(Icons.AutoMirrored.Filled.MenuBook, tr("Instrukcja obsługi", "User guide")) }
                },
            )
        },
    ) { pad ->
        Column(Modifier.fillMaxSize().padding(pad)) {
            PrimaryTabRow(selectedTabIndex = tab) {
                listOf(
                    Triple(tr("Czytanie", "Reading"), Icons.Default.TextFields, SettingsScreenHost.TAB_READING),
                    Triple(tr("Głos", "Voice"), Icons.Default.RecordVoiceOver, SettingsScreenHost.TAB_VOICE),
                    Triple("Audiobook", Icons.Default.Headphones, SettingsScreenHost.TAB_AUDIO),
                ).forEach { (label, icon, index) ->
                    Tab(selected = tab == index, onClick = { tab = index }, text = { Text(label) }, icon = { Icon(icon, null) })
                }
            }
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when (tab) {
                    SettingsScreenHost.TAB_READING -> ReadingTab(host)
                    SettingsScreenHost.TAB_VOICE -> VoiceSettingsScreen(app)
                    else -> AudiobookTab(app, host)
                }
            }
        }
    }
}

// ───────────────────────────── Reading ─────────────────────────────

private class Preset(val bg: Int, val gray: Int, val pl: String, val en: String)
private val PRESETS = listOf(
    Preset(0xfff4f4f4.toInt(), 25, "Dzień", "Day"),
    Preset(0xfffbf8f1.toInt(), 40, "Papier", "Paper"),
    Preset(0xffe7d9b8.toInt(), 60, "Sepia", "Sepia"),
    Preset(0xffafc3b0.toInt(), 30, "Szałwia", "Sage"),
    Preset(0xff2b2b2b.toInt(), 190, "Grafit", "Graphite"),
    Preset(0xff000000.toInt(), 200, "Noc", "Night"),
)

@Composable
private fun ReadingTab(host: SettingsCallbacks) {
    var active by remember { mutableIntStateOf(host.activeProfile()) }
    var revision by remember { mutableIntStateOf(0) }
    val profile = remember(active, revision) { host.loadProfile(active) }
    fun edit(change: Profile.() -> Unit) {
        val p = host.loadProfile(active); p.change(); host.applyProfile(active, p); revision++
    }
    // Live values while a slider is being dragged; saved when the finger lifts.
    var previewSize by remember(profile) { mutableFloatStateOf(profile.size) }
    var previewLine by remember(profile) { mutableFloatStateOf(profile.line) }
    var previewGray by remember(profile) { mutableIntStateOf(profile.gray) }
    var previewMargin by remember(profile) { mutableFloatStateOf((profile.left + profile.right) / 2) }
    var advanced by rememberSaveable { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        // Profiles
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            (0..2).forEach { i ->
                val name = remember(i, revision) { host.loadProfile(i).name }
                FilterChip(selected = active == i, onClick = { active = i; host.selectProfile(i) }, label = { Text(name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    leadingIcon = { if (active == i) Icon(Icons.Default.Check, null, Modifier.size(18.dp)) }, modifier = Modifier.weight(1f))
            }
        }

        // Preview
        val ink = Color(previewGray, previewGray, previewGray)
        val face = remember(profile.font) { FontFamily(ReaderFonts.face(profile.font)) }
        Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = Color(profile.bg)), elevation = CardDefaults.cardElevation(2.dp)) {
            Text(
                tr("Zażółć gęślą jaźń. — Chodź tu — powiedział cicho, a ona odłożyła książkę i spojrzała w okno.",
                    "The quick brown fox. — Come here — he said quietly, and she put the book down and looked out of the window."),
                color = ink, fontFamily = face, fontSize = previewSize.sp, lineHeight = (previewSize * previewLine * 1.2f).sp,
                letterSpacing = (profile.letters / 100f).em, textAlign = if (profile.justify) TextAlign.Justify else TextAlign.Start,
                modifier = Modifier.fillMaxWidth().padding(horizontal = (12 + previewMargin / 2).dp, vertical = 16.dp),
            )
        }

        Section(tr("Motyw", "Theme")) {
            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                PRESETS.forEach { preset ->
                    val presetBg = preset.bg; val presetGray = preset.gray
                    val selected = profile.bg == presetBg
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            Modifier.size(44.dp).clip(CircleShape).background(Color(presetBg))
                                .border(if (selected) 3.dp else 1.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, CircleShape)
                                .clickable { edit { bg = presetBg; gray = presetGray } },
                            contentAlignment = Alignment.Center,
                        ) { Text("A", color = Color(presetGray, presetGray, presetGray), fontSize = 18.sp) }
                        Text(tr(preset.pl, preset.en), style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
            LabeledSlider(tr("Jasność tekstu", "Text brightness"), "$previewGray", previewGray.toFloat(), 0f..255f,
                onChange = { previewGray = it.toInt() }, onDone = { edit { gray = previewGray } })
        }

        Section(tr("Tekst", "Text")) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.hScroll()) {
                ReaderFonts.IDS.forEachIndexed { i, id ->
                    FilterChip(selected = profile.font == id, onClick = { edit { font = id } },
                        label = { Text(ReaderFonts.labels()[i].substringBefore(" ("), fontFamily = FontFamily(ReaderFonts.face(id))) })
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                FilledTonalIconButton(onClick = { edit { size = (size - 1).coerceAtLeast(12f) } }) { Text("A−", fontSize = 14.sp) }
                Slider(value = previewSize, onValueChange = { previewSize = it }, onValueChangeFinished = { edit { size = previewSize } },
                    valueRange = 12f..40f, modifier = Modifier.weight(1f).padding(horizontal = 8.dp))
                FilledTonalIconButton(onClick = { edit { size = (size + 1).coerceAtMost(40f) } }) { Text("A+", fontSize = 18.sp) }
            }
            Text(String.format(Locale.ROOT, "%.0f sp", previewSize), style = MaterialTheme.typography.labelMedium, modifier = Modifier.align(Alignment.CenterHorizontally))
            LabeledSlider(tr("Odstęp między wierszami", "Line spacing"), String.format(Locale.ROOT, "%.2f×", previewLine), previewLine, 1f..2.5f,
                onChange = { previewLine = it }, onDone = { edit { line = previewLine } })
            LabeledSlider(tr("Marginesy boczne", "Side margins"), String.format(Locale.ROOT, "%.0f dp", previewMargin), previewMargin, 0f..48f,
                onChange = { previewMargin = it }, onDone = { edit { left = previewMargin; right = previewMargin } })
            SwitchRow(tr("Wyrównanie do obu stron", "Justify text"), profile.justify) { on -> edit { justify = on } }
        }

        // Advanced
        Surface(shape = RoundedCornerShape(12.dp), tonalElevation = 1.dp, modifier = Modifier.fillMaxWidth()) {
            Column {
                Row(Modifier.fillMaxWidth().clickable { advanced = !advanced }.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Tune, null); Spacer(Modifier.width(12.dp))
                    Text(tr("Więcej opcji", "More options"), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                    Icon(if (advanced) Icons.Default.ExpandLess else Icons.Default.ExpandMore, null)
                }
                if (advanced) Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    var nameField by remember(profile) { mutableStateOf(profile.name) }
                    OutlinedTextField(value = nameField, onValueChange = { nameField = it.take(24) }, singleLine = true, label = { Text(tr("Nazwa profilu", "Profile name")) },
                        modifier = Modifier.fillMaxWidth(), trailingIcon = {
                            if (nameField.isNotBlank() && nameField != profile.name) IconButton(onClick = { val newName = nameField.trim(); edit { name = newName } }) { Icon(Icons.Default.Check, tr("Zapisz", "Save")) }
                        })
                    CommitSlider(tr("Odstęp akapitów", "Paragraph spacing"), "%.0f%%", profile.paragraph, 0f..100f) { v -> edit { paragraph = v } }
                    CommitSlider(tr("Odstęp słów", "Word spacing"), "%.1f dp", profile.words, -2f..12f) { v -> edit { words = v } }
                    CommitSlider(tr("Odstęp liter", "Letter spacing"), "%.0f%% em", profile.letters, -4f..12f) { v -> edit { letters = v } }
                    CommitSlider(tr("Margines górny", "Top margin"), "%.0f dp", profile.top, 0f..48f) { v -> edit { top = v } }
                    CommitSlider(tr("Margines dolny", "Bottom margin"), "%.0f dp", profile.bottom, 0f..48f) { v -> edit { bottom = v } }
                    HorizontalDivider()
                    Text(tr("Wycięcie aparatu", "Camera cutout"), style = MaterialTheme.typography.labelLarge)
                    CommitSlider(tr("Odstęp od aparatu", "Clearance"), "%.1f dp", profile.clearance, 0f..20f) { v -> edit { clearance = v } }
                    CommitSlider(tr("Rozmiar otworu", "Hole size"), "%.0f%%", profile.cutoutScale, 50f..100f) { v -> edit { cutoutScale = v } }
                    var simulate by remember { mutableStateOf(host.cutoutSimulation()) }
                    SwitchRow(tr("Symulacja wycięcia", "Simulate cutout"), simulate) { on -> simulate = on; host.setCutoutSimulation(on) }
                }
            }
        }
        Text(tr("Zmiany są zapisywane od razu w wybranym profilu.", "Changes are saved to the selected profile right away."),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private fun Modifier.hScroll(): Modifier = composed { horizontalScroll(rememberScrollState()) }

@Composable
private fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
        content()
    }
}

@Composable
private fun LabeledSlider(label: String, value: String, current: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit, onDone: () -> Unit) {
    Column {
        Row(Modifier.fillMaxWidth()) {
            Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            Text(value, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Slider(value = current, onValueChange = onChange, onValueChangeFinished = onDone, valueRange = range)
    }
}

@Composable
private fun CommitSlider(label: String, format: String, initial: Float, range: ClosedFloatingPointRange<Float>, commit: (Float) -> Unit) {
    var v by remember(initial) { mutableFloatStateOf(initial) }
    LabeledSlider(label, String.format(Locale.ROOT, format, v), v, range, onChange = { v = it }, onDone = { commit(v) })
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().clickable { onChange(!checked) }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

// ───────────────────────────── Audiobook ─────────────────────────────

private fun clock(ms: Long): String {
    val s = (ms / 1000).coerceAtLeast(0)
    return if (s >= 3600) String.format(Locale.ROOT, "%d:%02d:%02d", s / 3600, (s / 60) % 60, s % 60) else String.format(Locale.ROOT, "%d:%02d", s / 60, s % 60)
}

private data class AudioUi(val folder: String, val status: String, val tracks: List<String>, val index: Int, val playing: Boolean,
    val duration: Long, val position: Long, val speed: Float, val cover: android.graphics.Bitmap?)

@Composable
private fun AudiobookTab(app: CzytaczApp, host: SettingsCallbacks) {
    // The service has no observable state: refresh twice a second while the tab is visible.
    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) { while (true) { delay(500); tick++ } }
    val audio = remember(tick) { host.audiobook() }
    if (audio == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }
    // Plain getters do not notify Compose: take a value snapshot on every tick so changes recompose.
    val ui = remember(tick) { AudioUi(audio.folder() ?: "", audio.status() ?: "", audio.tracks().map { it.name() }, audio.index(), audio.playing(), audio.duration(), audio.position(), audio.speed(), audio.cover()) }
    val tracks = ui.tracks
    val hasTracks = tracks.isNotEmpty()
    var seeking by remember { mutableStateOf<Float?>(null) }
    var pickTrack by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        // Folder
        val folderUri = ui.folder
        val folderName = if (folderUri.isEmpty()) tr("Nie wybrano folderu", "No folder selected")
            else runCatching { android.provider.DocumentsContract.getTreeDocumentId(android.net.Uri.parse(folderUri)).substringAfterLast(':').substringAfterLast('/') }.getOrDefault(folderUri)
        ListItem(
            headlineContent = { Text(folderName, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            supportingContent = { Text(if (hasTracks) tr("Plików: ", "Files: ") + tracks.size else ui.status.ifEmpty { tr("Wybierz folder z plikami audio", "Choose a folder with audio files") }) },
            leadingContent = { Icon(Icons.Default.Folder, null) },
            trailingContent = { TextButton(onClick = { host.chooseAudio() }) { Text(if (folderUri.isEmpty()) tr("Wybierz", "Choose") else tr("Zmień", "Change")) } },
            modifier = Modifier.clip(RoundedCornerShape(12.dp)),
            colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        )

        if (hasTracks) {
            // Player
            Card(shape = RoundedCornerShape(16.dp)) {
                Column(Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ui.cover?.let { art ->
                        androidx.compose.foundation.Image(art.asImageBitmap(), tr("Okładka audiobooka", "Audiobook cover"),
                            contentScale = ContentScale.Fit, modifier = Modifier.height(160.dp).clip(RoundedCornerShape(8.dp)).clickable { host.showAudioCover() })
                    }
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable { pickTrack = true }.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(tracks[ui.index.coerceIn(0, tracks.size - 1)], style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text("${ui.index + 1} / ${tracks.size}" + ui.status.let { if (it.isEmpty()) "" else " · $it" }, style = MaterialTheme.typography.bodySmall)
                        }
                        Icon(Icons.AutoMirrored.Filled.List, tr("Wybierz plik / rozdział", "Choose file / chapter"))
                    }
                    val total = ui.duration
                    val position = seeking?.let { (it * total).toLong() } ?: ui.position
                    Slider(value = if (total > 0) (position.toFloat() / total).coerceIn(0f, 1f) else 0f, enabled = total > 0,
                        onValueChange = { seeking = it }, onValueChangeFinished = { seeking?.let { audio.seek((it * total).toLong()) }; seeking = null })
                    Row(Modifier.fillMaxWidth()) {
                        Text(clock(position), style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(1f))
                        Text(clock(total), style = MaterialTheme.typography.labelMedium)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        IconButton(enabled = ui.index > 0, onClick = { audio.skip(-1) }) { Icon(Icons.Default.SkipPrevious, tr("Poprzedni", "Previous")) }
                        IconButton(enabled = total > 0, onClick = { audio.seek((audio.position() - 30_000).coerceAtLeast(0)) }) { Icon(Icons.Default.Replay30, "−30 s") }
                        FilledIconButton(onClick = { audio.toggle() }, modifier = Modifier.size(64.dp)) {
                            Icon(if (ui.playing) Icons.Default.Pause else Icons.Default.PlayArrow, if (ui.playing) tr("Pauza", "Pause") else "Play", Modifier.size(36.dp))
                        }
                        IconButton(enabled = total > 0, onClick = { audio.seek((audio.position() + 30_000).coerceAtMost(total)) }) { Icon(Icons.Default.Forward30, "+30 s") }
                        IconButton(enabled = ui.index + 1 < tracks.size, onClick = { audio.skip(1) }) { Icon(Icons.Default.SkipNext, tr("Następny", "Next")) }
                    }
                }
            }

            Section(tr("Prędkość", "Speed")) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.hScroll()) {
                    listOf(1f, 1.1f, 1.25f, 1.5f, 1.75f, 2f).forEach { s ->
                        FilterChip(selected = kotlin.math.abs(ui.speed - s) < .01f, onClick = { audio.setSpeed(s) },
                            label = { Text(String.format(Locale.ROOT, "%.2f", s).trimEnd('0').trimEnd('.') + "×") })
                    }
                }
                var speed by remember(ui.speed) { mutableFloatStateOf(ui.speed) }
                LabeledSlider(tr("Dokładnie", "Fine"), String.format(Locale.ROOT, "%.2f×", speed), speed, 1f..2f,
                    onChange = { speed = (Math.round(it * 20) / 20f) }, onDone = { audio.setSpeed(speed) })
            }
        }

        Section(tr("Synchronizacja z książką", "Sync with the book")) {
            WhisperModelCard(app, host, tick)
            Button(enabled = hasTracks, onClick = { host.syncAudio(true) }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.Headphones, null); Spacer(Modifier.width(8.dp)); Text(tr("Słuchaj od miejsca w książce", "Listen from the book position"))
            }
            OutlinedButton(enabled = hasTracks, onClick = { host.syncAudio(false) }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.AutoMirrored.Filled.MenuBook, null); Spacer(Modifier.width(8.dp)); Text(tr("Czytaj od miejsca w nagraniu", "Read from the audio position"))
            }
            TextButton(enabled = hasTracks, onClick = { host.calibrateAudio() }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                Text(tr("Kalibracja (⅓ i ⅔ książki) – poprawia trafność", "Calibration (⅓ and ⅔ of the book) – improves accuracy"))
            }
        }
    }

    if (pickTrack) {
        AlertDialog(onDismissRequest = { pickTrack = false }, confirmButton = { TextButton(onClick = { pickTrack = false }) { Text(tr("Zamknij", "Close")) } },
            title = { Text(tr("Plik / rozdział", "File / chapter")) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    tracks.forEachIndexed { i, t ->
                        Row(Modifier.fillMaxWidth().clickable { audio.selectTrack(i); pickTrack = false }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(selected = i == ui.index, onClick = { audio.selectTrack(i); pickTrack = false })
                            Text(t, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            })
    }
}

@Composable
private fun WhisperModelCard(app: CzytaczApp, host: SettingsCallbacks, tick: Int) {
    val variant = pl.czytacz.tts.ModelCatalog.whisper
    val progress by app.models.progress.collectAsState()
    val revision by app.models.revision.collectAsState()
    val error by app.models.error.collectAsState()
    val installed = remember(revision, progress) { app.models.isInstalled(variant) }
    val downloaded = remember(revision, progress) { java.io.File(app.models.modelDir(variant), variant.files[0].name) }
    val notifications = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) { }
    // Host values are plain getters: re-read them on every refresh tick and after our own changes.
    var selected by remember { mutableStateOf(host.whisperModelUri()) }
    var status by remember { mutableStateOf(host.whisperStatus()) }
    LaunchedEffect(tick) { selected = host.whisperModelUri(); status = host.whisperStatus() }
    fun use() { host.useWhisperFile(downloaded.absolutePath); selected = host.whisperModelUri(); status = host.whisperStatus() }
    // A finished download becomes the selected model right away.
    LaunchedEffect(installed) { if (installed && host.whisperModelUri().isEmpty()) use() }
    val usingDownloaded = installed && selected == android.net.Uri.fromFile(downloaded).toString()
    Card(shape = RoundedCornerShape(12.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.GraphicEq, null); Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(tr("Model Whisper", "Whisper model"), style = MaterialTheme.typography.titleSmall)
                    Text(status, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                if (selected.isNotEmpty()) Icon(Icons.Default.CheckCircle, null, tint = MaterialTheme.colorScheme.primary)
            }
            val p = progress
            when {
                p != null && p.id == variant.id -> {
                    LinearProgressIndicator(progress = { if (p.total > 0) (p.bytes.toFloat() / p.total).coerceIn(0f, 1f) else 0f }, modifier = Modifier.fillMaxWidth())
                    Text(String.format(Locale.ROOT, "%d / %d MB", p.bytes / 1_000_000, p.total / 1_000_000), style = MaterialTheme.typography.labelSmall)
                }
                !installed -> Button(enabled = p == null, onClick = {
                    if (android.os.Build.VERSION.SDK_INT >= 33) notifications.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                    app.models.download(variant)
                }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.Download, null); Spacer(Modifier.width(8.dp))
                    Text(tr("Pobierz model Whisper", "Download Whisper model") + " (${variant.sizeBytes / 1_000_000} MB)")
                }
                !usingDownloaded -> OutlinedButton(onClick = { use() }, modifier = Modifier.fillMaxWidth()) {
                    Text(tr("Użyj pobranego modelu", "Use the downloaded model"))
                }
            }
            TextButton(onClick = { host.chooseWhisperModel() }) { Text(tr("Wskaż własny plik .bin", "Choose your own .bin file")) }
        }
    }
    error?.let { e -> AlertDialog(onDismissRequest = { app.models.clearError() }, confirmButton = { TextButton(onClick = { app.models.clearError() }) { Text("OK") } }, text = { Text(e) }) }
}
