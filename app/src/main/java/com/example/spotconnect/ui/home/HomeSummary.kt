package com.example.spotconnect.ui.home

/**
 * Placeholder model for the numbers shown on the Home screen.
 *
 * This is dummy data for the skeleton only. The steps will come from the step counter and
 * the encounters from the local database once those features exist.
 */
data class HomeSummary(
    val steps: Int,
    val stepGoal: Int,
    val spotsCrossedRecently: Int,
)

/** Dummy summary matching the Home mock-up, used until the Home screen reads real data. */
val dummyHomeSummary =
    HomeSummary(
        steps = 8150,
        stepGoal = 10000,
        spotsCrossedRecently = 5,
    )
