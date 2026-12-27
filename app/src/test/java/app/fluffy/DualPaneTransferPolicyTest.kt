package app.fluffy

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DualPaneTransferPolicyTest {
    @Test fun rejectsSelfAndDescendant() {
        assertTrue(DualPaneTransferPolicy.sameOrNested("/Downloads/photos", "/Downloads/photos"))
        assertTrue(DualPaneTransferPolicy.sameOrNested("/Downloads/photos/", "/Downloads/photos/2026"))
        assertTrue(DualPaneTransferPolicy.sameOrNested("/", "/Downloads"))
    }

    @Test fun acceptsSiblingWithMatchingPrefix() {
        assertFalse(DualPaneTransferPolicy.sameOrNested("/Downloads/photos", "/Downloads/photos-old"))
        assertFalse(DualPaneTransferPolicy.sameOrNested("/Downloads/photos", "/Music"))
    }
}
