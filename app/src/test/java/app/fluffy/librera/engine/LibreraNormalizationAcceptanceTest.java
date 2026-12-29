package app.fluffy.librera.engine;

import org.junit.Test;
import static org.junit.Assert.*;

public final class LibreraNormalizationAcceptanceTest {
    @Test public void strictPageKeepsOriginalHyphenAtExactNativeMarker() {
        String raw="real-<end-line>continuation and second- <end-line>line";
        assertEquals("real- continuation and second-  line",LibreraPdfReflow.normalizePage(raw));
        assertEquals("realcontinuation and secondline",LibreraPdfReflow.normalize(raw));
        assertEquals("ordinary text",LibreraPdfReflow.normalizePage("ordinary<end-line>text"));
    }
    @Test public void styleIsNeverDocumentText() {
        String xhtml=LibreraPdfReflow.pageXhtml("sample "+LibreraPdfReflow.imageTag("image-0.png"));
        assertFalse(xhtml.contains("<style>"));
        assertTrue(xhtml.contains("style=\"max-width:100%;height:auto;\""));
        assertTrue(xhtml.contains("src=\"image-0.png\""));
        assertTrue(xhtml.contains("<body>sample <img"));
    }
}
