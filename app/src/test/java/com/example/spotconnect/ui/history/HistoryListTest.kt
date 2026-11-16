package com.example.spotconnect.ui.history

import com.example.spotconnect.ui.viewmodels.buildDays
import com.example.spotconnect.ui.viewmodels.dayLabel
import com.example.spotconnect.ui.viewmodels.filterEncounters
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.text.SimpleDateFormat
import java.util.Locale

/**
 * The list rules the History screen depends on, tested without Compose or a database.
 *
 * Filtering, grouping and the day label were previously buried in a composable, where only a device
 * could run them; they are plain functions now, so the edge cases below run as normal unit tests.
 */
class HistoryListTest {
    private val john = HistoryEncounter(id = "1", displayName = "John", dateLabel = "30-09-2026", isFriend = false)
    private val test2 = HistoryEncounter(id = "2", displayName = "Test2", dateLabel = "30-09-2026", isFriend = true)
    private val sam = HistoryEncounter(id = "3", displayName = "Sam", dateLabel = "29-09-2026", isFriend = false)

    @Test
    fun aBlankQueryKeepsEveryEncounter() {
        assertEquals(listOf(john, test2, sam), filterEncounters(listOf(john, test2, sam), "   "))
    }

    @Test
    fun theQueryIgnoresCaseAndSurroundingSpaces() {
        assertEquals(listOf(test2), filterEncounters(listOf(john, test2, sam), "  tEsT  "))
    }

    @Test
    fun aQueryWithNoMatchLeavesNoDays() {
        assertTrue(buildDays(listOf(john, sam), "zzz").isEmpty())
    }

    @Test
    fun groupingKeepsTheOrderTheEncountersArrivedIn() {
        val days = buildDays(listOf(john, test2, sam), "")

        assertEquals(listOf("30-09-2026", "29-09-2026"), days.map { it.dateLabel })
        assertEquals(listOf(john, test2), days.first().encounters)
        assertEquals(listOf(sam), days.last().encounters)
    }

    @Test
    fun filteringHappensBeforeGrouping() {
        // Only one of the two rows on the newest day matches, so the day keeps just that row.
        val days = buildDays(listOf(john, test2, sam), "john")

        assertEquals(1, days.size)
        assertEquals(listOf(john), days.single().encounters)
    }

    @Test
    fun theDayLabelIsWrittenDayMonthYear() {
        val time = SimpleDateFormat("dd-MM-yyyy", Locale.US).parse("07-01-2026")!!.time

        assertEquals("07-01-2026", dayLabel(time))
    }
}
