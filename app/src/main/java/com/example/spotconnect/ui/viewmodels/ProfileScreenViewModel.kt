package com.example.spotconnect.ui.viewmodels

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.spotconnect.data.local.ProfileDataSource
import com.example.spotconnect.data.local.ProfilePhotoException
import com.example.spotconnect.data.local.User
import com.example.spotconnect.data.session.SessionProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

const val DISPLAY_NAME_LIMIT = 50
const val BIO_LIMIT = 300

/** Returns an error for a blank or overly long name, or null when valid. */
fun displayNameError(value: String): String? =
    when {
        value.isBlank() -> "Display name is required."
        value.length > DISPLAY_NAME_LIMIT -> "Use $DISPLAY_NAME_LIMIT characters or fewer."
        else -> null
    }

/** A bio can be empty, but must stay within its length limit. */
fun bioError(value: String): String? = if (value.length > BIO_LIMIT) "Use $BIO_LIMIT characters or fewer." else null

data class ProfileDetails(
    val displayName: String = "",
    val username: String = "",
    val bio: String = "",
    val photoUri: String? = null,
)

/** The cached profile, unsaved edits, and loading/error states. */
data class ProfileUiState(
    val profile: ProfileDetails = ProfileDetails(),
    val friends: List<String> = emptyList(),
    val isVisible: Boolean = true,
    val draft: ProfileDetails? = null,
    val error: String? = null,
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val isUpdatingVisibility: Boolean = false,
    val hasProfile: Boolean = false,
    val notice: String? = null,
)

/** Observes Room for the signed-in user; writes go through the shared offline queue. */
class ProfileViewModel(
    private val source: ProfileDataSource,
    private val session: SessionProvider,
) : ViewModel() {
    var uiState by mutableStateOf(ProfileUiState(isLoading = true))
        private set
    private var writeJob: Job? = null
    private var visibilityJob: Job? = null
    private var refreshJob: Job? = null
    private var friendsJob: Job? = null

    init {
        viewModelScope.launch {
            session.userIdFlow.collectLatest { userId ->
                writeJob?.cancel()
                visibilityJob?.cancel()
                refreshJob?.cancel()
                friendsJob?.cancel()
                uiState = ProfileUiState(isLoading = userId != null)
                if (userId == null) {
                    uiState = uiState.copy(error = "Sign in to view your profile.")
                    return@collectLatest
                }
                friendsJob =
                    viewModelScope.launch {
                        try {
                            source.watchFriendNames(userId).collect { uiState = uiState.copy(friends = it) }
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (_: Exception) {
                            uiState = uiState.copy(notice = "Friends could not be loaded.")
                        }
                    }
                try {
                    source.watchProfile(userId).collect { user ->
                        uiState =
                            uiState.copy(
                                profile = user?.details() ?: ProfileDetails(),
                                isVisible = user?.visible ?: true,
                                hasProfile = user != null,
                                isLoading = false,
                                error = if (user == null) "Your profile is not cached yet. Connect and tap Retry." else null,
                            )
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    uiState = uiState.copy(isLoading = false, error = "Unable to read your profile. Please try again.")
                }
            }
        }
    }

    /** Fetches the cloud copy without overwriting pending local edits. */
    fun retry() {
        val userId = session.currentUserId ?: return
        if (refreshJob?.isActive == true) return
        refreshJob =
            viewModelScope.launch {
                uiState = uiState.copy(isLoading = true, error = null)
                try {
                    source.refresh(userId)
                    uiState = uiState.copy(error = if (uiState.hasProfile) null else "Profile not available yet. Try signing in again.")
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    uiState = uiState.copy(error = "Unable to refresh. Your cached profile is still available.")
                } finally {
                    if (session.currentUserId == userId) uiState = uiState.copy(isLoading = false)
                }
            }
    }

    /** Starts a draft that live cache updates won't overwrite while typing. */
    fun editProfile() {
        if (uiState.hasProfile && !uiState.isSaving) uiState = uiState.copy(draft = uiState.profile, error = null, notice = null)
    }

    fun updateDraft(
        displayName: String,
        bio: String,
    ) {
        if (!uiState.isSaving) uiState = uiState.copy(draft = uiState.draft?.copy(displayName = displayName, bio = bio), error = null)
    }

    /** Discards text and photo edits together, unless a save is already running. */
    fun cancelEdit() {
        if (!uiState.isSaving) uiState = uiState.copy(draft = null, error = null)
    }

    /** Uploads a new picture first, then saves validated fields in Room for synchronization. */
    fun saveProfile() {
        val draft = uiState.draft ?: return
        val userId = session.currentUserId ?: return
        if (uiState.isSaving) return
        val error = displayNameError(draft.displayName) ?: bioError(draft.bio)
        if (error != null) {
            uiState = uiState.copy(error = error)
            return
        }
        uiState = uiState.copy(isSaving = true, error = null)
        writeJob =
            viewModelScope.launch {
                try {
                    var photo = draft.photoUri
                    if (photo != null && !photo.startsWith("https://")) {
                        photo = source.uploadPhoto(userId, photo)
                        // Reuse the uploaded URL if a subsequent local save fails.
                        uiState = uiState.copy(draft = draft.copy(photoUri = photo))
                    }
                    check(session.currentUserId == userId) { "The signed-in account changed." }
                    source.save(userId, draft.displayName.trim(), draft.bio.trim(), photo)
                    uiState =
                        uiState.copy(
                            profile = draft.copy(displayName = draft.displayName.trim(), bio = draft.bio.trim(), photoUri = photo),
                            draft = null,
                            notice = "Saved on this device. Cloud sync will finish when connected.",
                        )
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: ProfilePhotoException) {
                    uiState = uiState.copy(error = error.message)
                } catch (_: Exception) {
                    uiState = uiState.copy(error = "Your profile could not be saved on this device. Please try again.")
                } finally {
                    if (session.currentUserId == userId) uiState = uiState.copy(isSaving = false)
                }
            }
    }

    /** Persists visibility without changing other profile fields. */
    fun setVisibility(visible: Boolean) {
        val userId = session.currentUserId ?: return
        if (!uiState.hasProfile || uiState.isUpdatingVisibility) return
        uiState = uiState.copy(isUpdatingVisibility = true, error = null)
        visibilityJob =
            viewModelScope.launch {
                try {
                    source.setVisibility(userId, visible)
                    uiState = uiState.copy(isVisible = visible)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    uiState = uiState.copy(error = "Visibility could not be saved. Please try again.")
                } finally {
                    if (session.currentUserId == userId) uiState = uiState.copy(isUpdatingVisibility = false)
                }
            }
    }

    /** Keeps the chosen picture in the draft until Save. */
    fun setPhoto(uri: String) {
        if (!uiState.isSaving) uiState = uiState.copy(draft = uiState.draft?.copy(photoUri = uri), error = null)
    }

    fun showNotice(message: String) {
        uiState = uiState.copy(notice = message)
    }
}

private fun User.details() = ProfileDetails(displayName, username, bio.orEmpty(), photoUrl)
