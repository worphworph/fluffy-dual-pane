package app.fluffy.ui.viewers.integrated

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import app.fluffy.data.repository.SettingsRepository
import app.fluffy.ui.theme.AppTheme
import app.fluffy.ui.util.PdfColorMode
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

/** Own settings keys; changes here must not alter the existing PDF reader. */
class IntegratedPdfActivity : ComponentActivity(), KoinComponent {
    private val settingsRepository: SettingsRepository by inject()

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(ContextCompat.getContextForLanguage(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val uri = intent.data ?: run { finish(); return }
        val sourceIdentity = intent.getStringExtra("source") ?: uri.toString()
        val prefs = getSharedPreferences("integrated_pdf_reader", Context.MODE_PRIVATE)
        setContent {
            val settings = settingsRepository.settingsFlow.collectAsState(initial = null).value ?: return@setContent
            var colorMode by remember {
                mutableStateOf(runCatching {
                    PdfColorMode.valueOf(prefs.getString("colorMode", settings.pdfColorMode.name)!!)
                }.getOrDefault(settings.pdfColorMode))
            }
            val privateSettings = settings.copy(pdfColorMode = colorMode)
            AppTheme(settings = privateSettings) {
                IntegratedPdfiumViewer(uri, sourceIdentity, privateSettings,
                    onColorModeChange = { mode ->
                        colorMode = mode
                        prefs.edit().putString("colorMode", mode.name).apply()
                    },
                    onClose = { finish() }
                )
            }
        }
    }
}
