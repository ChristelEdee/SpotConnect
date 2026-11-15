package com.example.spotconnect.ui.home

/**
 * The numbers shown on the Home screen.
 *
 * Today's steps come from the step counter (rememberStepCountState). The goal and the people met
 * recently come from the Room cache (rememberHomeSummary), which the sync fills from Firestore.
 * [dummyHomeSummary] is only used by previews.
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
