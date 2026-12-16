package research.llmtiming.android.study

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Maia2Test {
    @Test
    fun hasEightDomainsAndThirtySevenItems() {
        assertEquals(8, Maia2.sections.size)
        assertEquals(37, Maia2.items.size)
        assertEquals((1..37).toList(), Maia2.items.map { it.number })
        assertEquals("Noticing", Maia2.sections[0].name)
        assertEquals("Trusting", Maia2.sections[7].name)
    }

    @Test
    fun copiesFormWording() {
        assertEquals(
            "When I am tense I notice where the tension is located in my body.",
            Maia2.items[0].text
        )
        assertEquals(
            "When I feel unpleasant body sensations, I occupy myself with something else so I don't have to feel them.",
            Maia2.items[9].text
        )
        assertEquals(
            "I notice how my body changes when I feel happy / joyful.",
            Maia2.items[26].text
        )
        assertEquals("I trust my body sensations.", Maia2.items[36].text)
    }

    @Test
    fun reverseItemsMatchThePrintedScoreKeys() {
        val reverse = setOf(5, 6, 7, 8, 9, 10, 11, 12, 15)
        for (item in Maia2.items) {
            assertEquals(item.number in reverse, item.reverseScored)
        }
        val item1 = Maia2.items[0]
        val item5 = Maia2.items[4]
        assertEquals("1  NEVER", Maia2.optionCaption(item1, 0))
        assertEquals("5  ALWAYS", Maia2.optionCaption(item1, 4))
        assertEquals("5  NEVER", Maia2.optionCaption(item5, 0))
        assertEquals("1  ALWAYS", Maia2.optionCaption(item5, 4))
        assertEquals(1, Maia2.optionScore(item1, 0))
        assertEquals(5, Maia2.optionScore(item5, 0))
    }

    @Test
    fun stateFormUsesTheSameOneToFiveScoring() {
        assertEquals(1, Maia2.optionValue(0))
        assertEquals(5, Maia2.optionValue(4))
        val forward = Maia2.stateItems.first { it.number == 3 }
        val reverse = Maia2.stateItems.first { it.number == 6 }
        assertEquals(1, Maia2.optionScore(forward, 0))
        assertEquals(5, Maia2.optionScore(forward, 4))
        assertEquals(5, Maia2.optionScore(reverse, 0))
        assertEquals(1, Maia2.optionScore(reverse, 4))
    }

    @Test
    fun subscaleIsTheAverageAndThereIsNoTotal() {
        val scores = (1..37).associateWith { 4 }
        val noticing = Maia2.subscaleAverage(Maia2.sections[0], scores)
        assertEquals(4.0, noticing!!, 0.001)
        val summary = Maia2.scoreSummary(scores)
        assertTrue(summary.contains("no total score"))
        assertFalse(summary.contains("Total:"))
        assertTrue(summary.contains("DOMAIN 8 Trusting: 4.00"))
    }

    @Test
    fun stateFormIsThreeFocusDomainsAndTraitFormIsTwelve() {
        assertEquals(37, Maia2.traitItems.size)
        assertEquals((1..37).toList(), Maia2.traitItems.map { it.number })
        assertEquals(listOf(3, 6, 12, 17, 27, 30, 34, 36), Maia2.stateItems.map { it.number })
        assertTrue(Maia2.stateItems[1].reverseScored)
        assertTrue(Maia2.stateItems[2].reverseScored)
        assertTrue(Maia2.stateItems[0].text.startsWith("At this moment"))
    }
}
