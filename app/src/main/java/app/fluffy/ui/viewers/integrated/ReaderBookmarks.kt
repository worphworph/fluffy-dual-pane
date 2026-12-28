package app.fluffy.ui.viewers.integrated

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.fluffy.R
import java.security.MessageDigest
import org.json.JSONArray
import org.json.JSONObject

/** The UI/bookmark store depends on these stable opaque locations, not engine APIs. */
internal enum class ReaderPositionKind { PDF_PAGE, READIUM_LOCATOR, FOLIATE_CFI }

internal data class ReaderPosition(val kind: ReaderPositionKind, val value: String) {
    fun pageIndex(): Int? = value.toIntOrNull()?.takeIf { kind == ReaderPositionKind.PDF_PAGE && it >= 0 }
    fun isValid(): Boolean = when (kind) {
        ReaderPositionKind.PDF_PAGE -> pageIndex() != null
        else -> value.isNotBlank()
    }
    companion object {
        fun pdfPage(page: Int) = ReaderPosition(ReaderPositionKind.PDF_PAGE, page.toString())
    }
}
internal data class ReaderBookmark(val position: ReaderPosition, val title: String = "")

internal object ReaderBookmarkList {
    fun add(items: List<ReaderBookmark>, bookmark: ReaderBookmark): List<ReaderBookmark> =
        if (!bookmark.position.isValid() || items.any { it.position == bookmark.position }) items
        else items + bookmark
    fun remove(items: List<ReaderBookmark>, position: ReaderPosition): List<ReaderBookmark> =
        items.filterNot { it.position == position }
    fun forKind(items: List<ReaderBookmark>, kind: ReaderPositionKind): List<ReaderBookmark> =
        items.filter { it.position.kind == kind }
}

/** App-private local storage, independent of file-manager shortcuts and bookmarks. */
internal class ReaderBookmarkStore(context: Context, documentId: String) {
    private val prefs = context.getSharedPreferences("reader_bookmarks_v1", Context.MODE_PRIVATE)
    private val key = MessageDigest.getInstance("SHA-256").digest(documentId.toByteArray(Charsets.UTF_8))
        .joinToString("") { "%02x".format(it.toInt() and 0xff) }

    fun list(): List<ReaderBookmark> = synchronized(lock) { read() }

    fun add(bookmark: ReaderBookmark): List<ReaderBookmark> = synchronized(lock) {
        ReaderBookmarkList.add(read(), bookmark).also(::write)
    }
    fun remove(position: ReaderPosition): List<ReaderBookmark> = synchronized(lock) {
        ReaderBookmarkList.remove(read(), position).also(::write)
    }
    private fun read(): List<ReaderBookmark> = runCatching {
        val array = JSONArray(prefs.getString(key, "[]") ?: "[]")
        (0 until array.length()).mapNotNull { index ->
            val obj = array.optJSONObject(index) ?: return@mapNotNull null
            val kind = runCatching { ReaderPositionKind.valueOf(obj.optString("kind")) }.getOrNull()
                ?: return@mapNotNull null
            val position = ReaderPosition(kind, obj.optString("value"))
            if (!position.isValid()) null else ReaderBookmark(position, obj.optString("title"))
        }
    }.getOrDefault(emptyList())
    private fun write(bookmarks: List<ReaderBookmark>) {
        val array = JSONArray()
        bookmarks.forEach { item ->
            array.put(JSONObject().put("kind", item.position.kind.name)
                .put("value", item.position.value).put("title", item.title))
        }
        prefs.edit().putString(key, array.toString()).apply()
    }
    companion object { private val lock = Any() }
}

/** Existing Fluffy viewer overflow: do not add another toolbar icon or focus target. */
@Composable
internal fun ReaderFeatureMenuItem(
    icon: ImageVector,
    label: Int,
    closeMenu: () -> Unit,
    enabled: Boolean = true,
    action: () -> Unit
) {
    DropdownMenuItem(
        text = { Text(stringResource(label)) },
        leadingIcon = { Icon(icon, contentDescription = null) },
        enabled = enabled,
        onClick = { closeMenu(); action() }
    )
}

@Composable
internal fun ReaderBookmarkMenuItem(closeMenu: () -> Unit, enabled: Boolean = true, action: () -> Unit) =
    ReaderFeatureMenuItem(Icons.Filled.Bookmark, R.string.reader_bookmarks, closeMenu, enabled, action)

@Composable
internal fun ReaderBookmarksForDocument(
    documentId: String,
    currentPosition: ReaderPosition,
    currentTitle: String = "",
    onOpen: (ReaderPosition) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val store = remember(context, documentId) { ReaderBookmarkStore(context, documentId) }
    var all by remember(store) { mutableStateOf(store.list()) }
    val items = ReaderBookmarkList.forKind(all, currentPosition.kind)
    val addFocus = remember { FocusRequester() }
    val alreadySaved = items.any { it.position == currentPosition }
    LaunchedEffect(Unit) { if (!alreadySaved) runCatching { addFocus.requestFocus() } }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.reader_bookmarks)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    modifier = Modifier.fillMaxWidth().focusRequester(addFocus),
                    onClick = { all = store.add(ReaderBookmark(currentPosition, currentTitle)) },
                    enabled = currentPosition.isValid() && !alreadySaved
                ) {
                    Text(stringResource(if (alreadySaved) R.string.reader_bookmark_saved else R.string.reader_bookmark_add))
                }
                if (items.isEmpty()) Text(stringResource(R.string.reader_bookmarks_empty))
                LazyColumn(Modifier.heightIn(max = 280.dp)) {
                    items(items, key = { it.position.value }) { bookmark ->
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            val label = bookmark.position.pageIndex()?.let {
                                stringResource(R.string.reader_bookmark_page, it + 1)
                            } ?: bookmark.title.ifBlank { stringResource(R.string.reader_bookmark_location) }
                            TextButton(
                                modifier = Modifier.weight(1f),
                                onClick = { onDismiss(); onOpen(bookmark.position) }
                            ) { Text(label, maxLines = 2, overflow = TextOverflow.Ellipsis) }
                            IconButton(onClick = { all = store.remove(bookmark.position) }) {
                                Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.reader_bookmark_remove))
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) } }
    )
}
