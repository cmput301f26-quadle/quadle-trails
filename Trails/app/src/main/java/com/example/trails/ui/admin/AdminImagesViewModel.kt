// OWNER: Zainab (zsaghir) — Admin, Ratings & Policy
// USER STORIES: 03.06.01, 03.03.01
// PURPOSE: Controller for the admin's Images screen: combines every stored image, campsite and
//   user with the selected filter chip, and re-lists Storage after an image is removed.
// Outstanding issues: Storage is listed once (and again on refresh), not watched live; if the
//   listing fails the screen shows only images a campsite or profile uses, with no error.
// AI assistance: Used AI (Claude Code) to help write this file.
package com.example.trails.ui.admin

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.trails.data.AppContainer
import com.example.trails.data.repository.CampsiteRepository
import com.example.trails.data.repository.ImageRepository
import com.example.trails.data.repository.StoredImage
import com.example.trails.data.repository.UserRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/**
 * Lists Storage each time [refreshes] emits. A failed listing gives an empty list, so images a
 * campsite or profile uses are still shown. Shared by the Images, Image and Admin home controllers.
 *
 * @param imageRepository where uploaded images are stored.
 * @param refreshes emits once per listing wanted; a StateFlow lists immediately.
 * @return a flow of every stored image, one list per emission of [refreshes].
 */
internal fun storedImagesFlow(imageRepository: ImageRepository, refreshes: Flow<Int>): Flow<List<StoredImage>> =
    refreshes.map { runCatching { imageRepository.listAll() }.getOrElse { emptyList() } }

/**
 * Controller for [AdminImagesScreen].
 *
 * @param imageRepository where uploaded images are stored.
 * @param campsiteRepository where campsites are stored, to label campsite photos.
 * @param userRepository where user profiles are stored, to label profile photos and owners.
 */
class AdminImagesViewModel(
    imageRepository: ImageRepository = AppContainer.imageRepository,
    campsiteRepository: CampsiteRepository = AppContainer.campsiteRepository,
    userRepository: UserRepository = AppContainer.userRepository
) : ViewModel() {

    private val refreshes = MutableStateFlow(0)
    private val filter = MutableStateFlow(ImageFilter.ALL)

    /** The screen state; starts as Loading. */
    val state: StateFlow<AdminImagesUiState> = combine(
        storedImagesFlow(imageRepository, refreshes),
        campsiteRepository.observeAll(),
        userRepository.observeAll(),
        filter
    ) { stored, campsites, users, filter ->
        buildAdminImagesState(stored, campsites, users, filter)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AdminImagesUiState.Loading)

    /**
     * Selects a filter chip; the grid re-filters immediately.
     *
     * @param newFilter the chip tapped.
     */
    fun onFilterChange(newFilter: ImageFilter) {
        filter.value = newFilter
    }

    /** Lists Storage again, e.g. after an image was removed on the Image page. */
    fun refresh() {
        refreshes.value++
    }
}
