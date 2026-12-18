package pl.malcerz.ebookaudioreader

import android.content.Context
import android.graphics.Bitmap
import android.text.format.DateUtils
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import pl.malcerz.ebookaudioreader.UiLanguage.tr
import java.util.Locale

/** What the library screen needs from the reader activity. */
interface LibraryCallbacks {
    fun closeLibrary()
    fun openFromLibrary(key: String)
    fun addBook()
    fun renameBook(key: String, title: String)
    fun removeBook(key: String)
    fun currentBook(): String?
}

object LibraryScreenHost {
    @JvmStatic fun create(context: Context, callbacks: LibraryCallbacks): ComposeView = ComposeView(context).apply {
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
        setContent {
            val dark = isSystemInDarkTheme()
            val colors = if (android.os.Build.VERSION.SDK_INT >= 31) {
                if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            } else if (dark) darkColorScheme() else lightColorScheme()
            MaterialTheme(colorScheme = colors) { LibraryScreen(context.applicationContext, callbacks) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LibraryScreen(context: Context, host: LibraryCallbacks) {
    val prefs = remember { context.getSharedPreferences("reader", Context.MODE_PRIVATE) }
    var revision by remember { mutableIntStateOf(0) }
    val books = remember(revision) { Library.list(context, prefs) }
    val current = host.currentBook()
    var query by remember { mutableStateOf("") }
    var renaming by remember { mutableStateOf<Library.Entry?>(null) }
    var removing by remember { mutableStateOf<Library.Entry?>(null) }
    val shown = remember(books, query) { if (query.isBlank()) books else books.filter { it.title().contains(query.trim(), ignoreCase = true) } }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(tr("Biblioteka", "Library")) },
                navigationIcon = { IconButton(onClick = { host.closeLibrary() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, tr("Wróć do książki", "Back to book")) } },
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(onClick = { host.addBook() }, icon = { Icon(Icons.Default.Add, null) }, text = { Text(tr("Dodaj książkę", "Add book")) })
        },
    ) { pad ->
        if (books.isEmpty()) {
            Column(Modifier.fillMaxSize().padding(pad).padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Icon(Icons.AutoMirrored.Filled.MenuBook, null, Modifier.size(72.dp), tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.height(16.dp))
                Text(tr("Biblioteka jest pusta", "The library is empty"), style = MaterialTheme.typography.titleLarge)
                Text(tr("Dodaj e-book EPUB, MOBI lub TXT z telefonu.", "Add an EPUB, MOBI or TXT e-book from your phone."),
                    style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            return@Scaffold
        }
        LazyColumn(Modifier.fillMaxSize().padding(pad), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (books.size > 5) item {
                OutlinedTextField(value = query, onValueChange = { query = it }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                    leadingIcon = { Icon(Icons.Default.Search, null) }, placeholder = { Text(tr("Szukaj tytułu", "Search titles")) },
                    shape = RoundedCornerShape(28.dp))
            }
            val reading = shown.firstOrNull { it.key() == current }
            if (reading != null) {
                item { SectionLabel(tr("Czytasz teraz", "Reading now")) }
                item(key = "now:" + reading.key()) { BookCard(context, reading, true, host, onRename = { renaming = it }, onRemove = { removing = it }) }
            }
            val others = shown.filter { it.key() != current }
            if (others.isNotEmpty()) {
                item { SectionLabel(if (reading != null) tr("Pozostałe", "Other books") else tr("Książki", "Books")) }
                items(others, key = { it.key() }) { BookCard(context, it, false, host, onRename = { e -> renaming = e }, onRemove = { e -> removing = e }) }
            }
        }
    }

    renaming?.let { entry ->
        var title by remember(entry) { mutableStateOf(entry.title()) }
        AlertDialog(onDismissRequest = { renaming = null },
            title = { Text(tr("Tytuł", "Title")) },
            text = { OutlinedTextField(value = title, onValueChange = { title = it }, singleLine = true) },
            confirmButton = { TextButton(enabled = title.isNotBlank(), onClick = { host.renameBook(entry.key(), title.trim()); renaming = null; revision++ }) { Text("OK") } },
            dismissButton = { TextButton(onClick = { renaming = null }) { Text(tr("Anuluj", "Cancel")) } })
    }
    removing?.let { entry ->
        AlertDialog(onDismissRequest = { removing = null },
            icon = { Icon(Icons.Default.DeleteOutline, null) },
            title = { Text(tr("Usunąć „", "Remove “") + entry.title() + tr("”?", "”?")) },
            text = { Text(tr("Tekst zostanie usunięty z aplikacji. Pliki audiobooka i model Whisper zostają.", "The text is removed from the app. Audiobook files and the Whisper model stay.")) },
            confirmButton = { TextButton(onClick = { host.removeBook(entry.key()); removing = null; revision++ }) { Text(tr("Usuń", "Remove")) } },
            dismissButton = { TextButton(onClick = { removing = null }) { Text(tr("Anuluj", "Cancel")) } })
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(text, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 8.dp, start = 4.dp))
}

@Composable
private fun BookCard(context: Context, book: Library.Entry, reading: Boolean, host: LibraryCallbacks, onRename: (Library.Entry) -> Unit, onRemove: (Library.Entry) -> Unit) {
    val cover by produceState<Bitmap?>(null, book.key()) { value = withContext(Dispatchers.IO) { Library.cover(context, book.key()) } }
    val audio = remember(book.key()) { Library.hasAudiobook(context, book.key()) }
    var menu by remember { mutableStateOf(false) }
    val colors = if (reading) CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.primaryContainer) else CardDefaults.elevatedCardColors()
    ElevatedCard(onClick = { host.openFromLibrary(book.key()) }, colors = colors, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Cover(book.title(), cover, Modifier.width(if (reading) 76.dp else 60.dp).aspectRatio(2f / 3f))
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(book.title(), style = if (reading) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(DateUtils.getRelativeTimeSpanString(book.opened(), System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS).toString(),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (audio) AssistChip(onClick = {}, label = { Text("Audiobook", fontSize = 11.sp) },
                        leadingIcon = { Icon(Icons.Default.Headphones, null, Modifier.size(14.dp)) }, modifier = Modifier.height(24.dp))
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    LinearProgressIndicator(progress = { (book.progress() / 100f).coerceIn(0f, 1f) }, modifier = Modifier.weight(1f).height(6.dp).clip(RoundedCornerShape(3.dp)))
                    Spacer(Modifier.width(8.dp))
                    Text(String.format(Locale.ROOT, "%.0f%%", book.progress()), style = MaterialTheme.typography.labelMedium)
                }
            }
            Box {
                IconButton(onClick = { menu = true }) { Icon(Icons.Default.MoreVert, tr("Więcej", "More")) }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(text = { Text(tr("Zmień tytuł", "Rename")) }, leadingIcon = { Icon(Icons.Default.Edit, null) }, onClick = { menu = false; onRename(book) })
                    DropdownMenuItem(text = { Text(tr("Usuń z biblioteki", "Remove from library")) }, leadingIcon = { Icon(Icons.Default.DeleteOutline, null) }, onClick = { menu = false; onRemove(book) })
                }
            }
        }
    }
}

/** The book's first picture, or a coloured placeholder with its initials. */
@Composable
private fun Cover(title: String, bitmap: Bitmap?, modifier: Modifier) {
    val shape = RoundedCornerShape(6.dp)
    if (bitmap != null) {
        Image(bitmap.asImageBitmap(), null, contentScale = ContentScale.Crop, modifier = modifier.clip(shape))
        return
    }
    val hue = ((title.hashCode() and 0x7fffffff) % 360).toFloat()
    val top = Color.hsl(hue, .45f, .42f)
    val bottom = Color.hsl((hue + 30f) % 360f, .5f, .28f)
    val initials = title.split(' ', '-', '_').filter { it.isNotBlank() && it[0].isLetterOrDigit() }.take(2).joinToString("") { it.take(1).uppercase() }
    Box(modifier.clip(shape).background(Brush.verticalGradient(listOf(top, bottom))), contentAlignment = Alignment.Center) {
        Text(initials.ifEmpty { "📖" }, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
    }
}
