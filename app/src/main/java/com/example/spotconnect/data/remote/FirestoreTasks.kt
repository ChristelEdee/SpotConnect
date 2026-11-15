package com.example.spotconnect.data.remote

import com.google.android.gms.tasks.Task
import com.google.firebase.firestore.FieldValue
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * The field every document carries, so two devices can tell which copy of a record is newer.
 *
 * The value is written by the server, not the phone, so a wrong clock can't win a conflict. It is
 * added on the way out by [withServerUpdateTime], which keeps the mappers free of Firestore types.
 */
internal const val UPDATED_AT = "updatedAt"

/** Marks a document as just written, with the server's own clock. */
internal fun Map<String, Any?>.withServerUpdateTime(): Map<String, Any?> = this + (UPDATED_AT to FieldValue.serverTimestamp())

/**
 * Waits for a Firestore write to finish.
 *
 * Firestore returns a `Task`, and the coroutines bridge for it lives in a dependency this project
 * doesn't have, so the two helpers here do the same job in a few lines.
 */
internal suspend fun Task<*>.awaitCompletion() {
    suspendCancellableCoroutine { continuation ->
        addOnCompleteListener { task ->
            val error = task.exception
            if (error == null) {
                continuation.resume(Unit)
            } else {
                continuation.resumeWithException(error)
            }
        }
    }
}

/** Waits for a Firestore read and returns its result. */
internal suspend fun <T> Task<T>.awaitResult(): T =
    suspendCancellableCoroutine { continuation ->
        addOnCompleteListener { task ->
            val error = task.exception
            if (error == null) {
                continuation.resume(task.result)
            } else {
                continuation.resumeWithException(error)
            }
        }
    }
