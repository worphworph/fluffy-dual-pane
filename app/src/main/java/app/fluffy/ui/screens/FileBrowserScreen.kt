package app.fluffy.ui.screens

import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.width
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.Dialog
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.os.StatFs
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.app.Activity
import androidx.compose.ui.platform.LocalView
import app.fluffy.helper.imageViewerIntent
import app.fluffy.ui.viewers.ImageViewerActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.DriveFileMove
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SdCard
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AlertDialogDefaults
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.foundation.focusable
import androidx.compose.foundation.focusGroup
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.documentfile.provider.DocumentFile
import app.fluffy.R
import app.fluffy.data.repository.Bookmark
import app.fluffy.io.FileSystemAccess
import app.fluffy.io.ShellEntry
import app.fluffy.io.ShellIo
import app.fluffy.helper.DeviceUtils
import app.fluffy.helper.cardAsFocusGroup
import app.fluffy.ui.components.AlertBanner
import app.fluffy.ui.components.AlertBannerManager
import app.fluffy.ui.components.ConfirmationDialog
import app.fluffy.ui.components.FileGridItem
import app.fluffy.ui.components.FileListRow
import app.fluffy.ui.components.DialogCloseButton
import app.fluffy.ui.components.DpadReleaseGate
import app.fluffy.ui.components.DoubleUpGate
import app.fluffy.ui.components.ItemPropertiesDialog
import app.fluffy.ui.components.RowModel
import app.fluffy.ui.components.PaneRole
import app.fluffy.ui.components.TvDialogScrollBox
import app.fluffy.ui.components.toRowModel
import app.fluffy.ui.dialogs.AddBookmarkDialog
import app.fluffy.ui.viewers.DirectoryImageSelection
import app.fluffy.ui.viewers.DirectoryImageEntry
import app.fluffy.viewmodel.BrowseLocation
import app.fluffy.viewmodel.FileBrowserState
import app.fluffy.util.UiFormat.formatDate
import app.fluffy.util.UiFormat.formatSize
import app.fluffy.viewmodel.QuickAccessItem
import app.fluffy.archive.ArchiveEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koin.compose.koinInject
import java.io.File

data class ZipCreateRequest(
    val sources: List<Uri>,
    val targetDir: Uri? = null,
    val outName: String,
    val password: String?,
    val encryption: ArchiveEngine.ZipEncryption,
    val comment: String?,
    val splitBytes: Long?,
    val overwrite: Boolean,
)

