package com.example.spotconnect.ui.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.spotconnect.data.local.UserRepository
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.launch

/**
 * The one action behind the welcome pages: finishing them.
 *
 * The screen owns the pager and the copy; this owns the account flag. Marking the flag does not
 * wait for Firestore: [UserRepository.markOnboarded] writes Room first and queues the cloud copy,
 * so a user who finishes offline still never sees the pages again on this phone.
 *
 * @param auth the Firebase Auth instance whose signed-in uid is marked.
 * @param users the profile store holding the onboarding flag.
 */
class OnboardingViewModel(
    private val auth: FirebaseAuth,
    private val users: UserRepository,
) : ViewModel() {
    /**
     * Records that the signed-in user finished onboarding, then calls [onCompleted].
     *
     * A failure to write is swallowed on purpose: the pages are not a gate the user can fail, so
     * they always continue into the app. The flag is retried naturally on the next finish if it
     * was lost, and at worst the pages appear once more.
     */
    fun complete(onCompleted: () -> Unit) {
        val userId = auth.currentUser?.uid
        viewModelScope.launch {
            if (userId != null) {
                runCatching { users.markOnboarded(userId) }
            }
            onCompleted()
        }
    }
}
