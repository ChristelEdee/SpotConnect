package com.example.spotconnect.ui.viewmodels

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.spotconnect.data.local.ProfileDataSource
import com.example.spotconnect.data.local.User
import com.example.spotconnect.data.local.isValidDailyStepGoal
import com.example.spotconnect.data.local.profilePhotoUrlError
import com.example.spotconnect.data.session.SessionProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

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

/** Accepts whole step counts within the supported range and 500-step increments. */
fun dailyStepGoalError(value: String): String? {
    val goal = value.toIntOrNull()
    return if (goal != null && value.all { it in '0'..'9' } && isValidDailyStepGoal(goal)) {
        null
    } else {
        "Choose 1,000–50,000 steps in increments of 500."
    }
}

data class ProfileDetails(
    val displayName: String = "",
    val username: String = "",
    val bio: String = "",
    val photoUrl: String? = null,
    val dailyStepGoal: Int = User.DEFAULT_DAILY_STEP_GOAL,
)

/** The cached profile, unsaved edits, and loading/error states. */
data class ProfileUiState(
    val profile: ProfileDetails = ProfileDetails(),
    val friends: List<String> = emptyList(),
    val isVisible: Boolean = true,
    val draft: ProfileDetails? = null,
    val goalInput: String = "",
    val todaySteps: Int? = null,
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
    private val dates: () -> Flow<String> = ::profileDates,
) : ViewModel() {
    var uiState by mutableStateOf(ProfileUiState(isLoading = true))
        private set
    private var writeJob: Job? = null
    private var visibilityJob: Job? = null
    private var refreshJob: Job? = null
    private var friendsJob: Job? = null
    private var stepsJob: Job? = null

    init {
        viewModelScope.launch {
            session.userIdFlow.collectLatest { userId ->
                writeJob?.cancel()
                visibilityJob?.cancel()
                refreshJob?.cancel()
                friendsJob?.cancel()
                stepsJob?.cancel()
                uiState = ProfileUiState(isLoading = userId != null)
                if (userId == null) {
                    uiState = uiState.copy(error = "Sign in to view your profile.")
                    return@collectLatest
                }
                stepsJob =
                    viewModelScope.launch {
                        try {
                            dates().distinctUntilChanged().collectLatest { date ->
                                uiState = uiState.copy(todaySteps = null)
                                source.watchDailySteps(userId, date).collect { steps ->
                                    uiState = uiState.copy(todaySteps = steps)
                                }
                            }
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (_: Exception) {
                            uiState = uiState.copy(todaySteps = null, notice = "Today's progress could not be loaded.")
                        }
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
        if (uiState.hasProfile && !uiState.isSaving) {
            uiState =
                uiState.copy(
                    draft = uiState.profile,
                    goalInput = uiState.profile.dailyStepGoal.toString(),
                    error = null,
                    notice = null,
                )
        }
    }

    /** Keeps raw numeric input so empty or invalid values can show an inline error. */
    fun setDailyStepGoal(value: String) {
        if (uiState.draft != null && !uiState.isSaving) {
            uiState = uiState.copy(goalInput = value, error = null)
        }
    }

    fun updateDraft(
        displayName: String,
        bio: String,
    ) {
        if (!uiState.isSaving) uiState = uiState.copy(draft = uiState.draft?.copy(displayName = displayName, bio = bio), error = null)
    }

    /** Discards profile and goal edits together, unless a save is already running. */
    fun cancelEdit() {
        if (!uiState.isSaving) uiState = uiState.copy(draft = null, error = null)
    }

    /** Saves validated text, image URL and daily goal in Room for synchronization. */
    fun saveProfile() {
        val draft = uiState.draft ?: return
        val userId = session.currentUserId ?: return
        if (uiState.isSaving) return
        val error =
            displayNameError(draft.displayName) ?: bioError(draft.bio)
                ?: profilePhotoUrlError(draft.photoUrl.orEmpty()) ?: dailyStepGoalError(uiState.goalInput)
        if (error != null) {
            uiState = uiState.copy(error = error)
            return
        }
        val goal = uiState.goalInput.toInt()
        uiState = uiState.copy(isSaving = true, error = null)
        writeJob =
            viewModelScope.launch {
                try {
                    val photo = draft.photoUrl?.trim()?.ifBlank { null }
                    check(session.currentUserId == userId) { "The signed-in account changed." }
                    source.save(userId, draft.displayName.trim(), draft.bio.trim(), photo, goal)
                    uiState =
                        uiState.copy(
                            profile =
                                draft.copy(
                                    displayName = draft.displayName.trim(),
                                    bio = draft.bio.trim(),
                                    photoUrl = photo,
                                    dailyStepGoal = goal,
                                ),
                            draft = null,
                            notice = "Saved on this device. Cloud sync will finish when connected.",
                        )
                } catch (cancelled: CancellationException) {
                    throw cancelled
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
    fun setPhoto(url: String) {
        if (!uiState.isSaving) uiState = uiState.copy(draft = uiState.draft?.copy(photoUrl = url), error = null)
    }

    fun showNotice(message: String) {
        uiState = uiState.copy(notice = message)
    }

    /** Consumes a displayed message without clearing a newer notification. */
    fun clearNotice(message: String) {
        if (uiState.notice == message) uiState = uiState.copy(notice = null)
    }
}

private fun User.details() = ProfileDetails(displayName, username, bio.orEmpty(), photoUrl, dailyStepGoal)

/** Rechecks the local date so an open profile switches to the new day's progress. */
private fun profileDates(): Flow<String> =
    flow {
        while (true) {
            emit(SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()))
            delay(60_000)
        }
    }
