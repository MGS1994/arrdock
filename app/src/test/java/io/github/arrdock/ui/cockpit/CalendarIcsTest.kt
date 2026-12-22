package io.github.arrdock.ui.cockpit

import io.github.arrdock.core.model.CalendarEntry
import io.github.arrdock.core.model.ServiceType
import org.junit.Assert.assertTrue
import org.junit.Test

class CalendarIcsTest {
    @Test
    fun buildsValidVCalendarWithEvents() {
        val ics = buildCalendarIcs(
            listOf(
                CalendarEntry(ServiceType.SONARR, "Black Clover", "S01E12 • Finale", "2026-12-25", false)
            )
        )
        assertTrue(ics.contains("BEGIN:VCALENDAR"))
        assertTrue(ics.contains("BEGIN:VEVENT"))
        assertTrue(ics.contains("DTSTART;VALUE=DATE:20261225"))
        assertTrue(ics.contains("SUMMARY:Black Clover - S01E12 • Finale"))
        assertTrue(ics.contains("END:VCALENDAR"))
    }
}
