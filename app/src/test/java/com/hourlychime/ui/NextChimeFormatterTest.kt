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
}