val ArchiveEngine.ZipEncryption.labelRes: Int
    get() = when (this) {
        ArchiveEngine.ZipEncryption.NONE -> R.string.zip_encryption_none
        ArchiveEngine.ZipEncryption.ZIP_CRYPTO -> R.string.zip_encryption_zipcrypto
        ArchiveEngine.ZipEncryption.AES_128 -> R.string.zip_encryption_aes128
        ArchiveEngine.ZipEncryption.AES_192 -> R.string.zip_encryption_aes192
        ArchiveEngine.ZipEncryption.AES_256 -> R.string.zip_encryption_aes256
    }

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun FileBrowserScreen(
    state: FileBrowserState,
    isPickerMode: Boolean = false,
    onPickFile: (Uri) -> Unit = {},
    onPickRoot: (() -> Unit)? = null,
    onOpenDir: (Uri) -> Unit,
    onBack: () -> Unit,
    onExtractArchive: (Uri, Uri) -> Unit,
    onCreateZip: (ZipCreateRequest) -> Unit,
    taskMode: Boolean = false,
    zipSplitEnabled: Boolean = false,
    onZipSplitEnabledChange: (Boolean) -> Unit = {},
    onOpenSettings: () -> Unit,
    onOpenTasks: () -> Unit,
    onAddBookmark: (String) -> Unit = {},
    onOpenContent: (Uri, String) -> Unit = { _, _ -> },
    openDirectoryImages: Boolean = false,
    onOpenWith: (Uri, String) -> Unit = { _, _ -> },
    onOpenArchive: (Uri) -> Unit,
    onOpenRecursiveSearch: (Uri) -> Unit = {},
    onOpenDuplicates: (Uri) -> Unit = {},
    onOpenTrash: () -> Unit = {},
    onTrashSelected: (List<Uri>) -> Unit = {},
    trashEnabled: Boolean = false,
    onCopySelected: (List<Uri>) -> Unit = {},
    onMoveSelected: (List<Uri>) -> Unit = {},
    onDeleteSelected: (List<Uri>) -> Unit = {},
    onShareSelected: (List<Uri>) -> Unit = {},
    onPasteClipboard: (String) -> Unit = {},
    singleRemote: Boolean = false,
    onStageFileClipboard: (List<Uri>, Uri, Boolean) -> Unit = { _, _, _ -> },
    canPasteFiles: Boolean = false,
    onPasteFiles: (Uri) -> Unit = {},
    onRenameOne: (Uri, String, String) -> Unit = { _, _, _ -> },
    onCreate7z: (List<Uri>, String, String?, Uri?, Boolean) -> Unit = { _, _, _, _, _ -> },
    onOpenFile: (File) -> Unit = {},
    onQuickAccessClick: (QuickAccessItem) -> Unit = {},
    onBookmarkClick: (Bookmark) -> Unit = {},
    onRemoveBookmark: (Bookmark) -> Unit = {},
    customBookmarks: List<Bookmark> = emptyList(),
    onRequestPermission: () -> Unit = {},
    onShowQuickAccess: () -> Unit = {},
    onCreateFolder: (String) -> Unit = {},
    onCreateFile: (String) -> Unit = {},
    onCreatedItemHandled: () -> Unit = {},
    showFileCount: Boolean = true,
    showStorageInfo: Boolean = true,
    viewMode: Int = 0,
    showThumbnails: Boolean = true,
    onViewModeChange: (Int) -> Unit = {},

    pickFolderMode: Boolean = false,
    pickFolderTitle: String = "Choose destination folder",
    onPickFolder: (Uri) -> Unit = {},
    onCancelPickFolder: () -> Unit = {},

    isTreePickMode: Boolean = false,
    isCreateDocumentMode: Boolean = false,
    createDocumentInitialName: String? = null,
    onPickTreeFolder: (Uri) -> Unit = {},
    onCancelTreePick: () -> Unit = {},
    onCreateDocumentConfirmed: (Uri, String) -> Unit = { _, _ -> },
    backEnabled: Boolean = true,
    directTransfer: Boolean = false,
    paneRole: PaneRole = PaneRole.SINGLE,
    onSwitchPane: () -> Unit = {},
    onQuickCross: (QuickPaneCross) -> Unit = { onSwitchPane() },
    incomingQuickCross: QuickPaneCross? = null,
    onQuickCrossConsumed: () -> Unit = {},
    paneContentFocus: FocusRequester? = null,
    toolbarSessionOpen: Boolean = false,
    onToolbarSessionChanged: (Boolean) -> Unit = {},
    toolbarFirstFocus: FocusRequester? = null,
    toolbarLastFocus: FocusRequester? = null,
    onCrossToolbar: () -> Unit = {},
    onExitApp: (() -> Unit)? = null,
) {
    val shellIo: ShellIo = koinInject()
    val safIo: app.fluffy.io.SafIo = koinInject()

    val currentLocation = state.currentLocation
    val singleRemoteList = singleRemote && paneRole == PaneRole.SINGLE && viewMode != 1 &&
        !isPickerMode && !pickFolderMode && !isTreePickMode && !isCreateDocumentMode
    val singleRemoteQa = singleRemote && paneRole == PaneRole.SINGLE && currentLocation is BrowseLocation.QuickAccess &&
        !isPickerMode && !pickFolderMode && !isTreePickMode && !isCreateDocumentMode
    val remoteList = paneRole != PaneRole.SINGLE || singleRemoteList
    val canUp = state.stack.size > 1
    val canGoBack = currentLocation != null && currentLocation !is BrowseLocation.QuickAccess

    val context = LocalContext.current
    val quickPrefs = remember(context) { context.getSharedPreferences("quick_access_layout", Context.MODE_PRIVATE) }
    var hiddenQuickKeys by remember { mutableStateOf(quickPrefs.getStringSet("hidden", emptySet()).orEmpty().toSet()) }
    var pinnedBookmarkKeys by remember { mutableStateOf(quickPrefs.getStringSet("pinned", emptySet()).orEmpty().toSet()) }
    var quickShortcuts by remember { mutableStateOf(readQuickShortcuts(quickPrefs)) }
    var shortcutIcons by remember { mutableStateOf(readShortcutIcons(quickPrefs)) }
    var shortcutIconColors by remember { mutableStateOf(readShortcutIconColors(quickPrefs)) }
    var shortcutRecentColors by remember { mutableStateOf(readShortcutRecentColors(quickPrefs)) }
    var shortcutIconTarget by remember { mutableStateOf<QuickTileTarget?>(null) }
    var shortcutBackgroundTarget by remember { mutableStateOf<QuickTileTarget?>(null) }
    var shortcutBackgrounds by remember { mutableStateOf(readQuickBackgroundColors(quickPrefs)) }
    var migratedQuickKeys by remember { mutableStateOf(quickPrefs.getStringSet("migrated_shortcuts", emptySet()).orEmpty().toSet()) }
    var shortcutOrder by remember { mutableStateOf(readQuickOrder(quickPrefs, "shortcut_order")) }
    var bookmarkOrder by remember { mutableStateOf(readQuickOrder(quickPrefs, "bookmark_order")) }
    var focusedQuickTile by remember { mutableStateOf<QuickTileTarget?>(null) }
    var focusedQuickRequester by remember { mutableStateOf<FocusRequester?>(null) }
    var movingQuickTile by remember { mutableStateOf<QuickTileTarget?>(null) }
    var quickMovePreview by remember { mutableStateOf<List<String>?>(null) }
    var removeBookmarkTarget by remember { mutableStateOf<Bookmark?>(null) }
    DisposableEffect(quickPrefs) {
        val listener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { prefs, key ->
            if (key == "hidden") hiddenQuickKeys = prefs.getStringSet("hidden", emptySet()).orEmpty().toSet()
            if (key == "pinned") pinnedBookmarkKeys = prefs.getStringSet("pinned", emptySet()).orEmpty().toSet()
            if (key == "shortcuts_v2") quickShortcuts = readQuickShortcuts(prefs)
            if (key == SHORTCUT_ICONS_PREF) shortcutIcons = readShortcutIcons(prefs)
            if (key == SHORTCUT_ICON_COLORS_PREF) shortcutIconColors = readShortcutIconColors(prefs)
            if (key == QUICK_BACKGROUND_COLORS_PREF) shortcutBackgrounds = readQuickBackgroundColors(prefs)
            if (key == SHORTCUT_ICON_RECENT_COLORS_PREF) shortcutRecentColors = readShortcutRecentColors(prefs)
            if (key == "migrated_shortcuts") migratedQuickKeys = prefs.getStringSet("migrated_shortcuts", emptySet()).orEmpty().toSet()
            if (key == "shortcut_order") shortcutOrder = readQuickOrder(prefs, key)
            if (key == "bookmark_order") bookmarkOrder = readQuickOrder(prefs, key)
        }
        quickPrefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose { quickPrefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    fun saveShortcutAppearance(target: QuickTileTarget, iconId: String?, colorId: String?, rememberCustom: Boolean = false) {
        // Read both current maps so independent pane edits do not overwrite one another.
        val key = target.appearanceKey
        shortcutIcons = ShortcutIconIds.update(readShortcutIcons(quickPrefs), key, iconId)
        shortcutIconColors = ShortcutIconColorIds.update(readShortcutIconColors(quickPrefs), key, colorId)
        val editor = quickPrefs.edit()
            .putString(SHORTCUT_ICONS_PREF, encodeShortcutIcons(shortcutIcons))
            .putString(SHORTCUT_ICON_COLORS_PREF, encodeShortcutIconColors(shortcutIconColors))
        if (rememberCustom) {
            shortcutRecentColors = ShortcutIconColorIds.recent(readShortcutRecentColors(quickPrefs), colorId)
            editor.putString(SHORTCUT_ICON_RECENT_COLORS_PREF, encodeShortcutRecentColors(shortcutRecentColors))
        }
        editor.apply()
    }
    fun saveQuickBackground(target: QuickTileTarget, value: String?, rememberCustom: Boolean = false) {
        shortcutBackgrounds = ShortcutIconColorIds.update(readQuickBackgroundColors(quickPrefs), target.appearanceKey, value)
        val editor = quickPrefs.edit().putString(QUICK_BACKGROUND_COLORS_PREF, encodeShortcutIconColors(shortcutBackgrounds))
        if (rememberCustom) {
            shortcutRecentColors = ShortcutIconColorIds.recent(readShortcutRecentColors(quickPrefs), value)
            editor.putString(SHORTCUT_ICON_RECENT_COLORS_PREF, encodeShortcutRecentColors(shortcutRecentColors))
        }
        editor.apply()
    }
    fun resetQuickAppearance(target: QuickTileTarget) {
        saveShortcutAppearance(target, null, null)
        saveQuickBackground(target, null)
    }
    fun saveQuickShortcuts(shortcuts: List<Bookmark>) {
        quickShortcuts = shortcuts
        quickPrefs.edit().putString("shortcuts_v2", encodeQuickShortcuts(shortcuts)).apply()
    }
    LaunchedEffect(customBookmarks, pinnedBookmarkKeys, migratedQuickKeys) {
        val legacy = customBookmarks.filter { quickBookmarkKey(it) in pinnedBookmarkKeys && quickBookmarkKey(it) !in migratedQuickKeys }
        if (legacy.isNotEmpty()) {
            val keys = legacy.map(::quickBookmarkKey)
            val saved = (quickShortcuts + legacy).distinctBy(::quickBookmarkKey)
            quickShortcuts = saved
            migratedQuickKeys = migratedQuickKeys + keys
            quickPrefs.edit().putString("shortcuts_v2", encodeQuickShortcuts(saved))
                .putStringSet("migrated_shortcuts", migratedQuickKeys).apply()
        }
    }
    fun currentQuickBookmark(name: String): Bookmark? {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return null
        return when (val loc = currentLocation) {
            is BrowseLocation.FileSystem -> Bookmark(trimmed, loc.file.absolutePath, "file")
            is BrowseLocation.SAF -> { val uri = state.currentDir ?: loc.uri; Bookmark(trimmed, uri.toString(), uri.scheme) }
            else -> null
        }
    }
    fun removeQuickTile(target: QuickTileTarget) {
        when (target) {
            is QuickTileTarget.System -> {
                hiddenQuickKeys = hiddenQuickKeys + quickAccessKey(target.item)
                quickPrefs.edit().putStringSet("hidden", hiddenQuickKeys).apply()
            }
            is QuickTileTarget.Shortcut -> {
                saveQuickShortcuts(quickShortcuts.filterNot { quickBookmarkKey(it) == quickBookmarkKey(target.bookmark) })
                resetQuickAppearance(target)
            }
            is QuickTileTarget.Saved -> removeBookmarkTarget = target.bookmark
        }
    }
    fun moveQuickTile(target: QuickTileTarget): Boolean {
        val origin = movingQuickTile ?: return false
        if (origin.isBookmark != target.isBookmark) return true
        val keys = if (origin.isBookmark) {
            orderedQuickKeys(customBookmarks.filterNot { quickBookmarkKey(it) in pinnedBookmarkKeys }.map { QuickTileTarget.Saved(it).key }, bookmarkOrder)
        } else {
            orderedQuickKeys(
                state.quickAccessItems.distinctBy(::quickAccessKey).filterNot { quickAccessKey(it) in hiddenQuickKeys }.map { QuickTileTarget.System(it).key } +
                    quickShortcuts.map { QuickTileTarget.Shortcut(it).key }, shortcutOrder)
        }
        val from = keys.indexOf(origin.key)
        val to = keys.indexOf(target.key)
        if (from >= 0 && to >= 0) {
            val preview = quickMovePreview
            val reordered = if (preview != null && preview.size == keys.size && preview.toSet() == keys.toSet()) preview
                else keys.toMutableList().apply { add(to, removeAt(from)) }.toList()
            if (origin.isBookmark) bookmarkOrder = reordered else shortcutOrder = reordered
            quickPrefs.edit().putString(if (origin.isBookmark) "bookmark_order" else "shortcut_order", org.json.JSONArray(reordered).toString()).apply()
        }
        movingQuickTile = null
        quickMovePreview = null
        return true
    }
    var addBookmarkToQuickAccess by remember { mutableStateOf(false) }

    val selected = state.selectedItems
    val currentDirKey = when (val loc = currentLocation) {
        is BrowseLocation.FileSystem -> "file:${loc.file.absolutePath}"
        is BrowseLocation.SAF -> "saf:${loc.uri}"
        else -> "qa"
    }
    // Each composed browser pane owns its own activity-result launcher and pending directory.
    var imageViewerOriginDir by rememberSaveable { mutableStateOf<String?>(null) }
    var imageReturnUri by rememberSaveable { mutableStateOf<String?>(null) }
    val browserView = LocalView.current
    val imageViewerLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK && imageViewerOriginDir == currentDirKey) {
            imageReturnUri = result.data?.getStringExtra(ImageViewerActivity.EXTRA_LAST_VIEWED_URI)
        }
        imageViewerOriginDir = null
    }
    val selectedFiles = remember(currentDirKey) { mutableStateListOf<File>() }
    LaunchedEffect(currentDirKey) {
        selectedFiles.clear()
    }
    var contextTargets by remember(currentDirKey) { mutableStateOf<List<Uri>>(emptyList()) }
    var contextName by remember(currentDirKey) { mutableStateOf("") }
    var showFileContext by remember(currentDirKey) { mutableStateOf(false) }
    var contextDeleteTargets by remember(currentDirKey) { mutableStateOf<List<Uri>>(emptyList()) }
    var contextOriginFocus by remember(currentDirKey) { mutableStateOf<FocusRequester?>(null) }
    var lastListFocus by remember(currentDirKey) { mutableStateOf<FocusRequester?>(null) }
    var topBarReturnFocus by remember(currentDirKey) { mutableStateOf<FocusRequester?>(null) }
    LaunchedEffect(toolbarSessionOpen) { if (!toolbarSessionOpen) topBarReturnFocus = null }
    var requestTopBar by remember { mutableStateOf(false) }
    val localOverflowFocus = remember { FocusRequester() }
    val overflowFocus = toolbarLastFocus ?: localOverflowFocus
    fun openToolbarFrom(origin: FocusRequester?) {
        topBarReturnFocus = origin
        onToolbarSessionChanged(true)
        requestTopBar = true
    }
    LaunchedEffect(requestTopBar) {
        if (requestTopBar) {
            runCatching { overflowFocus.requestFocus() }
            requestTopBar = false
        }
    }
    var showZipNameDialog by remember { mutableStateOf(false) }
    var show7zDialog by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<Uri?>(null) }
    var renameOriginalName by remember { mutableStateOf("") }
    var showRenameDialog by remember { mutableStateOf(false) }
    var renameTextFieldValue by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue("")) }
    var showNewFolderDialog by remember { mutableStateOf(false) }
    var showNewFileDialog by remember { mutableStateOf(false) }
    var showPasteClipboardDialog by remember { mutableStateOf(false) }
    var createMenuExpanded by remember { mutableStateOf(false) }
    var overflowMenuExpanded by remember { mutableStateOf(false) }
    var showAddBookmarkDialog by remember { mutableStateOf(false) }
    var pendingBookmarkName by remember { mutableStateOf("") }
    var showStorageInfoDialog by remember { mutableStateOf(false) }
    var showPropertiesDialog by remember { mutableStateOf(false) }
    var propertiesUris by remember { mutableStateOf<List<Uri>>(emptyList()) }

    val scope = rememberCoroutineScope()
    var showCtaBanner by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        showCtaBanner = AlertBannerManager.shouldShowBanner(context)
    }

    var pendingZipRequest by remember { mutableStateOf<ZipCreateRequest?>(null) }
    var pending7zName by remember { mutableStateOf<String?>(null) }
    var pending7zPwd by remember { mutableStateOf<String?>(null) }
    var showOverwriteConfirm by remember { mutableStateOf(false) }
    var overwriteMessage by remember { mutableStateOf("") }

    val currentDirUri: Uri? = when (currentLocation) {
        is BrowseLocation.FileSystem -> Uri.fromFile(currentLocation.file)
        is BrowseLocation.SAF -> state.currentDir
        else -> null
    }

    var backFocusUri by remember { mutableStateOf<Uri?>(null) }
    var backFromDirKey by remember { mutableStateOf<String?>(null) }
    var backFocusReady by remember { mutableStateOf(false) }
    fun goBackWithFocus() {
        if (remoteList) {
            backFocusUri = currentDirUri
            backFromDirKey = currentDirKey
            backFocusReady = false
        }
        onBack()
    }

    val selectionAllowed = true
    val anySelected = selectionAllowed && (selected.isNotEmpty() || selectedFiles.isNotEmpty())

    val isShellDir = state.currentDir?.scheme in listOf("root", "shizuku", "sftp", "ftp", "smb", "webdav")
    val isFileSystemDir = state.currentLocation is BrowseLocation.FileSystem

    var searchActive by rememberSaveable(currentDirKey) { mutableStateOf(false) }
    var searchQuery by rememberSaveable(currentDirKey) { mutableStateOf("") }

    val filterQuery = searchQuery.trim()
    val isFiltering = filterQuery.isNotEmpty()

    // Filtering is done on the source lists, before RowModel mapping, so the
    // per-item stat calls in toRowModel() stay lazy inside the list item scope.
    val visibleNames: String? = remember(filterQuery) {
        if (filterQuery.isEmpty()) null else filterQuery.lowercase()
    }

    val fileRows: List<File> = remember(state.fileItems, visibleNames, state.directoryContentRevision) {
        if (visibleNames == null) state.fileItems else state.fileItems.filter { it.name.lowercase().contains(visibleNames) }
    }
    val shellRows: List<ShellEntry> = remember(state.shellItems, visibleNames) {
        if (visibleNames == null) state.shellItems else state.shellItems.filter { it.name.lowercase().contains(visibleNames) }
    }
    val docRows: List<DocumentFile> = remember(state.items, visibleNames) {
        if (visibleNames == null) state.items else state.items.filter { (it.name ?: "").lowercase().contains(visibleNames) }
    }

    val browseCount: Int
    val visibleCount: Int
    when {
        isFileSystemDir -> { browseCount = state.fileItems.size; visibleCount = fileRows.size }
        state.currentLocation is BrowseLocation.SAF && isShellDir -> { browseCount = state.shellItems.size; visibleCount = shellRows.size }
        state.currentLocation is BrowseLocation.SAF -> { browseCount = state.items.size; visibleCount = docRows.size }
        else -> { browseCount = 0; visibleCount = 0 }
    }
    val totalCount = browseCount
    val isEmptyFolder = browseCount == 0

    fun closeSearch() {
        searchActive = false
        searchQuery = ""
    }

    BackHandler(enabled = backEnabled && searchActive) {
        closeSearch()
    }

    BackHandler(enabled = backEnabled && canGoBack && !searchActive) {
        goBackWithFocus()
    }

    BackHandler(enabled = backEnabled && currentLocation is BrowseLocation.QuickAccess && !searchActive &&
        !isPickerMode && !pickFolderMode && !isTreePickMode && !isCreateDocumentMode) {
        movingQuickTile = null
        quickMovePreview = null
    }

    val totalItems = if (isFiltering) visibleCount else totalCount
    val allSelected = (selected.size + selectedFiles.size) == totalItems && totalItems > 0
    // Do not let Android's spatial focus jump from a file row to either toolbar.
    val toolbarFocusAllowed = paneRole == PaneRole.SINGLE || (toolbarSessionOpen && backEnabled)
    val toolbarFocusModifier = Modifier.focusProperties { canFocus = toolbarFocusAllowed }
    val firstToolbarModifier = toolbarFocusModifier
        .then(if (toolbarFirstFocus != null) Modifier.focusRequester(toolbarFirstFocus) else Modifier)
        .onPreviewKeyEvent { event ->
            if (paneRole != PaneRole.SINGLE && event.key == Key.DirectionLeft) {
                true
            } else false
        }
    val lastToolbarModifier = toolbarFocusModifier
        .focusRequester(overflowFocus)
        .onPreviewKeyEvent { event ->
            if (paneRole != PaneRole.SINGLE && event.key == Key.DirectionRight) {
                true
            } else false
        }

    fun toggleSelectAll() {
        if (!selectionAllowed) return
        if (allSelected) {
            selected.clear()
            selectedFiles.clear()
            return
        }
        selected.clear()
        selectedFiles.clear()
        if (isFileSystemDir) {
            selectedFiles.addAll(fileRows)
        } else if (isShellDir) {
            selected.addAll(shellRows.map { it.uri })
        } else {
            selected.addAll(docRows.map { it.uri })
        }
    }

    fun uriChildExists(parent: Uri, name: String): Boolean {
        return runCatching { safIo.childExists(parent, name) }.getOrDefault(false)
    }

    fun confirmOrCreateZip(
        name: String,
        pwd: String? = null,
        encryption: ArchiveEngine.ZipEncryption = ArchiveEngine.ZipEncryption.NONE,
        comment: String? = null,
        splitBytes: Long? = null
    ) {
        val dir = currentDirUri ?: return
        val sources = contextTargets.ifEmpty { selected + selectedFiles.map { Uri.fromFile(it) } }
        val fixedName = if (splitBytes != null && !name.endsWith(".zip", ignoreCase = true)) {
            "$name.zip"
        } else {
            name
        }
        val request = ZipCreateRequest(
            sources = sources,
            targetDir = dir,
            outName = fixedName,
            password = pwd?.ifBlank { null },
            encryption = encryption,
            comment = comment?.ifBlank { null },
            splitBytes = splitBytes,
            overwrite = false
        )
        if (!taskMode && uriChildExists(dir, fixedName)) {
            pendingZipRequest = request
            overwriteMessage = "A file named \"$fixedName\" already exists here. Overwrite it?"
            showOverwriteConfirm = true
        } else {
            onCreateZip(request)
            selected.clear(); selectedFiles.clear(); contextTargets = emptyList()
        }
    }

    fun confirmOrCreate7z(name: String, pwd: String?) {
        val dir = currentDirUri ?: return
        val sources = contextTargets.ifEmpty { selected + selectedFiles.map { Uri.fromFile(it) } }
        if (!taskMode && uriChildExists(dir, name)) {
            pending7zName = name
            pending7zPwd = pwd
            overwriteMessage = "A file named \"$name\" already exists here. Overwrite it?"
            showOverwriteConfirm = true
        } else {
            onCreate7z(sources, name, pwd?.ifBlank { null }, dir, false)
            selected.clear(); selectedFiles.clear(); contextTargets = emptyList()
        }
    }

    Scaffold(
        topBar = {
            Column {
                if (showCtaBanner) {
                    AlertBanner(
                        text = stringResource(R.string.cta_banner),
                        linkText = stringResource(R.string.learn_more),
                        url = "https://keepandroidopen.org",
                        onDismiss = {
                            showCtaBanner = false
                            scope.launch { AlertBannerManager.dismissBanner() }
                        }
                    )
                }
                TopAppBar(
                    modifier = Modifier.onPreviewKeyEvent { event ->
                        val returnFocus = topBarReturnFocus ?: lastListFocus ?: paneContentFocus
                        if ((remoteList || singleRemoteQa) && toolbarSessionOpen && event.key == Key.DirectionDown) {
                            if (event.type == KeyEventType.KeyUp) {
                                topBarReturnFocus = null
                                onToolbarSessionChanged(false)
                                val returned = runCatching { returnFocus?.requestFocus() == true }.getOrDefault(false)
                                if (!returned) runCatching { paneContentFocus?.requestFocus() }
                            }
                            true
                        } else false
                    },
                    title = {
                        Text(
                            text = when (currentLocation) {
                                is BrowseLocation.FileSystem -> currentLocation.file.absolutePath
                                is BrowseLocation.SAF -> state.currentDir?.toString() ?: stringResource(R.string.saf_location)
                                is BrowseLocation.QuickAccess -> stringResource(R.string.quick_access)
                                null -> stringResource(R.string.select_a_location)
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    navigationIcon = {
                        if (canUp) {
                            IconButton(onClick = ::goBackWithFocus, modifier = firstToolbarModifier) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, null)
                            }
                        } else {
                            IconButton(onClick = onShowQuickAccess, modifier = firstToolbarModifier) {
                                Icon(Icons.Default.Home, contentDescription = stringResource(R.string.home))
                            }
                        }
                    },
                    actions = {
                        if (currentLocation !is BrowseLocation.QuickAccess) {
                            // Create dropdown menu (New File / New Folder)
                            if (!pickFolderMode) {
                                Box {
                                    IconButton(onClick = { createMenuExpanded = true }, modifier = toolbarFocusModifier) {
                                        Icon(Icons.Default.CreateNewFolder, contentDescription = stringResource(R.string.create))
                                    }
                                    DropdownMenu(
                                        expanded = createMenuExpanded,
                                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                                        onDismissRequest = { createMenuExpanded = false }
                                    ) {
                                        DropdownMenuItem(
                                            text = { Text(stringResource(R.string.new_folder)) },
                                            leadingIcon = { Icon(Icons.Default.CreateNewFolder, null) },
                                            onClick = {
                                                createMenuExpanded = false
                                                showNewFolderDialog = true
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text(stringResource(R.string.new_file)) },
                                            leadingIcon = { Icon(Icons.Default.Description, null) },
                                            onClick = {
                                                createMenuExpanded = false
                                                showNewFileDialog = true
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text(stringResource(R.string.paste_from_clipboard)) },
                                            leadingIcon = { Icon(Icons.Default.ContentCopy, null) },
                                            onClick = {
                                                createMenuExpanded = false
                                                showPasteClipboardDialog = true
                                            }
                                        )
                                    }
                                }
                            }
                            if (totalCount > 0) {
                                IconButton(onClick = { searchActive = true }, modifier = toolbarFocusModifier) {
                                    Icon(Icons.Default.Search, contentDescription = stringResource(R.string.search))
                                }
                            }
                        }
                        if (showStorageInfo &&
                            currentLocation is BrowseLocation.QuickAccess &&
                            state.canAccessFileSystem
                        ) {
                            IconButton(onClick = { showStorageInfoDialog = true }, modifier = toolbarFocusModifier) {
                                Icon(
                                    Icons.Default.Info,
                                    contentDescription = stringResource(R.string.storage_info)
                                )
                            }
                        }
                        IconButton(onClick = onOpenSettings, modifier = toolbarFocusModifier) {
                                Icon(Icons.Default.Settings, contentDescription = stringResource(R.string.settings))
                        }
                        Box {
                            IconButton(onClick = { overflowMenuExpanded = true }, modifier = lastToolbarModifier) {
                                Icon(Icons.Default.MoreVert, contentDescription = stringResource(R.string.more))
                            }
                            DropdownMenu(
                                expanded = overflowMenuExpanded,
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                onDismissRequest = { overflowMenuExpanded = false }
                            ) {
                                if (singleRemoteList && currentDirUri != null && canPasteFiles) {
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.paste)) },
                                        leadingIcon = { Icon(Icons.Default.ContentPaste, null) },
                                        onClick = { overflowMenuExpanded = false; onPasteFiles(currentDirUri) }
                                    )
                                }
                                if (paneRole == PaneRole.SINGLE && selectionAllowed && currentLocation !is BrowseLocation.QuickAccess && totalItems > 0 && !pickFolderMode) {
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                stringResource(
                                                    if (allSelected) R.string.deselect_all else R.string.select_all
                                                )
                                            )
                                        },
                                        leadingIcon = { Icon(Icons.Default.Checklist, null) },
                                        onClick = {
                                            overflowMenuExpanded = false
                                            toggleSelectAll()
                                        }
                                    )
                                }
                                if (!pickFolderMode && currentLocation !is BrowseLocation.QuickAccess && currentDirUri != null) {
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.search_recursive)) },
                                        leadingIcon = { Icon(Icons.Default.Search, null) },
                                        onClick = {
                                            overflowMenuExpanded = false
                                            onOpenRecursiveSearch(currentDirUri)
                                        }
                                    )
                                }
                                if (!pickFolderMode && currentLocation !is BrowseLocation.QuickAccess && currentDirUri != null) {
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.find_duplicates)) },
                                        leadingIcon = { Icon(Icons.Default.ContentCopy, null) },
                                        onClick = {
                                            overflowMenuExpanded = false
                                            onOpenDuplicates(currentDirUri)
                                        }
                                    )
                                }
                                if (!pickFolderMode && currentLocation !is BrowseLocation.QuickAccess) {
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.add_bookmark)) },
                                        leadingIcon = { Icon(Icons.Default.Bookmark, null) },
                                        onClick = {
                                            overflowMenuExpanded = false
                                            pendingBookmarkName = when (currentLocation) {
                                                is BrowseLocation.FileSystem -> currentLocation.file.name.ifBlank { currentLocation.file.absolutePath }
                                                is BrowseLocation.SAF -> {
                                                    val path = state.currentDir?.path
                                                    path?.trimEnd('/')?.substringAfterLast('/') ?: ""
                                                }
                                                else -> ""
                                            }
                                            addBookmarkToQuickAccess = false
                                            showAddBookmarkDialog = true
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.add_to_quick_access)) },
                                        leadingIcon = { Icon(Icons.Default.Bookmark, null) },
                                        onClick = {
                                            overflowMenuExpanded = false
                                            pendingBookmarkName = when (currentLocation) {
                                                is BrowseLocation.FileSystem -> currentLocation.file.name.ifBlank { currentLocation.file.absolutePath }
                                                is BrowseLocation.SAF -> state.currentDir?.path?.trimEnd('/')?.substringAfterLast('/') ?: ""
                                                else -> ""
                                            }
                                            addBookmarkToQuickAccess = true
                                            showAddBookmarkDialog = true
                                        }
                                    )
                                }
                                if (!pickFolderMode && currentLocation !is BrowseLocation.QuickAccess && currentDirUri != null) {
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.properties)) },
                                        leadingIcon = { Icon(Icons.Default.Info, null) },
                                        onClick = {
                                            overflowMenuExpanded = false
                                            propertiesUris = listOf(currentDirUri)
                                            showPropertiesDialog = true
                                        }
                                    )
                                }
                                if (!pickFolderMode && trashEnabled) {
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.trash)) },
                                        leadingIcon = { Icon(Icons.Default.Delete, null) },
                                        onClick = {
                                            overflowMenuExpanded = false
                                            onOpenTrash()
                                        }
                                    )
                                }
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.tasks)) },
                                    leadingIcon = { Icon(Icons.Default.Archive, null) },
                                    onClick = {
                                        overflowMenuExpanded = false
                                        onOpenTasks()
                                    }
                                )
                                if (canUp && currentLocation !is BrowseLocation.QuickAccess) {
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.home)) },
                                        leadingIcon = { Icon(Icons.Default.Home, null) },
                                        onClick = {
                                            overflowMenuExpanded = false
                                            onShowQuickAccess()
                                        }
                                    )
                                }
                                if (paneRole == PaneRole.SINGLE && currentLocation !is BrowseLocation.QuickAccess) {
                                    DropdownMenuItem(
                                        text = {
                                            Text(stringResource(if (viewMode == 0) R.string.option_grid else R.string.option_list))
                                        },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = if (viewMode == 0) Icons.Filled.GridView
                                                              else Icons.AutoMirrored.Filled.ViewList,
                                                null
                                            )
                                        },
                                        onClick = {
                                            overflowMenuExpanded = false
                                            onViewModeChange(if (viewMode == 0) 1 else 0)
                                        }
                                    )
                                }
                                if (!pickFolderMode && onPickRoot != null) {
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.pick_saf_folder)) },
                                        leadingIcon = { Icon(Icons.Default.FolderOpen, null) },
                                        onClick = {
                                            overflowMenuExpanded = false
                                            onPickRoot?.invoke()
                                        }
                                    )
                                }
                                if (onExitApp != null && !pickFolderMode && !isPickerMode && !isTreePickMode && !isCreateDocumentMode) {
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.exit_app)) },
                                        leadingIcon = { Icon(Icons.Default.Close, null) },
                                        onClick = { overflowMenuExpanded = false; onExitApp.invoke() }
                                    )
                                }
                            }
                        }
                    }
                )

                var pendingCreateName by rememberSaveable(createDocumentInitialName) {
                    mutableStateOf(createDocumentInitialName ?: "")
                }

                if (searchActive) {
                    SearchFilterBar(
                        query = searchQuery,
                        onQueryChange = { searchQuery = it },
                        matchCount = visibleCount,
                        totalCount = totalCount,
                        onClose = { closeSearch() },
                    )
                } else if (isTreePickMode) {
                    if (isCreateDocumentMode) {
                        CreateDocumentBar(
                            pendingCreateName = pendingCreateName,
                            onNameChange = { pendingCreateName = it },
                            currentDirUri = currentDirUri,
                            onCancel = onCancelTreePick,
                            onConfirm = { name, dir -> onCreateDocumentConfirmed(dir, name) },
                        )
                    } else {
                        PickFolderBar(
                            currentDirUri = currentDirUri,
                            onCancel = onCancelTreePick,
                            onConfirm = { dir -> onPickTreeFolder(dir) },
                        )
                    }
                } else if (pickFolderMode) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = pickFolderTitle,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                TextButton(onClick = onCancelPickFolder) { Text(stringResource(R.string.cancel)) }
                                Button(
                                    onClick = { currentDirUri?.let(onPickFolder) },
                                    enabled = currentDirUri != null
                                ) { Text(stringResource(R.string.use_this_folder)) }
                            }
                        }
                    }
                } else if (isPickerMode && currentLocation !is BrowseLocation.QuickAccess) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = stringResource(R.string.select_a_file),
                            modifier = Modifier.padding(12.dp),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }

                // Animated selection action bar (disabled during picker/folder-pick mode)
                AnimatedVisibility(
                    visible = anySelected &&
                            currentLocation !is BrowseLocation.QuickAccess &&
                            !isPickerMode &&
                            !pickFolderMode,
                    enter = fadeIn(animationSpec = tween(200)),
                    exit = fadeOut(animationSpec = tween(200))
                ) {
                    val count = selected.size + selectedFiles.size
                    val allSelectedUris = selected + selectedFiles.map { Uri.fromFile(it) }

                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = androidx.compose.ui.graphics.lerp(MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.primary, 0.28f)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        pluralStringResource(R.plurals.selected_count, count, count),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                    TooltipBox(
                                        positionProvider = TooltipDefaults.rememberTooltipPositionProvider(
                                            TooltipAnchorPosition.Above
                                        ),
                                        tooltip = { PlainTooltip { Text(stringResource(R.string.clear)) } },
                                        state = rememberTooltipState(),
                                    ) {
                                        IconButton(
                                            modifier = Modifier,
                                            onClick = {
                                                selected.clear()
                                                selectedFiles.clear()
                                            }
                                        ) {
                                            Icon(
                                                Icons.Default.Close,
                                                contentDescription = stringResource(R.string.clear),
                                                tint = MaterialTheme.colorScheme.onPrimaryContainer
                                            )
                                        }
                                    }
                                }

                                if (paneRole == PaneRole.SINGLE && !singleRemoteList) Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    val transferChips: @Composable () -> Unit = {
                                    AssistChip(
                                        onClick = { onCopySelected(allSelectedUris) },
                                        label = { Text(stringResource(if (directTransfer) R.string.copy_to_other_pane else R.string.copy)) },
                                        leadingIcon = {
                                            Icon(Icons.Default.ContentCopy, null, Modifier.size(18.dp))
                                        }
                                    )
                                    AssistChip(
                                        onClick = { onMoveSelected(allSelectedUris); selected.clear(); selectedFiles.clear() },
                                        label = { Text(stringResource(if (directTransfer) R.string.move_to_other_pane else R.string.move)) },
                                        leadingIcon = {
                                            Icon(Icons.AutoMirrored.Filled.DriveFileMove, null, Modifier.size(18.dp))
                                        }
                                    )
                                    }
                                    if (paneRole == PaneRole.SOURCE) transferChips()
                                    AssistChip(
                                        onClick = { showZipNameDialog = true },
                                        label = { Text(stringResource(R.string.zip)) },
                                        leadingIcon = {
                                            Icon(Icons.Default.FolderZip, null, Modifier.size(18.dp))
                                        }
                                    )
                                    AssistChip(
                                        onClick = { show7zDialog = true },
                                        label = { Text("7z") },
                                        leadingIcon = {
                                            Icon(Icons.Default.Archive, null, Modifier.size(18.dp))
                                        }
                                    )

                                    if (trashEnabled) {
                                        AssistChip(
                                            onClick = {
                                                onTrashSelected(allSelectedUris)
                                                selected.clear()
                                                selectedFiles.clear()
                                            },
                                            label = { Text(stringResource(R.string.move_to_trash)) },
                                            leadingIcon = {
                                                Icon(Icons.Default.Delete, null, Modifier.size(18.dp))
                                            }
                                        )
                                    }
                                    AssistChip(
                                        onClick = { onShareSelected(allSelectedUris) },
                                        label = { Text(stringResource(R.string.share)) },
                                        leadingIcon = {
                                            Icon(Icons.Default.Share, null, Modifier.size(18.dp))
                                        }
                                    )
                                    if (paneRole != PaneRole.SOURCE) transferChips()
                                    AssistChip(
                                        onClick = {
                                            onDeleteSelected(allSelectedUris)
                                            selected.clear()
                                            selectedFiles.clear()
                                        },
                                        label = { Text(stringResource(R.string.delete)) },
                                        leadingIcon = {
                                            Icon(Icons.Default.Delete, null, Modifier.size(18.dp))
                                        }
                                    )
                                    AssistChip(
                                        onClick = {
                                            propertiesUris = allSelectedUris
                                            showPropertiesDialog = true
                                        },
                                        label = { Text(stringResource(R.string.info)) },
                                        leadingIcon = {
                                            Icon(Icons.Default.Info, null, Modifier.size(18.dp))
                                        }
                                    )
                                    if (count == 1) {
                                        AssistChip(
                                            onClick = {
                                                val target = allSelectedUris.first()
                                                val name = getNameForUri(target, currentLocation, state) ?: ""
                                                val ext = name.substringAfterLast('.', "")
                                                val baseLen = if (ext.isNotEmpty()) name.length - ext.length - 1 else name.length
                                                renameTarget = target
                                                renameOriginalName = name
                                                renameTextFieldValue = TextFieldValue(text = name, selection = TextRange(0, baseLen))
                                                showRenameDialog = true
                                            },
                                            label = { Text(stringResource(R.string.rename)) },
                                            leadingIcon = {
                                                Icon(Icons.Default.Edit, null, Modifier.size(18.dp))
                                            }
                                        )
                                        AssistChip(
                                            onClick = {
                                                onOpenWith(allSelectedUris.first(), "")
                                            },
                                            label = { Text(stringResource(R.string.open_with)) },
                                            leadingIcon = {
                                                Icon(Icons.Default.OpenWith, null, Modifier.size(18.dp))
                                            }
                                        )
                                    }
                                }
                            }
                    }
                }
            }
        }
    ) {
        val isGrid = paneRole == PaneRole.SINGLE && viewMode == 1

        val scrollKey = state.currentDir?.path?.takeIf { it.isNotBlank() }
            ?: currentDirUri?.toString()
            ?: currentLocation.toString()
        var scrollMemory by rememberSaveable { mutableStateOf(emptyMap<String, Int>()) }
        val listState = remember(scrollKey) { LazyListState(scrollMemory[scrollKey] ?: 0) }
        val gridState = remember(scrollKey) { LazyGridState(scrollMemory[scrollKey] ?: 0) }
        LaunchedEffect(backFocusUri, currentDirKey, fileRows, shellRows, docRows) {
            val target = backFocusUri ?: return@LaunchedEffect
            if (currentDirKey == backFromDirKey) return@LaunchedEffect
            val index = when {
                isFileSystemDir -> fileRows.indexOfFirst { Uri.fromFile(it) == target }
                isShellDir -> shellRows.indexOfFirst { it.uri == target }
                else -> docRows.indexOfFirst { it.uri == target }
            }
            if (index >= 0) {
                androidx.compose.runtime.withFrameNanos { }
                if (listState.layoutInfo.visibleItemsInfo.none { it.index == index }) listState.scrollToItem(index)
                backFocusReady = true
            } else if (!state.isLoading) {
                backFocusUri = null
                backFromDirKey = null
                backFocusReady = false
            }
        }
        var imageFocusReady by remember(currentDirKey) { mutableStateOf(false) }
        LaunchedEffect(imageReturnUri, currentDirKey, isGrid, fileRows, shellRows, docRows, state.isLoading) {
            val target = imageReturnUri ?: return@LaunchedEffect
            val rows = when {
                isFileSystemDir -> fileRows.map { Uri.fromFile(it).toString() }
                isShellDir -> shellRows.map { it.uri.toString() }
                else -> docRows.map { it.uri.toString() }
            }
            val index = DirectoryImageSelection.returnIndex(rows, target)
            if (index >= 0) {
                if (isGrid) {
                    if (gridState.layoutInfo.visibleItemsInfo.none { it.index == index }) gridState.scrollToItem(index)
                } else {
                    if (listState.layoutInfo.visibleItemsInfo.none { it.index == index }) listState.scrollToItem(index)
                }
                imageFocusReady = true
            } else if (!state.isLoading) {
                imageReturnUri = null
                imageFocusReady = false
            }
        }
        val createdKey = state.createdItemKey
        LaunchedEffect(createdKey, isFileSystemDir, isGrid, fileRows, shellRows, docRows) {
            if (createdKey == null) return@LaunchedEffect
            val rows = when {
                isFileSystemDir -> fileRows.map { it.absolutePath }
                isShellDir -> shellRows.map { it.uri.toString() }
                else -> docRows.map { it.uri.toString() }
            }
            val index = rows.indexOfFirst { it == createdKey }
            if (index >= 0) {
                if (isGrid) gridState.animateScrollToItem(index) else listState.animateScrollToItem(index)
                onCreatedItemHandled()
            }
        }
        DisposableEffect(scrollKey) {
            onDispose {
                val index = if (isGrid) gridState.firstVisibleItemIndex else listState.firstVisibleItemIndex
                if (index > 0) scrollMemory = scrollMemory + (scrollKey to index)
            }
        }

        @Composable
        fun FileBrowserEntry(
            model: RowModel,
            selected: Boolean,
            hasSelection: Boolean,
            onToggleSelect: (Boolean) -> Unit,
            onOpenDir: (Uri) -> Unit,
            onOpenArchive: (Uri) -> Unit,
            onOpenContent: (Uri, String) -> Unit,
            onOpenWith: (Uri, String) -> Unit,
            onClick: (() -> Unit)?,
            onExtractHere: (() -> Unit)?,
        ) {
            val entryFocus = remember(model.uri) { FocusRequester() }
            LaunchedEffect(backFocusReady, backFocusUri, currentDirKey) {
                if (backFocusReady && backFocusUri == model.uri && currentDirKey != backFromDirKey) {
                    androidx.compose.runtime.withFrameNanos { }
                    runCatching { entryFocus.requestFocus() }
                    backFocusUri = null
                    backFromDirKey = null
                    backFocusReady = false
                }
            }
            LaunchedEffect(imageFocusReady, imageReturnUri, model.uri) {
                if (imageFocusReady && imageReturnUri == model.uri.toString()) {
                    // Result may arrive before Android restores window focus to this activity.
                    repeat(40) {
                        if (browserView.hasWindowFocus() && runCatching { entryFocus.requestFocus() }.getOrDefault(false)) {
                            imageReturnUri = null
                            imageFocusReady = false
                            return@LaunchedEffect
                        }
                        kotlinx.coroutines.delay(25)
                    }
                    imageReturnUri = null
                    imageFocusReady = false
                }
            }
            if (isGrid) {
                FileGridItem(
                    model = model,
                    selected = selected,
                    hasSelection = hasSelection,
                    showFileCount = showFileCount,
                    showThumbnail = showThumbnails,
                    onToggleSelect = onToggleSelect,
                    onOpenDir = onOpenDir,
                    onOpenArchive = onOpenArchive,
                    onOpenContent = onOpenContent,
                    onOpenWith = onOpenWith,
                    onClick = onClick,
                    onExtractHere = onExtractHere,
                    itemFocusRequester = entryFocus,
                )
            } else {
                FileListRow(
                    model = model,
                    selected = selected,
                    hasSelection = hasSelection,
                    showFileCount = showFileCount,
                    showThumbnail = showThumbnails,
                    onToggleSelect = onToggleSelect,
                    onOpenDir = onOpenDir,
                    onOpenArchive = onOpenArchive,
                    onOpenContent = onOpenContent,
                    onOpenWith = onOpenWith,
                    onClick = onClick,
                    onExtractHere = onExtractHere,
                    paneRole = paneRole,
                    singleRemoteList = singleRemoteList,
                    onSwitchPane = onSwitchPane,
                    rowFocusRequester = entryFocus,
                    onRowFocused = { lastListFocus = entryFocus; if (toolbarSessionOpen) onToolbarSessionChanged(false) },
                    onTopEdgeUp = { openToolbarFrom(entryFocus) },
                    blockUp = remoteList && model.uri == when {
                        isFileSystemDir -> fileRows.firstOrNull()?.let(Uri::fromFile)
                        isShellDir -> shellRows.firstOrNull()?.uri
                        else -> docRows.firstOrNull()?.uri
                    },
                    blockDown = remoteList && model.uri == when {
                        isFileSystemDir -> fileRows.lastOrNull()?.let(Uri::fromFile)
                        isShellDir -> shellRows.lastOrNull()?.uri
                        else -> docRows.lastOrNull()?.uri
                    },
                    onContextMenu = if (!remoteList) null else {
                        {
                            contextTargets = if (anySelected)
                                state.selectedItems.toList() + selectedFiles.map { Uri.fromFile(it) }
                            else listOf(model.uri)
                            contextName = model.name
                            contextOriginFocus = entryFocus
                            showFileContext = true
                        }
                    },
                )
            }
        }

        var navigationHoldJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
        var navigationLongTriggered by remember { mutableStateOf(false) }
        val paneSwitchPress = remember { DpadReleaseGate() }
        val navigationOnly = currentLocation is BrowseLocation.QuickAccess || visibleCount == 0
        val emptyTopEdge = remember(currentDirKey, visibleCount == 0) { DoubleUpGate() }
        val singleEmptyFocus = remember(currentDirKey) { FocusRequester() }
        val contentFocusModifier = if (paneContentFocus != null || singleRemoteQa || singleRemoteList) {
            (if (paneContentFocus != null) Modifier.focusRequester(paneContentFocus) else Modifier)
                .onFocusChanged { if (!it.hasFocus) { paneSwitchPress.clear(); emptyTopEdge.clear() } }
                .focusRestorer().focusGroup()
                .onPreviewKeyEvent { event ->
                    val switch = currentLocation !is BrowseLocation.QuickAccess &&
                        ((paneRole == PaneRole.SOURCE && event.key == Key.DirectionRight) ||
                        (paneRole == PaneRole.TARGET && event.key == Key.DirectionLeft))
                    val key = event.nativeKeyEvent
                    val center = key.keyCode == android.view.KeyEvent.KEYCODE_DPAD_CENTER ||
                        key.keyCode == android.view.KeyEvent.KEYCODE_ENTER || key.keyCode == android.view.KeyEvent.KEYCODE_NUMPAD_ENTER
                    if (event.type == KeyEventType.KeyDown && event.key != Key.DirectionUp) emptyTopEdge.clear()
                    when {
                        remoteList && currentLocation !is BrowseLocation.QuickAccess &&
                            visibleCount == 0 && !state.isLoading && event.key == Key.DirectionUp -> {
                            val owner = paneRole.name
                            if (event.type == KeyEventType.KeyDown) {
                                emptyTopEdge.down(owner, key.keyCode, key.downTime, key.deviceId, key.repeatCount)
                            } else if (event.type == KeyEventType.KeyUp && emptyTopEdge.up(
                                    owner, key.keyCode, key.downTime, key.deviceId, key.isCanceled, key.eventTime)) {
                                openToolbarFrom(paneContentFocus ?: singleEmptyFocus)
                            }
                            true
                        }
                        switch -> {
                            val owner = paneRole.name
                            if (event.type == KeyEventType.KeyDown) {
                                paneSwitchPress.down(owner, key.keyCode, key.downTime, key.deviceId, key.repeatCount)
                            } else if (event.type == KeyEventType.KeyUp && paneSwitchPress.up(
                                    owner, key.keyCode, key.downTime, key.deviceId, key.isCanceled)) {
                                onSwitchPane()
                            }
                            true
                        }
                        navigationOnly && center && movingQuickTile == null -> {
                            if (event.type == KeyEventType.KeyDown && key.repeatCount == 0) {
                                navigationHoldJob?.cancel()
                                navigationLongTriggered = false
                                navigationHoldJob = scope.launch {
                                    kotlinx.coroutines.delay(450L)
                                    navigationLongTriggered = true
                                    contextTargets = emptyList()
                                    contextName = ""
                                    contextOriginFocus = paneContentFocus ?: if (currentLocation is BrowseLocation.QuickAccess) focusedQuickRequester else singleEmptyFocus
                                    showFileContext = true
                                }
                                false
                            } else if (event.type == KeyEventType.KeyUp) {
                                navigationHoldJob?.cancel()
                                navigationHoldJob = null
                                val long = navigationLongTriggered
                                navigationLongTriggered = false
                                long
                            } else navigationLongTriggered
                        }
                        else -> false
                    }
                }
        } else Modifier
        when (currentLocation) {
            is BrowseLocation.QuickAccess -> {
                QuickAccessView(
                    items = state.quickAccessItems.filter { quickAccessKey(it) !in hiddenQuickKeys },
                    customBookmarks = customBookmarks.filterNot { quickBookmarkKey(it) in pinnedBookmarkKeys },
                    pinnedBookmarks = quickShortcuts,
                    shortcutIcons = shortcutIcons,
                    shortcutIconColors = shortcutIconColors,
                    shortcutBackgrounds = shortcutBackgrounds,
                    incomingQuickCross = incomingQuickCross,
                    onQuickCross = onQuickCross,
                    onQuickCrossConsumed = onQuickCrossConsumed,
                    onQuickCrossEmpty = { runCatching { paneContentFocus?.requestFocus() } },
                    shortcutOrder = shortcutOrder,
                    bookmarkOrder = bookmarkOrder,
                    movingTile = movingQuickTile,
                    previewOrder = quickMovePreview,
                    onPreviewOrder = { quickMovePreview = it },
                    paneRole = paneRole,
                    onSwitchPane = onSwitchPane,
                    singleRemote = singleRemoteQa,
                    onTileFocused = { tile, requester -> focusedQuickTile = tile; focusedQuickRequester = requester },
                    onTopEdgeUp = ::openToolbarFrom,
                    onTileActivated = ::moveQuickTile,
                    onItemClick = onQuickAccessClick,
                    onBookmarkClick = onBookmarkClick,
                    onRequestPermission = onRequestPermission,
                    onPickFolder = onPickRoot,
                    hasPermission = state.canAccessFileSystem,
                    modifier = Modifier.padding(it).then(contentFocusModifier)
                )
            }

            is BrowseLocation.FileSystem, is BrowseLocation.SAF -> {
                if (isEmptyFolder && remoteList) {
                    Box(Modifier.fillMaxSize().padding(it).then(contentFocusModifier), contentAlignment = Alignment.Center) {
                        Box(Modifier.fillMaxSize().then(if(singleRemoteList) Modifier.focusRequester(singleEmptyFocus) else Modifier).focusable(), contentAlignment = Alignment.Center) {
                            Text(stringResource(R.string.no_visible_files), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                } else if (isEmptyFolder) {
                    EmptyFolderView(
                        pv = it,
                        onBack = ::goBackWithFocus,
                        canUp = canUp,
                        onShowQuickAccess = onShowQuickAccess,
                        panelModifier = contentFocusModifier,
                        message = if (paneRole != PaneRole.SINGLE && currentDirUri != null)
                            stringResource(R.string.no_visible_files) else stringResource(R.string.this_folder_is_empty_or_inaccessible)
                    )
                } else if (visibleCount == 0) {
                    NoSearchResultsView(
                        pv = it,
                        onClear = { searchQuery = "" },
                        panelModifier = contentFocusModifier,
                        returnFocus = if (singleRemoteList) singleEmptyFocus else null
                    )
                } else {
                    val listMod = Modifier
                        .fillMaxSize()
                        .padding(it)
                        .then(contentFocusModifier)

                    val content: @Composable (RowModel) -> Unit = { model ->
                        val file = if (isFileSystemDir) {
                            model.uri.path?.let(::File)
                        } else null
                        val isSelected = selectionAllowed && !pickFolderMode && when {
                            file != null -> selectedFiles.contains(file)
                            else -> selected.contains(model.uri)
                        }
                        FileBrowserEntry(
                            model = model,
                            selected = isSelected,
                            hasSelection = paneRole == PaneRole.SINGLE && !singleRemoteList && !pickFolderMode && anySelected,
                            onToggleSelect = { toggled ->
                                if (pickFolderMode || !selectionAllowed) return@FileBrowserEntry
                                if (file != null) {
                                    if (toggled) selectedFiles.add(file) else selectedFiles.remove(file)
                                } else {
                                    if (toggled) selected.add(model.uri) else selected.remove(model.uri)
                                }
                            },
                            onOpenDir = {
                                if (file != null) onOpenFile(file) else onOpenDir(model.uri)
                            },
                            onOpenArchive = { onOpenArchive(model.uri) },
                            onOpenContent = { _, _ ->
                                if (openDirectoryImages && model.isImage && !model.isDir &&
                                    model.uri.scheme in setOf("file", "content") && !isShellDir) {
                                    // Existing filtered, sorted rows from this pane; no second directory scan.
                                    val selected = model.uri.toString()
                                    scope.launch {
                                        val selection = withContext(Dispatchers.IO) {
                                            val entries = if (isFileSystemDir) fileRows.map { file ->
                                                DirectoryImageEntry(Uri.fromFile(file).toString(), !file.isDirectory &&
                                                    FileSystemAccess.getMimeType(file.name).startsWith("image/"))
                                            } else docRows.map { doc ->
                                                val image = runCatching {
                                                    !doc.isDirectory && (doc.type?.startsWith("image/") == true ||
                                                        FileSystemAccess.getMimeType(doc.name.orEmpty()).startsWith("image/"))
                                                }.getOrDefault(false)
                                                DirectoryImageEntry(doc.uri.toString(), image)
                                            }
                                            DirectoryImageSelection.fromVisible(entries, selected)
                                        }
                                        imageViewerOriginDir = currentDirKey
                                        imageReturnUri = null
                                        imageViewerLauncher.launch(context.imageViewerIntent(selection.uris.map(Uri::parse), selection.selectedIndex, model.name, directorySnapshot = true))
                                    }
                                } else onOpenContent(model.uri, model.name)
                            },
                            onOpenWith = { _, _ -> onOpenWith(model.uri, model.name) },
                            onClick = when {
                                pickFolderMode -> {
                                    if (model.isDir) {
                                        {
                                            if (file != null) onOpenFile(file) else onOpenDir(model.uri)
                                        }
                                    } else null
                                }
                                isPickerMode -> {
                                    {
                                        if (model.isDir) {
                                            if (file != null) onOpenFile(file) else onOpenDir(model.uri)
                                        } else {
                                            onPickFile(model.uri)
                                        }
                                    }
                                }
                                else -> null
                            },
                            onExtractHere = {
                                currentDirUri?.let { targetDir -> onExtractArchive(model.uri, targetDir) }
                            },
                        )
                    }

                    if (isFileSystemDir) {
                        if (isGrid) {
                            LazyVerticalGrid(
                                state = gridState,
                                columns = GridCells.Adaptive(minSize = 140.dp),
                                modifier = listMod,
                                contentPadding = PaddingValues(8.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(fileRows, key = { f -> f.absolutePath }) { file ->
                                    content(file.toRowModel())
                                }
                            }
                        } else {
                            LazyColumn(
                                state = listState,
                                modifier = listMod,
                                contentPadding = if (!remoteList) PaddingValues(8.dp) else PaddingValues(horizontal = 3.dp, vertical = 6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                items(fileRows, key = { f -> f.absolutePath }) { file ->
                                    content(file.toRowModel())
                                }
                            }
                        }
                    } else if (isShellDir) {
                        if (isGrid) {
                            LazyVerticalGrid(
                                state = gridState,
                                columns = GridCells.Adaptive(minSize = 140.dp),
                                modifier = listMod,
                                contentPadding = PaddingValues(8.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(shellRows, key = { e -> e.uri.toString() }) { entry ->
                                    content(entry.toRowModel())
                                }
                            }
                        } else {
                            LazyColumn(
                                state = listState,
                                modifier = listMod,
                                contentPadding = if (!remoteList) PaddingValues(8.dp) else PaddingValues(horizontal = 3.dp, vertical = 6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                items(shellRows, key = { e -> e.uri.toString() }) { entry ->
                                    content(entry.toRowModel())
                                }
                            }
                        }
                    } else {
                        if (isGrid) {
                            LazyVerticalGrid(
                                state = gridState,
                                columns = GridCells.Adaptive(minSize = 140.dp),
                                modifier = listMod,
                                contentPadding = PaddingValues(8.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(docRows, key = { df -> df.uri.toString() }) { df ->
                                    content(df.toRowModel())
                                }
                            }
                        } else {
                            LazyColumn(
                                state = listState,
                                modifier = listMod,
                                contentPadding = if (!remoteList) PaddingValues(8.dp) else PaddingValues(horizontal = 3.dp, vertical = 6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                items(docRows, key = { df -> df.uri.toString() }) { df ->
                                    content(df.toRowModel())
                                }
                            }
                        }
                    }
                }
            }

            null -> {
                Box(
                    Modifier
                        .fillMaxSize()
                        .padding(it),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Icon(
                            Icons.Default.Folder,
                            contentDescription = null,
                            modifier = Modifier.size(64.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(stringResource(R.string.no_location_selected), style = MaterialTheme.typography.titleMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Button(onClick = onShowQuickAccess) { Text(stringResource(R.string.browse_files)) }
                            onPickRoot?.let { pick -> OutlinedButton(onClick = pick) { Text(stringResource(R.string.pick_folder)) } }
                        }
                    }
                }
            }
        }
    }

    if (showFileContext) {
        val targets = contextTargets
        val contextFocus = remember { FocusRequester() }
        var suppressOpeningRelease by remember { mutableStateOf(true) }
        var chooseArchiveFormat by remember { mutableStateOf(false) }
        fun closeContext(clearTargets: Boolean = true) {
            showFileContext = false
            if (clearTargets) contextTargets = emptyList()
        }
        fun clearSelection() { selected.clear(); selectedFiles.clear() }
        val actions = if (chooseArchiveFormat) listOf<Triple<ImageVector, String, () -> Unit>>(
            Triple(Icons.Filled.FolderZip, "ZIP", { closeContext(false); showZipNameDialog = true }),
            Triple(Icons.Filled.Archive, "7z", { closeContext(false); show7zDialog = true })
        ) else buildList<Triple<ImageVector, String, () -> Unit>> {
            add(Triple(Icons.Filled.ArrowUpward, context.getString(R.string.go_to_top_bar), {
                topBarReturnFocus = contextOriginFocus
                onToolbarSessionChanged(true)
                closeContext(); requestTopBar = true
            }))
            if (currentLocation is BrowseLocation.QuickAccess) {
                focusedQuickTile?.let { tile ->
                    add(Triple(Icons.Filled.Edit, context.getString(R.string.quick_change_icon), {
                        closeContext(); shortcutIconTarget = tile
                    }))
                    add(Triple(Icons.Filled.Edit, context.getString(R.string.quick_change_background), {
                        closeContext(); shortcutBackgroundTarget = tile
                    }))
                    if (tile.appearanceKey in shortcutIcons || tile.appearanceKey in shortcutIconColors || tile.appearanceKey in shortcutBackgrounds)
                        add(Triple(Icons.Filled.Edit, context.getString(R.string.quick_reset_appearance), {
                            closeContext(); resetQuickAppearance(tile)
                        }))
                    add(Triple(Icons.Filled.Delete, context.getString(if (tile.isBookmark) R.string.quick_remove_bookmark else R.string.quick_remove_shortcut), {
                        closeContext(); removeQuickTile(tile)
                    }))
                    add(Triple(Icons.AutoMirrored.Filled.DriveFileMove, context.getString(R.string.quick_move_tile), {
                        quickMovePreview = null
                        movingQuickTile = tile
                        closeContext()
                    }))
                }
            }
            if (targets.isNotEmpty()) {
            if (remoteList) {
                if (!allSelected && totalItems > 0)
                    add(Triple(Icons.Filled.Checklist, context.getString(R.string.select_all), { closeContext(); toggleSelectAll() }))
                if (paneRole != PaneRole.SINGLE && anySelected)
                    add(Triple(Icons.Filled.Close, context.getString(R.string.deselect_all), { closeContext(); clearSelection() }))
                if (singleRemoteList) {
                    currentDirUri?.let { origin ->
                        add(Triple(Icons.Filled.ContentCopy, context.getString(R.string.file_clipboard_copy), {
                            closeContext(); onStageFileClipboard(targets, origin, false); clearSelection()
                        }))
                        add(Triple(Icons.AutoMirrored.Filled.DriveFileMove, context.getString(R.string.file_clipboard_cut), {
                            closeContext(); onStageFileClipboard(targets, origin, true); clearSelection()
                        }))
                    }
                } else {
                    add(Triple(Icons.Filled.ContentCopy, context.getString(R.string.copy_to_other_pane), { closeContext(); onCopySelected(targets) }))
                    add(Triple(Icons.AutoMirrored.Filled.DriveFileMove, context.getString(R.string.move_to_other_pane), { closeContext(); onMoveSelected(targets); clearSelection() }))
                }
                add(Triple(Icons.Filled.FolderZip, context.getString(R.string.archive_action), { chooseArchiveFormat = true }))
                add(Triple(Icons.Filled.Share, context.getString(R.string.share), { closeContext(); onShareSelected(targets) }))
                if (paneRole != PaneRole.SINGLE && trashEnabled) add(Triple(Icons.Filled.Delete, context.getString(R.string.move_to_trash), { closeContext(); onTrashSelected(targets); clearSelection() }))
            }
            add(Triple(Icons.Filled.Info, context.getString(R.string.info), { closeContext(); propertiesUris = targets; showPropertiesDialog = true }))
            if (targets.size == 1) {
                if (remoteList) {
                    add(Triple(Icons.Filled.Edit, context.getString(R.string.rename), {
                        val target = targets.single()
                        val name = getNameForUri(target, currentLocation, state) ?: contextName
                        val ext = name.substringAfterLast('.', "")
                        val baseLen = if (ext.isNotEmpty()) name.length - ext.length - 1 else name.length
                        closeContext()
                        renameTarget = target
                        renameOriginalName = name
                        renameTextFieldValue = TextFieldValue(text = name, selection = TextRange(0, baseLen))
                        showRenameDialog = true
                    }))
                    if (paneRole != PaneRole.SINGLE && FileSystemAccess.isArchiveFile(contextName) && currentDirUri != null) {
                        add(Triple(Icons.Filled.Archive, context.getString(R.string.extract_here), { closeContext(); onExtractArchive(targets.single(), currentDirUri) }))
                    }
                }
                add(Triple(Icons.Filled.OpenWith, context.getString(R.string.open_with), { closeContext(); onOpenWith(targets.single(), "") }))
            }
            if (remoteList) add(Triple(Icons.Filled.Delete, context.getString(R.string.delete), {
                closeContext()
                contextDeleteTargets = targets
            }))
            }
        }
        Dialog(onDismissRequest = { if (chooseArchiveFormat) chooseArchiveFormat = false else closeContext() }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            LaunchedEffect(chooseArchiveFormat) { runCatching { contextFocus.requestFocus() } }
            Surface(
                modifier = Modifier.width(284.dp).onPreviewKeyEvent { event ->
                    val key = event.nativeKeyEvent
                    val center = key.keyCode == android.view.KeyEvent.KEYCODE_DPAD_CENTER ||
                        key.keyCode == android.view.KeyEvent.KEYCODE_ENTER || key.keyCode == android.view.KeyEvent.KEYCODE_NUMPAD_ENTER
                    if (!center || !suppressOpeningRelease) false
                    else if (event.type == KeyEventType.KeyDown && key.repeatCount == 0) {
                        suppressOpeningRelease = false
                        false
                    } else {
                        if (event.type == KeyEventType.KeyUp) suppressOpeningRelease = false
                        true
                    }
                },
                shape = RoundedCornerShape(12.dp),
                color = AlertDialogDefaults.containerColor,
                contentColor = AlertDialogDefaults.textContentColor,
                tonalElevation = AlertDialogDefaults.TonalElevation
            ) {
                Column(Modifier.padding(10.dp)) {
                    Text(
                        if (chooseArchiveFormat) stringResource(R.string.archive_action)
                        else if (targets.isEmpty()) stringResource(R.string.more)
                        else if (targets.size == 1) getNameForUri(targets.single(), currentLocation, state) ?: contextName
                        else pluralStringResource(R.plurals.selected_count, targets.size, targets.size),
                        style = MaterialTheme.typography.titleMedium,
                        color = AlertDialogDefaults.titleContentColor,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                    )
                    Column(Modifier.heightIn(max = 400.dp).verticalScroll(rememberScrollState())) {
                        actions.forEachIndexed { index, (icon, label, action) ->
                            val isDeleteAction = label == context.getString(R.string.delete)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(28.dp)
                                    .then(if (index == 0) Modifier.focusRequester(contextFocus) else Modifier)
                                    .clickable(onClick = action)
                                    .padding(horizontal = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(icon, contentDescription = null, tint = if (isDeleteAction) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                Text(label, style = MaterialTheme.typography.bodyMedium, color = if (isDeleteAction) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        }
    }

    if (contextDeleteTargets.isNotEmpty()) {
        val targets = contextDeleteTargets
        ConfirmationDialog(
            title = stringResource(R.string.delete),
            message = stringResource(R.string.delete_entries_confirm, targets.size),
            onConfirm = {
                contextDeleteTargets = emptyList()
                onDeleteSelected(targets)
                selected.clear(); selectedFiles.clear()
            },
            onDismiss = { contextDeleteTargets = emptyList() }
        )
    }

    if (showZipNameDialog && currentDirUri != null) {
        var name by rememberSaveable { mutableStateOf("archive.zip") }
        var pwd by rememberSaveable { mutableStateOf("") }
        var encryption by remember { mutableStateOf(ArchiveEngine.ZipEncryption.AES_256) }
        var comment by rememberSaveable { mutableStateOf("") }
        var splitMb by rememberSaveable { mutableStateOf("") }
        var encryptionMenu by remember { mutableStateOf(false) }
        val hasPassword = pwd.isNotBlank()
        val dlgScroll = rememberScrollState()
        val splitEnabled = zipSplitEnabled
        AlertDialog(
            onDismissRequest = { showZipNameDialog = false; contextTargets = emptyList() },
            title = { Text(stringResource(R.string.create_zip)) },
            text = {
                Box(Modifier.fillMaxWidth().heightIn(max = 360.dp)) {
                    Column(
                        Modifier.fillMaxWidth().verticalScroll(dlgScroll),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        singleLine = true,
                        label = { Text(stringResource(R.string.filename)) }
                    )
                    OutlinedTextField(
                        value = pwd,
                        onValueChange = { pwd = it },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        label = { Text(stringResource(R.string.zip_password)) }
                    )
                    Box {
                        OutlinedTextField(
                            value = stringResource(encryption.labelRes),
                            onValueChange = {},
                            readOnly = true,
                            singleLine = true,
                            enabled = hasPassword,
                            label = { Text(stringResource(R.string.zip_encryption)) },
                            trailingIcon = {
                                IconButton(
                                    enabled = hasPassword,
                                    onClick = { encryptionMenu = true }
                                ) {
                                    Icon(
                                        Icons.Default.ArrowDropDown,
                                        contentDescription = null
                                    )
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                        DropdownMenu(
                            expanded = encryptionMenu,
                            onDismissRequest = { encryptionMenu = false }
                        ) {
                            ArchiveEngine.ZipEncryption.entries.forEach { option ->
                                DropdownMenuItem(
                                    text = { Text(stringResource(option.labelRes)) },
                                    onClick = {
                                        encryption = option
                                        encryptionMenu = false
                                    }
                                )
                            }
                        }
                    }
                    Text(
                        stringResource(
                            if (!hasPassword) R.string.zip_encryption_hint
                            else if (encryption == ArchiveEngine.ZipEncryption.ZIP_CRYPTO) {
                                R.string.zip_crypto_warning
                            } else {
                                R.string.zip_encryption_hint
                            }
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (hasPassword &&
                            encryption == ArchiveEngine.ZipEncryption.ZIP_CRYPTO
                        ) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                    OutlinedTextField(
                        value = comment,
                        onValueChange = { comment = it },
                        singleLine = true,
                        label = { Text(stringResource(R.string.zip_comment)) }
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            stringResource(R.string.zip_split_enable),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(
                            checked = splitEnabled,
                            onCheckedChange = { onZipSplitEnabledChange(it) }
                        )
                    }
                    if (splitEnabled) {
                        OutlinedTextField(
                            value = splitMb,
                            onValueChange = { splitMb = it.filter { c -> c.isDigit() }.take(5) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            label = { Text(stringResource(R.string.zip_split_mb)) }
                        )
                    }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    showZipNameDialog = false
                    val splitBytes = splitMb.toLongOrNull()
                        ?.takeIf { it >= 1 }
                        ?.times(1024L * 1024L)
                    confirmOrCreateZip(
                        name = name,
                        pwd = pwd,
                        encryption = if (hasPassword) encryption
                        else ArchiveEngine.ZipEncryption.NONE,
                        comment = comment,
                        splitBytes = splitBytes
                    )
                }) { Text(stringResource(R.string.create)) }
            },
            dismissButton = {
                TextButton(onClick = { showZipNameDialog = false; contextTargets = emptyList() }) { Text(stringResource(R.string.cancel)) }
            }
        )
    }

    if (show7zDialog && currentDirUri != null) {
        var name by rememberSaveable { mutableStateOf("archive.7z") }
        var pwd by rememberSaveable { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { show7zDialog = false; contextTargets = emptyList() },
            title = { Text(stringResource(R.string.create_7z)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        singleLine = true,
                        label = { Text(stringResource(R.string.filename)) }
                    )
                    OutlinedTextField(
                        value = pwd,
                        onValueChange = { pwd = it },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        label = { Text(stringResource(R.string.password)) }
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    show7zDialog = false
                    confirmOrCreate7z(name, pwd.ifBlank { null })
                }) { Text(stringResource(R.string.create)) }
            },
            dismissButton = {
                TextButton(onClick = { show7zDialog = false; contextTargets = emptyList() }) { Text(stringResource(R.string.cancel)) }
            }
        )
    }

    if (showNewFolderDialog) {
        var folderName by rememberSaveable { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showNewFolderDialog = false },
            title = { Text(stringResource(R.string.create_new_folder)) },
            text = {
                OutlinedTextField(
                    value = folderName,
                    onValueChange = { folderName = it },
                    singleLine = true,
                    label = { Text(stringResource(R.string.folder_name)) }
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (folderName.isNotBlank()) {
                            onCreateFolder(folderName)
                            showNewFolderDialog = false
                        }
                    }
                ) { Text(stringResource(R.string.create)) }
            },
            dismissButton = {
                TextButton(onClick = { showNewFolderDialog = false }) { Text(stringResource(R.string.cancel)) }
            }
        )
    }

    if (showNewFileDialog) {
        var fileName by rememberSaveable { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showNewFileDialog = false },
            title = { Text(stringResource(R.string.create_new_file)) },
            text = {
                OutlinedTextField(
                    value = fileName,
                    onValueChange = { fileName = it },
                    singleLine = true,
                    label = { Text(stringResource(R.string.file_name)) }
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (fileName.isNotBlank()) {
                            onCreateFile(fileName)
                            showNewFileDialog = false
                        }
                    }
                ) { Text(stringResource(R.string.create)) }
            },
            dismissButton = {
                TextButton(onClick = { showNewFileDialog = false }) { Text(stringResource(R.string.cancel)) }
            }
        )
    }

    if (showPasteClipboardDialog) {
        var clipboardFileName by rememberSaveable { mutableStateOf("clipboard.txt") }
        AlertDialog(
            onDismissRequest = { showPasteClipboardDialog = false },
            title = { Text(stringResource(R.string.paste_from_clipboard)) },
            text = {
                OutlinedTextField(
                    value = clipboardFileName,
                    onValueChange = { clipboardFileName = it },
                    singleLine = true,
                    label = { Text(stringResource(R.string.file_name)) }
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (clipboardFileName.isNotBlank()) {
                            onPasteClipboard(clipboardFileName)
                            showPasteClipboardDialog = false
                        }
                    }
                ) { Text(stringResource(R.string.paste)) }
            },
            dismissButton = {
                TextButton(onClick = { showPasteClipboardDialog = false }) { Text(stringResource(R.string.cancel)) }
            }
        )
    }

    if (showAddBookmarkDialog) {
        AddBookmarkDialog(
            initialName = pendingBookmarkName,
            onDismiss = { showAddBookmarkDialog = false },
            onConfirm = { name ->
                val bookmark = currentQuickBookmark(name)
                if (bookmark != null) {
                    if (addBookmarkToQuickAccess) {
                        val key = quickBookmarkKey(bookmark)
                        saveQuickShortcuts(quickShortcuts.filterNot { quickBookmarkKey(it) == key } + bookmark)
                        shortcutIconTarget = QuickTileTarget.Shortcut(bookmark)
                    } else {
                        // A deliberately added bookmark is independent from the shortcut.
                        pinnedBookmarkKeys = pinnedBookmarkKeys - quickBookmarkKey(bookmark)
                        quickPrefs.edit().putStringSet("pinned", pinnedBookmarkKeys).apply()
                        onAddBookmark(name)
                    }
                }
                showAddBookmarkDialog = false
            }
        )
    }

    shortcutIconTarget?.let { target ->
        ShortcutIconDialog(
            selectedId = shortcutIcons[target.appearanceKey] ?: target.defaultIconId,
            selectedColorId = shortcutIconColors[target.appearanceKey],
            recentColors = shortcutRecentColors,
            onSelect = { icon, color, recentCustom ->
                saveShortcutAppearance(target, icon, color, recentCustom)
                shortcutIconTarget = null
            },
            onDismiss = { shortcutIconTarget = null }
        )
    }

    shortcutBackgroundTarget?.let { target ->
        ShortcutIconColorDialog(
            iconId = shortcutIcons[target.appearanceKey] ?: target.defaultIconId,
            selectedColorId = shortcutBackgrounds[target.appearanceKey],
            recent = shortcutRecentColors,
            backgroundMode = true,
            automaticColor = if (target.isBookmark) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerHighest,
            onChoose = { color, custom -> saveQuickBackground(target, color, custom); shortcutBackgroundTarget = null },
            onDismiss = { shortcutBackgroundTarget = null }
        )
    }
    removeBookmarkTarget?.let { bookmark ->
        ConfirmationDialog(
            title = stringResource(R.string.quick_remove_bookmark),
            message = stringResource(R.string.remove_bookmark_prompt, bookmark.name),
            onConfirm = { onRemoveBookmark(bookmark); removeBookmarkTarget = null },
            onDismiss = { removeBookmarkTarget = null }
        )
    }

    if (showRenameDialog && renameTarget != null) {
        val focusRequester = remember { FocusRequester() }
        LaunchedEffect(showRenameDialog) {
            if (showRenameDialog) focusRequester.requestFocus()
        }
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            title = { Text(stringResource(R.string.rename)) },
            text = {
                OutlinedTextField(
                    value = renameTextFieldValue,
                    onValueChange = { renameTextFieldValue = it },
                    singleLine = true,
                    label = { Text(stringResource(R.string.new_name)) },
                    modifier = Modifier.focusRequester(focusRequester)
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val t = renameTarget!!
                    onRenameOne(t, renameTextFieldValue.text, renameOriginalName)
                    showRenameDialog = false
                    selected.clear()
                    selectedFiles.clear()
                }) { Text(stringResource(R.string.apply)) }
            },
            dismissButton = {
                TextButton(onClick = { showRenameDialog = false }) { Text(stringResource(R.string.cancel)) }
            }
        )
    }

    if (showOverwriteConfirm) {
        ConfirmationDialog(
            title = stringResource(R.string.overwrite_file),
            message = overwriteMessage,
            onConfirm = {
                showOverwriteConfirm = false
                if (currentDirUri != null) {
                    val sources = contextTargets.ifEmpty { selected + selectedFiles.map { Uri.fromFile(it) } }
                    pendingZipRequest?.let { req ->
                        onCreateZip(req.copy(overwrite = true))
                        pendingZipRequest = null
                    }
                    pending7zName?.let { n ->
                        onCreate7z(sources, n, pending7zPwd, currentDirUri, true)
                        pending7zName = null
                        pending7zPwd = null
                    }
                    selected.clear(); selectedFiles.clear(); contextTargets = emptyList()
                }
            },
            onDismiss = {
                showOverwriteConfirm = false
                pendingZipRequest = null
                pending7zName = null
                pending7zPwd = null
                contextTargets = emptyList()
            }
        )
    }

    if (showStorageInfoDialog) {
        StorageInfoDialog(onDismiss = { showStorageInfoDialog = false })
    }

    if (showPropertiesDialog && propertiesUris.isNotEmpty()) {
        ItemPropertiesDialog(
            uris = propertiesUris,
            knownIsDir = { uri ->
                when (val loc = state.currentLocation) {
                    is BrowseLocation.FileSystem ->
                        state.fileItems.find { Uri.fromFile(it) == uri }?.isDirectory
                    is BrowseLocation.SAF -> {
                        if (state.currentDir?.scheme in listOf("root", "shizuku")) {
                            state.shellItems.find { it.uri == uri }?.isDir
                        } else {
                            state.items.find { it.uri == uri }?.isDirectory
                        }
                    }
                    else -> null
                }
            },
            onDismiss = {
                showPropertiesDialog = false
                propertiesUris = emptyList()
            }
        )
    }
}

@Composable
private fun QuickAccessView(
    items: List<QuickAccessItem>,
    customBookmarks: List<Bookmark>,
    pinnedBookmarks: List<Bookmark> = emptyList(),
    shortcutIcons: Map<String, String> = emptyMap(),
    shortcutIconColors: Map<String, String> = emptyMap(),
    shortcutBackgrounds: Map<String, String> = emptyMap(),
    incomingQuickCross: QuickPaneCross? = null,
    onQuickCross: (QuickPaneCross) -> Unit = {},
    onQuickCrossConsumed: () -> Unit = {},
    onQuickCrossEmpty: () -> Unit = {},
    shortcutOrder: List<String> = emptyList(),
    bookmarkOrder: List<String> = emptyList(),
    movingTile: QuickTileTarget? = null,
    previewOrder: List<String>? = null,
    onPreviewOrder: (List<String>) -> Unit = {},
    paneRole: PaneRole = PaneRole.SINGLE,
    singleRemote: Boolean = false,
    onSwitchPane: () -> Unit = {},
    onItemClick: (QuickAccessItem) -> Unit,
    onBookmarkClick: (Bookmark) -> Unit,
    onTileFocused: (QuickTileTarget?, FocusRequester) -> Unit = { _, _ -> },
    onTopEdgeUp: (FocusRequester) -> Unit = {},
    onTileActivated: (QuickTileTarget) -> Boolean = { false },
    onRequestPermission: () -> Unit,
    hasPermission: Boolean,
    modifier: Modifier = Modifier,
    onPickFolder: (() -> Unit)? = null
) {
    if (!hasPermission) {
        LaunchedEffect(incomingQuickCross) {
            if (incomingQuickCross != null) { onQuickCrossEmpty(); onQuickCrossConsumed() }
        }
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Icon(
                    Icons.Default.Lock,
                    contentDescription = null,
                    modifier = Modifier.size(64.dp),
                    tint = MaterialTheme.colorScheme.error
                )
                Text(stringResource(R.string.storage_permission_required), style = MaterialTheme.typography.titleMedium)
                Text(
                    stringResource(R.string.grant_permission),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(onClick = onRequestPermission) { Text(stringResource(R.string.grant_permission_action)) }
                onPickFolder?.let { pick -> OutlinedButton(onClick = pick) { Text(stringResource(R.string.pick_folder)) } }
            }
        }
    } else {
        val uniqueItems = remember(items) {
            items.distinctBy { it.file?.absolutePath ?: it.uri?.toString() ?: it.name }
        }
        val quickGridState = remember { LazyGridState() }
        val gridScope = rememberCoroutineScope()
        var gridMoveJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
        val topTiles = uniqueItems.map { QuickTileTarget.System(it) } + pinnedBookmarks.map { QuickTileTarget.Shortcut(it) }
        val savedTiles = customBookmarks.map { QuickTileTarget.Saved(it) }
        val topKeys = orderedQuickKeys(topTiles.map { it.key }, if (movingTile?.isBookmark == false) previewOrder ?: shortcutOrder else shortcutOrder)
        val bookmarkKeys = orderedQuickKeys(savedTiles.map { it.key }, if (movingTile?.isBookmark == true) previewOrder ?: bookmarkOrder else bookmarkOrder)
        val byKey = (topTiles + savedTiles).associateBy { it.key }
        val headerKey = "quick_bookmarks_header"
        val allKeys = topKeys + headerKey + bookmarkKeys
        val requesters = remember { mutableMapOf<String, FocusRequester>() }
        val paneSwitchPress = remember { DpadReleaseGate() }
        val topEdgePress = remember(topKeys, bookmarkKeys, movingTile?.key) { DoubleUpGate() }
        val emptyFocus = remember { FocusRequester() }

        fun topEdgeKey(event: androidx.compose.ui.input.key.KeyEvent, owner: String, focus: FocusRequester): Boolean {
            val native = event.nativeKeyEvent
            if (event.type == KeyEventType.KeyDown) {
                topEdgePress.down(owner, native.keyCode, native.downTime, native.deviceId, native.repeatCount)
            } else if (event.type == KeyEventType.KeyUp && topEdgePress.up(
                    owner, native.keyCode, native.downTime, native.deviceId, native.isCanceled, native.eventTime)) {
                onTopEdgeUp(focus)
            }
            return true
        }

        fun focusTile(key: String) {
            val requester = requesters.getOrPut(key) { FocusRequester() }
            val index = allKeys.indexOf(key)
            if (index < 0 || gridMoveJob?.isActive == true) return
            gridMoveJob = gridScope.launch {
                if (quickGridState.layoutInfo.visibleItemsInfo.none { it.key == key }) {
                    quickGridState.scrollToItem(index)
                    androidx.compose.runtime.withFrameNanos { }
                }
                runCatching { requester.requestFocus() }
            }
        }

        LaunchedEffect(incomingQuickCross) {
            val request = incomingQuickCross ?: return@LaunchedEffect
            gridMoveJob?.cancel()
            androidx.compose.runtime.withFrameNanos { }
            val columns = quickGridState.layoutInfo.maxSpan.coerceAtLeast(1)
            val target = QuickPaneNavigation.target(request, topKeys, bookmarkKeys, columns)
            if (target != null && movingTile == null) {
                val index = allKeys.indexOf(target)
                if (quickGridState.layoutInfo.visibleItemsInfo.none { it.key == target }) quickGridState.scrollToItem(index)
                androidx.compose.runtime.withFrameNanos { }
                val focused = runCatching { requesters[target]?.requestFocus() == true }.getOrDefault(false)
                if (!focused) onQuickCrossEmpty()
            } else onQuickCrossEmpty()
            onQuickCrossConsumed()
        }
        LaunchedEffect(movingTile?.key, previewOrder) {
            val moving = movingTile ?: return@LaunchedEffect
            val index = allKeys.indexOf(moving.key)
            if (index >= 0) {
                if (quickGridState.layoutInfo.visibleItemsInfo.none { it.key == moving.key }) quickGridState.scrollToItem(index)
                androidx.compose.runtime.withFrameNanos { }
                requesters[moving.key]?.let { runCatching { it.requestFocus() } }
            }
        }

        fun topTileModifier(key: String): Modifier = Modifier
            .focusRequester(requesters.getOrPut(key) { FocusRequester() })
            .onFocusChanged {
                if (it.isFocused) byKey[key]?.let { tile -> onTileFocused(tile, requesters.getValue(key)) }
                else { paneSwitchPress.cancel(key); topEdgePress.cancel(key) }
            }
            .onPreviewKeyEvent { event ->
                val direction = event.key
                val native = event.nativeKeyEvent
                val columns = quickGridState.layoutInfo.maxSpan.coerceAtLeast(1)
                val inTop = key in topKeys
                val group = if (inTop) topKeys else bookmarkKeys
                val index = group.indexOf(key)
                if ((paneRole != PaneRole.SINGLE || singleRemote) && movingTile == null && direction == Key.DirectionUp &&
                    index in 0 until columns && (inTop || topKeys.isEmpty())) {
                    return@onPreviewKeyEvent topEdgeKey(event, key, requesters.getValue(key))
                }
                if (event.type == KeyEventType.KeyDown) topEdgePress.clear()
                if (direction != Key.DirectionLeft && direction != Key.DirectionRight &&
                    direction != Key.DirectionUp && direction != Key.DirectionDown) return@onPreviewKeyEvent false
                if (event.type == KeyEventType.KeyUp) {
                    // Hand off focus only after the entire crossing press is consumed here.
                    if (paneSwitchPress.up(key, native.keyCode, native.downTime, native.deviceId, native.isCanceled)) {
                        val inTop = key in topKeys
                        val group = if (inTop) topKeys else bookmarkKeys
                        val index = group.indexOf(key)
                        if (index >= 0) onQuickCross(QuickPaneCross(!inTop, index / quickGridState.layoutInfo.maxSpan.coerceAtLeast(1), paneRole == PaneRole.SOURCE))
                        else onSwitchPane()
                    }
                    return@onPreviewKeyEvent true
                }
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent true
                if (native.repeatCount == 0) paneSwitchPress.clear()
                if (index < 0) return@onPreviewKeyEvent true
                val column = index % columns
                val row = index / columns
                if (movingTile != null) {
                    val moveIndex = group.indexOf(movingTile.key)
                    if (moveIndex < 0) return@onPreviewKeyEvent true
                    val moveColumn = moveIndex % columns
                    val moveRow = moveIndex / columns
                    val target = when (direction) {
                        Key.DirectionLeft -> if (moveColumn > 0) moveIndex - 1 else moveIndex
                        Key.DirectionRight -> if (moveColumn < columns - 1 && moveIndex < group.lastIndex) moveIndex + 1 else moveIndex
                        Key.DirectionUp -> if (moveRow > 0) moveIndex - columns else moveIndex
                        Key.DirectionDown -> if ((moveRow + 1) * columns < group.size) minOf(moveIndex + columns, group.lastIndex) else moveIndex
                        else -> moveIndex
                    }
                    if (target != moveIndex) onPreviewOrder(group.toMutableList().apply { add(target, removeAt(moveIndex)) }.toList())
                    return@onPreviewKeyEvent true
                }
                when (direction) {
                    Key.DirectionUp -> {
                        if (row > 0) focusTile(group[index - columns])
                        else if (!inTop && movingTile == null && topKeys.isNotEmpty()) {
                            val start = ((topKeys.size - 1) / columns) * columns
                            focusTile(topKeys[minOf(start + column, topKeys.lastIndex)])
                        }
                    }
                    Key.DirectionDown -> {
                        val nextRow = (row + 1) * columns
                        if (nextRow < group.size) focusTile(group[minOf(nextRow + column, group.lastIndex)])
                        else if (inTop && movingTile == null && bookmarkKeys.isNotEmpty()) {
                            focusTile(bookmarkKeys[minOf(column, bookmarkKeys.lastIndex)])
                        }
                    }
                    Key.DirectionLeft -> {
                        if (column > 0) focusTile(group[index - 1])
                        else if (movingTile == null && paneRole == PaneRole.TARGET && native.repeatCount == 0) {
                            paneSwitchPress.down(key, native.keyCode, native.downTime, native.deviceId, native.repeatCount)
                        }
                    }
                    Key.DirectionRight -> {
                        if (column < columns - 1 && index < group.lastIndex) focusTile(group[index + 1])
                        else if (movingTile == null && (column == columns - 1 || index == group.lastIndex) && paneRole == PaneRole.SOURCE && native.repeatCount == 0) {
                            paneSwitchPress.down(key, native.keyCode, native.downTime, native.deviceId, native.repeatCount)
                        }
                    }
                }
                true
            }

        fun tileClick(tile: QuickTileTarget) {
            if (onTileActivated(tile)) return
            when (tile) {
                is QuickTileTarget.System -> if (tile.item.enabled) onItemClick(tile.item)
                is QuickTileTarget.Shortcut -> onBookmarkClick(tile.bookmark)
                is QuickTileTarget.Saved -> onBookmarkClick(tile.bookmark)
            }
        }

        LazyVerticalGrid(
            state = quickGridState,
            columns = GridCells.Adaptive(minSize = 120.dp),
            modifier = modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(topKeys, key = { it }) { key ->
                when (val tile = byKey.getValue(key)) {
                    is QuickTileTarget.System -> QuickAccessCard(item = tile.item, modifier = topTileModifier(key), isMoving = movingTile?.key == key,
                        shortcutIconId = shortcutIcons[tile.appearanceKey], shortcutIconColorId = shortcutIconColors[tile.appearanceKey],
                        backgroundColorId = shortcutBackgrounds[tile.appearanceKey], onClick = { tileClick(tile) })
                    is QuickTileTarget.Shortcut -> BookmarkCard(bookmark = tile.bookmark, isEditMode = false, isQuickShortcut = true, isMoving = movingTile?.key == key,
                        shortcutIconId = shortcutIcons[quickBookmarkKey(tile.bookmark)],
                        shortcutIconColorId = shortcutIconColors[tile.appearanceKey],
                        backgroundColorId = shortcutBackgrounds[tile.appearanceKey],
                        modifier = topTileModifier(key), onClick = { tileClick(tile) })
                    else -> Unit
                }
            }
            item(key = headerKey, span = { GridItemSpan(maxLineSpan) }) {
                Text(
                    stringResource(R.string.bookmarks),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 4.dp)
                        .then(if ((paneRole != PaneRole.SINGLE || singleRemote) && topKeys.isEmpty() && bookmarkKeys.isEmpty()) {
                            Modifier.focusRequester(emptyFocus)
                                .onFocusChanged { if (it.isFocused) onTileFocused(null, emptyFocus) else if (!it.hasFocus) topEdgePress.clear() }
                                .onPreviewKeyEvent { event ->
                                    if (event.key == Key.DirectionUp) topEdgeKey(event, headerKey, emptyFocus)
                                    else {
                                        if (event.type == KeyEventType.KeyDown) topEdgePress.clear()
                                        false
                                    }
                                }.focusable()
                        } else Modifier)
                )
            }
            items(bookmarkKeys, key = { it }) { key ->
                val tile = byKey.getValue(key) as QuickTileTarget.Saved
                BookmarkCard(bookmark = tile.bookmark, isEditMode = false, isMoving = movingTile?.key == key, modifier = topTileModifier(key),
                    shortcutIconId = shortcutIcons[tile.appearanceKey], shortcutIconColorId = shortcutIconColors[tile.appearanceKey],
                    backgroundColorId = shortcutBackgrounds[tile.appearanceKey], onClick = { tileClick(tile) })
            }
        }
    }
}

private data class DeviceStorage(val totalBytes: Long, val freeBytes: Long)

private fun loadDeviceStorage(): DeviceStorage = runCatching {
    val path = Environment.getExternalStorageDirectory().path
    val stat = StatFs(path)
    DeviceStorage(
        totalBytes = stat.totalBytes,
        freeBytes = stat.availableBytes
    )
}.getOrElse { DeviceStorage(0L, 0L) }

@Composable
private fun StorageInfoDialog(onDismiss: () -> Unit) {
    val storage = remember { loadDeviceStorage() }
    val scroll = rememberScrollState()
    val contentFocus = remember { FocusRequester() }
    val confirmFocus = remember { FocusRequester() }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.storage_info)) },
        text = {
            TvDialogScrollBox(
                scroll = scroll,
                contentFocus = contentFocus,
                confirmFocus = confirmFocus,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    StorageInfoCard(
                        modifier = Modifier.weight(1f),
                        label = stringResource(R.string.total_storage),
                        value = formatSize(storage.totalBytes)
                    )
                    StorageInfoCard(
                        modifier = Modifier.weight(1f),
                        label = stringResource(R.string.remaining_storage),
                        value = formatSize(storage.freeBytes)
                    )
                }
                StorageUsageBar(
                    usedBytes = (storage.totalBytes - storage.freeBytes).coerceAtLeast(0L),
                    totalBytes = storage.totalBytes
                )
            }
        },
        confirmButton = {
            DialogCloseButton(onDismiss = onDismiss, contentFocus = contentFocus, confirmFocus = confirmFocus)
        }
    )
}

@Composable
private fun StorageInfoCard(label: String, value: String, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .height(100.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHighest
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = Icons.Filled.Storage,
                contentDescription = null,
                modifier = Modifier.size(32.dp),
                tint = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.height(8.dp))
            Text(
                value,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun StorageUsageBar(usedBytes: Long, totalBytes: Long) {
    val usedRatio = if (totalBytes > 0) (usedBytes.toFloat() / totalBytes) else 0f
    val used = formatSize(usedBytes)
    val total = formatSize(totalBytes)
    Column(modifier = Modifier.fillMaxWidth()) {
        LinearProgressIndicator(
            progress = { usedRatio.coerceIn(0f, 1f) },
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp),
            color = MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
        )
        Spacer(Modifier.height(4.dp))
        Text(
            stringResource(R.string.used_of_total, used, total),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun QuickAccessCard(item: QuickAccessItem, modifier: Modifier = Modifier, isMoving: Boolean = false,
    shortcutIconId: String? = null, shortcutIconColorId: String? = null, backgroundColorId: String? = null, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val background = shortcutBackgroundColor(backgroundColorId)
    val textColor = background?.let(::quickContrastText) ?: if (item.enabled) scheme.onSurface else scheme.onSurfaceVariant
    Card(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .height(100.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isMoving) {
                androidx.compose.ui.graphics.lerp(MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.primary, 0.28f)
            } else if (background != null) {
                background
            } else if (item.enabled) {
                MaterialTheme.colorScheme.surfaceContainerHighest
            } else {
                MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.6f)
            }
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = shortcutIconId?.let(::shortcutIconVector) ?: getIconForQuickAccess(item.icon),
                contentDescription = item.name,
                modifier = Modifier.size(32.dp),
                tint = if (shortcutIconColorId != null) shortcutIconTint(shortcutIconColorId, scheme) else quickAutomaticIcon(if (item.enabled) scheme.primary else scheme.onSurfaceVariant, background)
            )
            Spacer(Modifier.height(8.dp))
            Text(
                item.name,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = textColor
            )
        }
    }
}

@Composable
private fun BookmarkCard(
    bookmark: Bookmark,
    isEditMode: Boolean,
    isQuickShortcut: Boolean = false,
    shortcutIconId: String? = null,
    shortcutIconColorId: String? = null,
    backgroundColorId: String? = null,
    isMoving: Boolean = false,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val background = shortcutBackgroundColor(backgroundColorId)
    val textColor = background?.let(::quickContrastText) ?: if (isQuickShortcut) scheme.onSurface else if (isEditMode) scheme.onErrorContainer else scheme.onSecondaryContainer
    Card(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .height(100.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isMoving) androidx.compose.ui.graphics.lerp(MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.primary, 0.28f)
            else if (background != null) background
            else if (isQuickShortcut) MaterialTheme.colorScheme.surfaceContainerHighest
            else if (isEditMode) MaterialTheme.colorScheme.errorContainer
            else MaterialTheme.colorScheme.secondaryContainer
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = if (isEditMode) Icons.Default.Delete
                else if (shortcutIconId != null || isQuickShortcut) shortcutIconVector(shortcutIconId)
                else Icons.Default.Bookmark,
                contentDescription = null,
                modifier = Modifier.size(if (isQuickShortcut) 32.dp else 28.dp),
                tint = if (shortcutIconColorId != null) shortcutIconTint(shortcutIconColorId, scheme) else quickAutomaticIcon(if (isQuickShortcut) scheme.primary else if (isEditMode) scheme.onErrorContainer else scheme.onSecondaryContainer, background)
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = if (isEditMode) stringResource(R.string.tap_to_remove) else bookmark.name,
                style = if (isQuickShortcut) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.bodySmall,
                maxLines = if (isQuickShortcut) 1 else 2,
                overflow = TextOverflow.Ellipsis,
                color = textColor
            )
        }
    }
}

private fun getNameForUri(uri: Uri, location: BrowseLocation?, state: FileBrowserState): String? {
    return when (location) {
        is BrowseLocation.FileSystem -> state.fileItems.find { Uri.fromFile(it) == uri }?.name
        is BrowseLocation.SAF -> {
            if (state.currentDir?.scheme in listOf("root", "shizuku")) {
                state.shellItems.find { it.uri == uri }?.name
            } else {
                state.items.find { it.uri == uri }?.name
            }
        }
        else -> null
    }
}

private fun getIconForQuickAccess(icon: String) = when (icon.lowercase()) {
    "storage" -> Icons.Default.Storage
    "downloads" -> Icons.Default.Download
    "documents" -> Icons.Default.Description
    "pictures" -> Icons.Default.Image
    "music" -> Icons.Default.MusicNote
    "movies" -> Icons.Default.Movie
    "dcim" -> Icons.Default.CameraAlt
    "root" -> Icons.Default.Security
    "shizuku" -> Icons.Default.Settings
    "sd" -> Icons.Filled.SdCard
    "terminal" -> Icons.Default.Settings
    "cloud" -> Icons.Default.Cloud
    else -> Icons.Default.Folder
}

@Composable
internal fun SearchFilterBar(
    query: String,
    onQueryChange: (String) -> Unit,
    matchCount: Int,
    totalCount: Int,
    onClose: () -> Unit,
) {
    val fieldFocus = remember { FocusRequester() }
    val closeFocus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current

    LaunchedEffect(Unit) {
        runCatching { fieldFocus.requestFocus() }
        keyboard?.show()
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.primaryContainer
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                placeholder = { Text(stringResource(R.string.search_filter_hint)) },
                modifier = Modifier
                    .weight(1f)
                    .focusRequester(fieldFocus)
                    .focusProperties {
                        right = closeFocus
                        down = closeFocus
                    }
            )
            if (query.isNotEmpty()) {
                Text(
                    text = stringResource(R.string.search_match_count, matchCount, totalCount),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    maxLines = 1
                )
            }
            IconButton(
                onClick = onClose,
                modifier = Modifier
                    .focusRequester(closeFocus)
                    .focusProperties { left = fieldFocus }
            ) {
                Icon(
                    Icons.Default.Close,
                    contentDescription = stringResource(R.string.cancel),
                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }
    }
}

@Composable
private fun NoSearchResultsView(
    pv: PaddingValues,
    onClear: () -> Unit,
    panelModifier: Modifier = Modifier,
    returnFocus: FocusRequester? = null,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(pv)
            .then(panelModifier),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Icon(
                Icons.Default.SearchOff,
                contentDescription = null,
                modifier = Modifier.size(64.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                stringResource(R.string.search_no_matches),
                style = MaterialTheme.typography.titleMedium
            )
            OutlinedButton(onClick = onClear, modifier = if (returnFocus != null) Modifier.focusRequester(returnFocus) else Modifier) {
                Text(stringResource(R.string.clear))
            }
        }
    }
}

@Composable
private fun PickFolderBar(
    currentDirUri: Uri?,
    onCancel: () -> Unit,
    onConfirm: (Uri) -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.primaryContainer
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.save_into_folder),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onCancel) { Text(stringResource(R.string.cancel)) }
                Button(
                    onClick = { currentDirUri?.let(onConfirm) },
                    enabled = currentDirUri != null
                ) { Text(stringResource(R.string.use_this_folder)) }
            }
        }
    }
}

