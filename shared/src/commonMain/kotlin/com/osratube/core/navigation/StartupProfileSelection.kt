package com.osratube.core.navigation

enum class StartupProfileSelectionDecision {
    LOADING,
    AUTO_SELECT,
    SHOW_PICKER,
}

/**
 * Decides whether startup should wait for profiles, auto-select the single child profile once,
 * or show the profile picker.
 */
fun decideStartupProfileSelection(
    profileCount: Int?,
    autoSelectConsumed: Boolean,
): StartupProfileSelectionDecision = when {
    profileCount == null -> StartupProfileSelectionDecision.LOADING
    !autoSelectConsumed && profileCount == 1 -> StartupProfileSelectionDecision.AUTO_SELECT
    else -> StartupProfileSelectionDecision.SHOW_PICKER
}
