package com.example.spotconnect.data.session

import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged

/**
 * Who is signed in on this phone.
 *
 * Everything that needs to know which user a record belongs to asks this, so the user id comes
 * from one place instead of being read from FirebaseAuth throughout the app.
 */
interface SessionProvider {
    /** The id of the signed-in user, or null when nobody is signed in. */
    val currentUserId: String?

    /**
     * The signed-in user's id, emitted again every time the user signs in or out.
     *
     * Screens collect this to notice that the account changed without the app restarting.
     */
    val userIdFlow: Flow<String?>
}

/** [SessionProvider] backed by Firebase Authentication. */
class FirebaseSessionProvider(
    private val auth: FirebaseAuth = Firebase.auth,
) : SessionProvider {
    override val currentUserId: String?
        get() = auth.currentUser?.uid

    override val userIdFlow: Flow<String?> =
        callbackFlow {
            // The listener is called right away with the current state, then on every sign in or out.
            val listener = FirebaseAuth.AuthStateListener { trySend(it.currentUser?.uid) }
            auth.addAuthStateListener(listener)
            awaitClose { auth.removeAuthStateListener(listener) }
        }.distinctUntilChanged()
}
