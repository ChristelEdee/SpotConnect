package com.example.spotconnect.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class FriendshipStatus { PENDING, ACCEPTED, DECLINED }

@Entity(
    tableName = "friendship",
    primaryKeys = ["requesterId", "receiverId"],
)
data class Friendship(
    val requesterId: String,
    val receiverId: String,
    val status: FriendshipStatus = FriendshipStatus.PENDING,
    val createdAt: Long,
)
