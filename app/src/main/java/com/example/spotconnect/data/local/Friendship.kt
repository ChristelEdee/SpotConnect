package com.example.spotconnect.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class FriendshipStatus { PENDING, ACCEPTED, DECLINED }

@Entity(
    tableName = "friendship",
)
data class Friendship(
    @PrimaryKey
    val requesterId: String,
    val receiverId: String,
    val status: FriendshipStatus = FriendshipStatus.PENDING,
    val createdAt: Long,
)
