package com.hourlychime.alarm

import android.app.NotificationManager
import android.media.AudioManager
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChimeTriggerPolicyTest {

    @Test
    fun withinGraceWindowAllowsOnTimeSlightEarlyAndUpToTwoMinutesLate() {
        val expected = 1_765_100_000_000L
        assertTrue(ChimeTriggerPolicy.isWithinGraceWindow(expected - 5_000L, expected))
        assertTrue(ChimeTriggerPolicy.isWithinGraceWindow(expected, expected))
        assertTrue(ChimeTriggerPolicy.isWithinGraceWindow(expected + 120_000L, expected))
        assertFalse(ChimeTriggerPolicy.isWithinGraceWindow(expected + 120_001L, expected))
        assertTrue(ChimeTriggerPolicy.isWithinGraceWindow(expected, expectedTriggerMillis = -1L))
    }

    @Test
    fun requiresForegroundServiceOnlyOnApi37AndAbove() {
        assertFalse(ChimeTriggerPolicy.requiresForegroundServiceForSound(35))
        assertFalse(ChimeTriggerPolicy.requiresForegroundServiceForSound(36))
        assertTrue(ChimeTriggerPolicy.requiresForegroundServiceForSound(37))
        assertTrue(ChimeTriggerPolicy.requiresForegroundServiceForSound(38))
    }

    @Test
    fun dndDetectionMatchesPriorityNoneAlarmsOnly() {
        assertFalse(ChimeTriggerPolicy.isDndActive(NotificationManager.INTERRUPTION_FILTER_ALL))
        assertFalse(ChimeTriggerPolicy.isDndActive(NotificationManager.INTERRUPTION_FILTER_UNKNOWN))
        assertTrue(ChimeTriggerPolicy.isDndActive(NotificationManager.INTERRUPTION_FILTER_PRIORITY))
        assertTrue(ChimeTriggerPolicy.isDndActive(NotificationManager.INTERRUPTION_FILTER_NONE))
        assertTrue(ChimeTriggerPolicy.isDndActive(NotificationManager.INTERRUPTION_FILTER_ALARMS))
    }

    @Test
    fun inCallDetectionMatchesInCallCommunicationAndRingtone() {
        assertFalse(ChimeTriggerPolicy.isInCall(AudioManager.MODE_NORMAL))
        assertTrue(ChimeTriggerPolicy.isInCall(AudioManager.MODE_IN_CALL))
        assertTrue(ChimeTriggerPolicy.isInCall(AudioManager.MODE_IN_COMMUNICATION))
        assertTrue(ChimeTriggerPolicy.isInCall(AudioManager.MODE_RINGTONE))
    }

    @Test
    fun stopForegroundGuardAllowsOnlyLatestStartId() {
        assertFalse(ChimeTriggerPolicy.shouldStopForegroundForStartId(completedStartId = 1, latestStartId = 2))
        assertTrue(ChimeTriggerPolicy.shouldStopForegroundForStartId(completedStartId = 2, latestStartId = 2))
    }
}
