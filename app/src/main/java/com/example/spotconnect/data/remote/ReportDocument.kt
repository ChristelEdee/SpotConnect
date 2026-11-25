package com.example.spotconnect.data.remote

/** Why a user reported someone. Stored as the enum name, the same way a friendship's status is. */
enum class ReportReason {
    SPAM,
    HARASSMENT,
    INAPPROPRIATE_PROFILE,
    OTHER,
}

/**
 * One report: who reported whom, why and when.
 *
 * A report is only ever written by the phone. Nobody reads it back in the app; the team reviews
 * reports in the Firebase console, which is why the rules let a user create one and nothing else.
 */
data class Report(
    val reporterId: String,
    val reportedId: String,
    val reason: ReportReason,
    val createdAt: Long,
)

/**
 * Maps [Report] to and from a `reports/{reportId}` document.
 *
 * The id is made by Firestore, so the same person can be reported again later, and one report can't
 * overwrite another.
 */
object ReportDocument {
    const val COLLECTION = "reports"

    fun toDocument(report: Report): Map<String, Any?> =
        mapOf(
            "reporterId" to report.reporterId,
            "reportedId" to report.reportedId,
            "reason" to report.reason.name,
            "createdAt" to report.createdAt,
        )

    /** Returns null when the document is missing a field or names a reason the app doesn't know. */
    fun fromDocument(document: Map<String, Any?>): Report? {
        val reporterId = document.documentString("reporterId") ?: return null
        val reportedId = document.documentString("reportedId") ?: return null
        val reason =
            document.documentString("reason")?.let { name ->
                ReportReason.entries.firstOrNull { it.name == name }
            } ?: return null
        val createdAt = document.documentLong("createdAt") ?: return null

        return Report(
            reporterId = reporterId,
            reportedId = reportedId,
            reason = reason,
            createdAt = createdAt,
        )
    }
}
