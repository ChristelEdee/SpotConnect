package com.example.spotconnect.data.remote

import com.example.spotconnect.data.local.DailyActivity

/**
 * Maps [DailyActivity] to and from a `users/{userId}/dailyActivity/{date}` document.
 *
 * The document id is the local day in the same `yyyy-MM-dd` format as [DailyActivity.date], so a day
 * can be read or written without a query. Step data stays on the phone for now; this mapping exists
 * so the daily numbers can join the cloud layer later without changing the local model.
 */
object DailyActivityDocument {
    const val COLLECTION = "dailyActivity"

    fun collectionPath(userId: String): String = "${UserDocument.COLLECTION}/$userId/$COLLECTION"

    fun documentId(activity: DailyActivity): String = activity.date

    fun toDocument(activity: DailyActivity): Map<String, Any?> =
        mapOf(
            "userId" to activity.userId,
            "date" to activity.date,
            "steps" to activity.steps,
            "activeMinutes" to activity.activeMinutes,
            "peopleMet" to activity.peopleMet,
        )

    // Every field has a sensible default, so a day document always maps to an activity.
    fun fromDocument(
        userId: String,
        date: String,
        document: Map<String, Any?>,
    ): DailyActivity =
        DailyActivity(
            userId = userId,
            date = date,
            steps = document.documentInt("steps") ?: 0,
            activeMinutes = document.documentInt("activeMinutes") ?: 0,
            peopleMet = document.documentInt("peopleMet") ?: 0,
        )
}
