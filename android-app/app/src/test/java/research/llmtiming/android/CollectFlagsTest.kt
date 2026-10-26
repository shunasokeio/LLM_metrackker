package research.llmtiming.android

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CollectFlagsTest {
    @Test
    fun listsRawEventItemsOnly() {
        assertEquals(6, CollectItem.values().size)
        assertTrue(CollectItem.APP_OPEN.needsAccessibility)
        assertTrue(CollectItem.TEXT.needsAccessibility)
        assertTrue(CollectItem.COPY_PASTE.needsAccessibility)
        assertTrue(CollectItem.CLICKS.needsAccessibility)
        assertTrue(CollectItem.SCROLLS.needsAccessibility)
        assertFalse(CollectItem.SCREEN.needsAccessibility)
        assertFalse(CollectItem.SCREEN.needsUsageAccess)
    }
}
