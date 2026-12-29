package app.fluffy.ui.viewers.integrated

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.webkit.CookieManager
import android.webkit.ConsoleMessage
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import app.fluffy.R
import app.fluffy.data.repository.AppSettings
import app.fluffy.data.repository.SettingsRepository
import app.fluffy.ui.theme.AppTheme
import app.fluffy.ui.theme.appIsDarkTheme
import app.fluffy.ui.util.PdfColorMode
import app.fluffy.ui.viewers.ViewerActionBar
import java.io.ByteArrayInputStream
import java.security.MessageDigest
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

private const val HOST = "fluffy-reader.invalid"
private const val ORIGIN = "https://fluffy-reader.invalid"
private const val ENTRY_URL = "$ORIGIN/static/reader.html"

private val trustedAssets = setOf(
        "reader.html",
        "reader.css",
        "reader.js",
        "reader-startup.js",
        "reader-color.js",
        "foliate/view.js",
        "foliate/epubcfi.js",
        "foliate/progress.js",
        "foliate/overlayer.js",
        "foliate/text-walker.js",
        "foliate/vendor/zip.js",
        "foliate/epub.js",
        "foliate/comic-book.js",
        "foliate/fb2.js",
        "foliate/mobi.js",
        "foliate/vendor/fflate.js",
        "foliate/fixed-layout.js",
        "foliate/paginator.js",
        "foliate/search.js",
        "foliate/tts.js"
)
private const val CSP = "default-src 'none'; script-src 'self'; style-src 'self' 'unsafe-inline' blob:; img-src 'self' blob: data:; font-src 'self' blob: data:; media-src 'self' blob: data:; frame-src blob:; connect-src 'self'; object-src 'none'; base-uri 'none'; form-action 'none'"

private data class ReaderEntry(val title: String, val target: String, val depth: Int)
private data class FoliateState(
    val revision: Int = -1,
    val ready: Boolean = false,
    val error: String = "",
    val phase: String = "",
    val failure: String = "",
    val cfi: String = "",
    val progress: Double = 0.0,
    val label: String = "",
    val toc: List<ReaderEntry> = emptyList(),
    val searchable: Boolean = false,
    val fixed: Boolean = false,
    val busy: Boolean = false,
    val searchDone: Boolean = false,
    val results: List<ReaderEntry> = emptyList()
) {
    companion object {
        fun parse(obj: JSONObject) = FoliateState(
            revision = obj.optInt("revision", -1), ready = obj.optBoolean("ready"),
            error = obj.optString("error"), phase = obj.optString("phase"), failure = obj.optString("failure"), cfi = obj.optString("cfi"),
            progress = obj.optDouble("progress", 0.0).takeIf { it.isFinite() }?.coerceIn(0.0, 1.0) ?: 0.0, label = obj.optString("label"),
            toc = entries(obj.optJSONArray("toc")), searchable = obj.optBoolean("searchable"), fixed = obj.optBoolean("fixed"),
            busy = obj.optBoolean("busy"), searchDone = obj.optBoolean("searchDone"),
            results = entries(obj.optJSONArray("results"))
        )
        private fun entries(array: JSONArray?): List<ReaderEntry> = if (array == null) emptyList() else
            (0 until array.length()).mapNotNull { i ->
                val item = array.optJSONObject(i) ?: return@mapNotNull null
                item.optString("target").takeIf { it.isNotBlank() }?.let {
                    ReaderEntry(item.optString("label").ifBlank { it }, it, item.optInt("depth", 0))
                }
            }
    }
}

