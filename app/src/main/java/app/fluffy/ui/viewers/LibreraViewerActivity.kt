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
import androidx.compose.runtime.key
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.first
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color as ComposeColor
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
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
import app.fluffy.io.SafIo
import app.fluffy.librera.engine.LibreraConverters
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Search
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import java.io.File
import java.io.FileOutputStream

class LibreraViewerActivity : ComponentActivity(), KoinComponent {
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(ContextCompat.getContextForLanguage(newBase))
    }

    private var readerResumed by mutableStateOf(false)
    private var oledKeyHandler: ((KeyEvent) -> Boolean)? = null
    override fun onResume() { super.onResume(); readerResumed = true }
    override fun onPause() { readerResumed = false; oledKeyHandler = null; super.onPause() }
    override fun dispatchKeyEvent(event: KeyEvent): Boolean =
        if (oledKeyHandler?.invoke(event) == true) true else super.dispatchKeyEvent(event)

    private val settings: SettingsRepository by inject()
    private val io: SafIo by inject()
    companion object {
        const val EXTRA_URI = "uri"
        const val EXTRA_NAME = "name"
        const val EXTRA_ORIGINAL_URI = "original_uri"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val inputUri = (intent.getStringExtra(EXTRA_URI)?.let(Uri::parse)) ?: intent.data
        if (inputUri == null) {
            finish(); return
        }
        val displayName = intent.getStringExtra(EXTRA_NAME) ?: inputUri.lastPathSegment ?: "document"
        val originalUri = intent.getStringExtra(EXTRA_ORIGINAL_URI)?.let(Uri::parse) ?: inputUri
        // Grant read (if caller didn’t set)
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)

        setContent {
            val s = settings.settingsFlow.collectAsState(initial = null).value ?: return@setContent
            val viewerScope = rememberCoroutineScope()
            val prefs = remember { getSharedPreferences("librera_color", Context.MODE_PRIVATE) }
            var readerColor by remember { mutableStateOf(runCatching { PdfColorMode.valueOf(prefs.getString("mode", s.pdfColorMode.name) ?: s.pdfColorMode.name) }.getOrDefault(s.pdfColorMode)) }
            AppTheme(settings = s) {
                val onColorModeChange: (PdfColorMode) -> Unit = { mode ->
                    readerColor = mode; prefs.edit().putString("mode",mode.name).apply()
                }
                FullscreenLibreraViewer(inputUri, originalUri, displayName, io, s.copy(pdfColorMode=readerColor), onColorModeChange,
                    onOledSettingsChange = { brightness, shift -> viewerScope.launch {
                        settings.updateSettings { it.copy(libreraOledBrightness=brightness,libreraOledShift=shift) }
                    } },
                    readerResumed = readerResumed, setOledKeyHandler = { oledKeyHandler = it }, onClose = { finish() })
            }
        }
    }
}

