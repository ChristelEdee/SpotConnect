package com.example.spotconnect.data.remote

import com.example.spotconnect.data.local.BluetoothToken

/**
 * Maps [BluetoothToken] to and from a `tokens/{token}` document.
 *
 * The document lives at the top level, not under the user, because discovery starts from a token
 * seen over Bluetooth and has to resolve it to a user in one read. The token is the document id.
 */
object BluetoothTokenDocument {
    const val COLLECTION = "tokens"

    fun documentId(token: BluetoothToken): String = token.token

    fun toDocument(token: BluetoothToken): Map<String, Any?> =
        mapOf(
            "userId" to token.userId,
            "validDate" to token.validDate,
        )

    /** Returns null when the document is missing a field the app can't work without. */
    fun fromDocument(
        token: String,
        document: Map<String, Any?>,
    ): BluetoothToken? {
        val userId = document.documentString("userId") ?: return null
        val validDate = document.documentLong("validDate") ?: return null

        return BluetoothToken(
            token = token,
            userId = userId,
            validDate = validDate,
        )
    }
}
