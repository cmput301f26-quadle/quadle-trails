// OWNER: Zainab (zsaghir) — Admin, Ratings & Policy
// USER STORIES: 03.07.01, 03.01.01, 03.02.01, 03.03.01
// PURPOSE: UI (intent) tests for the Flag for policy review button, its dialog and its messages on
//   the admin Campsite, Profile and Image pages.
// Outstanding issues: none.
// AI assistance: Used AI (Claude Code) to help write this file.
package com.example.trails.ui.admin

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import com.example.trails.data.model.Campsite
import com.example.trails.data.model.User
import com.example.trails.ui.theme.TrailsTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class AdminFlagContentTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val lakeview = AdminCampsiteUiState.Loaded(
        Campsite(id = "lake", ownerId = "device-maya", name = "Lakeview"), "Maya Singh",
        lotteryCount = 0, entryCount = 0
    )

    private fun show(
        flagState: FlagState,
        onConfirm: (String, String) -> Unit = { _, _ -> },
        onDismiss: () -> Unit = {}
    ) = composeRule.setContent {
        TrailsTheme {
            AdminCampsiteContent(
                lakeview, AdminCampsiteRemoveState(), onBack = {}, onOpenPublicPage = {}, onConfirmRemove = {},
                flagState = flagState, onFlagConfirm = onConfirm, onFlagDismiss = onDismiss
            )
        }
    }

    // This checks that the Flag button opens the dialog.
    @Test
    fun flagButton_opensDialog() {
        var state by mutableStateOf(FlagState.Idle)
        composeRule.setContent {
            TrailsTheme {
                AdminCampsiteContent(
                    lakeview, AdminCampsiteRemoveState(), onBack = {}, onOpenPublicPage = {}, onConfirmRemove = {},
                    flagState = state, onFlagClick = { state = FlagState.Choosing }
                )
            }
        }
        composeRule.onNodeWithTag(AdminFlagTags.DIALOG).assertDoesNotExist()
        composeRule.onNodeWithTag(AdminFlagTags.FLAG_BUTTON).assertIsDisplayed().performClick()
        composeRule.onNodeWithTag(AdminFlagTags.DIALOG).assertIsDisplayed()
    }

    // This checks that Flag is disabled until a rule is chosen, then reports the rule and the note.
    @Test
    fun flagDialog_needsRuleBeforeConfirm() {
        var confirmed: Pair<String, String>? = null
        show(FlagState.Choosing, onConfirm = { rule, note -> confirmed = rule to note })
        composeRule.onNodeWithTag(AdminFlagTags.CONFIRM).assertIsNotEnabled()
        composeRule.onNodeWithTag(AdminFlagTags.rule("Safety")).performScrollTo().performClick()
        composeRule.onNodeWithTag(AdminFlagTags.CONFIRM).assertIsEnabled()
        composeRule.onNodeWithTag(AdminFlagTags.NOTE).performScrollTo().performTextInput("Open fire pit")
        composeRule.onNodeWithTag(AdminFlagTags.CONFIRM).performClick()
        assertEquals("Safety" to "Open fire pit", confirmed)
    }

    // This checks that a note over the limit is cut to 300 characters.
    @Test
    fun flagDialog_longNote_isCut() {
        var confirmed: Pair<String, String>? = null
        show(FlagState.Choosing, onConfirm = { rule, note -> confirmed = rule to note })
        composeRule.onNodeWithTag(AdminFlagTags.rule("Other")).performScrollTo().performClick()
        composeRule.onNodeWithTag(AdminFlagTags.NOTE).performScrollTo().performTextInput("x".repeat(320))
        composeRule.onNodeWithTag(AdminFlagTags.CONFIRM).performClick()
        assertEquals(300, confirmed?.second?.length)
    }

    // This checks that Cancel asks to close the dialog.
    @Test
    fun flagDialog_cancel_reportsDismiss() {
        var closed = false
        show(FlagState.Choosing, onDismiss = { closed = true })
        composeRule.onNodeWithTag(AdminFlagTags.CANCEL).performClick()
        assertTrue(closed)
    }

    // This checks that everything in the dialog is disabled while saving.
    @Test
    fun flagSaving_dialogDisabled() {
        show(FlagState.Saving)
        composeRule.onNodeWithTag(AdminFlagTags.DIALOG).assertIsDisplayed()
        composeRule.onNodeWithTag(AdminFlagTags.CONFIRM).assertIsNotEnabled()
        composeRule.onNodeWithTag(AdminFlagTags.CANCEL).assertIsNotEnabled()
        composeRule.onNodeWithTag(AdminFlagTags.rule("Safety")).assertIsNotEnabled()
        composeRule.onNodeWithTag(AdminFlagTags.NOTE).assertIsNotEnabled()
    }

    // This checks that after saving, the dialog is closed and the added message is shown.
    @Test
    fun flagDone_showsAddedMessage() {
        show(FlagState.Done)
        composeRule.onNodeWithTag(AdminFlagTags.DONE).assertIsDisplayed().assertTextEquals("Added to policy review")
        composeRule.onNodeWithTag(AdminFlagTags.DIALOG).assertDoesNotExist()
    }

    // This checks that something already flagged shows the already message.
    @Test
    fun flagAlready_showsAlreadyMessage() {
        show(FlagState.AlreadyFlagged)
        composeRule.onNodeWithTag(AdminFlagTags.ALREADY).assertIsDisplayed()
            .assertTextEquals("Already in policy review")
        composeRule.onNodeWithTag(AdminFlagTags.DIALOG).assertDoesNotExist()
    }

    // This checks that a failed save keeps the dialog open with the error in it.
    @Test
    fun flagError_showsErrorInDialog() {
        show(FlagState.Error)
        composeRule.onNodeWithTag(AdminFlagTags.ERROR).performScrollTo()
            .assertTextEquals("Couldn't flag. Please try again.")
        composeRule.onNodeWithTag(AdminFlagTags.DIALOG).assertIsDisplayed()
    }

    private fun showProfile(isSelf: Boolean) = composeRule.setContent {
        TrailsTheme {
            AdminProfileContent(
                AdminProfileUiState.Loaded(User(deviceId = "device-jordan", name = "Jordan Lee"), 0, isSelf = isSelf),
                onBack = {}
            )
        }
    }

    // This checks that another user's profile can be flagged.
    @Test
    fun flagButton_otherProfile_shown() {
        showProfile(isSelf = false)
        composeRule.onNodeWithTag(AdminFlagTags.FLAG_BUTTON).assertIsDisplayed()
    }

    // This checks that the admin's own profile has no Flag button.
    @Test
    fun flagButton_ownProfile_hidden() {
        showProfile(isSelf = true)
        composeRule.onNodeWithTag(AdminFlagTags.FLAG_BUTTON).assertDoesNotExist()
    }

    private fun showImage(item: AdminImageItem) = composeRule.setContent {
        TrailsTheme { AdminImageContent(AdminImageUiState.Loaded(item), onBack = {}) }
    }

    // This checks that an image somebody is responsible for can be flagged.
    @Test
    fun flagButton_profilePhoto_shown() {
        showImage(
            AdminImageItem(
                "https://example.com/priya.jpg", ImageKind.PROFILE, "Priya Sharma", "Profile photo",
                userId = "device-priya", ownerId = "device-priya", ownerName = "Priya Sharma"
            )
        )
        composeRule.onNodeWithTag(AdminFlagTags.FLAG_BUTTON).assertIsDisplayed()
    }

    // This checks that an unused file has no Flag button, since nobody is responsible for it.
    @Test
    fun flagButton_unusedImage_hidden() {
        showImage(AdminImageItem("https://example.com/old.jpg", ImageKind.UNUSED, "Not in use", "Uploaded file"))
        composeRule.onNodeWithTag(AdminFlagTags.FLAG_BUTTON).assertDoesNotExist()
    }
}
