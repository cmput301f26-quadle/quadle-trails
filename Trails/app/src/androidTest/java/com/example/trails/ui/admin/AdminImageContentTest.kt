// OWNER: Zainab (zsaghir) — Admin, Ratings & Policy
// USER STORIES: 03.06.01, 03.03.01
// PURPOSE: UI (intent) tests for the admin's Image page and its Remove image dialog.
// Outstanding issues: none.
// AI assistance: Used AI (Claude Code) to help write this file.
package com.example.trails.ui.admin

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.trails.ui.theme.TrailsTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class AdminImageContentTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val tunnelPhoto = AdminImageItem(
        url = "https://firebasestorage.googleapis.com/v0/b/quadle-trails.appspot.com/o/campsite-images%2Fbanff.jpg?alt=media",
        kind = ImageKind.CAMPSITE, title = "Tunnel Mountain Site 14", subtitle = "by Daniel Whitehorse",
        campsiteId = "campsite-banff-tunnel", ownerId = "device-owner-001", ownerName = "Daniel Whitehorse"
    )

    private fun tunnelWith(removal: ImageRemovalState) = AdminImageUiState.Loaded(tunnelPhoto, removal)

    private fun show(
        state: AdminImageUiState,
        onRemoveClick: () -> Unit = {},
        onDismiss: () -> Unit = {},
        onConfirmRemove: () -> Unit = {}
    ) = composeRule.setContent {
        TrailsTheme {
            AdminImageContent(
                state, onBack = {},
                onRemoveClick = onRemoveClick, onDismiss = onDismiss, onConfirmRemove = onConfirmRemove
            )
        }
    }

    // This checks that a loaded image shows the title, the image, what it belongs to with the
    // owner's name, and the Remove image button.
    @Test
    fun loaded_showsImageOwnerAndRemove() {
        show(tunnelWith(ImageRemovalState.Idle))
        composeRule.onNodeWithText("Image").assertIsDisplayed()
        composeRule.onNodeWithTag(AdminImageTags.IMAGE).assertIsDisplayed()
        composeRule.onNodeWithTag(AdminImageTags.OWNER)
            .assertTextEquals("Campsite photo · Tunnel Mountain Site 14 · by Daniel Whitehorse")
        composeRule.onNodeWithTag(AdminImageTags.REMOVE_BUTTON).assertIsDisplayed()
        composeRule.onNodeWithText("Remove image").assertIsDisplayed()
    }

    // This checks that tapping Remove image opens the dialog with its title and what is removed.
    @Test
    fun tapRemove_showsDialogWithMessage() {
        var state by mutableStateOf<AdminImageUiState>(tunnelWith(ImageRemovalState.Idle))
        composeRule.setContent {
            TrailsTheme {
                AdminImageContent(
                    state, onBack = {},
                    onRemoveClick = { state = tunnelWith(ImageRemovalState.Confirming) }
                )
            }
        }
        composeRule.onNodeWithTag(AdminImageTags.DIALOG).assertDoesNotExist()
        composeRule.onNodeWithTag(AdminImageTags.REMOVE_BUTTON).performClick()
        composeRule.onNodeWithTag(AdminImageTags.DIALOG).assertIsDisplayed()
        composeRule.onNodeWithText("Remove image?").assertIsDisplayed()
        composeRule.onNodeWithTag(AdminImageTags.DIALOG_MESSAGE).assertTextEquals(
            "It's removed from Tunnel Mountain Site 14 and Daniel Whitehorse is notified. This can't be undone."
        )
    }

    // This checks that Remove in the dialog asks to remove the image.
    @Test
    fun dialogRemove_reportsConfirm() {
        var confirmed = false
        show(tunnelWith(ImageRemovalState.Confirming), onConfirmRemove = { confirmed = true })
        composeRule.onNodeWithTag(AdminImageTags.DIALOG_REMOVE).performClick()
        assertTrue(confirmed)
    }

    // This checks that Cancel in the dialog asks to close it.
    @Test
    fun dialogCancel_reportsDismiss() {
        var dismissed = false
        show(tunnelWith(ImageRemovalState.Confirming), onDismiss = { dismissed = true })
        composeRule.onNodeWithTag(AdminImageTags.DIALOG_CANCEL).performClick()
        assertTrue(dismissed)
    }

    // This checks that while the removal runs the dialog stays open with both buttons disabled.
    @Test
    fun removing_buttonsDisabled() {
        show(tunnelWith(ImageRemovalState.Removing))
        composeRule.onNodeWithTag(AdminImageTags.DIALOG).assertIsDisplayed()
        composeRule.onNodeWithTag(AdminImageTags.DIALOG_CANCEL).assertIsNotEnabled()
        composeRule.onNodeWithTag(AdminImageTags.DIALOG_REMOVE).assertIsNotEnabled()
    }

    // This checks that a failed removal closes the dialog and shows an error.
    @Test
    fun error_isShown() {
        show(tunnelWith(ImageRemovalState.Error))
        composeRule.onNodeWithTag(AdminImageTags.DIALOG).assertDoesNotExist()
        composeRule.onNodeWithTag(AdminImageTags.ERROR).assertIsDisplayed()
        composeRule.onNodeWithText("Couldn't remove this image. Please try again.").assertIsDisplayed()
    }

    // This checks that an image that no longer exists shows a message and no Remove button.
    @Test
    fun notFound_showsMessage() {
        show(AdminImageUiState.NotFound)
        composeRule.onNodeWithTag(AdminImageTags.NOT_FOUND).assertTextEquals("This image no longer exists")
        composeRule.onNodeWithTag(AdminImageTags.REMOVE_BUTTON).assertDoesNotExist()
    }
}
