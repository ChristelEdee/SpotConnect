package com.example.spotconnect.ui.viewmodels

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel

const val DISPLAY_NAME_LIMIT = 50
const val BIO_LIMIT = 300

/** Returns an error for a blank or overly long name, or null when valid. */
fun displayNameError(value: String): String? =
    when {
        value.isBlank() -> "Display name is required."
        value.length > DISPLAY_NAME_LIMIT -> "Use $DISPLAY_NAME_LIMIT characters or fewer."
        else -> null
    }

/** Returns an error when the bio exceeds its limit. An empty bio is allowed. */
fun bioError(value: String): String? = if (value.length > BIO_LIMIT) "Use $BIO_LIMIT characters or fewer." else null

/** The user's profile information, currently filled with sample data. */
data class ProfileDetails(
    val displayName: String = "Alex Morgan",
    val username: String = "alexmorgan",
    val bio: String = "Finding new routes and making connections along the way.",
    val photoUri: String? = null,
)

/** Holds the displayed profile and an optional draft while editing. */
data class ProfileUiState(
    val profile: ProfileDetails = ProfileDetails(),
    val friends: List<String> = listOf("Jamie", "Taylor", "Jordan", "Sam", "Casey", "Riley"),
    val isVisible: Boolean = true,
    val draft: ProfileDetails? = null,
    val error: String? = null,
    val isLoading: Boolean = false,
    val notice: String? = null,
)

/** Layout prototype: changes are kept in memory until the data layer is connected. */
class ProfileViewModel : ViewModel() {
    var uiState by mutableStateOf(ProfileUiState())
        private set

    /** Starts editing a copy so the displayed profile stays unchanged until Save. */
    fun editProfile() {
        uiState = uiState.copy(draft = uiState.profile, error = null)
    }

    /** Updates the draft's text fields while preserving its username and photo. */
    fun updateDraft(
        displayName: String,
        bio: String,
    ) {
        uiState =
            uiState.copy(
                draft = uiState.draft?.copy(displayName = displayName, bio = bio),
                error = null,
            )
    }

    /** Discards all unsaved text and photo changes and closes the editor. */
    fun cancelEdit() {
        uiState = uiState.copy(draft = null, error = null)
    }

    /** Checks field limits, then saves the draft in memory and closes the editor. */
    fun saveProfile() {
        val draft = uiState.draft ?: return
        val name = draft.displayName.trim()
        val error = displayNameError(draft.displayName) ?: bioError(draft.bio)
        uiState =
            if (error != null) {
                uiState.copy(error = error)
            } else {
                uiState.copy(
                    profile = draft.copy(displayName = name, bio = draft.bio.trim()),
                    draft = null,
                    error = null,
                    notice = "Profile updated for this preview session.",
                )
            }
    }

    /** Updates the visibility switch locally; no server setting is changed yet. */
    fun setVisibility(visible: Boolean) {
        uiState = uiState.copy(isVisible = visible)
    }

    /** Stores the chosen picture in the draft so Cancel can still discard it. */
    fun setPhoto(uri: String) {
        uiState = uiState.copy(draft = uiState.draft?.copy(photoUri = uri))
    }

    /** Stores a message for the UI to display. */
    fun showNotice(message: String) {
        uiState = uiState.copy(notice = message)
    }
}

