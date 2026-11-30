// OWNER: Zainab (zsaghir) — Admin, Ratings & Policy
// USER STORIES: 03.06.01, 03.03.01, 03.07.01
// PURPOSE: Controller for the admin's Image page: finds one image by URL with what it belongs to,
//   runs the Remove image flow, and flags the image for policy review.
// Outstanding issues: Storage is listed once when the page opens, not watched live.
// AI assistance: Used AI (Claude Code) to help write this file.
package com.example.trails.ui.admin

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.trails.data.AppContainer
import com.example.trails.data.fake.CurrentUser
import com.example.trails.data.repository.CampsiteRepository
import com.example.trails.data.repository.ImageRepository
import com.example.trails.data.repository.UserRepository
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Controller for [AdminImageScreen].
 *
 * @param imageUrl the URL of the image to show.
 * @param imageRepository where uploaded images are stored.
 * @param campsiteRepository where campsites are stored, to find the campsite using the image.
 * @param userRepository where user profiles are stored, to find the profile or owner.
 * @param removal does the removal itself.
 * @param currentUserId device id of the signed-in admin, saved on their flags.
 * @param flagging saves the admin's flags.
 */
class AdminImageViewModel(
    private val imageUrl: String,
    imageRepository: ImageRepository = AppContainer.imageRepository,
    campsiteRepository: CampsiteRepository = AppContainer.campsiteRepository,
    userRepository: UserRepository = AppContainer.userRepository,
    private val removal: AdminRemoval = AdminRemoval(),
    currentUserId: String = CurrentUser.id(),
    flagging: AdminFlagging = AdminFlagging()
) : ViewModel() {

    private val removalState = MutableStateFlow<ImageRemovalState>(ImageRemovalState.Idle)
    private val removedEvents = Channel<Unit>(Channel.BUFFERED)

    /** The page state; starts as Loading. */
    val state: StateFlow<AdminImageUiState> = combine(
        storedImagesFlow(imageRepository, MutableStateFlow(0)),
        campsiteRepository.observeAll(),
        userRepository.observeAll(),
        removalState
    ) { stored, campsites, users, removal ->
        buildAdminImageState(imageUrl, stored, campsites, users, removal)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AdminImageUiState.Loading)

    private val flagFlow = FlagFlow(viewModelScope, flagging, currentUserId) {
        (state.value as? AdminImageUiState.Loaded)?.let { imageFlagSubject(it.item) }
    }

    /** Where the Flag for policy review flow is. */
    val flagState: StateFlow<FlagState> = flagFlow.state

    /** Emits once each time the image is removed, so the screen can go back to the grid. */
    val removed: Flow<Unit> = removedEvents.receiveAsFlow()

    /** Opens the "Remove image?" dialog; ignored while a removal is running. */
    fun onRemoveClick() {
        if (removalState.value != ImageRemovalState.Removing) removalState.value = ImageRemovalState.Confirming
    }

    /** Closes the dialog after Cancel or a tap outside; ignored while a removal is running. */
    fun onDismiss() {
        if (removalState.value != ImageRemovalState.Removing) removalState.value = ImageRemovalState.Idle
    }

    /** Removes the image after the admin confirmed; ignored while a removal is running. */
    fun onConfirmRemove() {
        if (removalState.value == ImageRemovalState.Removing) return
        removalState.value = ImageRemovalState.Removing
        viewModelScope.launch {
            val result = removal.removeImage(imageUrl)
            if (result.isSuccess) {
                removedEvents.send(Unit)
            } else {
                removalState.value = ImageRemovalState.Error
            }
        }
    }

    /** Opens the "Flag for policy review" dialog; ignored while a flag is being saved. */
    fun onFlagClick() = flagFlow.onClick()

    /**
     * Flags this image for policy review (US 03.07.01); ignored unless the dialog is open.
     *
     * @param rule the app rule the admin chose.
     * @param note the admin's note, possibly blank.
     */
    fun onFlagConfirm(rule: String, note: String) = flagFlow.onConfirm(rule, note)

    /** Closes the flag dialog without saving; ignored while a flag is being saved. */
    fun onFlagDismiss() = flagFlow.onDismiss()
}
