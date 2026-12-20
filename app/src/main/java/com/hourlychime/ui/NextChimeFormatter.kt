package com.hourlychime.ui

import com.hourlychime.data.SettingsCodec
import java.time.Duration
import java.time.ZonedDateTime

data class HeroDisplay(
    val overline: String,
    val period: String?,
    val primary: String,
    val caption: String,
    val isScheduled: Boolean
) {
    companion object {
        val Loading = HeroDisplay(
            overline = "다음 시보",
            period = null,
            primary = "—",
            caption = "확인 중",
            isScheduled = false
        )
    }
}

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

    /** 문자판 가운데에 보여 줄 내용. 예약된 상태에서만 [HeroDisplay.period]가 채워진다. */
    fun hero(
        isEnabled: Boolean,
        canScheduleExactAlarms: Boolean,
        nextTrigger: ZonedDateTime?,
        now: ZonedDateTime = ZonedDateTime.now()
    ): HeroDisplay {
        if (!isEnabled) {
            return HeroDisplay(
                overline = "정각 알림",
                period = null,
                primary = "꺼짐",
                caption = "켜면 다음 정각부터 울립니다",
                isScheduled = false
            )
        }
        if (!canScheduleExactAlarms) {
            return HeroDisplay(
                overline = "다음 시보",
                period = null,
                primary = "권한 필요",
                caption = "알람 권한을 허용해 주세요",
                isScheduled = false
            )
        }
        if (nextTrigger == null) {
            return HeroDisplay(
                overline = "다음 시보",
                period = null,
                primary = "예약 없음",
                caption = "활동 시간을 확인해 주세요",
                isScheduled = false
            )
        }

        val today = now.toLocalDate()
        val triggerDate = nextTrigger.toLocalDate()
        val overline = when (triggerDate) {
            today -> "다음 시보"
            today.plusDays(1) -> "내일 시보"
            else -> "${triggerDate.monthValue}/${triggerDate.dayOfMonth} 시보"
        }
        val (period, hour12) = formatPeriodAndHour12(nextTrigger.hour)
        return HeroDisplay(
            overline = overline,
            period = period,
            primary = "$hour12:00",
            caption = formatCountdown(
                isEnabled = true,
                canScheduleExactAlarms = true,
                nextTrigger = nextTrigger,
                now = now
            ),
            isScheduled = true
        )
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

    /**
     * 문자판 눈금이 채워지는 정도. 다가오는 정각에 실제로 시보가 울릴 때만 진행하고,
     * 다음 시보가 한 시간보다 멀면(활동 시간 밖 등) 0으로 비워 둔다.
     */
    fun dialProgress(now: ZonedDateTime, nextTrigger: ZonedDateTime?): Float {
        if (nextTrigger == null) return 0f
        val secondsUntil = Duration.between(now, nextTrigger).seconds
        if (secondsUntil <= 0L || secondsUntil > 3600L) return 0f
        return hourProgressFraction(now)
    }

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

    fun formatVibrationIntensity(intensity: Int): String =
        when (SettingsCodec.sanitizeVibrationIntensity(intensity)) {
            1 -> "아주 약하게"
            2 -> "약하게"
            3 -> "보통"
            4 -> "강하게"
            else -> "아주 강하게"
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
