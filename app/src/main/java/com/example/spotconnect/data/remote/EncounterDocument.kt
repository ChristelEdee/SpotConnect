package com.example.spotconnect.data.remote

import com.example.spotconnect.data.local.Encounter

/**
 * Maps [Encounter] to and from a `users/{ownerId}/encounters/{encounterId}` document.
 *
 * Encounters live under the user who recorded them, because each user keeps their own copy of a
 * meeting and can delete only that copy.
 */
object EncounterDocument {
    const val COLLECTION = "encounters"

    fun collectionPath(ownerId: String): String = "${UserDocument.COLLECTION}/$ownerId/$COLLECTION"

    fun documentId(encounter: Encounter): String = encounter.encounterId

    fun documentId(encounterId: String): String = encounterId

    fun toDocument(encounter: Encounter): Map<String, Any?> =
        buildMap {
            put("ownerId", encounter.ownerId)
            put("otherUserId", encounter.otherUserId)
            put("time", encounter.time)
            encounter.areaName?.let { put("areaName", it) }
        }

    /** Returns null when the document is missing a field the app can't work without. */
    fun fromDocument(
        encounterId: String,
        document: Map<String, Any?>,
    ): Encounter? {
        val ownerId = document.documentString("ownerId") ?: return null
        val otherUserId = document.documentString("otherUserId") ?: return null
        val time = document.documentLong("time") ?: return null

        return Encounter(
            encounterId = encounterId,
            ownerId = ownerId,
            otherUserId = otherUserId,
            time = time,
            areaName = document.documentString("areaName"),
        )
    }
}
