package com.example.spotconnect.ui.profile

import androidx.compose.material3.Surface
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import com.example.spotconnect.ui.profile.edit.EditProfileScreen
import com.example.spotconnect.ui.theme.SpotConnectTheme
import com.example.spotconnect.ui.viewmodels.BIO_LIMIT
import com.example.spotconnect.ui.viewmodels.DISPLAY_NAME_LIMIT
import com.example.spotconnect.ui.viewmodels.ProfileDetails
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** The profile editor: what it shows for a draft, when Save is allowed, and what the buttons report. */
class EditProfileScreenTest {
    @get:Rule
    val rule = createComposeRule()

    private val draft = ProfileDetails(displayName = "Alex Morgan", username = "alexmorgan", bio = "Enjoying the outdoors.")
    private val edits = mutableListOf<Pair<String, String>>()
    private var saves = 0
    private var cancels = 0
    private val goals = mutableListOf<String>()

    private fun show(
        details: ProfileDetails = draft,
        isSaving: Boolean = false,
        saveError: String? = null,
        goalInput: String = details.dailyStepGoal.toString(),
    ) {
        rule.setContent {
            SpotConnectTheme {
                Surface {
                    EditProfileScreen(
                        draft = details,
                        onChange = { name, bio -> edits += name to bio },
                        onPhotoUrlChange = {},
                        onSave = { saves++ },
                        onCancel = { cancels++ },
                        isSaving = isSaving,
                        saveError = saveError,
                        goalInput = goalInput,
                        onGoalChange = { goals += it },
                    )
                }
            }
        }
    }

    @Test
    fun invalidGoalShowsAnInlineErrorAndDisablesSave() {
        show(goalInput = "50500")
        rule.onNodeWithText("Choose 1,000–50,000 steps in increments of 500.").performScrollTo().assertIsDisplayed()
        rule.onNodeWithText("Save changes").performScrollTo().assertIsNotEnabled()
    }

    @Test
    fun presetReportsTheChosenGoal() {
        show()
        rule.onNodeWithText("15k").performScrollTo().performClick()
        assertEquals(listOf("15000"), goals)
    }

    @Test
    fun numericFieldReportsCustomInput() {
        show(goalInput = "")
        rule.onNodeWithText("Goal in steps").performScrollTo().performTextInput("15500")
        assertEquals(listOf("15500"), goals)
    }

    @Test
    fun aValidDraftCanBeSaved() {
        show()

        rule.onNodeWithText("@alexmorgan").assertIsDisplayed()
        rule
            .onNodeWithText("Save changes")
            .performScrollTo()
            .assertIsEnabled()
            .performClick()

        assertEquals(1, saves)
    }

    @Test
    fun typingReportsTheNewTextAndKeepsTheOtherField() {
        show()

        rule.onNodeWithText("Display name").performScrollTo().performTextInput("!")

        assertEquals("Enjoying the outdoors.", edits.last().second)
        assertEquals(true, edits.last().first.contains("!"))
    }

    @Test
    fun aBlankNameCannotBeSaved() {
        show(draft.copy(displayName = ""))

        rule.onNodeWithText("Display name is required.").assertIsDisplayed()
        rule.onNodeWithText("Save changes").performScrollTo().assertIsNotEnabled()
    }

    @Test
    fun aNameOrBioOverTheLimitCannotBeSaved() {
        show(draft.copy(displayName = "A".repeat(DISPLAY_NAME_LIMIT + 1), bio = "B".repeat(BIO_LIMIT + 1)))

        rule.onNodeWithText("Use $DISPLAY_NAME_LIMIT characters or fewer.").assertIsDisplayed()
        rule.onNodeWithText("Save changes").performScrollTo().assertIsNotEnabled()
    }

    @Test
    fun theLimitsAreShownWhileTyping() {
        show()

        rule.onNodeWithText("${draft.displayName.length}/$DISPLAY_NAME_LIMIT characters").assertIsDisplayed()
    }

    @Test
    fun savingDisablesBothButtonsAndShowsProgress() {
        show(isSaving = true)

        rule.onNodeWithText("Saving…").performScrollTo().assertIsNotEnabled()
        rule.onNodeWithText("Cancel").assertIsNotEnabled()
    }

    @Test
    fun aFailedSaveShowsWhy() {
        show(saveError = "Your profile could not be saved.")

        rule.onNodeWithText("Your profile could not be saved.").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun cancelReportsIt() {
        show()

        rule.onNodeWithText("Cancel").performScrollTo().performClick()

        assertEquals(1, cancels)
    }
}
