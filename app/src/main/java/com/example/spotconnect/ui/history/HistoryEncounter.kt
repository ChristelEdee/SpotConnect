package com.example.spotconnect.ui.history

/**
 * One row of the History screen: who the user met, when, and whether they are friends already.
 *
 * Built from the cached Encounter rows by `rememberHistoryState`. The dummy list below is only used
 * by previews.
 */
data class HistoryEncounter(
    val id: String,
    val displayName: String,
    val dateLabel: String,
    val isFriend: Boolean,
)

/** Dummy encounters, newest first, used until the History screen reads real data. */
val dummyHistoryEncounters =
    listOf(
        HistoryEncounter(id = "1", displayName = "John", dateLabel = "30-09-2026", isFriend = false),
        HistoryEncounter(id = "2", displayName = "Test2", dateLabel = "30-09-2026", isFriend = true),
        HistoryEncounter(id = "3", displayName = "LongTestUser", dateLabel = "30-09-2026", isFriend = false),
        HistoryEncounter(id = "4", displayName = "Name with spaces", dateLabel = "30-09-2026", isFriend = false),
        HistoryEncounter(id = "5", displayName = "John", dateLabel = "29-09-2026", isFriend = false),
        HistoryEncounter(id = "6", displayName = "Test2", dateLabel = "29-09-2026", isFriend = true),
        HistoryEncounter(id = "7", displayName = "LongTestUser", dateLabel = "29-09-2026", isFriend = false),
        HistoryEncounter(id = "8", displayName = "ThirtyCharacterDisplayNameTest", dateLabel = "28-09-2026", isFriend = false),
        HistoryEncounter(id = "9", displayName = "Sam", dateLabel = "28-09-2026", isFriend = true),
    )
