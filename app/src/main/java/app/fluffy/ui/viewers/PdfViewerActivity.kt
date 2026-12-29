package app.fluffy.ui.viewers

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
import androidx.lifecycle.lifecycleScope
import app.fluffy.io.SafIo
import kotlinx.coroutines.flow.first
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

class PdfViewerActivity : ComponentActivity(), KoinComponent {
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(ContextCompat.getContextForLanguage(newBase))
    }

    private val settings: SettingsRepository by inject()
    private val io: SafIo by inject()
    companion object {
        const val EXTRA_URI = "uri"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val inputUri = (intent.getStringExtra(EXTRA_URI)?.let(Uri::parse)) ?: intent.data
        if (inputUri == null) {
            finish(); return
        }
        // Grant read (if caller didn’t set)
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)

        // External PDF intents enter this exported Activity directly. Honor
        // the same optional reader setting before opening the native renderer.
        // Explicit internal native-viewer calls (EXTRA_URI) stay unchanged.
        if(intent.action==Intent.ACTION_VIEW && intent.data==inputUri && !intent.hasExtra(EXTRA_URI)){
            lifecycleScope.launch {
                val enabled=settings.settingsFlow.first().enableClassicLibrera
                if(enabled){
                    val handedOff=try{
                        val (name,mime)=withContext(Dispatchers.IO){
                            val providerName=runCatching{io.queryDisplayName(inputUri)}.getOrNull()
                            val resolvedMime=runCatching{contentResolver.getType(inputUri)}.getOrNull()
                            val mime=if(intent.type.equals("application/pdf",ignoreCase=true))intent.type else resolvedMime ?: intent.type
                            (providerName ?: inputUri.lastPathSegment) to mime
                        }
                        LibreraReaderRoute.openExternalPdf(this@PdfViewerActivity,inputUri,name,mime)
                    }catch(e:CancellationException){throw e}
                    catch(e:Exception){false}
                    if(handedOff){finish();return@launch}
                }
                showNative(inputUri)
            }
        }else showNative(inputUri)
    }

    private fun showNative(inputUri:Uri){
        setContent {
            val s = settings.settingsFlow.collectAsState(initial = null).value ?: return@setContent
            val coroutineScope = rememberCoroutineScope()
            AppTheme(settings = s) {
                val onColorModeChange: (PdfColorMode) -> Unit = { mode ->
                    coroutineScope.launch { settings.updateSettings { it.copy(pdfColorMode = mode) } }
                }
                FullscreenPdfViewer(inputUri, s, onColorModeChange, onClose = { finish() })
            }
        }
    }
}

private data class PdfViewportRequest(
    val pageIndex: Int,
    val width: Int,
    val height: Int,
    val zoom: Float,
    val offset: Offset,
    val wholePage: Boolean = false
)

private data class PdfViewportTile(val bitmap: Bitmap, val left: Int, val top: Int)

