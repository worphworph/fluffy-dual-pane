package app.fluffy.ui.viewers.integrated

import java.util.Locale

internal enum class DocumentReaderRoute { INTEGRATED_PDF, INTEGRATED_BOOK, LEGACY_EBOOK, NATIVE_PDF, ALTERNATE_PDF, OTHER }

/** Normal file-manager open; explicit Open With and external entrypoints keep their existing behavior. */
internal object DocumentReaderRouting {
    fun integratedRoute(name: String): DocumentReaderRoute? {
        val lower=name.lowercase(Locale.ROOT)
        if(lower.endsWith(".pdf"))return DocumentReaderRoute.INTEGRATED_PDF
        if(lower.endsWith(".fb2.zip") || lower.substringAfterLast('.', "") in setOf("epub","cbz","mobi","azw","azw3","fb2","fbz"))
            return DocumentReaderRoute.INTEGRATED_BOOK
        return null
    }
    fun supportsReadium(name:String)=name.lowercase(Locale.ROOT).substringAfterLast('.', "") in setOf("epub","cbz")
    fun choose(name:String,integrated:Boolean,alternatePdf:Boolean,ebook:Boolean,preferBuiltIn:Boolean,viewableSource:Boolean=true):DocumentReaderRoute {
        if(viewableSource && integrated)integratedRoute(name)?.let{return it}
        if(viewableSource && ebook && supportsReadium(name))return DocumentReaderRoute.LEGACY_EBOOK
        if(preferBuiltIn && name.endsWith(".pdf",ignoreCase=true))
            return if(alternatePdf) DocumentReaderRoute.ALTERNATE_PDF else DocumentReaderRoute.NATIVE_PDF
        return DocumentReaderRoute.OTHER
    }
}
