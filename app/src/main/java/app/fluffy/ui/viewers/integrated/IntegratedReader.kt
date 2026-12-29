package app.fluffy.ui.viewers.integrated

import android.content.Context
import android.content.Intent
import android.net.Uri
/** This route is called only when the user has enabled the integrated reader. */
object IntegratedReader {
    fun supports(name: String): Boolean = DocumentReaderRouting.integratedRoute(name) != null

    fun open(context: Context, uri: Uri, name: String, source: Uri = uri): Boolean {
        if (!supports(name) || uri.scheme !in setOf("file", "content")) return false
        val target = when(DocumentReaderRouting.integratedRoute(name)) {
            DocumentReaderRoute.INTEGRATED_PDF -> IntegratedPdfActivity::class.java
            DocumentReaderRoute.INTEGRATED_BOOK -> FoliateReaderActivity::class.java
            else -> return false
        }
        context.startActivity(Intent(context, target).apply {
            data = uri
            putExtra("name", name)
            putExtra("source", source.toString())
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        })
        return true
    }
}
