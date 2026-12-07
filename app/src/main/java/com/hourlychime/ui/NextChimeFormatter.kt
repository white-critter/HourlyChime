package com.hourlychime.ui

import com.hourlychime.data.SettingsCodec
import java.time.Duration
import java.time.ZonedDateTime

object NextChimeFormatter {

    fun format(
        isEnabled: Boolean,
        canScheduleExactAlarms: Boolean,
        nextTrigger: ZonedDateTime?,
        now: ZonedDateTime = ZonedDateTime.now()
    ): String {
        if (!isEnabled) return "꺼짐"
        if (!canScheduleExactAlarms) return "정확한 알람 권한 필요"
        if (nextTrigger == null) return "예약 없음"

        val today = now.toLocalDate()
        val triggerDate = nextTrigger.toLocalDate()
        val dayLabel = when (triggerDate) {
            today -> "오늘"
            today.plusDays(1) -> "내일"
            else -> "${triggerDate.monthValue}/${triggerDate.dayOfMonth}"
        }

        val (period, hour12) = formatPeriodAndHour12(nextTrigger.hour)
        return "다음 시보: $dayLabel $period $hour12:00"
    }

    fun formatHeroTime(
        isEnabled: Boolean,
        canScheduleExactAlarms: Boolean,
        nextTrigger: ZonedDateTime?
    ): String {
        if (!isEnabled) return "꺼짐"
        if (!canScheduleExactAlarms) return "권한 필요"
        if (nextTrigger == null) return "예약 없음"

        val (period, hour12) = formatPeriodAndHour12(nextTrigger.hour)
        return "$period $hour12:00"
    }

    fun formatCountdown(
        isEnabled: Boolean,
        canScheduleExactAlarms: Boolean,
        nextTrigger: ZonedDateTime?,
        now: ZonedDateTime = ZonedDateTime.now()
    ): String {
        if (!isEnabled) return "꺼져 있음"
        if (!canScheduleExactAlarms) return "권한 허용 필요"
        if (nextTrigger == null) return "예약 없음"

        val totalMinutes = ((Duration.between(now, nextTrigger).seconds + 59L) / 60L)
            .coerceAtLeast(1L)
        return when {
            totalMinutes < 60L -> "${totalMinutes}분 뒤"
            totalMinutes % 60L == 0L -> "${totalMinutes / 60L}시간 뒤"
            else -> "${totalMinutes / 60L}시간 ${totalMinutes % 60L}분 뒤"
        }
    }

    fun hourProgressFraction(now: ZonedDateTime): Float =
        ((now.minute * 60 + now.second).toFloat() / 3600f).coerceIn(0f, 1f)

    fun formatRepeatInterval(intervalMs: Int): String {
        val safe = SettingsCodec.sanitizeRepeatIntervalMs(intervalMs)
        return if (safe == 0) {
            "바로 이어서 (0.0초)"
        } else {
            "0.${safe / 100}초"
        }
    }

    fun formatRepeatSummary(repeatCount: Int, intervalMs: Int): String {
        val count = SettingsCodec.sanitizeRepeatCount(repeatCount)
        val safe = SettingsCodec.sanitizeRepeatIntervalMs(intervalMs)
        return when {
            count <= 1 -> "1회 울림"
            safe == 0 -> "${count}회 · 바로 이어서"
            else -> "${count}회 · 0.${safe / 100}초 간격"
        }
    }

    private fun formatPeriodAndHour12(hour24: Int): Pair<String, Int> {
        val period = if (hour24 < 12) "오전" else "오후"
        val hour12 = when (val mod = hour24 % 12) {
            0 -> 12
            else -> mod
        }
        return period to hour12
    }
}