/** Foliate JS reader is created only by the opt-in route, and disposed on leaving. */
class FoliateReaderActivity : ComponentActivity(), KoinComponent {
    private val settings: SettingsRepository by inject()
    private val prefs by lazy { getSharedPreferences("integrated_foliate", MODE_PRIVATE) }
    private val handler = Handler(Looper.getMainLooper())
    private val toolbarFocus = FocusRequester()
    private val counterFocus = FocusRequester()
    private val failureFocus = FocusRequester()
    private var source by mutableStateOf<FoliateBookSource?>(null)
    private var openFailed by mutableStateOf(false)
    private var startupReason by mutableStateOf("")
    private var prepareJob: Job? = null
    private var startupPhase = ""
    private var diagnosticEvents = 0
    private val sourceDeadline = Runnable { failStartup("source_timeout"); prepareJob?.cancel() }
    private val engineDeadline = Runnable { failStartup("engine_timeout") }
    private var state by mutableStateOf(FoliateState())
    private var webView: WebView? = null
    private var active = false
    private var started = false
    private var lastSavedCfi = ""
    private var scale by mutableStateOf(1.0)
    private var dark by mutableStateOf<Boolean?>(null)
    private var initialDark = false
    private var keepColorsOverride by mutableStateOf<Boolean?>(null)
    private var initialKeepColors = false
    private var calibratedScale = 2.0
    private lateinit var uri: Uri
    private lateinit var fileName: String
    private lateinit var identity: String
    private lateinit var progressKey: String

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(ContextCompat.getContextForLanguage(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        uri = intent.data ?: run { finish(); return }
        fileName = intent.getStringExtra("name").orEmpty()
        identity = intent.getStringExtra("source") ?: uri.toString()
        progressKey = "cfi:" + MessageDigest.getInstance("SHA-256").digest(identity.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it.toInt() and 0xff) }
        lastSavedCfi = prefs.getString(progressKey, "").orEmpty()
        val comic = fileName.endsWith(".cbz", true)
        scale = prefs.getFloat(if (comic) "scale_fixed" else "scale", 1f).toDouble()
            .coerceIn(if (comic) 1.0 else 0.7, if (comic) 5.0 else 2.5)
        dark = if (prefs.contains("dark")) prefs.getBoolean("dark", false) else null
        keepColorsOverride = if (prefs.contains("keep_colors")) prefs.getBoolean("keep_colors", false) else null
        calibratedScale = prefs.getFloat(if (comic) "preferred_scale_fixed" else "preferred_scale",
            if(scale>1.01) scale.toFloat() else 2f).toDouble().coerceIn(1.1, if(comic)5.0 else 2.5)
        setContent {
            val appSettings = settings.settingsFlow.collectAsState(initial = AppSettings()).value
            val darkMode = dark ?: appIsDarkTheme(appSettings)
            initialDark = darkMode
            val keepColors = keepColorsOverride ?: (appSettings.pdfColorMode == PdfColorMode.COLOR_PRESERVING)
            initialKeepColors = keepColors
            AppTheme(settings = appSettings, darkTheme = darkMode) { ReaderScreen(darkMode, keepColors) }
        }
        traceStartup("source_preparing")
        handler.postDelayed(sourceDeadline, 45_000L)
        prepareJob = lifecycleScope.launch {
            var prepared: FoliateBookSource? = null
            try {
                withContext(Dispatchers.IO) { prepared = FoliateBookSource.open(this@FoliateReaderActivity, uri) }
                handler.removeCallbacks(sourceDeadline)
                if (openFailed || isFinishing || isDestroyed) return@launch
                source = prepared
                prepared = null
                traceStartup("source_ready")
                handler.postDelayed(engineDeadline, 30_000L)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                failStartup("source_failed")
            } finally { handler.removeCallbacks(sourceDeadline); prepared?.close() }
        }
    }

    private fun traceStartup(stage: String) {
        if (diagnosticEvents++ < 20) Log.i("FluffyFoliate", "stage=$stage")
    }

    private fun failStartup(reason: String) {
        if (state.ready || openFailed) return
        startupReason = when (reason) {
            "source_failed", "source_timeout", "engine_unavailable", "engine_timeout", "read_timeout",
            "read_failed", "no_section", "page_timeout", "page_unavailable" -> reason
            else -> "page_unavailable"
        }
        openFailed = true
        handler.removeCallbacks(sourceDeadline)
        handler.removeCallbacks(engineDeadline)
        handler.removeCallbacks(tick)
        traceStartup("failed_$startupReason")
    }

