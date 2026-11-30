package com.example.spotconnect.data.remote

import com.example.spotconnect.data.local.SharedDailyActivity
import java.text.SimpleDateFormat
import java.util.Locale

/** Maps the deliberately small users/{uid}/socialActivity/{yyyy-MM-dd} summary. */
object SharedDailyActivityDocument {
    const val COLLECTION = "socialActivity"

    fun toDocument(activity: SharedDailyActivity): Map<String, Any?> {
        require(validDate(activity.date)) { "Invalid summary date." }
        require(activity.steps >= 0 && activity.stepGoal > 0) { "Invalid daily steps or goal." }
        return mapOf("date" to activity.date, "steps" to activity.steps, "stepGoal" to activity.stepGoal)
    }

    /** Invalid summaries are ignored rather than appearing as a fabricated zero-step day. */
    fun fromDocument(
        userId: String,
        date: String,
        document: Map<String, Any?>,
    ): SharedDailyActivity? {
        if (!validDate(date) || document["date"] != date) return null

        fun wholeInt(field: String): Int? {
            val number = document[field] as? Number ?: return null
            val value = number.toDouble()
            if (!value.isFinite() || value < 0 || value > Int.MAX_VALUE || value % 1.0 != 0.0) return null
            return number.toInt()
        }
        val steps = wholeInt("steps") ?: return null
        val goal = wholeInt("stepGoal")?.takeIf { it > 0 } ?: return null
        return SharedDailyActivity(userId, date, steps, goal)
    }

    private fun validDate(date: String): Boolean =
        date.matches(Regex("[0-9]{4}-[0-9]{2}-[0-9]{2}")) &&
            runCatching {
                SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }.parse(date) != null
            }.getOrDefault(false)
}
