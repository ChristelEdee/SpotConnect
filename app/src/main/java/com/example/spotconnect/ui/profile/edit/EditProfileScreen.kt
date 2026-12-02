package com.example.spotconnect.ui.profile.edit

import android.content.res.Configuration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.spotconnect.data.local.profilePhotoUrlError
import com.example.spotconnect.ui.profile.ProfilePhoto
import com.example.spotconnect.ui.theme.SpotConnectTheme
import com.example.spotconnect.ui.viewmodels.BIO_LIMIT
import com.example.spotconnect.ui.viewmodels.DISPLAY_NAME_LIMIT
import com.example.spotconnect.ui.viewmodels.ProfileDetails
import com.example.spotconnect.ui.viewmodels.bioError
import com.example.spotconnect.ui.viewmodels.dailyStepGoalError
import com.example.spotconnect.ui.viewmodels.displayNameError

/** Edits profile text and an image URL; changes are committed only by Save. */
@Composable
fun EditProfileScreen(
    draft: ProfileDetails,
    onChange: (String, String) -> Unit,
    onPhotoUrlChange: (String) -> Unit,
    onSave: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
    isSaving: Boolean = false,
    saveError: String? = null,
    goalInput: String = draft.dailyStepGoal.toString(),
    onGoalChange: (String) -> Unit = {},
) {
    val nameError = displayNameError(draft.displayName)
    val biographyError = bioError(draft.bio)
    val photoError = profilePhotoUrlError(draft.photoUrl.orEmpty())
    val goalError = dailyStepGoalError(goalInput)
    var previewUrl by remember { mutableStateOf(draft.photoUrl) }

    Column(
        modifier =
            modifier
                .fillMaxSize()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("Edit Profile", style = MaterialTheme.typography.displaySmall)

        ProfilePhoto(draft.copy(photoUrl = previewUrl))
        CurrentDisplayNameAndUsername(draft)

        HorizontalDivider()

        ProfilePictureProvider(
            draft = draft,
            onPhotoUrlChange = onPhotoUrlChange,
            photoError = photoError,
            isSaving = isSaving,
            onPreview = { previewUrl = draft.photoUrl?.trim()?.ifBlank { null } },
        )

        DisplayNameField(draft, onChange, nameError, !isSaving)
        BioField(draft, onChange, biographyError, !isSaving)
        DailyStepGoalField(goalInput, onGoalChange, enabled = !isSaving)

        saveError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        if (isSaving) CircularProgressIndicator()
        EditProfileButtons(onCancel, onSave, nameError, biographyError, isSaving, photoError, goalError)
    }
}