    private val tick = object : Runnable {
        override fun run() {
            val view = webView ?: return
            if (!active || openFailed) return
            view.evaluateJavascript("window.fluffyReader ? window.fluffyReader.snapshot(${state.revision}) : null") { raw ->
                if (webView !== view || !active || raw.isNullOrBlank() || raw == "null") return@evaluateJavascript
                runCatching {
                    val json = JSONTokener(raw).nextValue() as? String ?: return@runCatching
                    state = FoliateState.parse(JSONObject(json))
                    val phase = state.phase
                    if (phase in setOf("engine","reading","first_page","ready","failed") && phase != startupPhase) {
                        startupPhase = phase
                        traceStartup(phase)
                    }
                    if (state.error == "open_failed") failStartup(state.failure)
                    if (state.ready) handler.removeCallbacks(engineDeadline)
                    if (state.ready && state.cfi.isNotBlank() && state.cfi != lastSavedCfi) {
                        lastSavedCfi = state.cfi
                        prefs.edit().putString(progressKey, state.cfi).apply()
                    }
                }
            }
            handler.postDelayed(this, if (state.busy) 250 else 500)
        }
    }

    private fun startPoll() {
        handler.removeCallbacks(tick)
        if (active && !openFailed && webView != null) handler.post(tick)
    }
    private fun runJs(command: String) {
        webView?.evaluateJavascript("if(window.fluffyReader){window.fluffyReader.$command}", null)
    }
    private fun go(target: String) = runJs("go(${JSONObject.quote(target)})")
    private fun turn(delta: Int) = runJs("turn($delta)")
    private fun applyStyle(value: Double, darkMode: Boolean, keepColors: Boolean) = runJs("style($value,$darkMode,$keepColors)")
    private fun pan(dx: Double, dy: Double) = runJs("pan($dx,$dy)")
    private fun setScale(value: Double, darkMode: Boolean, keepColors: Boolean, calibrate: Boolean) {
        scale = value.coerceIn(if (state.fixed) 1.0 else .7, if (state.fixed) 5.0 else 2.5)
        val editor=prefs.edit().putFloat(if (state.fixed) "scale_fixed" else "scale",scale.toFloat())
        if(calibrate && scale>1.01) {
            calibratedScale=scale
            editor.putFloat(if(state.fixed) "preferred_scale_fixed" else "preferred_scale",scale.toFloat())
        }
        editor.apply()
        applyStyle(scale,darkMode,keepColors)
    }
    private fun changeScale(delta: Double, darkMode: Boolean, keepColors: Boolean) {
        setScale(((scale+delta)*10).roundToInt()/10.0,darkMode,keepColors,true)
    }
    private fun toggleScale(darkMode:Boolean,keepColors:Boolean) =
        setScale(if(kotlin.math.abs(scale-1.0)>0.01)1.0 else calibratedScale,darkMode,keepColors,false)
    private fun sourceMime(): String = when {
        fileName.endsWith(".cbz", true) -> "application/vnd.comicbook+zip"
        fileName.endsWith(".fb2.zip", true) || fileName.endsWith(".fbz", true) -> "application/x-zip-compressed-fb2"
        fileName.endsWith(".fb2", true) -> "application/x-fictionbook+xml"
        else -> "application/octet-stream"
    }

    private fun ownOrigin(url: Uri): Boolean = url.scheme == "https" && url.host == HOST && url.port in listOf(-1, 443)

    private fun errorResponse(code: Int, message: String): WebResourceResponse =
        WebResourceResponse("text/plain", "UTF-8", code, message, mapOf("Cache-Control" to "no-store"),
            ByteArrayInputStream(message.toByteArray()))

