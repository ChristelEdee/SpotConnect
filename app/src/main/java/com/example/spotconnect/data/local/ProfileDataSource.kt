package com.example.spotconnect.data.local

import android.net.Uri
import com.example.spotconnect.SpotConnectApp
import com.example.spotconnect.data.remote.awaitResult
import com.google.firebase.storage.FirebaseStorage
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import java.util.UUID

/** Data operations needed by the profile screen, separate from its layout. */
interface ProfileDataSource {
    fun watchProfile(userId: String): Flow<User?>
    fun watchFriendNames(userId: String): Flow<List<String>>
    suspend fun save(userId: String, name: String, bio: String, photoUrl: String?)
    suspend fun setVisibility(userId: String, visible: Boolean)
    suspend fun uploadPhoto(userId: String, uri: String): String
}

class RoomProfileDataSource(private val app: SpotConnectApp) : ProfileDataSource {
    override fun watchProfile(userId: String) = app.users.watchProfile(userId)

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun watchFriendNames(userId: String): Flow<List<String>> =
        app.friendships.watchFriends(userId).flatMapLatest { friendships ->
            val ids = friendships.map { if (it.requesterId == userId) it.receiverId else it.requesterId }.distinct()
            app.users.watchUsers(ids).map { profiles ->
                val names = profiles.associateBy { it.userId }
                ids.map { names[it]?.displayName?.ifBlank { "SpotConnect user" } ?: "SpotConnect user" }
            }
        }

    override suspend fun save(userId: String, name: String, bio: String, photoUrl: String?) =
        app.users.updateProfile(userId, name, bio, photoUrl)

    override suspend fun setVisibility(userId: String, visible: Boolean) = app.users.setVisibility(userId, visible)

    /** Uploads a new object first so a failed replacement keeps the existing picture working. */
    override suspend fun uploadPhoto(userId: String, uri: String): String {
        val photo = FirebaseStorage.getInstance().reference.child("profilePictures/$userId/${UUID.randomUUID()}")
        photo.putFile(Uri.parse(uri)).awaitResult()
        return photo.downloadUrl.awaitResult().toString()
    }
}
