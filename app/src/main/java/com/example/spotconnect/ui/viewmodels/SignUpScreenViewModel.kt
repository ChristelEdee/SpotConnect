package com.example.spotconnect.ui.viewmodels

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.spotconnect.data.local.ProfileResult
import com.example.spotconnect.data.local.UserRepository
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.userProfileChangeRequest
import kotlinx.coroutines.launch

/**
 * Everything the sign-up form shows.
 *
 * @property email what the user has typed as their email.
 * @property username the handle being claimed, before it is trimmed.
 * @property password what the user has typed as their password.
 * @property error the failure to show under the fields, or null while there is none.
 * @property isSigningUp true while an account is being created.
 */
data class SignUpUiState(
    val email: String = "",
    val username: String = "",
    val password: String = "",
    val error: String? = null,
    val isSigningUp: Boolean = false,
) {
    /** All three fields are filled in and no sign-up is already running. */
    val canSubmit: Boolean
        get() = email.isNotBlank() && username.isNotBlank() && password.isNotBlank() && !isSigningUp
}

/**
 * The state and the work behind the sign-up screen.
 *
 * Creating an account takes three steps — claim the username, create the Firebase user, then write
 * the profile — and all of them happen here so the screen stays a description of the form. The
 * permission request is the one part left to the screen, because it needs an Activity to ask from;
 * [signUp] reports a finished account and the screen decides what comes next.
 *
 * @param auth the Firebase Auth instance the account is created in.
 * @param users the profile store the new user's record is written to.
 */
class SignUpViewModel(
    private val auth: FirebaseAuth,
    private val users: UserRepository,
) : ViewModel() {
    var uiState by mutableStateOf(SignUpUiState())
        private set

    fun setEmail(value: String) {
        uiState = uiState.copy(email = value)
    }

    fun setUsername(value: String) {
        uiState = uiState.copy(username = value)
    }

    fun setPassword(value: String) {
        uiState = uiState.copy(password = value)
    }

    /**
     * Claims the username, creates the account and writes the profile, then calls [onProfileCreated].
     *
     * Every failure is reported in [SignUpUiState.error] with the form left filled in, so the user
     * can correct what was wrong instead of starting over.
     */
    fun signUp(onProfileCreated: () -> Unit) {
        if (!uiState.canSubmit) return
        val email = uiState.email
        val password = uiState.password
        val wantedUsername = uiState.username.trim()
        uiState = uiState.copy(error = null, isSigningUp = true)
        viewModelScope.launch {
            // Check the username before the account exists, so a taken name doesn't leave an
            // account behind without a profile.
            if (users.isUsernameTaken(wantedUsername)) {
                uiState = uiState.copy(isSigningUp = false, error = "That username is already taken.")
                return@launch
            }

            auth
                .createUserWithEmailAndPassword(email, password)
                .addOnCompleteListener { task ->
                    if (!task.isSuccessful) {
                        uiState =
                            uiState.copy(
                                isSigningUp = false,
                                error = task.exception?.message ?: "Sign up failed",
                            )
                        return@addOnCompleteListener
                    }

                    val user = auth.currentUser
                    if (user == null) {
                        uiState = uiState.copy(isSigningUp = false, error = "Sign up failed")
                        return@addOnCompleteListener
                    }

                    val profileUpdates =
                        userProfileChangeRequest {
                            displayName = wantedUsername
                        }
                    user.updateProfile(profileUpdates)

                    viewModelScope.launch {
                        val result = users.createProfile(user.uid, wantedUsername, wantedUsername)
                        uiState = uiState.copy(isSigningUp = false)
                        when (result) {
                            is ProfileResult.Created -> onProfileCreated()

                            ProfileResult.UsernameTaken ->
                                uiState = uiState.copy(error = "That username is already taken.")

                            ProfileResult.UsernameInvalid ->
                                uiState = uiState.copy(error = "Use letters or numbers in your username.")

                            // The account exists, but the username was never claimed. Logging in
                            // again finishes the profile.
                            ProfileResult.Unavailable ->
                                uiState = uiState.copy(error = "Couldn't check that username. Log in again to finish setting up.")
                        }
                    }
                }
        }
    }
}
