package app.fluffy.ui.viewers.integrated

import android.content.Context
import android.content.Intent
import android.net.Uri
import java.util.Locale

/** This route is called only when the user has enabled the integrated reader. */
object IntegratedReader {
    fun supports(name: String): Boolean =
        name.lowercase(Locale.ROOT).let { lower ->
            lower.endsWith(".fb2.zip") || lower.substringAfterLast('.', "") in
                setOf("pdf", "epub", "cbz", "mobi", "azw", "azw3", "fb2", "fbz")
        }

    fun open(context: Context, uri: Uri, name: String, source: Uri = uri): Boolean {
        if (!supports(name) || uri.scheme !in setOf("file", "content")) return false
        val target = if (name.endsWith(".pdf", true)) IntegratedPdfActivity::class.java
            else FoliateReaderActivity::class.java
        context.startActivity(Intent(context, target).apply {
            data = uri
            putExtra("name", name)
            putExtra("source", source.toString())
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        })
        return true
    }
}
