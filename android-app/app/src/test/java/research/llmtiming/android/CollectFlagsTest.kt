package research.llmtiming.android

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CollectFlagsTest {
    @Test
    fun listsEveryProtocolItem() {
        assertEquals(12, CollectItem.values().size)
        assertTrue(CollectItem.PHONE_TYPO.needsAccessibility)
        assertTrue(CollectItem.PHONE_SCREEN.needsUsageAccess)
        assertTrue(CollectItem.AI_LATENCY.needsAccessibility)
        assertTrue(CollectItem.SNS_TAPS.needsAccessibility)
    }
}