private class PdfDoc(
    private val pfd: ParcelFileDescriptor,
    private val tmpFile: File? = null
) : AutoCloseable {
    private val renderer: PdfRenderer = PdfRenderer(pfd)
    private val rendererLock = Any()
    val pageCount: Int = renderer.pageCount

    // Cache only the fit-to-screen previews, not zoomed pages.
    private val cache = object : LruCache<String, Bitmap>(16 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount
    }

    suspend fun render(pageIndex: Int, viewportW: Int, viewportH: Int): Bitmap =
        withContext(Dispatchers.IO) {
            synchronized(rendererLock) {
                val page = renderer.openPage(pageIndex)
                try {
                    val fit = minOf(viewportW.toFloat() / page.width, viewportH.toFloat() / page.height)
                    val rawW = page.width * fit
                    val rawH = page.height * fit
                    val targetW = ceil(rawW).toInt().coerceIn(1, viewportW)
                    val targetH = ceil(rawH).toInt().coerceIn(1, viewportH)
                    val key = "$pageIndex@${targetW}x${targetH}"
                    cache.get(key)?.let { return@synchronized it }
                    val bmp = createBitmap(targetW, targetH)
                    try {
                        bmp.eraseColor(Color.WHITE)
                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        cache.put(key, bmp)
                        bmp
                    } catch (e: Exception) {
                        bmp.recycle()
                        throw e
                    }
                } finally { page.close() }
            }
        }

    // Android's affine matrix renders just the visible subsection at screen pixel density.
    // A quarter-viewport buffer on each side covers one D-pad pan step.
    // Allocation stays bounded by viewport size, never the full zoomed page.
    suspend fun renderVisible(request: PdfViewportRequest): PdfViewportTile? =
        withContext(Dispatchers.IO) {
            synchronized(rendererLock) {
                val page = renderer.openPage(request.pageIndex)
                try {
                    val fit = minOf(request.width.toFloat() / page.width, request.height.toFloat() / page.height)
                    val scale = fit * request.zoom
                    val left = (request.width - page.width * scale) / 2f + request.offset.x
                    val top = (request.height - page.height * scale) / 2f + request.offset.y
                    val padX = (request.width / 4).coerceAtMost(512)
                    val padY = (request.height / 4).coerceAtMost(512)
                    val fullW = ceil(page.width * scale).toLong() + 2
                    val fullH = ceil(page.height * scale).toLong() + 2
                    val whole = request.wholePage && fullW * fullH <= 8_000_000L
                    val x0 = if (whole) floor(left).toInt() else floor(left).toInt().coerceIn(-padX, request.width + padX)
                    val y0 = if (whole) floor(top).toInt() else floor(top).toInt().coerceIn(-padY, request.height + padY)
                    val x1 = if (whole) ceil(left + page.width * scale).toInt() else ceil(left + page.width * scale).toInt().coerceIn(-padX, request.width + padX)
                    val y1 = if (whole) ceil(top + page.height * scale).toInt() else ceil(top + page.height * scale).toInt().coerceIn(-padY, request.height + padY)
                    if (x1 <= x0 || y1 <= y0) return@synchronized null
                    val bitmap = createBitmap(x1 - x0, y1 - y0)
                    try {
                        bitmap.eraseColor(Color.WHITE)
                        val matrix = Matrix().apply {
                            setScale(scale, scale)
                            postTranslate(left - x0, top - y0)
                        }
                        page.render(bitmap, null, matrix, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        PdfViewportTile(bitmap, x0, y0)
                    } catch (e: Exception) {
                        bitmap.recycle()
                        throw e
                    }
                } finally { page.close() }
            }
        }

    override fun close() {
        synchronized(rendererLock) {
            try { renderer.close() } catch (_: Exception) {}
            try { pfd.close() } catch (_: Exception) {}
            runCatching { tmpFile?.delete() }
            cache.evictAll()
        }
    }

    companion object {
        private fun hasPdfHeader(context: Context, uri: Uri): Boolean {
            return try {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    val header = ByteArray(5)
                    var read = 0
                    while (read < 5) {
                        val r = input.read(header, read, 5 - read)
                        if (r <= 0) break
                        read += r
                    }
                    if (read < 5) return false
                    header[0] == '%'.code.toByte() && header[1] == 'P'.code.toByte() &&
                        header[2] == 'D'.code.toByte() && header[3] == 'F'.code.toByte() && header[4] == '-'.code.toByte()
                } ?: false
            } catch (e: Exception) {
                AppLog.d("PdfViewer", "hasPdfHeader failed: $uri", e)
                false
            }
        }

        suspend fun open(context: Context, uri: Uri): PdfDoc? =
            withContext(Dispatchers.IO) {
                withTimeoutOrNull(3000) {
                    val hasHeader = hasPdfHeader(context, uri)

                    var pfd: ParcelFileDescriptor? = null
                    var tmpFile: File? = null
                    try {
                        pfd = runCatching {
                            context.contentResolver.openFileDescriptor(uri, "r")
                        }.getOrNull()

                        if (pfd == null) {
                            tmpFile = AppUtilsHelper.cache.tempFile(
                                CacheManager.Area.Previews, "doc_", ".pdf"
                            )
                            runCatching {
                                context.contentResolver.openInputStream(uri)?.use { src ->
                                    FileOutputStream(tmpFile).use { dst -> src.copyTo(dst) }
                                }
                            }
                            if (!hasHeader && tmpFile.length() == 0L) {
                                runCatching { tmpFile.delete() }
                                return@withTimeoutOrNull null
                            }
                            pfd = ParcelFileDescriptor.open(tmpFile, ParcelFileDescriptor.MODE_READ_ONLY)
                        }

                        if (pfd != null) {
                            if (pfd.statSize == 0L) {
                                try { pfd.close() } catch (_: Exception) {}
                                runCatching { tmpFile?.delete() }
                                return@withTimeoutOrNull null
                            }
                            runCatching { PdfDoc(pfd, tmpFile) }.getOrNull() ?: run {
                                try { pfd.close() } catch (_: Exception) {}
                                runCatching { tmpFile?.delete() }
                                null
                            }
                        } else null
                    } catch (e: Exception) {
                        AppLog.w("PdfViewer", "open failed: $uri", e)
                        try { pfd?.close() } catch (_: Exception) {}
                        null
                    }
                }
            }
    }
}

