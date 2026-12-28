package app.fluffy.ui.viewers.integrated

import app.fluffy.ui.viewers.EditablePageIndicator
import app.fluffy.ui.viewers.ViewerActionBar

import kotlin.math.roundToInt
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.foundation.shape.RoundedCornerShape
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Matrix
import androidx.compose.foundation.Canvas
import androidx.compose.ui.draw.clipToBounds
import kotlin.math.floor
import kotlin.math.ceil
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Bundle
import android.os.ParcelFileDescriptor
import android.util.LruCache
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.graphics.createBitmap
import app.fluffy.R
import app.fluffy.cache.CacheManager
import app.fluffy.data.repository.AppSettings
import app.fluffy.data.repository.SettingsRepository
import app.fluffy.helper.AppUtilsHelper
import app.fluffy.ui.theme.AppTheme
import app.fluffy.ui.theme.appIsDarkTheme
import app.fluffy.ui.util.PdfColorMatrix
import app.fluffy.ui.util.PdfColorMode
import app.fluffy.util.AppLog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import java.io.File
import java.io.FileOutputStream

import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.PointF
import android.view.View
import android.system.Os
import android.system.OsConstants
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.List
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.ui.viewinterop.AndroidView
import com.infomaniak.lib.pdfview.PDFView
import com.infomaniak.lib.pdfview.util.FitPolicy
import com.shockwave.pdfium.PdfiumCore
import com.shockwave.pdfium.PdfDocument
import kotlinx.coroutines.ensureActive
import kotlin.coroutines.coroutineContext

