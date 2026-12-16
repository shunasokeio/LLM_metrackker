package research.llmtiming.android.study

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StudyMessagesTest {
    @Test
    fun onlyNewNonBlankMessagesAreShown() {
        val notes = listOf("a" to "Please turn recording back on.", "b" to "Old", "c" to "  ")
        assertEquals(
            listOf("a" to "Please turn recording back on."),
            StudyMessages.unseen(notes, seen = setOf("b"))
        )
        assertEquals(emptyList<Pair<String, String>>(), StudyMessages.unseen(notes, setOf("a", "b")))
    }

    @Test
    fun notificationIdsStayClearOfQuestionnaireIds() {
        for (id in listOf("a", "msg-2026-12-16", "x".repeat(40))) {
            val nid = StudyMessages.notificationId(id)
            assertTrue(nid in 5000 until 5000 + 0x1000)
        }
    }
}
