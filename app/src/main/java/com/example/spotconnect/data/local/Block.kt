package com.example.spotconnect.data.local

import androidx.room.Entity
import androidx.room.Index

/**
 * One user blocking another.
 *
 * Matches the Block entity in the data model, and the `blocks` Firestore document once the cloud
 * layer exists.
 *
 * A block is not symmetric in the table: [blockerId] is the user who blocked and [blockedId] is the
 * user who was blocked. It hides both users from each other, so the queries check both directions.
 *
 * @property createdAt when the block was made, as a UTC timestamp in milliseconds.
 */
@Entity(
    tableName = "block",
    // A user can only block another user once.
    primaryKeys = ["blockerId", "blockedId"],
    // The primary key already covers lookups by blocker, so the reverse direction needs its own index.
    indices = [Index(value = ["blockedId"])],
)
data class Block(
    val blockerId: String,
    val blockedId: String,
    val createdAt: Long,
)