/** Independent integrated PDF path, based on the existing Fluffy PDFium UI. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun IntegratedPdfiumViewer(
    uri: Uri,
    sourceIdentity: String,
    appSettings: AppSettings,
    onColorModeChange: (PdfColorMode) -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val viewerScope = rememberCoroutineScope()
    var source by remember(uri) { mutableStateOf<PdfiumSource?>(null) }
    var loadError by remember(uri) { mutableStateOf(false) }
    LaunchedEffect(uri) {
        try { source = preparePdfiumSource(context, uri) }
        catch (e: CancellationException) { throw e }
        catch (e: Exception) { AppLog.w("PdfiumViewer", "Failed to prepare PDF", e); loadError = true }
    }
    val prepared = source
    DisposableEffect(prepared) { onDispose { prepared?.temp?.delete() } }
    val zoomPrefs = remember(context) { context.getSharedPreferences("integrated_reader_zoom", Context.MODE_PRIVATE) }
    var calibratedZoom by remember { mutableFloatStateOf(zoomPrefs.getFloat("preferred_scale", 2f).coerceIn(1.1f, 5f)) }
    var zoomTarget by remember(uri) { mutableFloatStateOf(1f) }
    val zoomMode = zoomTarget > 1.01f
    var view by remember(uri) { mutableStateOf<PDFView?>(null) }
    var pageCount by remember(uri) { mutableStateOf(0) }
    var currentPage by remember(uri) { mutableStateOf(0) }
    var pageAnchorX by remember(uri) { mutableFloatStateOf(0f) }
    var editingPageNumber by remember { mutableStateOf(false) }
    var okHoldJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    var okLongTriggered by remember { mutableStateOf(false) }
    val counterFocus = remember { FocusRequester() }
    val editorFocus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val initialDarkMode = appIsDarkTheme(appSettings)
    var pdfDarkMode by remember { mutableStateOf(initialDarkMode) }
    val colorMode = appSettings.pdfColorMode
    var findOpen by remember { mutableStateOf(false) }
    var outlineOpen by remember { mutableStateOf(false) }
    var readerBookmarksOpen by remember(uri) { mutableStateOf(false) }
    var outline by remember { mutableStateOf<List<PdfiumOutlineItem>>(emptyList()) }

    BackHandler { onClose() }
    LaunchedEffect(editingPageNumber, pageCount, findOpen, outlineOpen, readerBookmarksOpen) {
        if (pageCount > 0 && !findOpen && !outlineOpen && !readerBookmarksOpen) {
            if (editingPageNumber) {
                editorFocus.requestFocus()
                keyboard?.show()
            } else counterFocus.requestFocus()
        }
    }
    BackHandler(enabled = editingPageNumber) { editingPageNumber = false; keyboard?.hide() }
    DisposableEffect(Unit) { onDispose { okHoldJob?.cancel() } }

    fun goToPage(page: Int) {
        if (pageCount <= 0) return
        view?.let { v ->
            val dest = page.coerceIn(0, pageCount - 1)
            v.jumpTo(dest, false)
            pageAnchorX = v.currentXOffset
            val pageSize = v.getPageSize(dest)
            val dy = if (zoomTarget > 1.01f) 0f else (v.height - pageSize.height) / 2f
            v.moveTo(v.currentXOffset, dy)
            v.loadPages()
            currentPage = dest
        }
    }
    fun stepPage(delta: Int) = goToPage(currentPage + delta)
    fun setZoom(value: Float) {
        val page = currentPage
        zoomTarget = value.coerceIn(1f, 5f)
        view?.zoomTo(zoomTarget)
        goToPage(page)
    }
    fun adjustZoom(delta: Float) {
        val value = (((zoomTarget + delta) * 10f).roundToInt() / 10f).coerceIn(1f, 5f)
        if (value > 1.01f) {
            calibratedZoom = value
            zoomPrefs.edit().putFloat("preferred_scale", value).apply()
        }
        setZoom(value)
    }
    fun pan(x: Float, y: Float) {
        view?.let { v ->
            val pageWidth = v.getPageSize(currentPage).width * zoomTarget
            val maxPan = (pageWidth - v.width).coerceAtLeast(0f)
            val nextX = (v.currentXOffset + v.width * x).coerceIn(pageAnchorX - maxPan, pageAnchorX)
            v.moveTo(nextX, v.currentYOffset + v.height * y)
            v.loadPages()
        }
    }

    AppTheme(settings = appSettings, darkTheme = pdfDarkMode) {
    Scaffold(
        topBar = {
            Box {
                TopAppBar(
                    title = {
                        if (pageCount == 0) { Text("…") } else if (editingPageNumber) {
                            EditablePageIndicator(
                                currentPage = currentPage,
                                pageCount = pageCount,
                                modifier = Modifier.focusRequester(editorFocus),
                                onNavigate = { goToPage(it) },
                                onEditingFinished = { editingPageNumber = false }
                            )
                        } else {
                            var counterFocused by remember { mutableStateOf(false) }
                            val shape = RoundedCornerShape(8.dp)
                            Row(
                                modifier = Modifier
                                    .focusRequester(counterFocus)
                                    .onFocusChanged { counterFocused = it.isFocused }
                                    .focusProperties {
                                        up = FocusRequester.Cancel
                                        down = FocusRequester.Cancel
                                    }
                                    .onPreviewKeyEvent { ev ->
                                        val native = ev.nativeKeyEvent
                                        val center = native.keyCode == KeyEvent.KEYCODE_DPAD_CENTER ||
                                            native.keyCode == KeyEvent.KEYCODE_ENTER || native.keyCode == KeyEvent.KEYCODE_NUMPAD_ENTER
                                        if (center) {
                                            if (ev.type == KeyEventType.KeyDown && native.repeatCount == 0) {
                                                okHoldJob?.cancel()
                                                okLongTriggered = false
                                                okHoldJob = viewerScope.launch {
                                                    kotlinx.coroutines.delay(450L)
                                                    okLongTriggered = true
                                                    editingPageNumber = true
                                                }
                                            } else if (ev.type == KeyEventType.KeyUp) {
                                                okHoldJob?.cancel()
                                                okHoldJob = null
                                                if (!okLongTriggered && !native.isCanceled) {
                                                    zoomTarget = if (zoomMode) 1f else calibratedZoom
                                                    setZoom(zoomTarget)
                                                }
                                                okLongTriggered = false
                                            }
                                            return@onPreviewKeyEvent true
                                        }
                                        if (ev.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                                        when (ev.key) {
                                            Key.Plus, Key.NumPadAdd, Key.Equals -> { adjustZoom(0.1f); true }
                                            Key.Minus, Key.NumPadSubtract -> { adjustZoom(-0.1f); true }
                                            Key.DirectionUp -> { if (zoomMode) pan(0f, 0.3f) else stepPage(-1); true }
                                            Key.DirectionDown -> { if (zoomMode) pan(0f, -0.3f) else stepPage(1); true }
                                            Key.DirectionLeft -> if (zoomMode) { pan(0.3f, 0f); true } else false
                                            Key.DirectionRight -> if (zoomMode) { pan(-0.3f, 0f); true } else false
                                            else -> false
                                        }
                                    }
                                    .focusable(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = (currentPage + 1).toString(),
                                    modifier = Modifier
                                        .background(if (counterFocused) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f), shape)
                                        .border(if (counterFocused) 2.dp else 1.dp, if (counterFocused) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline, shape)
                                        .padding(horizontal = 8.dp, vertical = 4.dp),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text("/ $pageCount", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = onClose) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                        }
                    },
                    actions = {
                        IconButton(onClick = { adjustZoom(-0.1f) }) {
                            Icon(Icons.Filled.Remove, contentDescription = "−")
                        }
                        Text("${(zoomTarget * 100f).roundToInt()}%", style = MaterialTheme.typography.labelLarge)
                        IconButton(onClick = { adjustZoom(0.1f) }) {
                            Icon(Icons.Filled.Add, contentDescription = "+")
                        }
                        IconButton(onClick = { pdfDarkMode = !pdfDarkMode }) {
                            Icon(
                                imageVector = if (pdfDarkMode) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                                contentDescription = if (pdfDarkMode) stringResource(R.string.switch_to_light) else stringResource(R.string.switch_to_dark)
                            )
                        }
                        ViewerActionBar(
                            uri = uri,
                            onDeleted = onClose,
                            keepColors = colorMode == PdfColorMode.COLOR_PRESERVING,
                            extraMenuItems = { closeMenu ->
                                ReaderBookmarkMenuItem(closeMenu, enabled = pageCount > 0) { readerBookmarksOpen = true }
                                ReaderFeatureMenuItem(Icons.Filled.List, R.string.pdf_outline, closeMenu, pageCount > 0) {
                                    outline = flattenOutline(view?.tableOfContents.orEmpty())
                                    outlineOpen = true
                                }
                                ReaderFeatureMenuItem(Icons.Filled.Search, R.string.pdf_find, closeMenu, pageCount > 0) { findOpen = true }
                            },
                            onKeepColorsChange = { keep ->
                                onColorModeChange(
                                    if (keep) PdfColorMode.COLOR_PRESERVING else PdfColorMode.SEPIA
                                )
                            }
                        )
                    }
                )
            }
        }
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding).background(MaterialTheme.colorScheme.surfaceContainerLowest), contentAlignment = Alignment.Center) {
            if (prepared != null && !loadError) {
                val matrix = if (pdfDarkMode) PdfColorMatrix.forMode(colorMode) else null
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        PDFView(ctx, null).apply {
                            isFocusable = false
                            isFocusableInTouchMode = false
                            view = this
                            fromUri(prepared.uri)
                                .swipeHorizontal(true)
                                .enableSwipe(true)
                                .enableDoubletap(false)
                                .fitEachPage(true)
                                .pageFitPolicy(FitPolicy.BOTH)
                                .pageSnap(true)
                                .pageFling(true)
                                .autoSpacing(true)
                                .zoom(1f, calibratedZoom, 5f)
                                .useBestQuality(false)
                                .onLoad { count ->
                                    // PDFView defaults to 0.93; keep Fluffy's calibrated 100%.
                                    zoomTo(zoomTarget)
                                    pageCount = count
                                    post { if (view === this) pageAnchorX = currentXOffset }
                                }
                                .onPageChange { page, count ->
                                    if (page != currentPage) pageAnchorX = currentXOffset
                                    currentPage = page
                                    pageCount = count
                                }
                                .onError { error ->
                                    AppLog.w("PdfiumViewer", "PDFium open failed", error)
                                    loadError = true
                                }
                                .load()
                            enableRenderDuringScale(true)
                        }
                    },
                    update = { pdf ->
                        pdf.setBackgroundColor(android.graphics.Color.TRANSPARENT)
                        if (matrix == null) {
                            pdf.setLayerType(View.LAYER_TYPE_NONE, null)
                        } else {
                            pdf.setLayerType(View.LAYER_TYPE_HARDWARE, Paint().apply {
                                colorFilter = ColorMatrixColorFilter(matrix.values)
                            })
                        }
                    },
                    onRelease = { pdf -> pdf.recycle(); if (view === pdf) view = null }
                )
            }
            if (loadError) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(stringResource(R.string.failed_to_open_pdf))
                    Button(onClick = onClose) { Text(stringResource(R.string.close)) }
                }
            } else if (pageCount == 0) CircularWavyProgressIndicator()
        }
    }
    if (readerBookmarksOpen) {
        ReaderBookmarksForDocument(
            documentId = sourceIdentity,
            currentPosition = ReaderPosition.pdfPage(currentPage),
            onOpen = { position -> position.pageIndex()?.takeIf { it in 0 until pageCount }?.let(::goToPage) },
            onDismiss = { readerBookmarksOpen = false }
        )
    }
    if (findOpen && prepared != null) {
        PdfiumSearchDialog(prepared.uri, onDismiss = { findOpen = false }, onPage = { goToPage(it); findOpen = false })
    }
    if (outlineOpen) {
        AlertDialog(
            onDismissRequest = { outlineOpen = false },
            title = { Text(stringResource(R.string.pdf_outline)) },
            text = {
                if (outline.isEmpty()) Text(stringResource(R.string.pdf_outline_empty))
                else LazyColumn(Modifier.heightIn(max = 360.dp)) {
                    items(outline) { item ->
                        TextButton(onClick = { goToPage(item.page); outlineOpen = false }) {
                            Text(item.title, modifier = Modifier.padding(start = (item.depth.coerceAtMost(6) * 12).dp))
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { outlineOpen = false }) { Text(stringResource(R.string.close)) } }
        )
    }
    }
}

private data class PdfiumSource(val uri: Uri, val temp: File? = null)
private data class PdfiumOutlineItem(val title: String, val page: Int, val depth: Int)

private fun flattenOutline(items: List<PdfDocument.Bookmark>): List<PdfiumOutlineItem> =
    buildList {
        fun append(items: List<PdfDocument.Bookmark>, depth: Int) {
            if (depth > 40 || size >= 5000) return
            for (item in items) {
                if (size >= 5000) return
                if (item.pageIdx in 0L..Int.MAX_VALUE.toLong()) {
                    add(PdfiumOutlineItem(item.title, item.pageIdx.toInt(), depth))
                }
                append(item.children.orEmpty(), depth + 1)
            }
        }
        append(items, 0)
    }

private suspend fun preparePdfiumSource(context: Context, uri: Uri): PdfiumSource = withContext(Dispatchers.IO) {
    val seekable = runCatching {
        context.contentResolver.openFileDescriptor(uri, "r")?.use {
            Os.lseek(it.fileDescriptor, 0L, OsConstants.SEEK_CUR)
            true
        } ?: false
    }.getOrDefault(false)
    if (seekable) return@withContext PdfiumSource(uri)
    val temp = AppUtilsHelper.cache.tempFile(CacheManager.Area.Previews, "pdfium_", ".pdf")
    try {
        val stream = context.contentResolver.openInputStream(uri) ?: error("PDF stream unavailable")
        stream.use { input ->
            FileOutputStream(temp).use { output ->
                val buffer = ByteArray(64 * 1024)
                while (true) {
                    coroutineContext.ensureActive()
                    val count = input.read(buffer)
                    if (count < 0) break
                    output.write(buffer, 0, count)
                }
            }
        }
        PdfiumSource(Uri.fromFile(temp), temp)
    } catch (e: Throwable) {
        temp.delete()
        throw e
    }
}

/** Search uses separate, short-lived PDFium documents in batches; no resident index. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PdfiumSearchDialog(uri: Uri, onDismiss: () -> Unit, onPage: (Int) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var pages by remember { mutableStateOf<List<Int>>(emptyList()) }
    var completed by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var job by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    DisposableEffect(Unit) { onDispose { job?.cancel() } }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.pdf_find)) },
        text = {
            Column {
                OutlinedTextField(value = query, onValueChange = { query = it }, singleLine = true,
                    label = { Text(stringResource(R.string.pdf_find)) })
                if (busy) CircularProgressIndicator()
                if (failed) Text(stringResource(R.string.failed_to_open_pdf))
                if (completed && pages.isEmpty()) Text(stringResource(R.string.pdf_find_empty))
                LazyColumn(Modifier.heightIn(max = 280.dp)) {
                    items(pages) { page ->
                        TextButton(onClick = { onPage(page) }) { Text(stringResource(R.string.pdf_find_page, page + 1)) }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = query.isNotBlank() && !busy, onClick = {
                job?.cancel()
                busy = true
                completed = false
                failed = false
                pages = emptyList()
                val target = query.trim()
                job = scope.launch {
                    try {
                        pages = searchPdfium(context, uri, target)
                        completed = true
                    } catch (e: CancellationException) { throw e }
                    catch (e: Exception) { failed = true; AppLog.w("PdfiumViewer", "PDF search failed", e) }
                    finally { busy = false }
                }
            }) { Text(stringResource(R.string.pdf_find)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) } }
    )
}

private suspend fun searchPdfium(context: Context, uri: Uri, query: String): List<Int> =
    withContext(Dispatchers.IO) {
        val core = PdfiumCore(context)
        val result = mutableListOf<Int>()
        var offset = 0
        var total = Int.MAX_VALUE
        while (offset < total) {
            coroutineContext.ensureActive()
            val fd = context.contentResolver.openFileDescriptor(uri, "r") ?: error("PDF unavailable")
            val document = try { core.newDocument(fd) } catch (e: Throwable) { fd.close(); throw e }
            try {
                total = core.getPageCount(document)
                val stop = minOf(offset + 8, total)
                for (page in offset until stop) {
                    coroutineContext.ensureActive()
                    core.openPage(document, page)
                    try {
                        if (core.getPageText(document, page).contains(query, ignoreCase = true)) result.add(page)
                    } finally { core.closeTextPage(document, page) }
                }
                offset = stop
            } finally { core.closeDocument(document) }
        }
        result
    }
