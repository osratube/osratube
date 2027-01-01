package com.osratube.core.util

import kotlin.test.Test
import kotlin.test.assertEquals

class PlaybackResumeTest {
    @Test
    fun positions_at_or_before_five_seconds_restart_from_zero() {
        assertEquals(0L, resolveResumePositionMs(0L, 120_000L))
        assertEquals(0L, resolveResumePositionMs(5_000L, 120_000L))
    }

    @Test
    fun mid_video_position_resumes() {
        assertEquals(60_000L, resolveResumePositionMs(60_000L, 120_000L))
    }

    @Test
    fun remaining_fifteen_seconds_or_less_restarts_from_zero() {
        assertEquals(0L, resolveResumePositionMs(105_000L, 120_000L))
        assertEquals(0L, resolveResumePositionMs(119_000L, 120_000L))
    }

    @Test
    fun last_five_percent_restarts_from_zero() {
        assertEquals(0L, resolveResumePositionMs(95_000L, 100_000L))
        assertEquals(0L, resolveResumePositionMs(99_000L, 100_000L))
    }

    @Test
    fun unknown_duration_keeps_legacy_resume_behavior() {
        assertEquals(0L, resolveResumePositionMs(5_000L, 0L))
        assertEquals(60_000L, resolveResumePositionMs(60_000L, 0L))
    }

    @Test
    fun position_past_duration_restarts_from_zero() {
        assertEquals(0L, resolveResumePositionMs(150_000L, 120_000L))
    }
}