@Composable
private fun LibreraPageImage(
    doc: LibreraDoc,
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
        catch (e: Exception) { AppLog.d("LibreraViewer", "Preview render failed", e) }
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
private fun FullscreenLibreraViewer(
    uri: Uri,
    originalUri: Uri,
    displayName: String,
    io: SafIo,
    appSettings: AppSettings,
    onColorModeChange: (PdfColorMode) -> Unit,
    onOledSettingsChange: (Float,Float) -> Unit,
    readerResumed: Boolean,
    setOledKeyHandler: (((KeyEvent) -> Boolean)?) -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val reflowPrefs=remember(context){LibreraReflowPreferences(context)}
    var scrollSpeedPercent by remember(context){mutableIntStateOf(reflowPrefs.loadScrollSpeed())}
    val currentScrollSpeed by rememberUpdatedState(scrollSpeedPercent)
    var startupPreference by remember(uri){mutableStateOf(reflowPrefs.load())}
    var startupMode by remember(uri){mutableStateOf(LibreraReflowMode.OFF)}
    var startupLayoutFailure by remember(uri){mutableStateOf(false)}
    var doc by remember(uri) { mutableStateOf<LibreraDoc?>(null) }
    var loading by remember(uri) { mutableStateOf(true) }
    var loadError by remember(uri) { mutableStateOf<String?>(null) }
    val pdfLoadError = stringResource(R.string.librera_open_failed)
    val openingConfig = LocalConfiguration.current
    var password by remember(uri) { mutableStateOf("") }
    var passwordNeeded by remember(uri) { mutableStateOf(false) }
    var passwordAttempt by remember(uri) { mutableStateOf(0) }
    DisposableEffect(uri) { onDispose { LibreraConverters.cancel() } }

    LaunchedEffect(uri,passwordAttempt) {
        loading = true
        loadError = null
        passwordNeeded = false
        startupMode=LibreraReflowMode.OFF;startupLayoutFailure=false
        startupPreference=reflowPrefs.load()
        val preferred=startupPreference
        var unowned:LibreraDoc?=null
        try {
            val w=openingConfig.screenWidthDp
            val h=openingConfig.screenHeightDp-64
            val current=LibreraDoc.open(context,io,uri,displayName,w,h,password)
            unowned=current
            if(preferred.enabled && current.isTextReflowable && !current.isPdfReflowCandidate) {
                try {
                    if(preferred.mode==LibreraReflowMode.BOOK)current.setReflow(true,preferred.fontSize,w,h,0)
                    startupMode=preferred.mode
                } catch(e:CancellationException){throw e}
                catch(e:Exception){startupLayoutFailure=true}
            }
            // Transfer ownership only after all asynchronous startup work; on Back/cancel
            // the unowned native session must be closed and temporary files removed.
            doc=current
            unowned=null
        } catch (e: CancellationException) { throw e }
        catch(e:Exception) {
            passwordNeeded = e.cause is org.ebookdroid.droids.mupdf.codec.exceptions.MuPdfPasswordException || e is org.ebookdroid.droids.mupdf.codec.exceptions.MuPdfPasswordException
            loadError = pdfLoadError
        } finally {
            unowned?.let{ pending -> withContext(NonCancellable+Dispatchers.IO){pending.close()} }
            loading = false
        }
    }

    if (loading) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularWavyProgressIndicator()
        }
        BackHandler { onClose() }
        return
    }
    if (doc == null) {
        if(passwordNeeded) LibreraPasswordDialog(onConfirm={ password=it; passwordAttempt++ },onDismiss=onClose)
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

    var pageCount by remember(doc) { mutableStateOf(doc!!.pageCount) }
    var layoutEpoch by remember(doc) { mutableStateOf(0) }
    var layoutPage by remember(doc) { mutableStateOf(0) }
    var reflowMode by remember(doc) { mutableStateOf(startupMode) }
    var textSize by remember(doc) { mutableStateOf(startupPreference.fontSize) }
    var textSizePreferred by remember(doc) { mutableStateOf(startupPreference.preferredSize) }
    var layoutBusy by remember(doc) { mutableStateOf(false) }
    var layoutFailure by remember(doc) { mutableStateOf(startupLayoutFailure) }
    val pagerState = key(layoutEpoch) { rememberPagerState(initialPage = layoutPage, pageCount = { pageCount }) }
    // Per-source-page support may differ (e.g. a vector diagram); retain the selected
    // global mode but use the original viewer controls for that unsupported page.
    var wrapStatusPage by remember(doc,layoutEpoch){mutableStateOf(-1)}
    var wrapStatusAvailable by remember(doc,layoutEpoch){mutableStateOf(false)}
    val activeSourceWrap = reflowMode==LibreraReflowMode.PAGE && wrapStatusPage==pagerState.currentPage && wrapStatusAvailable
    val textReflow = reflowMode==LibreraReflowMode.BOOK || (reflowMode==LibreraReflowMode.PAGE && (activeSourceWrap||wrapStatusPage!=pagerState.currentPage))
    var wrappedMove:((Int,Boolean)->Unit)? by remember(doc){mutableStateOf(null)}
    var wrappedRelease:((Int)->Unit)? by remember(doc){mutableStateOf(null)}
    var wrappedCancel:(()->Unit)? by remember(doc){mutableStateOf(null)}
    BackHandler { onClose() }

    val cfg = LocalConfiguration.current
    val density = LocalDensity.current
    val fallbackW = with(density) { cfg.screenWidthDp.dp.roundToPx() }
    val fallbackH = with(density) { cfg.screenHeightDp.dp.roundToPx() }
    var viewportW by remember(uri) { mutableStateOf(fallbackW) }
    var viewportH by remember(uri) { mutableStateOf(fallbackH) }

    val viewerScope = rememberCoroutineScope()
    val zoomPrefs = remember(context) { context.getSharedPreferences("librera_zoom", Context.MODE_PRIVATE) }
    var calibratedZoom by remember { mutableFloatStateOf(zoomPrefs.getFloat("preferred_scale", 2f).coerceIn(1.1f, 5f)) }
    var zoomMode by remember(uri) { mutableStateOf(false) }
    var currentPageScale by remember { mutableFloatStateOf(1f) }
    var isNavigating by remember { mutableStateOf(false) }

    var zoomIn: (() -> Unit)? by remember { mutableStateOf(null) }
    var zoomOut: (() -> Unit)? by remember { mutableStateOf(null) }
    var toggleZoom: (() -> Unit)? by remember { mutableStateOf(null) }
    var setCustomZoom: ((Float) -> Unit)? by remember { mutableStateOf(null) }
    var editingPageNumber by remember { mutableStateOf(false) }
    var edgeDestination by remember(doc) { mutableStateOf<Pair<Int,Int>?>(null) }
    var edgeKeyHeld by remember(doc) { mutableStateOf(0) }
    var zoomTarget by remember(uri) { mutableFloatStateOf(1f) }
    var okHoldJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    var okLongTriggered by remember { mutableStateOf(false) }
    var panLeft: ((Boolean) -> Unit)? by remember { mutableStateOf(null) }
    var panRight: ((Boolean) -> Unit)? by remember { mutableStateOf(null) }
    var panUp: ((Boolean) -> Unit)? by remember { mutableStateOf(null) }
    var panDown: ((Boolean) -> Unit)? by remember { mutableStateOf(null) }

    var releasePan: ((Int,Int) -> Unit)? by remember { mutableStateOf(null) }
    var cancelPan: (() -> Unit)? by remember { mutableStateOf(null) }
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

    fun stepPage(delta: Int, retainEdge: Boolean = false) {
        if(layoutBusy)return
        val page = (pagerState.currentPage + delta).coerceIn(0, pageCount - 1)
        if (!isNavigating && page != pagerState.currentPage) {
            if(reflowMode==LibreraReflowMode.PAGE){zoomMode=false;zoomTarget=1f}
            if(retainEdge){edgeDestination=page to delta;edgeKeyHeld=delta}
            isNavigating = true
            viewerScope.launch {
                try { pagerState.scrollToPage(page) } finally { if(retainEdge&&pagerState.currentPage!=page)edgeDestination=null;isNavigating = false }
            }
        }
    }
    fun changeTextLayout(mode:LibreraReflowMode,size:Int) {
        if(layoutBusy)return
        val current=doc?:return
        if(current.isPdfReflowCandidate)return
        if(mode!=LibreraReflowMode.OFF&&!current.isTextReflowable)return
        val page=pagerState.currentPage
        layoutBusy=true;layoutFailure=false
        // Tear down the old page composables before changing native layout; their cached bitmaps
        // cannot be displayed after repagination. The doc itself stays owned by the activity.
        viewerScope.launch {
            try {
                androidx.compose.runtime.withFrameNanos { }
                val w=with(density){viewportW.toDp().value.roundToInt()}
                val h=with(density){viewportH.toDp().value.roundToInt()}
                val mapped=current.setReflow(mode==LibreraReflowMode.BOOK,size,w,h,page)
                layoutPage=mapped;pageCount=current.pageCount
                val saved=LibreraReflowPreference(reflowMode,textSize,textSizePreferred).selected(mode,size)
                reflowMode=saved.mode;textSize=saved.fontSize;textSizePreferred=saved.preferredSize
                reflowPrefs.save(saved)
                zoomMode=false;zoomTarget=1f
                layoutEpoch++
            } catch(e:CancellationException){ throw e }
            catch(e:Exception){ layoutFailure=true }
            finally{layoutBusy=false;runCatching{counterFocus.requestFocus()}}
        }
    }
    fun adjustZoom(delta: Float) {
        if(layoutBusy)return
        if(textReflow){changeTextLayout(reflowMode,(textSize+if(delta>0)2 else -2).coerceIn(12,48));return}
        val value = (((zoomTarget + delta) * 10f).roundToInt() / 10f).coerceIn(1f, 5f)
        zoomTarget = value
        if (value > 1.01f) {
            calibratedZoom = value
            zoomPrefs.edit().putFloat("preferred_scale", value).apply()
        }
        setCustomZoom?.invoke(value)
    }

    val oledEnabled = appSettings.enableLibreraOled
    val oled = remember(uri) { LibreraOledSession() }
    val oledBrightness = LibreraOledPolicy.brightness(appSettings.libreraOledBrightness)
    val oledShiftAmplitude = LibreraOledPolicy.shiftAmplitude(appSettings.libreraOledShift)
    val initialDarkMode = oledEnabled || appIsDarkTheme(appSettings)
    var pdfDarkMode by remember { mutableStateOf(initialDarkMode) }
    val colorMode = appSettings.pdfColorMode
    var readerMenu by remember { mutableStateOf<LibreraMenu?>(null) }
    val closeReaderMenu = { readerMenu = null; runCatching { counterFocus.requestFocus() }; Unit }
    var actionOverlayOpen by remember { mutableStateOf(false) }
    val oledDialogOpen = editingPageNumber || readerMenu != null || actionOverlayOpen || layoutBusy || layoutFailure

    // The timers exist only while this activity is resumed and the optional reader mode is on.
    LaunchedEffect(oledEnabled, readerResumed, oledDialogOpen, oled.interactionEpoch) {
        oled.resetVisibility()
        if (!oledEnabled || !readerResumed || oledDialogOpen) return@LaunchedEffect
        delay(LibreraOledPolicy.TOOLBAR_IDLE_MS)
        oled.applyIdle(LibreraOledPolicy.TOOLBAR_IDLE_MS)
        delay(LibreraOledPolicy.BLACK_IDLE_MS - LibreraOledPolicy.TOOLBAR_IDLE_MS)
        oled.applyIdle(LibreraOledPolicy.BLACK_IDLE_MS)
    }
    LaunchedEffect(oledShiftAmplitude) { oled.resetShift() }
    LaunchedEffect(oledEnabled, readerResumed, oledDialogOpen, oled.blackout,oledShiftAmplitude) {
        if (!oledEnabled) { oled.resetShift(); return@LaunchedEffect }
        if (!readerResumed || oledDialogOpen || oled.blackout) return@LaunchedEffect
        while (true) { delay(LibreraOledPolicy.SHIFT_MS); oled.advanceShift() }
    }
    DisposableEffect(oledEnabled, readerResumed, oled) {
        if (oledEnabled && readerResumed) setOledKeyHandler { event -> oled.handleKey(event.keyCode, event.action) }
        else setOledKeyHandler(null)
        onDispose { setOledKeyHandler(null); oled.resetWakeKey() }
    }
    BackHandler(enabled = oledEnabled && oled.blackout) { oled.interact() }
    val oledTouch = if (oledEnabled) Modifier.pointerInput(oled) {
        awaitPointerEventScope {
            var wakingGesture = false
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                if (event.changes.any { it.pressed && !it.previousPressed }) {
                    wakingGesture = oled.interact() || wakingGesture
                }
                if (wakingGesture) event.changes.forEach { it.consume() }
                if (event.changes.none { it.pressed }) wakingGesture = false
            }
        }
    } else Modifier

    AppTheme(settings = appSettings, darkTheme = pdfDarkMode) {
    Box(Modifier.fillMaxSize().then(oledTouch)) {
    Scaffold(
        containerColor = if (oledEnabled) ComposeColor.Black else MaterialTheme.colorScheme.background,
        topBar = {
            // Keep the same toolbar height and focus targets: only visual alpha changes.
            Box(Modifier.graphicsLayer { alpha = if (!oledEnabled || oled.toolbarVisible) 1f else 0f }) {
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
                                    .onFocusChanged { counterFocused = it.isFocused; if(!it.isFocused){cancelPan?.invoke();wrappedCancel?.invoke()} }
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
                                                    if(textReflow) changeTextLayout(reflowMode,if(textSize==18)textSizePreferred else 18)
                                                    else if(!layoutBusy) {
                                                        zoomTarget = if (zoomMode) 1f else calibratedZoom
                                                        toggleZoom?.invoke()
                                                    }
                                                }
                                                okLongTriggered = false
                                            }
                                            return@onPreviewKeyEvent true
                                        }
                                        if(ev.type==KeyEventType.KeyUp && edgeKeyHeld!=0 && (ev.key==Key.DirectionUp||ev.key==Key.DirectionDown)){
                                            edgeKeyHeld=0
                                            return@onPreviewKeyEvent true
                                        }
                                        if(ev.type==KeyEventType.KeyDown && edgeKeyHeld!=0 && native.repeatCount>0 && ((edgeKeyHeld<0&&ev.key==Key.DirectionUp)||(edgeKeyHeld>0&&ev.key==Key.DirectionDown))) return@onPreviewKeyEvent true
                                        if(ev.type==KeyEventType.KeyDown && native.repeatCount==0)edgeKeyHeld=0
                                        if(ev.type==KeyEventType.KeyUp && activeSourceWrap){
                                            when(ev.key){
                                                Key.DirectionUp->wrappedRelease?.invoke(-1)
                                                Key.DirectionDown->wrappedRelease?.invoke(1)
                                                else->return@onPreviewKeyEvent false
                                            }
                                            return@onPreviewKeyEvent true
                                        }
                                        if (ev.type == KeyEventType.KeyUp && zoomMode) {
                                            when(ev.key) {
                                                Key.DirectionUp -> releasePan?.invoke(0,1)
                                                Key.DirectionDown -> releasePan?.invoke(0,-1)
                                                Key.DirectionLeft -> releasePan?.invoke(1,0)
                                                Key.DirectionRight -> releasePan?.invoke(-1,0)
                                                else -> return@onPreviewKeyEvent false
                                            }
                                            return@onPreviewKeyEvent true
                                        }
                                        if (ev.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                                        when (ev.key) {
                                            Key.Plus, Key.NumPadAdd, Key.Equals -> { adjustZoom(0.1f); true }
                                            Key.Minus, Key.NumPadSubtract -> { adjustZoom(-0.1f); true }
                                            Key.DirectionUp -> { if(activeSourceWrap)wrappedMove?.invoke(-1,native.repeatCount>0) else if(reflowMode==LibreraReflowMode.PAGE&&wrapStatusPage!=pagerState.currentPage) Unit else if (zoomMode) panUp?.invoke(native.repeatCount>0) else stepPage(-1); true }
                                            Key.DirectionDown -> { if(activeSourceWrap)wrappedMove?.invoke(1,native.repeatCount>0) else if(reflowMode==LibreraReflowMode.PAGE&&wrapStatusPage!=pagerState.currentPage) Unit else if (zoomMode) panDown?.invoke(native.repeatCount>0) else stepPage(1); true }
                                            Key.DirectionLeft -> if (zoomMode) { panLeft?.invoke(native.repeatCount>0); true } else false
                                            Key.DirectionRight -> if (zoomMode) { panRight?.invoke(native.repeatCount>0); true } else false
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
                        Text(if(textReflow) "${(textSize*100f/18f).roundToInt()}%" else "${(zoomTarget * 100f).roundToInt()}%", style = MaterialTheme.typography.labelLarge)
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
                            uri = originalUri,
                            onDeleted = onClose,
                            keepColors = colorMode == PdfColorMode.COLOR_PRESERVING,
                            onKeepColorsChange = { keep ->
                                onColorModeChange(
                                    if (keep) PdfColorMode.COLOR_PRESERVING else PdfColorMode.SEPIA
                                )
                            },
                            extraMenuItems = { close ->
                                LibreraMenuItem(Icons.Filled.Bookmark,R.string.reader_bookmarks,close) { readerMenu=LibreraMenu.BOOKMARKS }
                                LibreraMenuItem(Icons.Filled.List,R.string.pdf_outline,close,doc?.canOutline==true) { readerMenu=LibreraMenu.OUTLINE }
                                LibreraMenuItem(Icons.Filled.Search,R.string.pdf_find,close,doc?.canSearch==true) { readerMenu=LibreraMenu.SEARCH }
                                val canOpenReflowMenu=doc?.let{it.isTextReflowable||it.isPdfReflowCandidate}==true
                                if(canOpenReflowMenu)
                                    LibreraMenuItem(Icons.Filled.List,R.string.librera_text_reflow,close,!layoutBusy) { readerMenu=LibreraMenu.REFLOW }
                                if (oledEnabled) LibreraMenuItem(Icons.Outlined.LightMode,R.string.librera_oled_settings,close) { readerMenu=LibreraMenu.OLED_SETTINGS }
                            },
                            onOverlayChanged = if (oledEnabled) ({ actionOverlayOpen = it }) else null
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
                .background(if (oledEnabled) ComposeColor.Black else MaterialTheme.colorScheme.surfaceContainerLowest),
            contentAlignment = Alignment.Center
        ) {
            // Reserve the selected symmetric device-pixel inset at the display layer only; shifts never
            // change viewport measurements, zoom, page layout or native render requests.
            val oledShift = if (oledEnabled) Modifier.graphicsLayer {
                val inset = oledShiftAmplitude * 2f
                scaleX = if (size.width > inset) (size.width - inset) / size.width else 1f
                scaleY = if (size.height > inset) (size.height - inset) / size.height else 1f
                translationX = if (size.width > inset) oled.shiftX(oledShiftAmplitude).toFloat() else 0f
                translationY = if (size.height > inset) oled.shiftY(oledShiftAmplitude).toFloat() else 0f
            } else Modifier
            if(layoutBusy) CircularWavyProgressIndicator()
            else HorizontalPager(state = pagerState, modifier = Modifier.fillMaxSize().then(oledShift), beyondViewportPageCount = if (zoomMode) 1 else 0) { page ->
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
                    val isCurrentSourcePage=page==pagerState.currentPage
                    var pageWrapInfo by remember(doc,page,reflowMode,textSize,vw,vh,isCurrentSourcePage){mutableStateOf<LibreraPageWrapInfo?>(null)}
                    var pageWrapDone by remember(doc,page,reflowMode,textSize,vw,vh,isCurrentSourcePage){mutableStateOf(false)}
                    LaunchedEffect(doc,page,reflowMode,textSize,vw,vh,isCurrentSourcePage){
                        if(reflowMode!=LibreraReflowMode.PAGE||!isCurrentSourcePage)return@LaunchedEffect
                        pageWrapDone=false;pageWrapInfo=null
                        zoomMode=false;zoomTarget=1f
                        wrapStatusPage=-1;wrapStatusAvailable=false
                        val dw=with(density){vw.toDp().value.roundToInt()}
                        val dh=with(density){vh.toDp().value.roundToInt()}
                        pageWrapInfo=doc?.preparePageWrap(page,textSize,dw,dh)
                        pageWrapDone=true
                        wrapStatusPage=page;wrapStatusAvailable=pageWrapInfo!=null
                        if(pageWrapInfo==null&&page==pagerState.currentPage)
                            android.widget.Toast.makeText(context,R.string.librera_page_wrap_fallback,android.widget.Toast.LENGTH_SHORT).show()
                    }
                    if(reflowMode==LibreraReflowMode.PAGE && isCurrentSourcePage && !pageWrapDone) {
                        CircularWavyProgressIndicator()
                    } else if(reflowMode==LibreraReflowMode.PAGE && isCurrentSourcePage && pageWrapInfo!=null) {
                        LibreraWrappedPageViewport(
                            doc=doc!!,info=pageWrapInfo!!,viewportW=vw,viewportH=vh,
                            darkMode=pdfDarkMode,colorMode=colorMode,readerResumed=readerResumed,scrollSpeedPercent=scrollSpeedPercent,
                            onBoundary={direction->stepPage(direction)},
                            onRenderFailed={
                                val failed=pageWrapInfo
                                if(page==pagerState.currentPage&&failed!=null){
                                    pageWrapInfo=null;wrapStatusAvailable=false;pageWrapDone=true
                                    android.widget.Toast.makeText(context,R.string.librera_page_wrap_fallback,android.widget.Toast.LENGTH_SHORT).show()
                                    viewerScope.launch{doc?.closePageWrap(failed)}
                                }
                            },
                            onHandlers={move,release,cancel->wrappedMove=move;wrappedRelease=release;wrappedCancel=cancel}
                        )
                    } else {
                    val scope = rememberCoroutineScope()
                    val minScale = 1f
                    val maxScale = 5f
                    val scaleAnim = remember(page) { Animatable(if (zoomMode) calibratedZoom else 1f) }
                    val offsetAnim = remember(page) { Animatable(Offset.Zero, Offset.VectorConverter) }
                    val panMotion = remember(page, context) { LibreraPanMotion(context, scope) }
                    DisposableEffect(panMotion) { onDispose { panMotion.stop() } }
                    LaunchedEffect(readerResumed) { if (!readerResumed) panMotion.stop() }
                    var pageFitHeight by remember(page, vw, vh) { mutableFloatStateOf(vh.toFloat()) }
                    var pageFitWidth by remember(page, vw, vh) { mutableFloatStateOf(vw.toFloat()) }
                    var knownAspect by remember(page, vw, vh) { mutableStateOf(false) }
                    LaunchedEffect(page, pagerState.currentPage, calibratedZoom, zoomMode, knownAspect) {
                        if (page != pagerState.currentPage) {
                            panMotion.stop()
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
                        panMotion.stop()
                        val newScale = (scaleAnim.value * zoomChange).coerceIn(minScale, maxScale)
                        scope.launch { scaleAnim.snapTo(newScale) }
                        val newOffset = clampOffset(offsetAnim.value + panChange, newScale)
                        scope.launch { offsetAnim.snapTo(newOffset) }
                    }

                    fun animateZoomTo(target: Float, tap: Offset? = null, anchorTop: Boolean = false) {
                        panMotion.stop()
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

                    fun panBy(dx: Int, dy: Int,repeated:Boolean) {
                        if (page!=pagerState.currentPage || edgeDestination!=null || !knownAspect || scaleAnim.isRunning || scaleAnim.value <= 1.01f) return
                        val bounds = LibreraPanBounds.from(pageFitWidth, pageFitHeight, vw, vh, scaleAnim.value)
                        val direction=LibreraFixedPaging.atEdge(LibreraPanPoint.from(offsetAnim.value),bounds,dy,repeated)
                        if(dx==0 && direction!=0 && reflowMode==LibreraReflowMode.OFF){
                            panMotion.stop();stepPage(direction,retainEdge=true);return
                        }
                        panMotion.move(offsetAnim.value, dx, dy, bounds,repeated,currentScrollSpeed) { offsetAnim.snapTo(it) }
                    }

                    LaunchedEffect(page, pagerState.currentPage, vw, vh) {
                        panMotion.stop()
                        if (page == pagerState.currentPage) {
                            val desired = if (zoomMode) calibratedZoom else 1f
                            scaleAnim.snapTo(desired)
                            val destination=edgeDestination?.takeIf{it.first==page}
                            if(destination!=null && zoomMode){
                                if(!knownAspect)snapshotFlow{knownAspect}.first{it}
                                val bounds=LibreraPanBounds.from(pageFitWidth,pageFitHeight,vw,vh,desired)
                                offsetAnim.snapTo(Offset(0f,LibreraFixedPaging.entryY(bounds,destination.second).toFloat()))
                                if(edgeDestination==destination)edgeDestination=null
                            } else offsetAnim.snapTo(if (zoomMode) Offset(0f, ((desired * pageFitHeight - vh) / 2f).coerceAtLeast(0f)) else Offset.Zero)
                            val panStep = LibreraPanBounds.step(vw, vh)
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
                            panLeft = { repeat -> panBy(panStep, 0,repeat) }
                            panRight = { repeat -> panBy(-panStep, 0,repeat) }
                            panUp = { repeat -> panBy(0, panStep,repeat) }
                            panDown = { repeat -> panBy(0, -panStep,repeat) }
                            releasePan = { dx,dy -> panMotion.release(dx,dy) }
                            cancelPan = { panMotion.stop() }
                        }
                    }

                    val zoomed = scaleAnim.value > 1.01f
                    val fullPixels = (ceil(pageFitWidth * scaleAnim.value).toLong() + 4) *
                        (ceil(pageFitHeight * scaleAnim.value).toLong() + 4)
                    val current = page == pagerState.currentPage
                    // Limit adjacent-page prefetch to modest bitmaps; avoid excessive RAM at high zoom.
                    val wholePage = knownAspect && fullPixels <= (if (current) 8_000_000L else 3_000_000L)
                    val activeZoom = zoomed && (current || wholePage)
                    // Whole-page tiles need no position read in composition. Partial tiles
                    // observe only quantized anchor changes; per-frame translation stays in draw.
                    val bufferedAnchor by remember(vw,vh,offsetAnim) { derivedStateOf {
                        val stepX = (vw / 8f).coerceAtLeast(1f)
                        val stepY = (vh / 8f).coerceAtLeast(1f)
                        Offset(
                            (offsetAnim.value.x / stepX).roundToInt() * stepX,
                            (offsetAnim.value.y / stepY).roundToInt() * stepY
                        )
                    } }
                    val visibleRequest = if (activeZoom && !scaleAnim.isRunning && knownAspect) {
                        LibreraViewportRequest(page, vw, vh, scaleAnim.value, if (wholePage) Offset.Zero else bufferedAnchor, wholePage)
                    } else null
                    var sharpTile by remember(doc, page) { mutableStateOf<Pair<LibreraViewportRequest, LibreraViewportTile>?>(null) }
                    LaunchedEffect(doc, visibleRequest, activeZoom) {
                        if (!activeZoom) { sharpTile = null; return@LaunchedEffect }
                        val request = visibleRequest ?: return@LaunchedEffect
                        // Keep displaying the last sharp tile until the buffered replacement arrives.
                        try {
                            doc?.renderVisible(request)?.let { sharpTile = request to it }
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            AppLog.d("LibreraViewer", "Viewport render failed", e)
                        }
                    }

                    Box(
                        Modifier
                            .fillMaxSize()
                            .pointerInput(page,textReflow,textSize) {
                                detectTapGestures(
                                    onDoubleTap = { pos ->
                                        if(textReflow) {
                                            changeTextLayout(reflowMode,if(textSize==18)textSizePreferred else 18)
                                            return@detectTapGestures
                                        }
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
                        LibreraPageImage(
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
            // Post-composition dimming: preserves the existing day/night and Keep colors matrices.
            if (oledEnabled && oledBrightness < 1f) {
                Box(Modifier.fillMaxSize().background(ComposeColor.Black.copy(alpha = 1f - oledBrightness)))
            }
        }
    }
    if (oledEnabled && oled.blackout) Box(Modifier.fillMaxSize().background(ComposeColor.Black))
    }
    }

    doc?.let { current ->
        when(readerMenu) {
            LibreraMenu.BOOKMARKS -> LibreraBookmarkDialog(originalUri.toString(),current,pagerState.currentPage,{ page -> viewerScope.launch { pagerState.scrollToPage(page) } },closeReaderMenu)
            LibreraMenu.OUTLINE -> LibreraOutlineDialog(current,{ page -> viewerScope.launch { pagerState.scrollToPage(page) } },closeReaderMenu)
            LibreraMenu.SEARCH -> LibreraSearchDialog(current,{ page -> viewerScope.launch { pagerState.scrollToPage(page) } },closeReaderMenu)
            LibreraMenu.REFLOW -> LibreraReflowDialog(
                mode = reflowMode,
                fontSize = textSize,
                allowReflow = current.isTextReflowable && !current.isPdfReflowCandidate,
                scrollSpeedPercent = scrollSpeedPercent,
                onScrollSpeedChange = { value -> scrollSpeedPercent=LibreraScrollSpeed.normalize(value);reflowPrefs.saveScrollSpeed(scrollSpeedPercent) },
                onDismiss = closeReaderMenu,
                onApply = { mode, size -> closeReaderMenu(); if(!current.isPdfReflowCandidate)changeTextLayout(mode,size) }
            )
            LibreraMenu.OLED_SETTINGS -> LibreraOledSettingsDialog(
                brightness = appSettings.libreraOledBrightness,
                shift = appSettings.libreraOledShift,
                onDismiss = closeReaderMenu,
                onApply = { brightness,shift -> onOledSettingsChange(brightness,shift);closeReaderMenu() }
            )
            null -> Unit
        }
    }
    if(layoutFailure) androidx.compose.material3.AlertDialog(
        onDismissRequest={layoutFailure=false},
        title={Text(stringResource(R.string.librera_text_reflow))},
        text={Text(stringResource(R.string.librera_reflow_failed))},
        confirmButton={Button(onClick={layoutFailure=false}){Text(stringResource(R.string.close))}}
    )
    DisposableEffect(doc) {
        val current=doc
        onDispose { if(current!=null) CoroutineScope(Dispatchers.IO).launch { current.close() } }
    }
}

