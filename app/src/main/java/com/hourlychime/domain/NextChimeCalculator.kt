package com.hourlychime.domain

import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit

object NextChimeCalculator {

    private const val MAX_SEARCH_HOURS = 48

    fun nextChimeTime(
        now: ZonedDateTime,
        activeHours: ActiveHours,
        isEnabled: Boolean,
        lastExpectedTrigger: ZonedDateTime? = null
    ): ZonedDateTime? {
        if (!isEnabled) return null

        val anchor = if (lastExpectedTrigger != null && lastExpectedTrigger.isAfter(now)) {
            lastExpectedTrigger
        } else {
            now
        }
        val minAllowed = if (lastExpectedTrigger != null) {
            anchor.plusSeconds(1)
        } else {
            anchor.plusNanos(1)
        }
        val truncated = minAllowed.truncatedTo(ChronoUnit.HOURS)
        var candidate = if (truncated.isBefore(minAllowed)) truncated.plusHours(1) else truncated

        repeat(MAX_SEARCH_HOURS) {
            if (activeHours.containsHour(candidate.hour)) {
                return candidate
            }
            candidate = candidate.plusHours(1)
        }
        return null
    }
}
