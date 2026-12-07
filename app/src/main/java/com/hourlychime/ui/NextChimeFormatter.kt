package com.hourlychime.ui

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

        val hour24 = nextTrigger.hour
        val period = if (hour24 < 12) "오전" else "오후"
        val hour12 = when (val mod = hour24 % 12) {
            0 -> 12
            else -> mod
        }
        return "다음 시보: $dayLabel $period $hour12:00"
    }
}
