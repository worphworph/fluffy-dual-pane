package app.fluffy.ui.viewers

import android.content.Context
import android.content.ClipData
import android.content.Intent
import android.net.Uri
import app.fluffy.librera.engine.LibreraFormat

/** Pure format check, no JNI load. TXT/HTML retain existing Fluffy editor/viewers. */
internal object LibreraReaderRoute {
    fun supports(name: String): Boolean = when (LibreraFormat.ofName(name)) {
        null, LibreraFormat.TEXT, LibreraFormat.HTML -> false
        else -> true
    }
    fun open(context: Context, uri: Uri, displayName: String, originalUri: Uri = uri): Boolean {
        if (!supports(displayName)) return false
        context.startActivity(Intent(context, LibreraViewerActivity::class.java).apply {
            putExtra(LibreraViewerActivity.EXTRA_URI, uri.toString())
            putExtra(LibreraViewerActivity.EXTRA_NAME, displayName)
            putExtra(LibreraViewerActivity.EXTRA_ORIGINAL_URI, originalUri.toString())
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        })
        return true
    }

    /** ACTION_VIEW may provide an opaque content URI; use the provider name/MIME,
     * not a guessed path. A synthetic suffix is only the label used by the reader. */
    fun externalPdfName(name: String?, mime: String?): String? {
        val label=name?.substringAfterLast('/')?.ifBlank { "document" } ?: "document"
        if(LibreraFormat.ofName(label)==LibreraFormat.PDF)return label
        return if(mime.equals("application/pdf",ignoreCase=true)) "$label.pdf" else null
    }
    fun openExternalPdf(context:Context,uri:Uri,name:String?,mime:String?):Boolean {
        val display=externalPdfName(name,mime) ?: return false
        context.startActivity(Intent(context,LibreraViewerActivity::class.java).apply {
            // Associate the original content URI with the receiving Activity so
            // its read grant remains valid after the exported entry Activity finishes.
            if(uri.scheme=="content"){
                setDataAndType(uri,"application/pdf")
                clipData=ClipData.newRawUri(display,uri)
            }
            putExtra(LibreraViewerActivity.EXTRA_URI,uri.toString())
            putExtra(LibreraViewerActivity.EXTRA_NAME,display)
            putExtra(LibreraViewerActivity.EXTRA_ORIGINAL_URI,uri.toString())
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        })
        return true
    }
}
