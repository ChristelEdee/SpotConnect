package com.example.spotconnect.ui.profile

import android.content.Intent
import android.content.res.Configuration
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.spotconnect.R
import com.example.spotconnect.ble.BlePermissions
import com.example.spotconnect.data.local.RoomProfileDataSource
import com.example.spotconnect.layout.LocalTopBarInset
import com.example.spotconnect.provider.LocalAppServices
import com.example.spotconnect.ui.components.HalftoneBackground
import com.example.spotconnect.ui.profile.edit.EditProfileScreen
import com.example.spotconnect.ui.safety.BlockedUsersList
import com.example.spotconnect.ui.safety.blockReportViewModel
import com.example.spotconnect.ui.theme.SpotConnectTheme
import com.example.spotconnect.ui.viewmodels.BlockReportViewModel
import com.example.spotconnect.ui.viewmodels.ProfileDetails
import com.example.spotconnect.ui.viewmodels.ProfileUiState
import com.example.spotconnect.ui.viewmodels.ProfileViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.NumberFormat
import kotlin.collections.chunked
import kotlin.collections.forEach

/** Shown on the profile when a Bluetooth permission stayed refused. */
private const val DISCOVERY_PERMISSION_MESSAGE =
    "Nearby discovery is off. SpotConnect needs Bluetooth permission to notice other people around you."

/** Creates a ViewModel scoped to this navigation entry using the shared app repositories. */
@Composable
private fun profileViewModel(): ProfileViewModel {
    val services = LocalAppServices.current
    val factory =
        remember(services) {
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    ProfileViewModel(RoomProfileDataSource(services), services.session) as T
            }
        }
    return viewModel(factory = factory)
}

