package com.example.spotconnect.ui.home

/**
 * The numbers shown on the Home screen.
 *
 * Today's steps come from the step counter (rememberStepCountState). The goal and the people met
 * recently come from HomeViewModel's Room observations, which the sync fills from Firestore.
 * [dummyHomeSummary] is only used by previews.
 */
data class HomeSummary(
    val stepGoal: Int,
    val spotsCrossedRecently: Int,
    val displayName: String? = null,
)

/** Sample summary matching the Home mock-up, used only by previews. */
val dummyHomeSummary =
    HomeSummary(
        stepGoal = 10000,
        spotsCrossedRecently = 5,
        displayName = "Jane Doe",
    )