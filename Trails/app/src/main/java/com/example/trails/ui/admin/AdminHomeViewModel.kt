// OWNER: Zainab (zsaghir) — Admin, Ratings & Policy
// USER STORIES: 03.04.01, 03.05.01, 03.07.01, 03.08.01, 03.06.01, 03.03.01
// PURPOSE: Controller for the admin's home screen: combines the signed-in admin, campsites, users,
//   policy reports, notifications and stored images into the greeting, the counts and the Needs
//   review card.
// Outstanding issues: the greeting's hour is read when the data changes, so it
//   doesn't switch from "morning" to "afternoon" while the screen sits open. Every notification
//   is loaded to count this week's, which is fine at this app's size. Storage is
//   listed when the screen starts watching, so the Images count catches up with a removal
//   only once the screen has been away for more than 5 seconds.
// AI assistance: Used AI (Claude Code) to help write this file.
package com.example.trails.ui.admin

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.trails.data.AppContainer
import com.example.trails.data.fake.CurrentUser
import com.example.trails.data.repository.CampsiteRepository
import com.example.trails.data.repository.ImageRepository
import com.example.trails.data.repository.NotificationRepository
import com.example.trails.data.repository.ReportRepository
import com.example.trails.data.repository.UserRepository
import com.google.firebase.Timestamp
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.util.Calendar

/**
 * Controller for [AdminHomeScreen]: combines the signed-in admin, every campsite, every user,
 * every policy report, every notification and every stored image.
 *
 * @param campsiteRepository where campsites are stored, counted for the Campsites tile.
 * @param userRepository where user profiles are stored, for the admin's name and the Profiles tile.
 * @param reportRepository where policy reports are stored, counted for the Needs review card.
 * @param currentUserId device id of the signed-in admin.
 * @param currentHour returns the current hour of the day, 0–23; replaceable for tests.
 * @param now returns the current time, for the report window and oldest report's age; replaceable for tests.
 * @param notificationRepository where notifications are stored, counted for the Notification logs card.
 * @param imageRepository where uploaded images are stored, counted for the Images tile.
 */
class AdminHomeViewModel(
    campsiteRepository: CampsiteRepository = AppContainer.campsiteRepository,
    userRepository: UserRepository = AppContainer.userRepository,
    reportRepository: ReportRepository = AppContainer.reportRepository,
    currentUserId: String = CurrentUser.id(),
    currentHour: () -> Int = { Calendar.getInstance().get(Calendar.HOUR_OF_DAY) },
    now: () -> Timestamp = { Timestamp.now() },
    notificationRepository: NotificationRepository = AppContainer.notificationRepository,
    imageRepository: ImageRepository = AppContainer.imageRepository
) : ViewModel() {

    /** The screen state; null while the first load is in progress. */
    val state: StateFlow<AdminHomeUiState?> = combine(
        userRepository.observe(currentUserId),
        campsiteRepository.observeAll(),
        userRepository.observeAll(),
        // combine() takes at most five typed flows, so reports and notifications share one.
        combine(reportRepository.observeAll(), notificationRepository.observeAll()) { reports, notifications ->
            reports to notifications
        },
        storedImagesFlow(imageRepository, MutableStateFlow(0))
    ) { user, campsites, users, (reports, notifications), stored ->
        buildAdminHomeState(
            user, campsites, users, currentHour(), reports, now(),
            notifications = notifications, storedImages = stored
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}
