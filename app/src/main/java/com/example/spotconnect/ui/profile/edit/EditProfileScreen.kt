package com.example.spotconnect.ui.profile.edit

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.spotconnect.ui.profile.ProfilePhoto
import com.example.spotconnect.ui.viewmodels.BIO_LIMIT
import com.example.spotconnect.ui.viewmodels.DISPLAY_NAME_LIMIT
import com.example.spotconnect.ui.viewmodels.ProfileDetails
import com.example.spotconnect.ui.viewmodels.bioError
import com.example.spotconnect.ui.viewmodels.displayNameError
import com.example.spotconnect.ui.theme.SpotConnectTheme

/** Sets up the picture picker and validates the draft before drawing the edit form.
 * Selected pictures are passed to the caller; they are not uploaded here.
 */
@Composable
fun EditProfileScreen(
    draft: ProfileDetails,
    onChange: (String, String) -> Unit,
    onPhotoSelected: (String) -> Unit,
    onSave: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val picker =
        rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            uri?.let { onPhotoSelected(it.toString()) }
        }
    val nameError = displayNameError(draft.displayName)
    val biographyError = bioError(draft.bio)
    val pickPhoto = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }

    EditProfileScreen(modifier, draft, pickPhoto, onChange, nameError, biographyError, onCancel, onSave)
}


/** Draws the profile header, editable fields, and Save/Cancel buttons. */
@Composable
fun EditProfileScreen(modifier: Modifier, draft: ProfileDetails, pickPhoto: () -> Unit,
                      onChange: (String, String) -> Unit, nameError: String?, biographyError: String?,
                      onCancel: () -> Unit, onSave: () -> Unit)
{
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
        Text("Edit profile", style = MaterialTheme.typography.displaySmall)

        ProfilePictureEditor(draft, pickPhoto)
        CurrentDisplayNameAndUsername(draft)

        HorizontalDivider()

        DisplayNameField(draft, onChange, nameError)
        BioField(draft, onChange, biographyError)

        EditProfileButtons(onCancel, onSave, nameError, biographyError)
    }
}


/** Shows the draft picture and opens the picker when the photo or button is tapped. */
@Composable
fun ProfilePictureEditor(draft: ProfileDetails, pickPhoto: () -> Unit)
{
    ProfilePhoto(draft, onClick = pickPhoto)
    TextButton(onClick = pickPhoto) { Text("Change photo") }
}

/** Shows the draft's display name and the read-only username in the header. */
@Composable
fun CurrentDisplayNameAndUsername(draft: ProfileDetails)
{
    Text(draft.displayName.ifBlank { "Your display name" }, style = MaterialTheme.typography.headlineSmall)
    Text("@${draft.username}", color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** Edits the name while keeping the bio, and shows an error or character count below. */
@Composable
fun DisplayNameField(draft: ProfileDetails, onChange: (String, String) -> Unit, nameError: String?)
{
    OutlinedTextField(
        value = draft.displayName,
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
fun BioField(draft: ProfileDetails, onChange: (String, String) -> Unit, biographyError: String?){
    OutlinedTextField(
        value = draft.bio,
        onValueChange = { onChange(draft.displayName, it) },
        label = { Text("Bio") },
        minLines = 4,
        isError = biographyError != null,
        supportingText = { Text(biographyError ?: "${draft.bio.length}/$BIO_LIMIT characters") },
        modifier = Modifier.fillMaxWidth(),
    )
}

/** Provides Cancel and Save actions; Save is disabled while either field has an error. */
@Composable
fun EditProfileButtons(onCancel: () -> Unit, onSave: () -> Unit, nameError: String?, biographyError: String?){

    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {

        //Cancel changes
        TextButton(onClick = onCancel, modifier = Modifier.weight(1f)) { Text("Cancel", fontSize = 20.sp) }

        //Save changes
        Button(onClick = onSave, enabled = nameError == null && biographyError == null, modifier = Modifier.weight(1f)) {
            Text("Save changes", fontSize = 20.sp)
        }
    }
}


@Preview(showBackground = true)
@Composable
private fun EditProfilePreview() {
    SpotConnectTheme {
        Surface { EditProfileScreen(ProfileDetails(), { _, _ -> }, {}, {}, {}) }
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

