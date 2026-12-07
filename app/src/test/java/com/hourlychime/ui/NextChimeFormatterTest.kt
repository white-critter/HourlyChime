package com.hourlychime.ui

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class NextChimeFormatterTest {

    private val seoulZone: ZoneId = ZoneId.of("Asia/Seoul")

    @Test
    fun formatsMutedState() {
        val now = ZonedDateTime.of(2026, 12, 7, 14, 30, 0, 0, seoulZone)
        val result = NextChimeFormatter.format(
            isEnabled = false,
            canScheduleExactAlarms = true,
            nextTrigger = null,
            now = now
        )
        assertEquals("꺼짐", result)
    }

    @Test
    fun formatsMissingPermissionState() {
        val now = ZonedDateTime.of(2026, 12, 7, 14, 30, 0, 0, seoulZone)
        val result = NextChimeFormatter.format(
            isEnabled = true,
            canScheduleExactAlarms = false,
            nextTrigger = null,
            now = now
        )
        assertEquals("정확한 알람 권한 필요", result)
    }

    @Test
    fun formatsSameDayMorningAndAfternoon() {
        assertEquals(
            "다음 시보: 오늘 오후 3:00",
            NextChimeFormatter.format(
                isEnabled = true,
                canScheduleExactAlarms = true,
                nextTrigger = ZonedDateTime.of(2026, 12, 7, 15, 0, 0, 0, seoulZone),
                now = ZonedDateTime.of(2026, 12, 7, 14, 30, 0, 0, seoulZone)
            )
        )

        assertEquals(
            "다음 시보: 오늘 오전 9:00",
            NextChimeFormatter.format(
                isEnabled = true,
                canScheduleExactAlarms = true,
                nextTrigger = ZonedDateTime.of(2026, 12, 7, 9, 0, 0, 0, seoulZone),
                now = ZonedDateTime.of(2026, 12, 7, 8, 30, 0, 0, seoulZone)
            )
        )

        assertEquals(
            "다음 시보: 오늘 오후 12:00",
            NextChimeFormatter.format(
                isEnabled = true,
                canScheduleExactAlarms = true,
                nextTrigger = ZonedDateTime.of(2026, 12, 7, 12, 0, 0, 0, seoulZone),
                now = ZonedDateTime.of(2026, 12, 7, 11, 30, 0, 0, seoulZone)
            )
        )

        assertEquals(
            "다음 시보: 내일 오전 12:00",
            NextChimeFormatter.format(
                isEnabled = true,
                canScheduleExactAlarms = true,
                nextTrigger = ZonedDateTime.of(2026, 12, 8, 0, 0, 0, 0, seoulZone),
                now = ZonedDateTime.of(2026, 12, 7, 23, 30, 0, 0, seoulZone)
            )
        )
    }

    @Test
    fun formatsNextDayMorning() {
        val result = NextChimeFormatter.format(
            isEnabled = true,
            canScheduleExactAlarms = true,
            nextTrigger = ZonedDateTime.of(2026, 12, 8, 9, 0, 0, 0, seoulZone),
            now = ZonedDateTime.of(2026, 12, 7, 22, 30, 0, 0, seoulZone)
        )
        assertEquals("다음 시보: 내일 오전 9:00", result)
    }

    @Test
    fun formatsHeroTimeAndCountdownAcrossStates() {
        val now = ZonedDateTime.of(2026, 12, 7, 21, 22, 10, 0, seoulZone)
        val next22 = ZonedDateTime.of(2026, 12, 7, 22, 0, 0, 0, seoulZone)
        val next09 = ZonedDateTime.of(2026, 12, 8, 9, 0, 0, 0, seoulZone)
        val next23 = ZonedDateTime.of(2026, 12, 7, 23, 0, 0, 0, seoulZone)

        assertEquals("꺼짐", NextChimeFormatter.formatHeroTime(false, true, null))
        assertEquals("권한 필요", NextChimeFormatter.formatHeroTime(true, false, null))
        assertEquals("오후 10:00", NextChimeFormatter.formatHeroTime(true, true, next22))
        assertEquals("오전 9:00", NextChimeFormatter.formatHeroTime(true, true, next09))

        assertEquals("꺼져 있음", NextChimeFormatter.formatCountdown(false, true, null, now))
        assertEquals("권한 허용 필요", NextChimeFormatter.formatCountdown(true, false, null, now))
        assertEquals("38분 뒤", NextChimeFormatter.formatCountdown(true, true, next22, now))
        assertEquals("11시간 38분 뒤", NextChimeFormatter.formatCountdown(true, true, next09, now))

        val exactOnHour = ZonedDateTime.of(2026, 12, 7, 21, 0, 0, 0, seoulZone)
        assertEquals("2시간 뒤", NextChimeFormatter.formatCountdown(true, true, next23, exactOnHour))
    }

    @Test
    fun computesHourProgressFractionWithinZeroToOne() {
        assertEquals(0f, NextChimeFormatter.hourProgressFraction(ZonedDateTime.of(2026, 12, 7, 21, 0, 0, 0, seoulZone)), 0.0001f)
        assertEquals(0.5f, NextChimeFormatter.hourProgressFraction(ZonedDateTime.of(2026, 12, 7, 21, 30, 0, 0, seoulZone)), 0.0001f)
        assertEquals(0.9997f, NextChimeFormatter.hourProgressFraction(ZonedDateTime.of(2026, 12, 7, 21, 59, 59, 0, seoulZone)), 0.001f)
    }

    @Test
    fun formatsRepeatIntervalAndSummary() {
        assertEquals("바로 이어서 (0.0초)", NextChimeFormatter.formatRepeatInterval(0))
        assertEquals("0.3초", NextChimeFormatter.formatRepeatInterval(300))
        assertEquals("0.8초", NextChimeFormatter.formatRepeatInterval(800))

        assertEquals("1회 울림", NextChimeFormatter.formatRepeatSummary(1, 300))
        assertEquals("3회 · 바로 이어서", NextChimeFormatter.formatRepeatSummary(3, 0))
        assertEquals("5회 · 0.3초 간격", NextChimeFormatter.formatRepeatSummary(5, 300))
    }
}
