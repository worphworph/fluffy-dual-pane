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
        listOf("a.PDF","b.epub","c.fb2","d.fb2.zip","e.fbz","f.fbd","g.mobi","h.azw","i.azw3","j.azw4","k.pdb","l.prc","m.doc","n.docx","o.odt","p.rtf","q.cbz","r.cbr","s.djvu","t.djv","u.xps","v.oxps","w.txt","x.html","y.htm","z.xhtml").forEach {
            assertTrue(it,LibreraReaderRoute.supports(it))
        }
    }
    @Test fun unrelatedViewersRetained() {
        listOf("d.jpg","e.mp4","f.apk","g.zip","h.7z").forEach {
            assertFalse(it,LibreraReaderRoute.supports(it))
        }
        assertEquals(LibreraFormat.TEXT,LibreraFormat.ofName("a.txt"))
        assertEquals(LibreraFormat.HTML,LibreraFormat.ofName("b.html"))
    }
}