/** Offers common goals and a numeric field with range and increment validation. */
@Composable
fun DailyStepGoalField(
    value: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val error = dailyStepGoalError(value)
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Daily step goal", style = MaterialTheme.typography.titleMedium)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(5000, 10000, 15000, 20000).forEach { goal ->
                FilterChip(
                    selected = value.toIntOrNull() == goal,
                    onClick = { onChange(goal.toString()) },
                    enabled = enabled,
                    label = { Text("${goal / 1000}k") },
                    modifier = Modifier.weight(1f),
                )
            }
        }
        OutlinedTextField(
            value = value,
            onValueChange = onChange,
            label = { Text("Goal in steps") },
            enabled = enabled,
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            isError = error != null,
            supportingText = { Text(error ?: "1,000–50,000 steps, in increments of 500.") },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/** Shows the draft's display name and the read-only username in the header. */
@Composable
fun CurrentDisplayNameAndUsername(draft: ProfileDetails) {
    Text(draft.displayName.ifBlank { "Your display name" }, style = MaterialTheme.typography.headlineSmall)
    Text("@${draft.username}", color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** Edits the name while keeping the bio, and shows an error or character count below. */
@Composable
fun DisplayNameField(
    draft: ProfileDetails,
    onChange: (String, String) -> Unit,
    nameError: String?,
    enabled: Boolean = true,
) {
    OutlinedTextField(
        value = draft.displayName,
        enabled = enabled,
        onValueChange = { onChange(it, draft.bio) },
        label = { Text("Display name") },
        singleLine = true,
        isError = nameError != null,
        supportingText = { Text(nameError ?: "${draft.displayName.length}/$DISPLAY_NAME_LIMIT characters") },
        modifier = Modifier.fillMaxWidth(),
    )
}

/** Edits the bio while keeping the name, and shows an error or character count below. */
@Composable
fun BioField(
    draft: ProfileDetails,
    onChange: (String, String) -> Unit,
    biographyError: String?,
    enabled: Boolean = true,
) {
    OutlinedTextField(
        value = draft.bio,
        enabled = enabled,
        onValueChange = { onChange(draft.displayName, it) },
        label = { Text("Bio") },
        minLines = 4,
        isError = biographyError != null,
        supportingText = { Text(biographyError ?: "${draft.bio.length}/$BIO_LIMIT characters") },
        modifier = Modifier.fillMaxWidth(),
    )
}

/** Shows the image URL field, validation message, and button to preview the picture. */
@Composable
fun ProfilePictureProvider(
    draft: ProfileDetails,
    onPhotoUrlChange: (String) -> Unit,
    photoError: String?,
    isSaving: Boolean,
    onPreview: () -> Unit,
) {
    OutlinedTextField(
        value = draft.photoUrl.orEmpty(),
        onValueChange = onPhotoUrlChange,
        label = { Text("Profile image URL") },
        placeholder = { Text("https://example.com/photo.jpg") },
        isError = photoError != null,
        enabled = !isSaving,
        singleLine = true,
        supportingText = {
            Text(photoError ?: "Paste a direct HTTPS link to an image. Leave blank to remove your picture.")
        },
        modifier = Modifier.fillMaxWidth(),
    )

    PreviewProfilePictureButton(isSaving, photoError, onPreview)

    Text(
        "The image must be publicly accessible. A webpage or sharing link may not display a picture.",
        style = MaterialTheme.typography.bodySmall,
    )
}

/** Asks the parent to update the preview; disabled while saving or when the URL is invalid. */
@Composable
fun PreviewProfilePictureButton(
    isSaving: Boolean,
    photoError: String?,
    onPreview: () -> Unit,
) {
    TextButton(
        onClick = onPreview,
        enabled = !isSaving && photoError == null,
    ) { Text("Preview picture") }
}

/** Provides Cancel and Save actions; Save is disabled while any field has an error. */
@Composable
fun EditProfileButtons(
    onCancel: () -> Unit,
    onSave: () -> Unit,
    nameError: String?,
    biographyError: String?,
    isSaving: Boolean = false,
    photoError: String? = null,
    goalError: String? = null,
) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        // Cancel changes
        TextButton(onClick = onCancel, enabled = !isSaving, modifier = Modifier.weight(1f)) { Text("Cancel", fontSize = 20.sp) }

        // Save changes
        Button(
            onClick = onSave,
            enabled = !isSaving && nameError == null && biographyError == null && photoError == null && goalError == null,
            modifier = Modifier.weight(1f),
        ) {
            Text(if (isSaving) "Saving…" else "Save changes", fontSize = 20.sp)
        }
    }
}

@Preview(showBackground = true)
@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun EditProfilePreview() {
    SpotConnectTheme {
        Surface { EditProfileScreen(ProfileDetails("Alex Morgan", "alexmorgan", "Enjoying the outdoors."), { _, _ -> }, {}, {}, {}) }
    }
}

@Preview(showBackground = true)
@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun DailyStepGoalPreview() {
    var value by remember { mutableStateOf("10000") }
    SpotConnectTheme {
        Surface { DailyStepGoalField(value, { value = it }, Modifier.padding(16.dp)) }
    }
}

@Preview(showBackground = true)
@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun DailyStepGoalErrorPreview() {
    SpotConnectTheme {
        Surface { DailyStepGoalField("750", {}, Modifier.padding(16.dp)) }
    }
}

@Preview(showBackground = true)
@Composable
private fun EditProfileErrorsPreview() {
    SpotConnectTheme {
        Surface {
            EditProfileScreen(ProfileDetails(displayName = "", bio = "A".repeat(BIO_LIMIT + 1)), { _, _ -> }, {}, {}, {})
        }
    }
}
