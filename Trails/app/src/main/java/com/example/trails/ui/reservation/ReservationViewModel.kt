// OWNER: Kasey (kcstarlight7)
// USER STORIES: US 01.05.01, US 01.05.02, US 01.06.01, US 01.07.01, US 01.07.02
// PURPOSE: To handle anything related to reservations, including
// - getting a list of one user's reservations
// - watching the list and send the correct notification(s) when change(s) happen
// OUTSTANDING ISSUES: None known.
// Bug fix (Ibrahim, written in assistance with Claude AI by Anthropic): confirmation and
// cancellation notifications are sent once per reservation (keyed send), so extra copies of
// this view model or app restarts no longer send duplicates.

package com.example.trails.ui.reservation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.trails.data.AppContainer
import com.example.trails.data.fake.CurrentUser
import com.example.trails.data.model.Notification
import com.example.trails.data.model.NotificationType
import com.example.trails.data.model.Reservation
import com.example.trails.data.model.ReservationStatus
import com.example.trails.data.repository.ReservationRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.runningFold
import kotlinx.coroutines.launch

/**
 * View model class for reservations.
 *
 * When initialized, will check current list of reservations in the repository, and if anything is changed, send the corresponding notification.
 *
 * @param repository The reservation repository to use.
 * @property currentList The current list of reservations that this model is aware of.
 */
class ReservationViewModel(
    private val repository: ReservationRepository = AppContainer.reservationRepository
) : ViewModel() {
    var currentList : List<Reservation> = listOf()

    /**
     * To emit a flow of reservations of the current user.
     */
    fun userReserveListener() : Flow<List<Reservation>> {
        return repository.observeForUser(CurrentUser.id())
    }

    /**
     * Sends one notification of this [kind] for [item], ever: the notification's id is
     * "reservation-<kind>-<reservation id>", so a second send (another copy of this view
     * model, a relaunch) finds it and stops. Skipped if the user opted out (US 01.10.01).
     */
    private suspend fun notifyOnce(item: Reservation, kind: String, title: String, type: NotificationType) {
        val userId = CurrentUser.id()
        if (userId.isBlank() || item.id.isBlank()) return
        // a confirmation sent before this fix (unkeyed) still counts
        if (kind == "confirm" && !AppContainer.notificationRepository.checkNotif(item)) return
        if (AppContainer.userRepository.getById(userId)?.notificationsOptOut == true) return
        AppContainer.notificationRepository.sendOnce(
            "reservation-$kind-${item.id}",
            Notification(recipient = userId, title = title, type = type, related = item)
        )
    }

    init {
        val reserveList = repository.observeForUser(CurrentUser.id())

        viewModelScope.launch {
            reserveList
                .distinctUntilChanged()
                .runningFold(emptyList<Reservation>() to emptyList<Reservation>()) { (_, previous), current ->
                    previous to current
                }
                .drop(1)
                .collect { (oldList, newList) ->
                    val added = newList - oldList.toSet()
                    val removed = oldList - newList.toSet()
                    currentList = newList
                    for (item in added) {
                        try {
                            if (item.status == ReservationStatus.ACTIVE) {
                                notifyOnce(item, "confirm", "Reservation Confirmed", NotificationType.RESERVE_CONFIRM)
                            } else if (item.status == ReservationStatus.CANCELLED) {
                                notifyOnce(item, "cancel", "Reservation Cancelled", NotificationType.RESERVE_CANCEL)
                            }
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Exception) {
                            // offline or refused: try again on the next change
                        }
                    }
                }
        }
    }
}