@Composable
private fun CreateDocumentBar(
    pendingCreateName: String,
    onNameChange: (String) -> Unit,
    currentDirUri: Uri?,
    onCancel: () -> Unit,
    onConfirm: (String, Uri) -> Unit,
) {
    val saveFocus = remember { FocusRequester() }
    val cancelFocus = remember { FocusRequester() }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.primaryContainer
    ) {
        // Single-line layout: text field + icon actions on the same row.
        // TV remote: Down from the field jumps straight to Save/Cancel.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = pendingCreateName,
                onValueChange = onNameChange,
                label = { Text(stringResource(R.string.file_name)) },
                singleLine = true,
                modifier = Modifier
                    .weight(1f)
                    .onPreviewKeyEvent { ev ->
                        if (ev.type == KeyEventType.KeyDown && ev.key == Key.DirectionDown) {
                            if (pendingCreateName.trim().isNotEmpty() && currentDirUri != null) {
                                saveFocus.requestFocus()
                            } else {
                                cancelFocus.requestFocus()
                            }
                            true
                        } else false
                    }
            )
            IconButton(
                onClick = onCancel,
                modifier = Modifier
                    .focusRequester(cancelFocus)
                    .focusProperties { right = saveFocus }
            ) {
                Icon(
                    Icons.Default.Close,
                    contentDescription = stringResource(R.string.cancel),
                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
            IconButton(
                onClick = {
                    val name = pendingCreateName.trim()
                    if (name.isNotEmpty() && currentDirUri != null) {
                        onConfirm(name, currentDirUri)
                    }
                },
                enabled = pendingCreateName.trim().isNotEmpty() && currentDirUri != null,
                modifier = Modifier
                    .focusRequester(saveFocus)
                    .focusProperties { left = cancelFocus }
            ) {
                Icon(
                    Icons.Default.Check,
                    contentDescription = stringResource(R.string.save_here),
                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }
    }
}

@Composable
private fun EmptyFolderView(
    pv: PaddingValues,
    onBack: () -> Unit,
    canUp: Boolean,
    onShowQuickAccess: () -> Unit,
    panelModifier: Modifier = Modifier,
    message: String = stringResource(R.string.this_folder_is_empty_or_inaccessible)
) {
    Box(modifier = Modifier.fillMaxSize().padding(pv).padding(16.dp).then(panelModifier), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(onClick = onBack, enabled = canUp) { Text(stringResource(R.string.go_up)) }
                Button(onClick = onShowQuickAccess) { Text(stringResource(R.string.open_quick_access)) }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AnimatedListCard(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val appeared = remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { appeared.value = true }

    AnimatedVisibility(
        visible = appeared.value,
        enter = fadeIn(tween(140)) + slideInVertically(initialOffsetY = { it / 8 }, animationSpec = tween(140))
    ) {
        Card(
            modifier = modifier
                .fillMaxWidth()
                .cardAsFocusGroup()
                .animateContentSize(animationSpec = tween(180)),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) { content() }
    }
}


private fun quickAccessKey(item: QuickAccessItem): String =
    item.file?.absolutePath ?: item.uri?.toString() ?: item.name

private fun quickBookmarkKey(bookmark: Bookmark): String = "${bookmark.access}:${bookmark.path}"

private sealed class QuickTileTarget(val key: String, val isBookmark: Boolean) {
    val defaultIconId: String get() = when (this) {
        is System -> when (item.icon.lowercase()) {
            "storage", "downloads", "documents", "pictures", "music", "movies", "dcim", "root", "sd", "cloud" -> item.icon.lowercase()
            "shizuku", "terminal" -> "settings"
            else -> "folder"
        }
        else -> "bookmark"
    }
    val appearanceKey: String get() = when (this) {
        is System -> QuickPaneNavigation.appearanceKey("system", quickAccessKey(item))
        is Shortcut -> QuickPaneNavigation.appearanceKey("shortcut", quickBookmarkKey(bookmark))
        is Saved -> QuickPaneNavigation.appearanceKey("bookmark", quickBookmarkKey(bookmark))
    }
    data class System(val item: QuickAccessItem) : QuickTileTarget("system:${quickAccessKey(item)}", false)
    data class Shortcut(val bookmark: Bookmark) : QuickTileTarget("shortcut:${quickBookmarkKey(bookmark)}", false)
    data class Saved(val bookmark: Bookmark) : QuickTileTarget("bookmark:${quickBookmarkKey(bookmark)}", true)
}

private fun orderedQuickKeys(keys: List<String>, order: List<String>): List<String> =
    order.filter { it in keys }.distinct() + keys.filterNot { it in order }.distinct()

private fun readQuickOrder(prefs: android.content.SharedPreferences, key: String): List<String> =
    runCatching {
        val array = org.json.JSONArray(prefs.getString(key, "[]") ?: "[]")
        List(array.length()) { array.getString(it) }
    }.getOrDefault(emptyList())

private fun readQuickShortcuts(prefs: android.content.SharedPreferences): List<Bookmark> =
    runCatching {
        val array = org.json.JSONArray(prefs.getString("shortcuts_v2", "[]") ?: "[]")
        List(array.length()) { index ->
            val item = array.getJSONObject(index)
            Bookmark(item.getString("name"), item.getString("path"), item.optString("access").takeIf { it.isNotBlank() })
        }
    }.getOrDefault(emptyList())

private fun encodeQuickShortcuts(bookmarks: List<Bookmark>): String =
    org.json.JSONArray().apply {
        bookmarks.forEach { b ->
            put(org.json.JSONObject().apply {
                put("name", b.name)
                put("path", b.path)
                put("access", b.access ?: "")
            })
        }
    }.toString()
