package app.fluffy.ui.viewers

import android.content.Context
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
}
