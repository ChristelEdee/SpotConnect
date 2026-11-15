package com.example.spotconnect.data.local

import android.net.Uri
import com.example.spotconnect.SpotConnectApp
import com.example.spotconnect.data.remote.awaitResult
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.StorageException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeout
import java.util.UUID
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** A photo failure with a message that can be shown directly in the editor. */
class ProfilePhotoException(
    message: String,
    cause: Throwable? = null,
) : Exception(message, cause)

/** Explains Storage failures without assuming every failed upload is a connection issue. */
internal fun photoUploadError(code: Int): String =
    when (code) {
        StorageException.ERROR_NOT_AUTHORIZED -> "Photo upload was denied. Check the Firebase Storage rules for profilePictures."
        StorageException.ERROR_NOT_AUTHENTICATED -> "Your sign-in expired. Sign in again before changing your picture."
        StorageException.ERROR_BUCKET_NOT_FOUND, StorageException.ERROR_PROJECT_NOT_FOUND ->
            "Photo storage is not configured. Check that Firebase Storage is enabled for this project."
        StorageException.ERROR_OBJECT_NOT_FOUND -> "Photo storage could not find the upload. Check the configured Storage bucket."
        StorageException.ERROR_QUOTA_EXCEEDED -> "Photo storage has reached its quota. Check the Firebase project's storage and billing."
        StorageException.ERROR_RETRY_LIMIT_EXCEEDED -> "The picture could not upload. Check your connection and try again."
        else -> "Photo upload failed (Storage error $code). Please try again."
    }

/** Data operations needed by the profile screen, separate from its layout. */
interface ProfileDataSource {
    fun watchProfile(userId: String): Flow<User?>

    fun watchFriendNames(userId: String): Flow<List<String>>

    suspend fun save(
        userId: String,
        name: String,
        bio: String,
        photoUrl: String?,
    )

    suspend fun setVisibility(
        userId: String,
        visible: Boolean,
    )

    suspend fun uploadPhoto(
        userId: String,
        uri: String,
    ): String

    suspend fun refresh(userId: String)
}

class RoomProfileDataSource(
    private val app: SpotConnectApp,
) : ProfileDataSource {
    override suspend fun refresh(userId: String) {
        app.remoteUsers.getUser(userId)?.let { app.cache.cacheProfile(it) }
    }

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

    override suspend fun save(
        userId: String,
        name: String,
        bio: String,
        photoUrl: String?,
    ) = app.users.updateProfile(userId, name, bio, photoUrl)

    override suspend fun setVisibility(
        userId: String,
        visible: Boolean,
    ) = app.users.setVisibility(userId, visible)

    /** Uploads a new object first so a failed replacement keeps the existing picture working. */
    override suspend fun uploadPhoto(
        userId: String,
        uri: String,
    ): String {
        try {
            return uploadSelectedPhoto(userId, uri)
        } catch (error: TimeoutCancellationException) {
            throw ProfilePhotoException("Photo upload timed out. Check your connection and Firebase Storage setup, then retry.", error)
        } catch (error: CancellationException) {
            throw error
        } catch (error: StorageException) {
            android.util.Log.w("ProfilePhoto", "Storage upload failed: ${error.errorCode}, HTTP ${error.httpResultCode}", error)
            throw ProfilePhotoException(photoUploadError(error.errorCode), error)
        } catch (error: IllegalArgumentException) {
            throw ProfilePhotoException(error.message ?: "Choose a valid image smaller than 5 MB.", error)
        } catch (error: SecurityException) {
            throw ProfilePhotoException("This picture can no longer be opened. Choose it again with Change photo.", error)
        } catch (error: java.io.IOException) {
            throw ProfilePhotoException("This picture could not be read. Choose another picture and try again.", error)
        }
    }

    private suspend fun uploadSelectedPhoto(
        userId: String,
        uri: String,
    ): String {
        val selected = Uri.parse(uri)
        val type = app.contentResolver.getType(selected)
        require(type?.startsWith("image/") == true) { "Choose an image file." }
        app.contentResolver.openAssetFileDescriptor(selected, "r")?.use {
            require(it.length <= 5 * 1024 * 1024) { "Choose a picture smaller than 5 MB." }
        }
        val photo = FirebaseStorage.getInstance().reference.child("profilePictures/$userId/${UUID.randomUUID()}")
        val metadata =
            com.google.firebase.storage.StorageMetadata
                .Builder()
                .setContentType(type)
                .build()
        withTimeout(60_000) {
            suspendCancellableCoroutine<Unit> { continuation ->
                val task = photo.putFile(selected, metadata)
                task.addOnSuccessListener { continuation.resume(Unit) }
                task.addOnFailureListener { continuation.resumeWithException(it) }
                task.addOnCanceledListener { continuation.cancel() }
                continuation.invokeOnCancellation { task.cancel() }
            }
        }
        return photo.downloadUrl.awaitResult().toString()
    }
}
