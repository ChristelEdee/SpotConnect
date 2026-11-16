package com.example.spotconnect.ui.social

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.spotconnect.data.local.SampleSocialDataSource
import com.example.spotconnect.provider.LocalAppServices
import com.example.spotconnect.ui.viewmodels.SocialViewModel

/**
 * The Social tab (issue #11), based on the Social mock-up in the Milestone 2b design document.
 *
 * This is the stateful half, and it has no layout of its own: it builds the [SocialViewModel], hands
 * its state to [SocialContent], and forwards the period chips and cheers. The top bar and the bottom
 * navigation are part of the shared layout around the screen, so they are not drawn here.
 *
 * @param viewModel the standings, the friends' updates and the selected period behind the screen.
 */
@Composable
fun SocialScreen(
    modifier: Modifier = Modifier,
    viewModel: SocialViewModel = socialViewModel(),
) {
    SocialContent(
        state = viewModel.uiState,
        modifier = modifier,
        onPeriodSelect = viewModel::selectPeriod,
        onCheerClick = viewModel::toggleCheer,
    )
}

/**
 * Builds the Social ViewModel with the signed-in session from [LocalAppServices].
 *
 * The standings and updates are sample data for now ([SampleSocialDataSource] says why); swapping in
 * a real source is a change to this function only.
 */
@Composable
private fun socialViewModel(): SocialViewModel {
    val services = LocalAppServices.current
    val factory =
        remember(services) {
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    SocialViewModel(SampleSocialDataSource(), services.session) as T
            }
        }
    return viewModel(factory = factory)
}
