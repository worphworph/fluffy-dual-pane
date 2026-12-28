package app.fluffy.ui.screens

import android.content.SharedPreferences
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.SdCard
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.AlertDialogDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.foundation.shape.RoundedCornerShape
import app.fluffy.R
import org.json.JSONObject

/** Stable IDs are independent of Compose vectors, translations, and shortcut order. */
internal object ShortcutIconIds {
    const val DEFAULT = "bookmark"
    val all = listOf(DEFAULT, "folder", "folder_open", "home", "storage", "downloads",
        "documents", "pictures", "music", "movies", "dcim", "cloud", "sd",
        "archive", "folder_zip", "root", "settings")

    fun normalize(id: String?): String = id?.takeIf { it in all } ?: DEFAULT

    fun update(old: Map<String, String>, key: String, icon: String?): Map<String, String> =
        if (icon == null || normalize(icon) == DEFAULT) old - key
        else old + (key to normalize(icon))
}

internal const val SHORTCUT_ICONS_PREF = "shortcut_icons_v1"

internal fun readShortcutIcons(prefs: SharedPreferences): Map<String, String> =
    runCatching {
        val json = JSONObject(prefs.getString(SHORTCUT_ICONS_PREF, "{}") ?: "{}")
        json.keys().asSequence().mapNotNull { key ->
            val icon = ShortcutIconIds.normalize(json.optString(key))
            if (icon == ShortcutIconIds.DEFAULT) null else key to icon
        }.toMap()
    }.getOrDefault(emptyMap())

internal fun encodeShortcutIcons(icons: Map<String, String>): String =
    JSONObject().apply { icons.forEach { (key, icon) -> put(key, icon) } }.toString()

internal fun shortcutIconVector(id: String?): ImageVector = when (ShortcutIconIds.normalize(id)) {
    "folder" -> Icons.Default.Folder
    "folder_open" -> Icons.Default.FolderOpen
    "home" -> Icons.Default.Home
    "storage" -> Icons.Default.Storage
    "downloads" -> Icons.Default.Download
    "documents" -> Icons.Default.Description
    "pictures" -> Icons.Default.Image
    "music" -> Icons.Default.MusicNote
    "movies" -> Icons.Default.Movie
    "dcim" -> Icons.Default.CameraAlt
    "cloud" -> Icons.Default.Cloud
    "sd" -> Icons.Default.SdCard
    "archive" -> Icons.Default.Archive
    "folder_zip" -> Icons.Default.FolderZip
    "root" -> Icons.Default.Security
    "settings" -> Icons.Default.Settings
    else -> Icons.Default.Bookmark
}

private fun shortcutIconLabel(id: String): Int = when (id) {
    "folder", "folder_open" -> R.string.folder
    "home" -> R.string.home
    "storage" -> R.string.storage
    "downloads" -> R.string.downloads
    "documents" -> R.string.documents
    "pictures" -> R.string.pictures
    "music" -> R.string.music
    "movies" -> R.string.movies
    "dcim" -> R.string.dcim
    "cloud" -> R.string.shortcut_icon_cloud
    "sd" -> R.string.shortcut_icon_sd
    "archive", "folder_zip" -> R.string.archive
    "root" -> R.string.root_slash
    "settings" -> R.string.settings
    else -> R.string.bookmarks
}

@Composable
internal fun ShortcutIconDialog(
    selectedId: String?,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val ids = ShortcutIconIds.all
    val columns = 6
    val requesters = remember { List(ids.size) { FocusRequester() } }
    val selectedIndex = ids.indexOf(ShortcutIconIds.normalize(selectedId))
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        LaunchedEffect(Unit) {
            androidx.compose.runtime.withFrameNanos { }
            runCatching { requesters[selectedIndex].requestFocus() }
        }
        Surface(
            modifier = Modifier.widthIn(max = 530.dp).fillMaxWidth(0.94f),
            shape = RoundedCornerShape(12.dp),
            color = AlertDialogDefaults.containerColor,
            contentColor = AlertDialogDefaults.textContentColor,
            tonalElevation = AlertDialogDefaults.TonalElevation
        ) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.quick_change_icon), style = MaterialTheme.typography.titleMedium,
                    color = AlertDialogDefaults.titleContentColor)
                ids.chunked(columns).forEachIndexed { row, rowIds ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        rowIds.forEachIndexed { col, id ->
                            val index = row * columns + col
                            var focused by remember { mutableStateOf(false) }
                            val label = stringResource(shortcutIconLabel(id))
                            Card(
                                onClick = { onSelect(id) },
                                modifier = Modifier.weight(1f).height(70.dp)
                                    .focusRequester(requesters[index])
                                    .onFocusChanged { focused = it.isFocused }
                                    .onPreviewKeyEvent { event ->
                                        val key = event.key
                                        if (key != Key.DirectionLeft && key != Key.DirectionRight &&
                                            key != Key.DirectionUp && key != Key.DirectionDown) return@onPreviewKeyEvent false
                                        if (event.type == KeyEventType.KeyDown) {
                                            val next = when (key) {
                                                Key.DirectionLeft -> if (col > 0) index - 1 else index
                                                Key.DirectionRight -> if (col < columns - 1 && index < ids.lastIndex) index + 1 else index
                                                Key.DirectionUp -> if (row > 0) index - columns else index
                                                Key.DirectionDown -> if ((row + 1) * columns < ids.size) minOf(index + columns, ids.lastIndex) else index
                                                else -> index
                                            }
                                            if (next != index) requesters[next].requestFocus()
                                        }
                                        true
                                    },
                                colors = CardDefaults.cardColors(containerColor = if (focused)
                                    MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHighest)
                            ) {
                                Column(Modifier.fillMaxSize().padding(6.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center) {
                                    Icon(shortcutIconVector(id), contentDescription = label,
                                        modifier = Modifier.size(27.dp), tint = MaterialTheme.colorScheme.primary)
                                    Text(label, style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurface, maxLines = 1,
                                        overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                        repeat(columns - rowIds.size) {
                            androidx.compose.foundation.layout.Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}
