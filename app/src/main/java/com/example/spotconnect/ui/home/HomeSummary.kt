package com.example.spotconnect.ui.home

/**
 * Placeholder model for the numbers shown on the Home screen.
 *
 * This is dummy data for now. Today's steps come from the step counter (rememberStepCountState),
 * the goal will come from the profile settings, and the encounters from the local database once
 * those features exist.
 */
data class HomeSummary(
    val stepGoal: Int,
    val spotsCrossedRecently: Int,
)

/** Dummy summary matching the Home mock-up, used until the Home screen reads real data. */
val dummyHomeSummary =
    HomeSummary(
        stepGoal = 10000,
        spotsCrossedRecently = 5,
    )
