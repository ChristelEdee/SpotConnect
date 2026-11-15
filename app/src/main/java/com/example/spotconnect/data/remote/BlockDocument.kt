package com.example.spotconnect.data.remote

import com.example.spotconnect.data.local.Block

/**
 * Maps [Block] to and from a `blocks/{blockerId}_{blockedId}` document.
 *
 * A block involves two users, so it is stored in a shared collection rather than under either one.
 * The direction matters: [Block.blockerId] is the user who blocked, so the document id is not
 * symmetric between the same two users.
 */
object BlockDocument {
    const val COLLECTION = "blocks"

    fun documentId(
        blockerId: String,
        blockedId: String,
    ): String = "${blockerId}_$blockedId"

    fun documentId(block: Block): String = documentId(block.blockerId, block.blockedId)

    fun toDocument(block: Block): Map<String, Any?> =
        mapOf(
            "blockerId" to block.blockerId,
            "blockedId" to block.blockedId,
            "createdAt" to block.createdAt,
        )

    /** Returns null when the document is missing a field the app can't work without. */
    fun fromDocument(document: Map<String, Any?>): Block? {
        val blockerId = document.documentString("blockerId") ?: return null
        val blockedId = document.documentString("blockedId") ?: return null
        val createdAt = document.documentLong("createdAt") ?: return null

        return Block(
            blockerId = blockerId,
            blockedId = blockedId,
            createdAt = createdAt,
        )
    }
}
