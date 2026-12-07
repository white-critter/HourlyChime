package com.hourlychime.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class NextChimeCalculatorTest {

    private val seoulZone: ZoneId = ZoneId.of("Asia/Seoul")

    @Test
    fun returnsNullWhenDisabled() {
        val now = ZonedDateTime.of(2026, 12, 7, 14, 23, 10, 0, seoulZone)

        val result = NextChimeCalculator.nextChimeTime(
            now = now,
            activeHours = ActiveHours(isAllDay = false, startHour = 9, endHour = 22),
            isEnabled = false
        )

        assertNull(result)
    }

    @Test
    fun returnsNextTopOfHourInsideActiveRange() {
        val now = ZonedDateTime.of(2026, 12, 7, 14, 23, 10, 0, seoulZone)
        val expected = ZonedDateTime.of(2026, 12, 7, 15, 0, 0, 0, seoulZone)

        val result = NextChimeCalculator.nextChimeTime(
            now = now,
            activeHours = ActiveHours(isAllDay = false, startHour = 9, endHour = 22),
            isEnabled = true
        )

        assertEquals(expected, result)
    }

    @Test
    fun includesEndHourAndSkipsToNextMorning() {
        val activeHours = ActiveHours(isAllDay = false, startHour = 9, endHour = 22)

        val at2130 = ZonedDateTime.of(2026, 12, 7, 21, 30, 0, 0, seoulZone)
        assertEquals(
            ZonedDateTime.of(2026, 12, 7, 22, 0, 0, 0, seoulZone),
            NextChimeCalculator.nextChimeTime(at2130, activeHours, isEnabled = true)
        )

        val at2200 = ZonedDateTime.of(2026, 12, 7, 22, 0, 0, 0, seoulZone)
        assertEquals(
            ZonedDateTime.of(2026, 12, 8, 9, 0, 0, 0, seoulZone),
            NextChimeCalculator.nextChimeTime(at2200, activeHours, isEnabled = true)
        )
    }

    @Test
    fun allDayReturnsEveryHour() {
        val now = ZonedDateTime.of(2026, 12, 7, 23, 45, 0, 0, seoulZone)
        val expected = ZonedDateTime.of(2026, 12, 8, 0, 0, 0, 0, seoulZone)

        val result = NextChimeCalculator.nextChimeTime(
            now = now,
            activeHours = ActiveHours(isAllDay = true, startHour = 9, endHour = 22),
            isEnabled = true
        )

        assertEquals(expected, result)
    }

    @Test
    fun crossMidnightRangeIncludesOvernightHours() {
        val activeHours = ActiveHours(isAllDay = false, startHour = 22, endHour = 2)

        val at2130 = ZonedDateTime.of(2026, 12, 7, 21, 30, 0, 0, seoulZone)
        assertEquals(
            ZonedDateTime.of(2026, 12, 7, 22, 0, 0, 0, seoulZone),
            NextChimeCalculator.nextChimeTime(at2130, activeHours, isEnabled = true)
        )

        val at2310 = ZonedDateTime.of(2026, 12, 7, 23, 10, 0, 0, seoulZone)
        assertEquals(
            ZonedDateTime.of(2026, 12, 8, 0, 0, 0, 0, seoulZone),
            NextChimeCalculator.nextChimeTime(at2310, activeHours, isEnabled = true)
        )

        val at0200 = ZonedDateTime.of(2026, 12, 8, 2, 0, 0, 0, seoulZone)
        assertEquals(
            ZonedDateTime.of(2026, 12, 8, 22, 0, 0, 0, seoulZone),
            NextChimeCalculator.nextChimeTime(at0200, activeHours, isEnabled = true)
        )
    }

    @Test
    fun singleHourRangeFiresOncePerDay() {
        val activeHours = ActiveHours(isAllDay = false, startHour = 14, endHour = 14)
        val at1400 = ZonedDateTime.of(2026, 12, 7, 14, 0, 0, 0, seoulZone)
        val expected = ZonedDateTime.of(2026, 12, 8, 14, 0, 0, 0, seoulZone)

        val result = NextChimeCalculator.nextChimeTime(at1400, activeHours, isEnabled = true)

        assertEquals(expected, result)
    }

    @Test
    fun earlyAlarmWakeupNeverDuplicatesSameHour() {
        val now = ZonedDateTime.of(2026, 12, 7, 13, 59, 59, 950_000_000, seoulZone)
        val lastExpected = ZonedDateTime.of(2026, 12, 7, 14, 0, 0, 0, seoulZone)
        val expected = ZonedDateTime.of(2026, 12, 7, 15, 0, 0, 0, seoulZone)

        val result = NextChimeCalculator.nextChimeTime(
            now = now,
            activeHours = ActiveHours(isAllDay = false, startHour = 9, endHour = 22),
            isEnabled = true,
            lastExpectedTrigger = lastExpected
        )

        assertEquals(expected, result)
    }

    @Test
    fun doesNotSkipImminentHourWhenNoLastExpectedTrigger() {
        val nowSubSecondBeforeHour = ZonedDateTime.of(2026, 12, 7, 13, 59, 59, 200_000_000, seoulZone)
        val expected1400 = ZonedDateTime.of(2026, 12, 7, 14, 0, 0, 0, seoulZone)

        val resultBefore = NextChimeCalculator.nextChimeTime(
            now = nowSubSecondBeforeHour,
            activeHours = ActiveHours(isAllDay = false, startHour = 9, endHour = 22),
            isEnabled = true,
            lastExpectedTrigger = null
        )
        assertEquals(expected1400, resultBefore)

        val exactHour = ZonedDateTime.of(2026, 12, 7, 14, 0, 0, 0, seoulZone)
        val expected1500 = ZonedDateTime.of(2026, 12, 7, 15, 0, 0, 0, seoulZone)
        val resultExact = NextChimeCalculator.nextChimeTime(
            now = exactHour,
            activeHours = ActiveHours(isAllDay = false, startHour = 9, endHour = 22),
            isEnabled = true,
            lastExpectedTrigger = null
        )
        assertEquals(expected1500, resultExact)
    }

    @Test
    fun handlesDstSpringForwardAndFallBackWithoutLooping() {
        val nyZone = ZoneId.of("America/New_York")
        val allDay = ActiveHours(isAllDay = true)

        // Spring forward: 2026-03-08 02:00 does not exist -> jumps to 03:00 EDT (-04:00)
        val springNow = ZonedDateTime.of(2026, 3, 8, 1, 30, 0, 0, nyZone)
        val springNext = NextChimeCalculator.nextChimeTime(springNow, allDay, isEnabled = true)
        assertEquals(ZonedDateTime.of(2026, 3, 8, 3, 0, 0, 0, nyZone), springNext)

        // Fall back: 2026-11-01 01:30 EDT (-04:00) -> 01:00 EST (-05:00)
        val fallNow = ZonedDateTime.parse("2026-11-01T01:30:00-04:00[America/New_York]")
        val fallNext = NextChimeCalculator.nextChimeTime(fallNow, allDay, isEnabled = true)
        assertTrue(fallNext != null && fallNext.isAfter(fallNow))
        assertEquals(0, fallNext!!.minute)
        assertEquals(0, fallNext.second)
    }
}
