package com.example.spotconnect.data.remote

import com.example.spotconnect.data.local.User

/**
 * Maps [User] to and from the `users/{userId}` document.
 *
 * The document id is the user's Firebase uid, so it is also [User.userId]. The id comes from the
 * path, never from the document body, so a damaged document can't claim to belong to someone else.
 */
object UserDocument {
    const val COLLECTION = "users"

    fun documentId(userId: String): String = userId

    fun toDocument(user: User): Map<String, Any?> =
        buildMap {
            put("username", user.username)
            put("displayName", user.displayName)
            put("visible", user.visible)
            put("dailyStepGoal", user.dailyStepGoal)
            put("onboarded", user.onboarded)
            // Optional fields are left out rather than written as null, so "not set" and "empty"
            // stay distinguishable.
            user.age?.let { put("age", it) }
            user.photoUrl?.let { put("photoUrl", it) }
            user.bio?.let { put("bio", it) }
        }

    /** Returns null when the document is missing a field the app can't work without. */
    fun fromDocument(
        userId: String,
        document: Map<String, Any?>,
    ): User? {
        val username = document.documentString("username") ?: return null
        val displayName = document.documentString("displayName") ?: return null

        return User(
            userId = userId,
            username = username,
            displayName = displayName,
            age = document.documentInt("age"),
            photoUrl = document.documentString("photoUrl"),
            bio = document.documentString("bio"),
            visible = document.documentBoolean("visible") ?: true,
            dailyStepGoal = document.documentInt("dailyStepGoal") ?: User.DEFAULT_DAILY_STEP_GOAL,
            // A profile written before onboarding existed belongs to an account that predates it.
            onboarded = document.documentBoolean("onboarded") ?: true,
        )
    }
}