@Composable
private fun PdfPageImage(
    doc: PdfDoc,
    pageIndex: Int,
    viewportW: Int,
    viewportH: Int,
    colorMode: PdfColorMode,
    darkModeActive: Boolean,
    onPageAspect: (Float) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var bmp by remember(pageIndex) { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(pageIndex, viewportW, viewportH, doc) {
        bmp = null
        try { bmp = doc.render(pageIndex, viewportW, viewportH) }
        catch (e: CancellationException) { throw e }
        catch (e: Exception) { AppLog.d("PdfViewer", "Preview render failed", e) }
    }

    LaunchedEffect(bmp?.width, bmp?.height) {
        bmp?.let { if (it.height > 0) onPageAspect(it.width.toFloat() / it.height.toFloat()) }
    }

    val colorFilter = remember(colorMode, darkModeActive) {
        if (darkModeActive) {
            PdfColorMatrix.forMode(colorMode)?.let { ColorFilter.colorMatrix(it) }
        } else {
            null
        }
    }

    bmp?.let {
        Image(
            bitmap = it.asImageBitmap(),
            contentDescription = null,
            modifier = modifier,
            contentScale = ContentScale.Fit,
            colorFilter = colorFilter
        )
    }
}

@SuppressLint("UnusedBoxWithConstraintsScope")
@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun FullscreenPdfViewer(
    uri: Uri,
    appSettings: AppSettings,
    onColorModeChange: (PdfColorMode) -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    var doc by remember(uri) { mutableStateOf<PdfDoc?>(null) }
    var loading by remember(uri) { mutableStateOf(true) }
    var loadError by remember(uri) { mutableStateOf<String?>(null) }
    val pdfLoadError = stringResource(R.string.failed_to_open_pdf)

    LaunchedEffect(uri) {
        loading = true
        loadError = null
        doc = PdfDoc.open(context, uri)
        loading = false
        if (doc == null) loadError = pdfLoadError
    }

    if (loading) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularWavyProgressIndicator()
        }
        BackHandler { onClose() }
        return
    }
    if (doc == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(24.dp)
            ) {
                Text(loadError ?: pdfLoadError, style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.padding(8.dp))
                Button(onClick = onClose) { Text(stringResource(R.string.close)) }
            }
        }
        BackHandler { onClose() }
        return
    }

    val pageCount = doc!!.pageCount
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { pageCount })
    LaunchedEffect(uri, pageCount) {
        runCatching { pagerState.scrollToPage(0) }
    }
    BackHandler { onClose() }

    val cfg = LocalConfiguration.current
    val density = LocalDensity.current
    val fallbackW = with(density) { cfg.screenWidthDp.dp.roundToPx() }
    val fallbackH = with(density) { cfg.screenHeightDp.dp.roundToPx() }
    var viewportW by remember(uri) { mutableStateOf(fallbackW) }
    var viewportH by remember(uri) { mutableStateOf(fallbackH) }

    val viewerScope = rememberCoroutineScope()
    val zoomPrefs = remember(context) { context.getSharedPreferences("pdf_zoom", Context.MODE_PRIVATE) }
    var calibratedZoom by remember { mutableFloatStateOf(zoomPrefs.getFloat("preferred_scale", 2f).coerceIn(1.1f, 5f)) }
    var zoomMode by remember(uri) { mutableStateOf(false) }
    var currentPageScale by remember { mutableFloatStateOf(1f) }
    var isNavigating by remember { mutableStateOf(false) }

    var zoomIn: (() -> Unit)? by remember { mutableStateOf(null) }
    var zoomOut: (() -> Unit)? by remember { mutableStateOf(null) }
    var toggleZoom: (() -> Unit)? by remember { mutableStateOf(null) }
    var setCustomZoom: ((Float) -> Unit)? by remember { mutableStateOf(null) }
    var editingPageNumber by remember { mutableStateOf(false) }
    var zoomTarget by remember(uri) { mutableFloatStateOf(1f) }
    var okHoldJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    var okLongTriggered by remember { mutableStateOf(false) }
    var panLeft: (() -> Unit)? by remember { mutableStateOf(null) }
    var panRight: (() -> Unit)? by remember { mutableStateOf(null) }
    var panUp: (() -> Unit)? by remember { mutableStateOf(null) }
    var panDown: (() -> Unit)? by remember { mutableStateOf(null) }

    val counterFocus = remember { FocusRequester() }
    val editorFocus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(editingPageNumber) {
        if (editingPageNumber) {
            editorFocus.requestFocus()
            keyboard?.show()
        } else counterFocus.requestFocus()
    }
    BackHandler(enabled = editingPageNumber) { editingPageNumber = false; keyboard?.hide() }

    fun stepPage(delta: Int) {
        val page = (pagerState.currentPage + delta).coerceIn(0, pageCount - 1)
        if (!isNavigating && page != pagerState.currentPage) {
            isNavigating = true
            viewerScope.launch {
                try { pagerState.scrollToPage(page) } finally { isNavigating = false }
            }
        }
    }
    fun adjustZoom(delta: Float) {
        val value = (((zoomTarget + delta) * 10f).roundToInt() / 10f).coerceIn(1f, 5f)
        zoomTarget = value
        if (value > 1.01f) {
            calibratedZoom = value
            zoomPrefs.edit().putFloat("preferred_scale", value).apply()
        }
        setCustomZoom?.invoke(value)
    }

    val initialDarkMode = appIsDarkTheme(appSettings)
    var pdfDarkMode by remember { mutableStateOf(initialDarkMode) }
    val colorMode = appSettings.pdfColorMode

    AppTheme(settings = appSettings, darkTheme = pdfDarkMode) {
    Scaffold(
        topBar = {
            Box {
                TopAppBar(
                    title = {
                        if (editingPageNumber) {
                            EditablePageIndicator(
                                currentPage = pagerState.currentPage,
                                pageCount = pageCount,
                                modifier = Modifier.focusRequester(editorFocus),
                                onNavigate = { viewerScope.launch { pagerState.scrollToPage(it) } },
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
                                                    toggleZoom?.invoke()
                                                }
                                                okLongTriggered = false
                                            }
                                            return@onPreviewKeyEvent true
                                        }
                                        if (ev.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                                        when (ev.key) {
                                            Key.Plus, Key.NumPadAdd, Key.Equals -> { adjustZoom(0.1f); true }
                                            Key.Minus, Key.NumPadSubtract -> { adjustZoom(-0.1f); true }
                                            Key.DirectionUp -> { if (zoomMode) panUp?.invoke() else stepPage(-1); true }
                                            Key.DirectionDown -> { if (zoomMode) panDown?.invoke() else stepPage(1); true }
                                            Key.DirectionLeft -> if (zoomMode) { panLeft?.invoke(); true } else false
                                            Key.DirectionRight -> if (zoomMode) { panRight?.invoke(); true } else false
                                            else -> false
                                        }
                                    }
                                    .focusable(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = (pagerState.currentPage + 1).toString(),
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
        Box(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .background(MaterialTheme.colorScheme.surfaceContainerLowest),
            contentAlignment = Alignment.Center
        ) {
            HorizontalPager(state = pagerState, modifier = Modifier.fillMaxSize(), beyondViewportPageCount = if (zoomMode) 1 else 0) { page ->
                BoxWithConstraints(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    val cw = with(density) { maxWidth.roundToPx() }
                    val ch = with(density) { maxHeight.roundToPx() }
                    LaunchedEffect(cw, ch) {
                        viewportW = cw.coerceAtLeast(64)
                        viewportH = ch.coerceAtLeast(64)
                    }
                    val vw = cw.coerceAtLeast(64)
                    val vh = ch.coerceAtLeast(64)
                    val scope = rememberCoroutineScope()
                    val minScale = 1f
                    val maxScale = 5f
                    val scaleAnim = remember(page) { Animatable(if (zoomMode) calibratedZoom else 1f) }
                    val offsetAnim = remember(page) { Animatable(Offset.Zero, Offset.VectorConverter) }
                    var pageFitHeight by remember(page, vw, vh) { mutableFloatStateOf(vh.toFloat()) }
                    var pageFitWidth by remember(page, vw, vh) { mutableFloatStateOf(vw.toFloat()) }
                    var knownAspect by remember(page, vw, vh) { mutableStateOf(false) }
                    LaunchedEffect(page, pagerState.currentPage, calibratedZoom, zoomMode, knownAspect) {
                        if (page != pagerState.currentPage) {
                            val nextScale = if (zoomMode) calibratedZoom else 1f
                            scaleAnim.snapTo(nextScale)
                            offsetAnim.snapTo(if (zoomMode) Offset(0f, ((nextScale * pageFitHeight - vh) / 2f).coerceAtLeast(0f)) else Offset.Zero)
                        }
                    }

                    LaunchedEffect(page, pagerState.currentPage, scaleAnim.value) {
                        if (page == pagerState.currentPage) currentPageScale = scaleAnim.value
                    }

                    fun clampOffset(o: Offset, s: Float): Offset {
                        val mx = ((s * vw - vw) / 2f).coerceAtLeast(0f)
                        val my = ((s * vh - vh) / 2f).coerceAtLeast(0f)
                        return Offset(o.x.coerceIn(-mx, mx), o.y.coerceIn(-my, my))
                    }

                    @Suppress("DEPRECATION")
                    val transformState = rememberTransformableState { zoomChange, panChange, _ ->
                        val newScale = (scaleAnim.value * zoomChange).coerceIn(minScale, maxScale)
                        scope.launch { scaleAnim.snapTo(newScale) }
                        val newOffset = clampOffset(offsetAnim.value + panChange, newScale)
                        scope.launch { offsetAnim.snapTo(newOffset) }
                    }

                    fun animateZoomTo(target: Float, tap: Offset? = null, anchorTop: Boolean = false) {
                        val startScale = scaleAnim.value
                        val factor = (target / startScale).coerceIn(0.01f, 100f)
                        val startOffset = offsetAnim.value
                        val targetOffset = when {
                            anchorTop -> Offset(0f, ((target * pageFitHeight - vh) / 2f).coerceAtLeast(0f))
                            tap != null -> (startOffset - tap) * factor + tap
                            else -> startOffset
                        }
                        val spec = tween<Float>(durationMillis = 180)
                        scope.launch {
                            launch { scaleAnim.animateTo(target, spec) }
                            launch { offsetAnim.animateTo(clampOffset(targetOffset, target), tween(180)) }
                        }
                    }

                    LaunchedEffect(page, pagerState.currentPage) {
                        if (page == pagerState.currentPage) {
                            val desired = if (zoomMode) calibratedZoom else 1f
                            scaleAnim.snapTo(desired)
                            offsetAnim.snapTo(if (zoomMode) Offset(0f, ((desired * pageFitHeight - vh) / 2f).coerceAtLeast(0f)) else Offset.Zero)
                            val panStepX = vw * 0.25f
                            val panStepY = vh * 0.25f
                            zoomIn = { zoomMode = true; animateZoomTo((scaleAnim.value + 0.25f).coerceIn(minScale, maxScale)) }
                            zoomOut = {
                                val t = (scaleAnim.value - 0.25f).coerceIn(minScale, maxScale)
                                zoomMode = t > 1.01f
                                animateZoomTo(if (t == minScale) 1f else t)
                            }
                            toggleZoom = {
                                val zoomingIn = !zoomMode
                                zoomMode = zoomingIn
                                animateZoomTo(if (zoomingIn) calibratedZoom else 1f, anchorTop = zoomingIn)
                            }
                            setCustomZoom = { target ->
                                zoomMode = target > 1.01f
                                animateZoomTo(target.coerceIn(1f, 5f), anchorTop = scaleAnim.value <= 1.01f && target > 1f)
                            }
                            panLeft  = { scope.launch { offsetAnim.animateTo(clampOffset(offsetAnim.value + Offset(panStepX, 0f), scaleAnim.value), tween(120)) } }
                            panRight = { scope.launch { offsetAnim.animateTo(clampOffset(offsetAnim.value + Offset(-panStepX, 0f), scaleAnim.value), tween(120)) } }
                            panUp    = { scope.launch { offsetAnim.animateTo(clampOffset(offsetAnim.value + Offset(0f, panStepY), scaleAnim.value), tween(120)) } }
                            panDown  = { scope.launch { offsetAnim.animateTo(clampOffset(offsetAnim.value + Offset(0f, -panStepY), scaleAnim.value), tween(120)) } }
                        }
                    }

                    val zoomed = scaleAnim.value > 1.01f
                    val fullPixels = (ceil(pageFitWidth * scaleAnim.value).toLong() + 4) *
                        (ceil(pageFitHeight * scaleAnim.value).toLong() + 4)
                    val current = page == pagerState.currentPage
                    // Limit adjacent-page prefetch to modest bitmaps; avoid excessive RAM at high zoom.
                    val wholePage = knownAspect && fullPixels <= (if (current) 8_000_000L else 3_000_000L)
                    val activeZoom = zoomed && (current || wholePage)
                    val visibleRequest = if (activeZoom && !scaleAnim.isRunning && knownAspect) {
                        // Snap render positions to a moderate grid so a continuous pan does
                        // not cancel the render on every animation frame.
                        val stepX = (vw / 8f).coerceAtLeast(1f)
                        val stepY = (vh / 8f).coerceAtLeast(1f)
                        val anchor = Offset(
                            (offsetAnim.value.x / stepX).roundToInt() * stepX,
                            (offsetAnim.value.y / stepY).roundToInt() * stepY
                        )
                        PdfViewportRequest(page, vw, vh, scaleAnim.value, if (wholePage) Offset.Zero else anchor, wholePage)
                    } else null
                    var sharpTile by remember(doc, page) { mutableStateOf<Pair<PdfViewportRequest, PdfViewportTile>?>(null) }
                    LaunchedEffect(doc, visibleRequest, activeZoom) {
                        if (!activeZoom) { sharpTile = null; return@LaunchedEffect }
                        val request = visibleRequest ?: return@LaunchedEffect
                        // Keep displaying the last sharp tile until the buffered replacement arrives.
                        try {
                            doc?.renderVisible(request)?.let { sharpTile = request to it }
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            AppLog.d("PdfViewer", "Viewport render failed", e)
                        }
                    }

                    Box(
                        Modifier
                            .fillMaxSize()
                            .pointerInput(page) {
                                detectTapGestures(
                                    onDoubleTap = { pos ->
                                        val s = scaleAnim.value
                                        val next = when {
                                            s < 1.75f -> 2f
                                            s < 2.75f -> 3f
                                            else -> 1f
                                        }
                                        zoomTarget = next
                                        zoomMode = next > 1.01f
                                        animateZoomTo(next, tap = pos)
                                    }
                                )
                            }
                            .transformable(
                                state = transformState,
                                enabled = scaleAnim.value > 1.01f
                            )
                            .graphicsLayer {
                                translationX = offsetAnim.value.x
                                translationY = offsetAnim.value.y
                                scaleX = scaleAnim.value
                                scaleY = scaleAnim.value
                                // Never magnify a low-resolution preview under a sharp render.
                                alpha = if (scaleAnim.value > 1.01f) 0f else 1f
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        PdfPageImage(
                            doc = doc!!,
                            pageIndex = page,
                            viewportW = vw,
                            viewportH = vh,
                            colorMode = colorMode,
                            darkModeActive = pdfDarkMode,
                            onPageAspect = { aspect ->
                                pageFitHeight = minOf(vh.toFloat(), vw / aspect)
                                pageFitWidth = minOf(vw.toFloat(), vh * aspect)
                                knownAspect = true
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    val sharp = sharpTile?.takeIf { (request, _) ->
                        zoomed && request.pageIndex == page && request.width == vw && request.height == vh &&
                            request.zoom == scaleAnim.value
                    }
                    if (sharp != null) {
                        val (request, tile) = sharp
                        val filter = remember(colorMode, pdfDarkMode) {
                            if (pdfDarkMode) PdfColorMatrix.forMode(colorMode)?.let { ColorFilter.colorMatrix(it) } else null
                        }
                        Canvas(Modifier.fillMaxSize().clipToBounds()) {
                            val delta = offsetAnim.value - request.offset
                            drawImage(
                                image = tile.bitmap.asImageBitmap(),
                                topLeft = Offset(tile.left.toFloat(), tile.top.toFloat()) + delta,
                                colorFilter = filter
                            )
                        }
                    }
                }
            }
        }
    }
    }

    DisposableEffect(doc) {
        onDispose { doc?.close() }
    }
}

