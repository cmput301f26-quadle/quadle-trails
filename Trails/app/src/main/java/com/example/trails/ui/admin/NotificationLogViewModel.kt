// OWNER: Zainab (zsaghir) — Admin, Ratings & Policy
// USER STORIES: 03.08.01
// PURPOSE: Controller for the admin's Notification logs screen: combines every notification and
//   user with the search text, filter chip and open notification.
// Outstanding issues: a failed Firestore read shows as an empty log, not as an error.
// AI assistance: Used AI (Claude Code) to help write this file.
package com.example.trails.ui.admin

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.trails.data.AppContainer
import com.example.trails.data.repository.NotificationRepository
import com.example.trails.data.repository.UserRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

/**
 * Controller for [NotificationLogScreen]. It only reads: the log can't be edited or deleted.
 *
 * @param notificationRepository where notifications are stored.
 * @param userRepository where user profiles are stored, used for recipient names.
 */
class NotificationLogViewModel(
    notificationRepository: NotificationRepository = AppContainer.notificationRepository,
    userRepository: UserRepository = AppContainer.userRepository
) : ViewModel() {

    private val query = MutableStateFlow("")
    private val filter = MutableStateFlow(NotificationLogFilter.ALL)
    private val selected = MutableStateFlow<NotificationLogItem?>(null)

    /** The screen state; Loading until notifications and users have both loaded. */
    val state: StateFlow<NotificationLogUiState> = combine(
        notificationRepository.observeAll(),
        userRepository.observeAll(),
        query,
        filter,
        selected,
        ::buildNotificationLogState
    ).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), NotificationLogUiState.Loading)

    /**
     * Updates the search text; the list re-filters immediately.
     *
     * @param newQuery the new search text.
     */
    fun onQueryChange(newQuery: String) {
        query.value = newQuery
    }

    /**
     * Selects a filter chip; the list re-filters immediately.
     *
     * @param newFilter the chip's filter.
     */
    fun onFilterChange(newFilter: NotificationLogFilter) {
        filter.value = newFilter
    }

    /**
     * Opens the detail dialog for a notification.
     *
     * @param item the card that was tapped.
     */
    fun onOpen(item: NotificationLogItem) {
        selected.value = item
    }

    /** Closes the detail dialog. */
    fun onClose() {
        selected.value = null
    }
}
