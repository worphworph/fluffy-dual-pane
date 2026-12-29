package app.fluffy.ui.viewers.integrated
import org.junit.Assert.assertEquals
import org.junit.Test
class DocumentReaderRoutingTest {
    @Test fun allToggleCombinationsForSupportedFormats() {
        for(integrated in listOf(false,true))for(alternate in listOf(false,true))for(ebook in listOf(false,true)){
            assertEquals(if(integrated)DocumentReaderRoute.INTEGRATED_PDF else if(alternate)DocumentReaderRoute.ALTERNATE_PDF else DocumentReaderRoute.NATIVE_PDF,
                DocumentReaderRouting.choose("manual.PDF",integrated,alternate,ebook,true))
            for(name in listOf("book.epub","comic.CBZ"))
                assertEquals(if(integrated)DocumentReaderRoute.INTEGRATED_BOOK else if(ebook)DocumentReaderRoute.LEGACY_EBOOK else DocumentReaderRoute.OTHER,
                    DocumentReaderRouting.choose(name,integrated,alternate,ebook,true))
            for(name in listOf("book.mobi","book.azw","book.azw3","book.fb2","book.fb2.zip","book.fbz"))
                assertEquals(if(integrated)DocumentReaderRoute.INTEGRATED_BOOK else DocumentReaderRoute.OTHER,
                    DocumentReaderRouting.choose(name,integrated,alternate,ebook,true))
            assertEquals(DocumentReaderRoute.OTHER,DocumentReaderRouting.choose("archive.zip",integrated,alternate,ebook,true))
        }
    }
    @Test fun explicitBuiltInPreferenceAndUriFallbackRemainSeparate() {
        assertEquals(DocumentReaderRoute.OTHER,DocumentReaderRouting.choose("manual.pdf",false,false,false,false))
        assertEquals(DocumentReaderRoute.INTEGRATED_PDF,DocumentReaderRouting.choose("manual.pdf",true,false,false,false))
        assertEquals(DocumentReaderRoute.NATIVE_PDF,DocumentReaderRouting.choose("manual.pdf",true,false,true,true,false))
        assertEquals(DocumentReaderRoute.OTHER,DocumentReaderRouting.choose("book.epub",true,true,true,true,false))
    }
}
