package pl.malcerz.ebookaudioreader

import android.app.Activity
import android.view.ViewGroup
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

/** One row of an action sheet. [icon] is a name from [ActionSheet.icon]. */
class SheetAction @JvmOverloads constructor(
    val icon: String, val title: String, val subtitle: String? = null, val enabled: Boolean = true, val primary: Boolean = false, val onClick: Runnable,
)

/** Rows under an optional small heading. */
class SheetGroup(val label: String?, val actions: List<SheetAction>)

/** Modern bottom sheet with icon rows, used instead of plain list dialogs. */
object ActionSheet {
    private fun icon(name: String): ImageVector = when (name) {
        "camera" -> Icons.Default.PhotoCamera
        "gallery" -> Icons.Default.PhotoLibrary
        "ereader" -> Icons.Default.TabletAndroid
        "paper" -> Icons.AutoMirrored.Filled.MenuBook
        "tts" -> Icons.Default.RecordVoiceOver
        "audio" -> Icons.Default.Headphones
        "folder" -> Icons.Default.FolderOpen
        "copy" -> Icons.Default.ContentCopy
        "search" -> Icons.Default.Search
        "left" -> Icons.Default.ChevronLeft
        "right" -> Icons.Default.ChevronRight
        "check" -> Icons.Default.CheckCircle
        "retry" -> Icons.Default.Refresh
        else -> Icons.Default.Circle
    }

    /**
     * Shows the sheet over [activity]. [title] is large, [quote] (optional) is shown in italics below it,
     * [subtitle] (optional) is a line of explanation.
     */
    @JvmStatic @JvmOverloads
    fun show(activity: Activity, title: String, quote: String?, subtitle: String?, groups: List<SheetGroup>, onDismiss: Runnable? = null) {
        val root = activity.findViewById<ViewGroup>(android.R.id.content)
        val view = ComposeView(activity)
        root.addView(view, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        view.setContent {
            val dark = isSystemInDarkTheme()
            val colors = if (android.os.Build.VERSION.SDK_INT >= 31) {
                if (dark) dynamicDarkColorScheme(activity) else dynamicLightColorScheme(activity)
            } else if (dark) darkColorScheme() else lightColorScheme()
            MaterialTheme(colorScheme = colors) {
                Sheet(title, quote, subtitle, groups) { action ->
                    root.post { root.removeView(view) }
                    if (action != null) action.onClick.run() else onDismiss?.run()
                }
            }
        }
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    private fun Sheet(title: String, quote: String?, subtitle: String?, groups: List<SheetGroup>, close: (SheetAction?) -> Unit) {
        val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val scope = rememberCoroutineScope()
        fun finish(action: SheetAction?) { scope.launch { state.hide() }.invokeOnCompletion { close(action) } }
        ModalBottomSheet(onDismissRequest = { close(null) }, sheetState = state) {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 24.dp, end = 24.dp, bottom = 24.dp)) {
                Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                quote?.let {
                    Spacer(Modifier.height(8.dp))
                    Text("„$it”", style = MaterialTheme.typography.bodyLarge, fontStyle = FontStyle.Italic,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 3, overflow = TextOverflow.Ellipsis)
                }
                subtitle?.let {
                    Spacer(Modifier.height(6.dp))
                    Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                groups.forEach { group ->
                    Spacer(Modifier.height(16.dp))
                    group.label?.let {
                        Text(it.uppercase(UiLanguage.locale()), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(start = 4.dp, bottom = 8.dp))
                    }
                    Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                        Column {
                            group.actions.forEachIndexed { i, action ->
                                if (i > 0) HorizontalDivider(Modifier.padding(start = 72.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .5f))
                                Row(
                                    Modifier.fillMaxWidth().clickable(enabled = action.enabled) { finish(action) }.padding(horizontal = 16.dp, vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    val tint = if (action.primary) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSecondaryContainer
                                    val bg = if (action.primary) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondaryContainer
                                    Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(if (action.enabled) bg else bg.copy(alpha = .4f)), contentAlignment = Alignment.Center) {
                                        Icon(icon(action.icon), null, tint = tint, modifier = Modifier.size(22.dp))
                                    }
                                    Spacer(Modifier.width(16.dp))
                                    Column(Modifier.weight(1f)) {
                                        val alpha = if (action.enabled) 1f else .45f
                                        Text(action.title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface.copy(alpha = alpha))
                                        action.subtitle?.let {
                                            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = alpha))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
