package com.osratube.core.navigation

import kotlin.test.Test
import kotlin.test.assertEquals

class StartupProfileSelectionTest {
    @Test
    fun null_count_is_loading() {
        assertEquals(
            StartupProfileSelectionDecision.LOADING,
            decideStartupProfileSelection(profileCount = null, autoSelectConsumed = false)
        )
        assertEquals(
            StartupProfileSelectionDecision.LOADING,
            decideStartupProfileSelection(profileCount = null, autoSelectConsumed = true)
        )
    }

    @Test
    fun single_profile_auto_selects_only_once() {
        assertEquals(
            StartupProfileSelectionDecision.AUTO_SELECT,
            decideStartupProfileSelection(profileCount = 1, autoSelectConsumed = false)
        )
        assertEquals(
            StartupProfileSelectionDecision.SHOW_PICKER,
            decideStartupProfileSelection(profileCount = 1, autoSelectConsumed = true)
        )
    }

    @Test
    fun zero_or_multiple_profiles_show_picker() {
        assertEquals(
            StartupProfileSelectionDecision.SHOW_PICKER,
            decideStartupProfileSelection(profileCount = 0, autoSelectConsumed = false)
        )
        assertEquals(
            StartupProfileSelectionDecision.SHOW_PICKER,
            decideStartupProfileSelection(profileCount = 2, autoSelectConsumed = false)
        )
    }
}
