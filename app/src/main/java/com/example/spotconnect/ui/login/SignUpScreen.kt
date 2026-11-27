package com.example.spotconnect.ui.login

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.spotconnect.provider.LocalAppServices
import com.example.spotconnect.ui.viewmodels.SignUpViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth

/**
 * The sign-up screen.
 *
 * This is the stateful half, and it has no layout of its own: it builds the [SignUpViewModel] and
 * hands its state to [SignUpContent]. Permission prompts deliberately do not happen here; they wait
 * until the user reaches Home, so creating the account and the welcome pages are never interrupted.
 *
 * @param onSignUpClick called once the account and its profile are created.
 * @param onLoginClick returns to the sign-in screen.
 * @param viewModel the state and work behind the form; provided by default from [LocalAppServices].
 */
@Composable
fun SignUpScreen(
    modifier: Modifier = Modifier,
    onSignUpClick: () -> Unit = {},
    onLoginClick: () -> Unit = {},
    viewModel: SignUpViewModel = signUpViewModel(),
) {
    SignUpContent(
        state = viewModel.uiState,
        modifier = modifier,
        onEmailChange = viewModel::setEmail,
        onUsernameChange = viewModel::setUsername,
        onPasswordChange = viewModel::setPassword,
        onSignUp = { viewModel.signUp(onProfileCreated = onSignUpClick) },
        onLogin = onLoginClick,
    )
}

/**
 * Builds the sign-up ViewModel from the repositories the app already created.
 *
 * The factory keeps the screen free of a `SpotConnectApp` cast: the services arrive through
 * [LocalAppServices], and the ViewModel is scoped to this navigation entry.
 */
@Composable
private fun signUpViewModel(): SignUpViewModel {
    val services = LocalAppServices.current
    val factory =
        remember(services) {
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T = SignUpViewModel(Firebase.auth, services.users) as T
            }
        }
    return viewModel(factory = factory)
}