    private fun localRequest(request: WebResourceRequest, book: FoliateBookSource): WebResourceResponse? {
        val url = request.url
        if (url.scheme == "blob" || url.scheme == "data") return null
        if (!ownOrigin(url) || request.method != "GET") return errorResponse(403, "Forbidden")
        return try {
            if (url.path == "/slice") {
                val start = url.getQueryParameter("start")?.toLongOrNull() ?: return errorResponse(400, "Invalid range")
                val end = url.getQueryParameter("end")?.toLongOrNull() ?: return errorResponse(400, "Invalid range")
                if (!BookRange.valid(start, end, book.size)) return errorResponse(416, "Range not satisfiable")
                WebResourceResponse("application/octet-stream", null, 200, "OK",
                    mapOf("Cache-Control" to "no-store", "Content-Length" to (end - start).toString()),
                    book.stream(start, end))
            } else {
                val asset = url.path?.removePrefix("/static/").orEmpty()
                if (url.path?.startsWith("/static/") != true || asset !in trustedAssets)
                    return errorResponse(404, "Not found")
                val mime = when {
                    asset.endsWith(".html") -> "text/html"
                    asset.endsWith(".css") -> "text/css"
                    else -> "text/javascript"
                }
                WebResourceResponse(mime, "UTF-8", 200, "OK",
                    mapOf("Content-Security-Policy" to CSP, "X-Content-Type-Options" to "nosniff", "Cache-Control" to "no-store"),
                    assets.open("integrated-reader/$asset"))
            }
        } catch (_: Exception) { errorResponse(500, "Read failed") }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun createWebView(book: FoliateBookSource): WebView = WebView(this).apply {
        webView = this
        this.settings.javaScriptEnabled = true
        this.settings.allowFileAccess = false
        this.settings.allowContentAccess = false
        this.settings.javaScriptCanOpenWindowsAutomatically = false
        this.settings.domStorageEnabled = false
        this.settings.setSupportMultipleWindows(false)
        this.settings.mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_NEVER_ALLOW
        CookieManager.getInstance().setAcceptThirdPartyCookies(this, false)
        // The loading WebView must not take D-pad focus before real document content is ready.
        isFocusable = false
        isFocusableInTouchMode = false
        webChromeClient = object : WebChromeClient() {
            override fun onConsoleMessage(message: ConsoleMessage): Boolean {
                if (!state.ready && diagnosticEvents < 20 && message.messageLevel() in setOf(ConsoleMessage.MessageLevel.ERROR, ConsoleMessage.MessageLevel.WARNING)) {
                    val text = message.message().lowercase()
                    val category = when {
                        "content security policy" in text || "refused to" in text -> "console_csp"
                        "typeerror" in text -> "console_typeerror"
                        "referenceerror" in text -> "console_referenceerror"
                        "syntaxerror" in text -> "console_syntaxerror"
                        "fetch" in text || "resource" in text -> "console_resource"
                        else -> "console_other"
                    }
                    traceStartup(category)
                }
                return true // Never log raw book text, source addresses, or saved locations.
            }
        }
        webViewClient = object : WebViewClient() {
            override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? =
                localRequest(request, book)
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean =
                if (request.isForMainFrame) request.url.toString() != ENTRY_URL
                else !ownOrigin(request.url) && request.url.scheme !in setOf("blob", "data")
            override fun onPageFinished(view: WebView, url: String) {
                if (url != ENTRY_URL || started) return
                startEngine(view, book)
            }
            override fun onReceivedError(view: WebView, request: WebResourceRequest, error: android.webkit.WebResourceError) {
                if (request.isForMainFrame) failStartup("engine_unavailable")
            }
        }
        addOnLayoutChangeListener { _, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom ->
            if (started && !openFailed && (right - left != oldRight - oldLeft || bottom - top != oldBottom - oldTop))
                updateViewport(this)
        }
        loadUrl(ENTRY_URL)
        startPoll()
    }

    // The WebView can be visible at full native size while percentage-height HTML
    // collapses to zero. Bind its document to measured native pixels before opening.
    private fun updateViewport(view: WebView) {
        if (webView === view && view.width > 0 && view.height > 0)
            view.evaluateJavascript("if(window.fluffyReader)window.fluffyReader.setViewport(${view.width},${view.height})", null)
    }

    private fun startEngine(view: WebView, book: FoliateBookSource, attempt: Int = 0) {
        if (webView !== view || started || openFailed) return
        view.evaluateJavascript("typeof window.fluffyReader === 'object'") { ready ->
            if (webView !== view || started || openFailed) return@evaluateJavascript
            if (ready == "true" && view.width > 0 && view.height > 0) {
                started = true
                traceStartup("engine_ready")
                val args = listOf(JSONObject.quote(fileName), book.size.toString(), JSONObject.quote(sourceMime()),
                    JSONObject.quote(lastSavedCfi), scale.toString(), initialDark.toString(), initialKeepColors.toString()).joinToString(",")
                view.evaluateJavascript("if(window.fluffyReader){window.fluffyReader.setViewport(${view.width},${view.height});window.fluffyReader.open($args)}", null)
            } else if (attempt < 60) {
                handler.postDelayed({ startEngine(view, book, attempt + 1) }, 150)
            } else failStartup("engine_unavailable")
        }
    }

    private fun disposeWebView(view: WebView) {
        if (webView !== view) return
        webView = null
        started = false
        handler.removeCallbacks(tick)
        view.stopLoading()
        view.destroy()
    }

    private fun fallback() {
        if (!fileName.endsWith(".epub", true) && !fileName.endsWith(".cbz", true)) return
        startActivity(Intent(this, IntegratedEbookActivity::class.java).apply {
            data = uri
            putExtra("name", fileName)
            putExtra("source", identity)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        })
        finish()
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    private fun ReaderScreen(darkMode: Boolean, keepColors: Boolean) {
        var counterFocused by remember { mutableStateOf(false) }
        var bookmarkOpen by remember { mutableStateOf(false) }
        var outlineOpen by remember { mutableStateOf(false) }
        var searchOpen by remember { mutableStateOf(false) }
        val failed = openFailed || state.error == "open_failed"
        LaunchedEffect(Unit) { withFrameNanos { }; runCatching { toolbarFocus.requestFocus() } }
        LaunchedEffect(state.ready) {
            if (state.ready) {
                // Native PDF convention: D-pad navigation lives in the focusable counter,
                // not the Android WebView (which otherwise captures arrows sideways).
                if (!bookmarkOpen && !outlineOpen && !searchOpen) {
                    withFrameNanos {}
                    runCatching { counterFocus.requestFocus() }
                }
            }
        }
        LaunchedEffect(failed) {
            if (failed) { withFrameNanos { }; runCatching { failureFocus.requestFocus() } }
        }
        Scaffold(topBar = {
            TopAppBar(
                modifier = Modifier.onPreviewKeyEvent { e ->
                    if (!counterFocused && e.key == Key.DirectionDown && e.type == KeyEventType.KeyDown) {
                        if (failed) runCatching { failureFocus.requestFocus() }
                        else if (state.ready) runCatching { counterFocus.requestFocus() }
                        true
                    } else !counterFocused && e.key == Key.DirectionDown && e.type == KeyEventType.KeyUp
                },
                title = {
                    Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(4.dp)) {
                        if(state.ready) FoliateProgressCounter(
                            progress=state.progress,
                            focusRequester=counterFocus,
                            panMode=state.fixed&&scale>1.01,
                            actions=FoliateCounterActions(
                                step=::turn,
                                pan=::pan,
                                scale={delta->changeScale(delta,darkMode,keepColors)},
                                toggleScale={toggleScale(darkMode,keepColors)},
                                jump={if(state.toc.isNotEmpty())outlineOpen=true}
                            ),
                            onFocused={counterFocused=it}
                        )
                        Text(fileName,maxLines=1,overflow=TextOverflow.Ellipsis)
                    }
                },
                navigationIcon = { IconButton(onClick = { finish() }, modifier = Modifier.focusRequester(toolbarFocus)) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back)) } },
                actions = {
                    IconButton(enabled = state.ready, onClick = {
                        changeScale(-.1, darkMode, keepColors)
                    }) { Icon(Icons.Filled.Remove, contentDescription = "−") }
                    Text("${(scale * 100).roundToInt()}%", style = MaterialTheme.typography.labelLarge)
                    IconButton(enabled = state.ready, onClick = {
                        changeScale(.1, darkMode, keepColors)
                    }) { Icon(Icons.Filled.Add, contentDescription = "+") }
                    IconButton(enabled = state.ready, onClick = {
                        dark = !darkMode; prefs.edit().putBoolean("dark", !darkMode).apply()
                        applyStyle(scale, !darkMode, keepColors)
                    }) {
                        Icon(if (darkMode) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                            contentDescription = stringResource(if (darkMode) R.string.switch_to_light else R.string.switch_to_dark))
                    }
                    ViewerActionBar(
                        uri = uri,
                        onDeleted = { finish() },
                        keepColors = keepColors,
                        onKeepColorsChange = { keep ->
                            keepColorsOverride=keep
                            prefs.edit().putBoolean("keep_colors",keep).apply()
                            applyStyle(scale,darkMode,keep)
                        },
                        extraMenuItems = { close ->
                            ReaderBookmarkMenuItem(close, state.ready && state.cfi.isNotBlank()) { bookmarkOpen = true }
                            ReaderFeatureMenuItem(Icons.Filled.List, R.string.ebook_contents, close, state.ready && state.toc.isNotEmpty()) { outlineOpen = true }
                            ReaderFeatureMenuItem(Icons.Filled.Search, R.string.pdf_find, close, state.ready && state.searchable) { searchOpen = true }
                        }
                    )
                }
            )
        }) { padding ->
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                val book = source
                if (book != null && !failed) {
                    AndroidView(factory = { createWebView(book) }, modifier = Modifier.fillMaxSize(),
                        onRelease = ::disposeWebView)
                }
                if (failed) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(stringResource(R.string.ebook_error))
                        Text(stringResource(when (startupReason) {
                            "source_failed", "source_timeout" -> R.string.reader_startup_source_error
                            "engine_unavailable", "engine_timeout" -> R.string.reader_startup_engine_error
                            "read_failed", "read_timeout", "no_section" -> R.string.reader_startup_book_error
                            else -> R.string.reader_startup_page_error
                        }))
                        val hasFallback = fileName.endsWith(".epub", true) || fileName.endsWith(".cbz", true)
                        if (hasFallback) {
                            Button(onClick = ::fallback, modifier = Modifier.focusRequester(failureFocus)) { Text(stringResource(R.string.reader_use_fallback)) }
                        }
                        TextButton(onClick = { finish() }, modifier = if (hasFallback) Modifier else Modifier.focusRequester(failureFocus)) { Text(stringResource(R.string.close)) }
                    }
                } else if (!state.ready) CircularWavyProgressIndicator()
            }
        }
        if (bookmarkOpen && state.cfi.isNotBlank()) ReaderBookmarksForDocument(
            documentId = identity, currentPosition = ReaderPosition(ReaderPositionKind.FOLIATE_CFI, state.cfi),
            currentTitle = state.label, onOpen = { go(it.value); runCatching { counterFocus.requestFocus() } },
            onDismiss = { bookmarkOpen = false; runCatching { counterFocus.requestFocus() } })
        if (outlineOpen) {
            // The document can publish relocation/progress events while this dialog is open.
            // Keep the TOC immutable for its lifetime so focus never rebuilds the list.
            val targets = remember { state.toc.toList() }
            val rows = remember(targets) { targets.map { FoliateOutlineItem(it.title, it.depth) } }
            FoliateOutlineDialog(
                title = stringResource(R.string.ebook_contents),
                closeLabel = stringResource(R.string.close),
                entries = rows,
                onChoose = { index ->
                    targets.getOrNull(index)?.let { go(it.target) }
                    outlineOpen = false
                    runCatching { counterFocus.requestFocus() }
                },
                onDismiss = { outlineOpen = false; runCatching { counterFocus.requestFocus() } }
            )
        }
        if (searchOpen) {
            var query by remember { mutableStateOf("") }
            fun closeSearch() { runJs("cancelSearch()"); searchOpen = false; runCatching { counterFocus.requestFocus() } }
            AlertDialog(
                onDismissRequest = ::closeSearch,
                title = { Text(stringResource(R.string.pdf_find)) },
                text = { Column {
                    OutlinedTextField(query, { query = it }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Button(enabled = query.isNotBlank() && !state.busy, onClick = { runJs("find(${JSONObject.quote(query.trim())})") }) {
                        Text(stringResource(R.string.pdf_find))
                    }
                    if (state.busy) CircularWavyProgressIndicator()
                    if (state.searchDone && state.results.isEmpty()) Text(stringResource(R.string.ebook_no_results))
                    LazyColumn(Modifier.heightIn(max = 250.dp)) {
                        items(state.results) { item -> TextButton(onClick = {
                            go(item.target); closeSearch()
                        }) { Text(item.title, maxLines = 2, overflow = TextOverflow.Ellipsis) } }
                    }
                } },
                confirmButton = { TextButton(onClick = ::closeSearch) { Text(stringResource(R.string.close)) } }
            )
        }
    }

    override fun onResume() {
        super.onResume()
        active = true
        webView?.onResume()
        startPoll()
    }
    override fun onPause() {
        active = false
        handler.removeCallbacks(tick)
        webView?.onPause()
        super.onPause()
    }
    override fun onDestroy() {
        active = false
        handler.removeCallbacks(tick)
        handler.removeCallbacks(sourceDeadline)
        handler.removeCallbacks(engineDeadline)
        prepareJob?.cancel()
        webView?.let(::disposeWebView)
        source?.close()
        source = null
        super.onDestroy()
    }
}
