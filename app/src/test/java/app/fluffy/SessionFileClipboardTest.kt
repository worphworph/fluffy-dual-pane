package app.fluffy

import org.junit.Assert.*
import org.junit.Test

class SessionFileClipboardTest {
    @Test fun copyRetainedAndCutClearedOnlyAfterSuccessfulMatchingWorker() {
        val copied=SessionFileClipboard<String>().stage(listOf("a","a","b"),"src",false)
        assertEquals(listOf("a","b"),copied.entry!!.sources)
        val submitted=copied.submitted("copy",copied.entry!!)
        assertFalse(submitted.canPaste)
        assertEquals(copied.entry,submitted.finished("copy",true).entry)
        val cut=copied.stage(listOf("a"),"src",true)
        val moving=cut.submitted("move",cut.entry!!)
        assertEquals(moving,moving.finished("other",true))
        assertEquals(cut.entry,moving.finished("move",false).entry)
        assertNull(moving.finished("move",true).entry)
    }

    @Test fun replacingClipboardWhileWorkerRunsDoesNotConsumeNewSelection() {
        val cut=SessionFileClipboard<String>().stage(listOf("a"),"src",true)
        val running=cut.submitted("move",cut.entry!!)
        val new=running.stage(listOf("a"),"src",true)
        assertNotEquals(cut.entry,new.entry)
        assertEquals(new.entry,new.finished("move",true).entry)
        assertTrue(new.finished("move",true).canPaste)
    }

    @Test fun rejectEmptyOrSelfStage() {
        val empty=SessionFileClipboard<String>()
        assertEquals(empty,empty.stage(emptyList(),"src",true))
        assertEquals(empty,empty.stage(listOf("src"),"src",true))
    }
}
