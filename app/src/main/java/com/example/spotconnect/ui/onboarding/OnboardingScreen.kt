package com.example.spotconnect.ui.onboarding

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.spotconnect.provider.LocalAppServices
import com.example.spotconnect.ui.viewmodels.OnboardingViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth

/**
 * The welcome pages, in their stateful half.
 *
 * It has no layout of its own: [OnboardingContent] draws the pages and this only builds the
 * ViewModel and turns Get started into the account update plus the navigation callback.
 *
 * @param onFinished called once the flag is saved, so the router can open Home.
 * @param viewModel the state behind the flow; provided by default from [LocalAppServices].
 */
@Composable
fun OnboardingScreen(
    modifier: Modifier = Modifier,
    onFinished: () -> Unit = {},
    viewModel: OnboardingViewModel = onboardingViewModel(),
) {
    OnboardingContent(
        modifier = modifier,
        onGetStarted = { viewModel.complete(onCompleted = onFinished) },
    )
}

/**
 * Builds the onboarding ViewModel from the services the app already created.
 *
 * The factory keeps the screen free of a `SpotConnectApp` cast, the same way the other screens do.
 */
@Composable
private fun onboardingViewModel(): OnboardingViewModel {
    val services = LocalAppServices.current
    val factory =
        remember(services) {
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    OnboardingViewModel(Firebase.auth, services.users) as T
            }
        }
    return viewModel(factory = factory)
}
