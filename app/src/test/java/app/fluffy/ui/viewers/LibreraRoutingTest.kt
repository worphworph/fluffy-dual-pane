package app.fluffy.ui.viewers
import app.fluffy.librera.engine.LibreraFormat
import app.fluffy.data.repository.AppSettings
import org.junit.Assert.*
import org.junit.Test

class LibreraRoutingTest {
    @Test fun classicReaderDisabledByDefault() {
        assertFalse(AppSettings().enableClassicLibrera)
    }
    @Test fun approvedDocumentFormats() {
        listOf("a.PDF","b.epub","c.fb2","d.fb2.zip","e.fbz","f.mobi","g.azw3","h.cbz","i.cbr","j.djvu","k.doc","l.docx","m.odt","n.rtf","o.xps").forEach {
            assertTrue(it,LibreraReaderRoute.supports(it))
        }
    }
    @Test fun nativeTextAndUnrelatedViewersRetained() {
        listOf("a.txt","b.html","c.xhtml","d.jpg","e.mp4","f.apk","g.zip","h.7z").forEach {
            assertFalse(it,LibreraReaderRoute.supports(it))
        }
        assertEquals(LibreraFormat.TEXT,LibreraFormat.ofName("a.txt"))
        assertEquals(LibreraFormat.HTML,LibreraFormat.ofName("b.html"))
    }
    @Test fun externalPdfUsesDisplayNameOrDeclaredPdfMime(){
        assertEquals("Guide.PDF",LibreraReaderRoute.externalPdfName("Guide.PDF",null))
        assertEquals("opaque.pdf",LibreraReaderRoute.externalPdfName("opaque","application/pdf"))
        assertEquals("document.pdf",LibreraReaderRoute.externalPdfName(null,"application/pdf"))
        assertEquals(null,LibreraReaderRoute.externalPdfName("archive.zip","application/zip"))
        assertEquals(null,LibreraReaderRoute.externalPdfName("opaque",null))
    }
}