/**
 * Connects the profile to its ViewModel and opens the editor when a draft exists. The Blocked users
 * button opens the list in a sheet, driven by a [BlockReportViewModel].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    onLogout: () -> Unit,
    onViewIntro: () -> Unit = {},
    modifier: Modifier = Modifier,
    profileViewModel: ProfileViewModel = profileViewModel(),
    safety: BlockReportViewModel = blockReportViewModel(),
) {
    val state = profileViewModel.uiState
    val context = LocalContext.current
    var permissionsMissing by remember { mutableStateOf(BlePermissions.missingForDiscovery(context).isNotEmpty()) }
    val settingsLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            permissionsMissing = BlePermissions.missingForDiscovery(context).isNotEmpty()
        }
    if (state.draft != null) {
        BackHandler(onBack = profileViewModel::cancelEdit)

        Box(modifier = modifier.fillMaxSize()) {
            HalftoneBackground(modifier = Modifier.fillMaxSize(), alpha = 0.35f)
            EditProfileScreen(
                draft = state.draft,
                onChange = profileViewModel::updateDraft,
                onPhotoUrlChange = profileViewModel::setPhoto,
                onSave = profileViewModel::saveProfile,
                onCancel = profileViewModel::cancelEdit,
                modifier = Modifier,
                isSaving = state.isSaving,
                saveError = state.error,
                goalInput = state.goalInput,
                onGoalChange = profileViewModel::setDailyStepGoal,
            )
        }
        return
    }

    val snackbarHost = remember { SnackbarHostState() }
    LaunchedEffect(state.notice) {
        val message = state.notice ?: return@LaunchedEffect
        try {
            snackbarHost.showSnackbar(message, duration = SnackbarDuration.Short)
        } finally {
            // Also consume the message if the user leaves before it disappears.
            profileViewModel.clearNotice(message)
        }
    }
    LaunchedEffect(safety.uiState.message) {
        val message = safety.uiState.message ?: return@LaunchedEffect
        try {
            snackbarHost.showSnackbar(message, duration = SnackbarDuration.Short)
        } finally {
            safety.clearMessage(message)
        }
    }
    Box(modifier = modifier.fillMaxSize()) {
        HalftoneBackground(modifier = Modifier.fillMaxSize(), alpha = 0.5f)
        ProfileContent(
            state = profileViewModel.uiState,
            onEdit = profileViewModel::editProfile,
            onRetry = profileViewModel::retry,
            onVisibilityChange = profileViewModel::setVisibility,
            onBlockedUsers = { safety.showBlockedUsers(true) },
            onViewIntro = onViewIntro,
            onLogout = onLogout,
            onDeleteAccount = { profileViewModel.showNotice("Account deletion is not connected in this layout preview.") },
            permissionNotice = if (permissionsMissing) DISCOVERY_PERMISSION_MESSAGE else null,
            onOpenSettings = {
                settingsLauncher.launch(
                    Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.fromParts("package", context.packageName, null),
                    ),
                )
            },
        )
        SnackbarHost(snackbarHost, modifier = Modifier.align(Alignment.BottomCenter).padding(16.dp))
    }
    if (safety.uiState.showingBlockedUsers) {
        ModalBottomSheet(onDismissRequest = { safety.showBlockedUsers(false) }) {
            BlockedUsersList(
                users = safety.uiState.blockedUsers,
                isWorking = safety.uiState.isWorking,
                onUnblock = safety::unblock,
            )
        }
    }
}

/** Draws the profile layout using the supplied state and button actions. */
@Composable
fun ProfileContent(
    state: ProfileUiState,
    modifier: Modifier = Modifier,
    onEdit: () -> Unit = {},
    onRetry: () -> Unit = {},
    onVisibilityChange: (Boolean) -> Unit = {},
    onBlockedUsers: () -> Unit = {},
    onViewIntro: () -> Unit = {},
    onLogout: () -> Unit = {},
    onDeleteAccount: () -> Unit = {},
    permissionNotice: String? = null,
    onOpenSettings: () -> Unit = {},
) {
    val topBarInset = LocalTopBarInset.current
    Column(
        modifier =
            modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(start = 24.dp, top = 24.dp + topBarInset, end = 24.dp, bottom = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("My Profile", style = MaterialTheme.typography.displaySmall)

        // Having a loading animation in case the state needs it
        if (state.isLoading) CircularProgressIndicator()
        state.error?.let {
            Text(it, color = MaterialTheme.colorScheme.error)
            TextButton(onClick = onRetry, enabled = !state.isLoading) { Text("Retry") }
        }
        if (!state.hasProfile) return@Column

        ProfilePhoto(state.profile)

        DisplayName(state)
        Username(state)
        Bio(state)

        Button(onClick = onEdit) { Text(text = "Edit profile", fontSize = 20.sp) }

        HorizontalDivider()

        DailyStepGoalRow(state.profile.dailyStepGoal, state.todaySteps)

        VisibilitySwitch(state, onVisibilityChange)

        // Says plainly that location never leaves the phone, beside the visibility setting.
        Text(
            text = stringResource(R.string.privacy_location_not_uploaded),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )

        permissionNotice?.let { message ->
            HorizontalDivider()
            PermissionNotice(message, onOpenSettings)
        }

        HorizontalDivider()

        FriendsList(state)

        HorizontalDivider()

        ProfileTextButtons(onBlockedUsers, onViewIntro, onLogout, onDeleteAccount)
    }
}

/** Shows the saved daily goal; it can be changed through Edit profile. */
@Composable
fun DailyStepGoalRow(
    goal: Int,
    todaySteps: Int? = null,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Daily step goal", style = MaterialTheme.typography.headlineSmall)
            Text(
                "${NumberFormat.getIntegerInstance().format(goal)} steps",
                style = MaterialTheme.typography.headlineMedium,
            )
            todaySteps?.let { steps ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                ) {
                    Text(
                        "${NumberFormat.getIntegerInstance().format(steps)} / " +
                            "${NumberFormat.getIntegerInstance().format(goal)} steps today",
                        modifier = Modifier.padding(12.dp),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}

/** Loads an HTTPS image or its cached copy, falling back to an initial if unavailable. */
@Composable
fun ProfilePhoto(
    profile: ProfileDetails,
    modifier: Modifier = Modifier.size(104.dp),
) {
    val context = LocalContext.current
    val bitmap by produceState<ImageBitmap?>(null, profile.photoUrl) {
        value = null
        val uri = profile.photoUrl ?: return@produceState
        value =
            withContext(Dispatchers.IO) {
                runCatching {
                    loadProfilePhoto(context, uri)?.asImageBitmap()
                }.getOrNull()
            }
    }
    val photo = bitmap
    val photoModifier = modifier.clip(CircleShape)
    if (photo == null) {
        InitialAvatar(profile.displayName, photoModifier)
    } else {
        Image(
            bitmap = photo,
            contentDescription = "Profile photo",
            modifier = photoModifier,
            contentScale = ContentScale.Crop,
        )
    }
}

/**
 * Shows the first letter of a name inside a circle when no photo is available.
 *
 * The circle keeps its size when the phone's font size is raised, so the letter stops growing once
 * it fills the circle instead of being cut off (issue #74). The name shown beside it still grows.
 */
@Composable
fun InitialAvatar(
    name: String,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(
        modifier.clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center,
    ) {
        val style = MaterialTheme.typography.headlineMedium
        val largest = with(LocalDensity.current) { (maxHeight * LETTER_SHARE_OF_CIRCLE).toSp() }
        val letterStyle =
            if (constraints.hasBoundedHeight && largest < style.fontSize) {
                style.copy(fontSize = largest, lineHeight = style.lineHeight * (largest.value / style.fontSize.value))
            } else {
                style
            }
        Text(name.take(1).uppercase().ifBlank { "?" }, style = letterStyle)
    }
}

/** How tall the letter in [InitialAvatar] may get, as a share of the circle, with room for its line height. */
private const val LETTER_SHARE_OF_CIRCLE = 0.6f

/** Shows the display name, with a placeholder when it is empty. */
@Composable
fun DisplayName(state: ProfileUiState) {
    Text(state.profile.displayName.ifBlank { "Your display name" }, style = MaterialTheme.typography.headlineSmall)
}

/** Shows the username with its @ prefix. */
@Composable
fun Username(state: ProfileUiState) {
    Text("@${state.profile.username}", color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** Shows the bio or a prompt to add one. */
@Composable
fun Bio(state: ProfileUiState) {
    Text(state.profile.bio.ifBlank { "Add a bio to tell people about yourself." }, textAlign = TextAlign.Center)
}

/** Displays the current visibility setting and reports switch changes to the caller. */
@Composable
fun VisibilitySwitch(
    state: ProfileUiState,
    onVisibilityChange: (Boolean) -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("Profile visibility", style = MaterialTheme.typography.headlineSmall)
            Text(
                if (state.isVisible) "Other users can discover your profile" else "Your profile is hidden from discovery",
                style = MaterialTheme.typography.titleMedium,
            )
        }
        Switch(checked = state.isVisible, onCheckedChange = onVisibilityChange, enabled = !state.isUpdatingVisibility)
    }
}

/** Explains that discovery is off because a Bluetooth permission is still missing. */
@Composable
fun PermissionNotice(
    message: String,
    onOpenSettings: () -> Unit,
) {
    Text(message, color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center)
    TextButton(onClick = onOpenSettings) { Text("Open app settings") }
}

/** Displays friends in rows of three, or an empty message when there are none. */
@Composable
fun FriendsList(state: ProfileUiState) {
    Text("Friends (${state.friends.size})", modifier = Modifier.fillMaxWidth(), style = MaterialTheme.typography.headlineSmall)
    if (state.friends.isEmpty()) {
        Text("Your friends will appear here once you connect.")
    }
    state.friends.chunked(3).forEach { friends ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            friends.forEach { name ->
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    InitialAvatar(name, Modifier.size(56.dp))
                    Text(name, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
                }
            }
            repeat(3 - friends.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}

/**
 * Displays the intro link and the account links, and passes clicks to the supplied actions.
 *
 * "View intro again" replays the welcome pages over the profile; it does not reset the flag that
 * keeps them from appearing on the next launch.
 */
@Composable
fun ProfileTextButtons(
    onBlockedUsers: () -> Unit,
    onViewIntro: () -> Unit,
    onLogout: () -> Unit,
    onDeleteAccount: () -> Unit,
) {
    TextButton(onClick = onViewIntro, modifier = Modifier.fillMaxWidth()) { Text("View intro again", fontSize = 20.sp) }
    TextButton(onClick = onBlockedUsers, modifier = Modifier.fillMaxWidth()) { Text("Blocked users", fontSize = 20.sp) }
    TextButton(onClick = onLogout, modifier = Modifier.fillMaxWidth()) { Text("Log out", fontSize = 20.sp) }
    TextButton(onClick = onDeleteAccount, modifier = Modifier.fillMaxWidth()) {
        Text("Delete account", color = MaterialTheme.colorScheme.error, fontSize = 20.sp)
    }
}

@Preview(showBackground = true)
@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun LoadedProfilePreview() {
    SpotConnectTheme {
        Surface {
            ProfileContent(
                ProfileUiState(
                    profile = ProfileDetails("Alex Morgan", "alexmorgan", "Enjoying the outdoors."),
                    friends = listOf("Jamie", "Sam"),
                    hasProfile = true,
                    todaySteps = 8150,
                ),
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun EmptyProfilePreview() {
    SpotConnectTheme { Surface { ProfileContent(ProfileUiState(profile = ProfileDetails("", "", ""), friends = emptyList())) } }
}

@Preview(showBackground = true)
@Composable
private fun ErrorProfilePreview() {
    SpotConnectTheme { Surface { ProfileContent(ProfileUiState(error = "Unable to load profile. Please try again.")) } }
}
