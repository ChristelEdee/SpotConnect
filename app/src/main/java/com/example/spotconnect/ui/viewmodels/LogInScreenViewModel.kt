package com.example.spotconnect.ui.viewmodels

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.spotconnect.data.local.UserRepository
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.launch

/**
 * Everything the sign-in form shows.
 *
 * @property email what the user has typed as their email.
 * @property password what the user has typed as their password.
 * @property error the failure to show under the fields, or null while there is none.
 * @property isLoggingIn true while a sign-in is in flight.
 */
data class LogInUiState(
    val email: String = "",
    val password: String = "",
    val error: String? = null,
    val isLoggingIn: Boolean = false,
) {
    /** Both credentials are present and no sign-in is already running. */
    val canSubmit: Boolean
        get() = email.isNotBlank() && password.isNotBlank() && !isLoggingIn
}

/**
 * The state and the work behind the sign-in screen.
 *
 * The screen itself only draws [uiState] and reports taps, so it can be previewed without Firebase.
 * Typed credentials survive rotation because they live here rather than in the composition; they are
 * deliberately not restored after the process is killed, since that would put a password back on
 * screen without the user asking for it.
 *
 * @param auth the Firebase Auth instance the credentials are checked against.
 * @param users the profile store, used to give accounts that predate profiles one on first sign in.
 */
class LogInViewModel(
    private val auth: FirebaseAuth,
    private val users: UserRepository,
) : ViewModel() {
    var uiState by mutableStateOf(LogInUiState())
        private set

    fun setEmail(value: String) {
        uiState = uiState.copy(email = value)
    }

    fun setPassword(value: String) {
        uiState = uiState.copy(password = value)
    }

    /**
     * Signs in with the typed credentials, then calls [onSignedIn] once the app may navigate on.
     * It reports whether the account still has to see the welcome pages.
     *
     * The callback is only called after the profile has been ensured, so the Home screen never
     * briefly sees an account with no profile. A failure is reported in [LogInUiState.error] and
     * leaves the user on the form.
     */
    fun logIn(onSignedIn: (needsOnboarding: Boolean) -> Unit) {
        if (!uiState.canSubmit) return
        val email = uiState.email
        val password = uiState.password
        uiState = uiState.copy(error = null, isLoggingIn = true)
        auth
            .signInWithEmailAndPassword(email, password)
            .addOnCompleteListener { task ->
                if (task.isSuccessful) {
                    val user = auth.currentUser
                    viewModelScope.launch {
                        // Accounts created before profiles existed get one the first time they log in.
                        val profile = user?.let { users.ensureProfile(it.uid, it.displayName, it.email) }
                        uiState = uiState.copy(isLoggingIn = false)
                        // An unfinished sign-up keeps its flag, so it sees the welcome pages here.
                        onSignedIn(profile?.onboarded == false)
                    }
                } else {
                    uiState = uiState.copy(isLoggingIn = false, error = task.exception?.message ?: "Login failed")
                }
            }
    }
}
