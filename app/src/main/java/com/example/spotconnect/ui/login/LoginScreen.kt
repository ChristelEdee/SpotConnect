package com.example.spotconnect.ui.login

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.spotconnect.provider.LocalAppServices
import com.example.spotconnect.ui.viewmodels.LogInViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth

/**
 * The sign-in screen.
 *
 * This is the stateful half, and it has no layout of its own: it builds the [LogInViewModel] from
 * the app's shared services, hands its state to [LogInContent], and turns a successful sign-in into
 * the navigation callback the router supplies.
 *
 * @param onLoginClick called once the user is signed in and their profile is ensured; true when
 *   the account has not finished onboarding yet.
 * @param onSignUpClick opens the sign-up screen.
 * @param viewModel the state and work behind the form; provided by default from [LocalAppServices].
 */
@Composable
fun LogInScreen(
    modifier: Modifier = Modifier,
    onLoginClick: (needsOnboarding: Boolean) -> Unit = {},
    onSignUpClick: () -> Unit = {},
    viewModel: LogInViewModel = logInViewModel(),
) {
    LogInContent(
        state = viewModel.uiState,
        modifier = modifier,
        onEmailChange = viewModel::setEmail,
        onPasswordChange = viewModel::setPassword,
        onLogin = { viewModel.logIn(onSignedIn = onLoginClick) },
        onSignUp = onSignUpClick,
    )
}

/**
 * Builds the sign-in ViewModel from the repositories the app already created.
 *
 * The factory is what keeps the screen free of a `SpotConnectApp` cast: the services arrive through
 * [LocalAppServices], and the ViewModel is scoped to this navigation entry.
 */
@Composable
private fun logInViewModel(): LogInViewModel {
    val services = LocalAppServices.current
    val factory =
        remember(services) {
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T = LogInViewModel(Firebase.auth, services.users) as T
            }
        }
    return viewModel(factory = factory)
}
