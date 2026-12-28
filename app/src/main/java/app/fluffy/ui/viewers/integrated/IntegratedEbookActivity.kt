@file:OptIn(org.readium.r2.shared.ExperimentalReadiumApi::class, org.readium.r2.shared.DelicateReadiumApi::class)

package app.fluffy.ui.viewers.integrated

import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.KeyEvent
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import androidx.compose.foundation.layout.Row
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.fragment.app.FragmentActivity
import androidx.fragment.app.FragmentContainerView
import androidx.lifecycle.lifecycleScope
import app.fluffy.R
import app.fluffy.data.repository.AppSettings
import app.fluffy.data.repository.SettingsRepository
import app.fluffy.ui.theme.AppTheme
import app.fluffy.ui.theme.appIsDarkTheme
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.withContext
import org.json.JSONObject
import org.readium.r2.navigator.OverflowableNavigator
import org.readium.r2.navigator.epub.EpubNavigatorFactory
import org.readium.r2.navigator.epub.EpubNavigatorFragment
import org.readium.r2.navigator.epub.EpubPreferences
import org.readium.r2.navigator.preferences.Theme
import org.readium.r2.navigator.image.ImageNavigatorFragment
import org.readium.r2.shared.publication.Link
import org.readium.r2.shared.publication.Locator
import org.readium.r2.shared.publication.Publication
import org.readium.r2.shared.publication.services.search.isSearchable
import org.readium.r2.shared.publication.services.search.search
import org.readium.r2.shared.util.AbsoluteUrl
import org.readium.r2.shared.util.getOrElse
import org.readium.r2.shared.util.asset.AssetRetriever
import org.readium.r2.shared.util.http.DefaultHttpClient
import org.readium.r2.streamer.PublicationOpener
import org.readium.r2.streamer.parser.DefaultPublicationParser

