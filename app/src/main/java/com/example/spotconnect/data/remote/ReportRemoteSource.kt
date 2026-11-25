package com.example.spotconnect.data.remote

import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.withTimeoutOrNull

/** What happened to a report once it was handed to Firestore. */
enum class ReportResult {
    /** The server accepted it. */
    SENT,

    /** No answer yet, usually because the phone is offline; Firestore sends it when it can. */
    QUEUED,
}

/**
 * Writes `reports/{reportId}` documents.
 *
 * Reports have no Room table: the app never shows them, so there is nothing to cache. Firestore
 * keeps a write made offline in its own local queue and sends it once the phone is back online,
 * so a report is never lost by waiting; [report] only waits a few seconds to tell the user which of
 * the two happened.
 */
class ReportRemoteSource(
    private val firestore: FirebaseFirestore,
) {
    /**
     * Files [report]. Throws if Firestore refuses it, which the rules only do for a malformed or
     * forged report.
     */
    suspend fun report(report: Report): ReportResult {
        val write =
            firestore
                .collection(ReportDocument.COLLECTION)
                .document()
                .set(ReportDocument.toDocument(report).withServerUpdateTime())
        return if (withTimeoutOrNull(SERVER_WAIT_MILLIS) { write.awaitCompletion() } == null) {
            ReportResult.QUEUED
        } else {
            ReportResult.SENT
        }
    }

    private companion object {
        const val SERVER_WAIT_MILLIS = 5_000L
    }
}
