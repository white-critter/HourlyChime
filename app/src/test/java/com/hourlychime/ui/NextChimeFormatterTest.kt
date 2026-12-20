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
    fun formatsHeroDisplayAndCountdownAcrossStates() {
        val now = ZonedDateTime.of(2026, 12, 7, 21, 22, 10, 0, seoulZone)
        val next22 = ZonedDateTime.of(2026, 12, 7, 22, 0, 0, 0, seoulZone)
        val next09 = ZonedDateTime.of(2026, 12, 8, 9, 0, 0, 0, seoulZone)
        val next23 = ZonedDateTime.of(2026, 12, 7, 23, 0, 0, 0, seoulZone)

        val off = NextChimeFormatter.hero(false, true, null, now)
        assertEquals("꺼짐", off.primary)
        assertEquals(null, off.period)
        assertEquals(false, off.isScheduled)

        val noPermission = NextChimeFormatter.hero(true, false, next22, now)
        assertEquals("권한 필요", noPermission.primary)
        assertEquals(false, noPermission.isScheduled)

        val today = NextChimeFormatter.hero(true, true, next22, now)
        assertEquals(
            HeroDisplay(
                overline = "다음 시보",
                period = "오후",
                primary = "10:00",
                caption = "38분 뒤",
                isScheduled = true
            ),
            today
        )

        val tomorrow = NextChimeFormatter.hero(true, true, next09, now)
        assertEquals("내일 시보", tomorrow.overline)
        assertEquals("오전", tomorrow.period)
        assertEquals("9:00", tomorrow.primary)
        assertEquals("11시간 38분 뒤", tomorrow.caption)

        val later = NextChimeFormatter.hero(
            true,
            true,
            ZonedDateTime.of(2026, 12, 9, 9, 0, 0, 0, seoulZone),
            now
        )
        assertEquals("12/9 시보", later.overline)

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

    @Test
    fun namesEveryVibrationIntensityLevel() {
        assertEquals("아주 약하게", NextChimeFormatter.formatVibrationIntensity(1))
        assertEquals("약하게", NextChimeFormatter.formatVibrationIntensity(2))
        assertEquals("보통", NextChimeFormatter.formatVibrationIntensity(3))
        assertEquals("강하게", NextChimeFormatter.formatVibrationIntensity(4))
        assertEquals("아주 강하게", NextChimeFormatter.formatVibrationIntensity(5))
        assertEquals("아주 약하게", NextChimeFormatter.formatVibrationIntensity(-1))
        assertEquals("아주 강하게", NextChimeFormatter.formatVibrationIntensity(9))
    }

    @Test
    fun dialFillsOnlyWhenTheUpcomingHourActuallyChimes() {
        val now = ZonedDateTime.of(2026, 12, 7, 21, 30, 0, 0, seoulZone)
        val next22 = ZonedDateTime.of(2026, 12, 7, 22, 0, 0, 0, seoulZone)
        val next09 = ZonedDateTime.of(2026, 12, 8, 9, 0, 0, 0, seoulZone)

        assertEquals(0.5f, NextChimeFormatter.dialProgress(now, next22), 0.0001f)
        assertEquals(0f, NextChimeFormatter.dialProgress(now, next09), 0.0001f)
        assertEquals(0f, NextChimeFormatter.dialProgress(now, null), 0.0001f)

        val onTheHour = ZonedDateTime.of(2026, 12, 7, 21, 0, 0, 0, seoulZone)
        assertEquals(0f, NextChimeFormatter.dialProgress(onTheHour, next22), 0.0001f)
    }
}