/** Integrated reflowable reader fallback; legacy readers stay independent. */
class IntegratedEbookActivity : FragmentActivity(), KoinComponent {
    private val settingsRepository: SettingsRepository by inject()
    private val toolbarFocus = FocusRequester()
    private lateinit var controls: LinearLayout
    private lateinit var page: FragmentContainerView
    private lateinit var status: TextView
    private var publication: Publication? = null
    private var navigator: OverflowableNavigator? = null
    private val preferences by lazy { getSharedPreferences("integrated_ebook_reader", MODE_PRIVATE) }
    private val comic get() = intent.getStringExtra("name").orEmpty().endsWith(".cbz", true)
    private val progressKey get() = "location:" + intent.getStringExtra("source").orEmpty()
    private var fontSize by mutableDoubleStateOf(1.0)
    private var readerDarkMode by mutableStateOf<Boolean?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        // Restore reading location ourselves; Readium factories need an opened publication.
        supportFragmentManager.fragmentFactory = if (comic)
            ImageNavigatorFragment.createDummyFactory()
        else EpubNavigatorFragment.createDummyFactory()
        super.onCreate(savedInstanceState)
        supportFragmentManager.fragments.forEach {
            supportFragmentManager.beginTransaction().remove(it).commitNow()
        }

        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        controls = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            isFocusable = false
        }
        status = TextView(this).apply { text = getString(R.string.ebook_loading) }
        page = FragmentContainerView(this).apply {
            id = View.generateViewId()
            isFocusable = true
            isFocusableInTouchMode = true
        }
        root.addView(controls, LinearLayout.LayoutParams(-1, -2))
        root.addView(status, LinearLayout.LayoutParams(-1, -2))
        root.addView(page, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)
        fontSize = preferences.getFloat("fontSize", 1f).toDouble().coerceIn(0.7, 2.5)
        readerDarkMode = if (preferences.contains("darkMode")) preferences.getBoolean("darkMode", false) else null

        lifecycleScope.launch {
            try {
                val uri = intent.data ?: error("Missing URI")
                val book = withContext(Dispatchers.IO) {
                    val url = AbsoluteUrl(uri.toString()) ?: error("Invalid URI")
                    val http = DefaultHttpClient()
                    val retriever = AssetRetriever(contentResolver, http)
                    val asset = retriever.retrieve(url).getOrElse { error(it.toString()) }
                    val opener = PublicationOpener(
                        DefaultPublicationParser(this@IntegratedEbookActivity, http, retriever, null)
                    )
                    opener.open(asset, allowUserInteraction = false).getOrElse {
                        asset.close()
                        error(it.toString())
                    }
                }
                publication = book
                val location = preferences.getString(progressKey, null)?.let {
                    runCatching { Locator.fromJSON(JSONObject(it)) }.getOrNull()
                }
                val factory = if (comic) ImageNavigatorFragment.createFactory(book, location)
                    else EpubNavigatorFactory(book).createFragmentFactory(
                        initialLocator = location, initialPreferences = epubPreferences()
                    )
                supportFragmentManager.fragmentFactory = factory
                val fragmentClass = if (comic) ImageNavigatorFragment::class.java
                    else EpubNavigatorFragment::class.java
                val fragment = factory.instantiate(classLoader, fragmentClass.name)
                supportFragmentManager.beginTransaction().add(page.id, fragment, "ebook").commitNow()
                val nav = fragment as OverflowableNavigator
                navigator = nav
                buildControls(book)
                status.visibility = View.GONE
                page.requestFocus()
                nav.currentLocator.collect { locator ->
                    preferences.edit().putString(progressKey, locator.toJSON().toString()).apply()
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                status.visibility = View.VISIBLE
                status.text = getString(R.string.ebook_error)
            }
        }
    }

    private fun epubPreferences() = EpubPreferences(
        fontSize = fontSize, scroll = false,
        theme = readerDarkMode?.let { if (it) Theme.DARK else Theme.LIGHT }
    )

    @OptIn(ExperimentalMaterial3Api::class)
    private fun buildControls(book: Publication) {
        val nav = navigator ?: return
        val toolbar = ComposeView(this)
        controls.addView(toolbar, LinearLayout.LayoutParams(-1, -2))
        toolbar.setContent {
            val settings by settingsRepository.settingsFlow.collectAsState(initial = AppSettings())
            val darkMode = readerDarkMode ?: appIsDarkTheme(settings)
            val locator by nav.currentLocator.collectAsState()
            var menuOpen by remember { mutableStateOf(false) }
            var bookmarksOpen by remember { mutableStateOf(false) }
            AppTheme(settings = settings, darkTheme = darkMode) {
                TopAppBar(
                    title = {
                        Text(intent.getStringExtra("name").orEmpty(), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    },
                    navigationIcon = {
                        IconButton(onClick = { finish() }, modifier = Modifier.focusRequester(toolbarFocus)) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                        }
                    },
                    actions = {
                        if (!comic) {
                            IconButton(onClick = { resizeFont(-0.15) }) {
                                Icon(Icons.Filled.Remove, contentDescription = stringResource(R.string.ebook_smaller))
                            }
                            Text("${(fontSize * 100).roundToInt()}%", style = MaterialTheme.typography.labelLarge)
                            IconButton(onClick = { resizeFont(0.15) }) {
                                Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.ebook_larger))
                            }
                            IconButton(onClick = {
                                readerDarkMode = !darkMode
                                preferences.edit().putBoolean("darkMode", !darkMode).apply()
                                (nav as? EpubNavigatorFragment)?.submitPreferences(epubPreferences())
                            }) {
                                Icon(if (darkMode) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                                    contentDescription = stringResource(if (darkMode) R.string.switch_to_light else R.string.switch_to_dark))
                            }
                        }
                        IconButton(onClick = { menuOpen = true }) {
                            Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.more))
                        }
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            val closeMenu = { menuOpen = false }
                            ReaderBookmarkMenuItem(closeMenu) { bookmarksOpen = true }
                            ReaderFeatureMenuItem(Icons.Filled.List, R.string.ebook_contents, closeMenu) { showContents(book) }
                            if (!comic && book.isSearchable) {
                                ReaderFeatureMenuItem(Icons.Filled.Search, R.string.ebook_search, closeMenu) { showSearch(book) }
                            }
                            ReaderFeatureMenuItem(Icons.AutoMirrored.Filled.ArrowBack, R.string.ebook_previous, closeMenu) { nav.goBackward(); page.requestFocus() }
                            ReaderFeatureMenuItem(Icons.AutoMirrored.Filled.ArrowForward, R.string.ebook_next, closeMenu) { nav.goForward(); page.requestFocus() }
                        }
                    }
                )
                if (bookmarksOpen) {
                    val position = ReaderPosition(ReaderPositionKind.READIUM_LOCATOR, locator.toJSON().toString())
                    ReaderBookmarksForDocument(
                        documentId = intent.getStringExtra("source") ?: intent.data.toString(),
                        currentPosition = position,
                        currentTitle = locator.title.orEmpty(),
                        onOpen = { saved ->
                            runCatching { Locator.fromJSON(JSONObject(saved.value)) }.getOrNull()?.let { nav.go(it) }
                            page.requestFocus()
                        },
                        onDismiss = { bookmarksOpen = false; page.requestFocus() }
                    )
                }
            }
        }
    }

    private fun resizeFont(delta: Double) {
        val epub = navigator as? EpubNavigatorFragment ?: return
        fontSize = (fontSize + delta).coerceIn(0.7, 2.5)
        epub.submitPreferences(epubPreferences())
        preferences.edit().putFloat("fontSize", fontSize.toFloat()).apply()
    }

    private fun showContents(book: Publication) {
        val entries = mutableListOf<Pair<Link, String>>()
        fun append(links: List<Link>, depth: Int) {
            links.forEach { link ->
                entries += link to ("  ".repeat(depth) + (link.title ?: link.href.toString()))
                append(link.children, depth + 1)
            }
        }
        append(book.tableOfContents.ifEmpty { book.readingOrder }, 0)
        AlertDialog.Builder(this).setTitle(R.string.ebook_contents)
            .setItems(entries.map { it.second }.toTypedArray()) { _, index ->
                navigator?.go(entries[index].first)
                page.requestFocus()
            }.setNegativeButton(android.R.string.cancel, null).show()
    }

    private fun showSearch(book: Publication) {
        val edit = EditText(this).apply { isSingleLine = true }
        AlertDialog.Builder(this).setTitle(R.string.ebook_search).setView(edit)
            .setPositiveButton(R.string.ebook_search) { _, _ ->
                val query = edit.text.toString().trim()
                if (query.isNotEmpty()) search(book, query)
            }.setNegativeButton(android.R.string.cancel, null).show()
        edit.requestFocus()
    }

    private fun search(book: Publication, query: String) {
        lifecycleScope.launch {
            try {
                val matches = withContext(Dispatchers.IO) {
                    val iterator = book.search(query) ?: return@withContext emptyList<Locator>()
                    try {
                        val result = mutableListOf<Locator>()
                        // Bound results to avoid unbounded memory consumption on TV.
                        while (result.size < 100) {
                            val batch = iterator.next().getOrElse { error(it.toString()) } ?: break
                            result += batch.locators.take(100 - result.size)
                        }
                        result
                    } finally { iterator.close() }
                }
                if (matches.isEmpty()) {
                    AlertDialog.Builder(this@IntegratedEbookActivity)
                        .setMessage(R.string.ebook_no_results)
                        .setPositiveButton(android.R.string.ok, null).show()
                } else {
                    AlertDialog.Builder(this@IntegratedEbookActivity)
                        .setTitle(R.string.ebook_search)
                        .setItems(matches.map { locator ->
                            listOfNotNull(locator.title, locator.text.before, locator.text.highlight,
                                locator.text.after).joinToString(" ").ifBlank { locator.href.toString() }
                        }.toTypedArray()) { _, i ->
                            navigator?.go(matches[i])
                            page.requestFocus()
                        }.setNegativeButton(android.R.string.cancel, null).show()
                }
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) {
                AlertDialog.Builder(this@IntegratedEbookActivity).setMessage(R.string.ebook_error)
                    .setPositiveButton(android.R.string.ok, null).show()
            }
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val nav = navigator
        val contentFocused = currentFocus == page || page.hasFocus()
        if (nav != null && contentFocused) {
            when (event.keyCode) {
                KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT,
                KeyEvent.KEYCODE_DPAD_UP -> {
                    if (event.action == KeyEvent.ACTION_DOWN) {
                        when (event.keyCode) {
                            KeyEvent.KEYCODE_DPAD_LEFT -> nav.goBackward()
                            KeyEvent.KEYCODE_DPAD_RIGHT -> nav.goForward()
                            else -> {
                                if (!runCatching { toolbarFocus.requestFocus() }.getOrDefault(false)) {
                                    controls.getChildAt(0)?.requestFocus()
                                }
                            }
                        }
                    }
                    return true
                }
            }
        } else if (nav != null && event.keyCode == KeyEvent.KEYCODE_DPAD_DOWN &&
            controls.hasFocus() && event.action == KeyEvent.ACTION_DOWN) {
            page.requestFocus()
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    override fun onDestroy() {
        super.onDestroy()
        publication?.close()
        publication = null
    }
}
