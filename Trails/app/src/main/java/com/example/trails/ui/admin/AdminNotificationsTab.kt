// OWNER: Zainab (zsaghir) — Admin, Ratings & Policy
// USER STORIES: 03.08.01
// PURPOSE: What the Notifications tab shows in admin mode: every notification sent to anyone, or
//   only the admin's own. Also decides whether the user is acting as an admin.
// Outstanding issues: none.
// AI assistance: Used AI (Claude Code) to help write this file.
package com.example.trails.ui.admin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.trails.R
import com.example.trails.data.AppContainer
import com.example.trails.data.fake.CurrentUser
import com.example.trails.data.model.Role
import com.example.trails.data.model.User
import com.example.trails.data.repository.UserRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/**
 * Whether a user is acting as an admin right now.
 *
 * @param user the user, or null if they have no profile.
 * @return true only if they hold the admin role and are in admin mode.
 */
fun isActingAsAdmin(user: User?): Boolean =
    user != null && Role.ADMIN in user.roles && user.activeMode == Role.ADMIN

/**
 * Watches whether the current user is acting as an admin.
 *
 * @param userId device id of the current user.
 * @param userRepository where user profiles are stored.
 */
class AdminModeViewModel(
    userId: String = CurrentUser.id(),
    userRepository: UserRepository = AppContainer.userRepository
) : ViewModel() {

    /** Null until the profile has loaded; false if it can't be read. */
    val isAdmin: StateFlow<Boolean?> = userRepository.observe(userId)
        .map<User?, Boolean?> { isActingAsAdmin(it) }
        .catch { emit(false) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}

/**
 * The admin's Notifications tab, connected to the log. Starts on everyone's notifications.
 *
 * @param mine draws the admin's own notifications, without a title.
 * @param modifier modifier for the screen.
 * @param viewModel supplies every notification.
 */
@Composable
fun AdminNotificationsTab(
    mine: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: NotificationLogViewModel = viewModel { NotificationLogViewModel() }
) {
    val state by viewModel.state.collectAsState()
    AdminNotificationsContent(
        everyone = {
            NotificationLogBody(
                state = state,
                onQueryChange = viewModel::onQueryChange,
                onFilterChange = viewModel::onFilterChange,
                onOpen = viewModel::onOpen,
                onClose = viewModel::onClose
            )
        },
        mine = mine,
        modifier = modifier
    )
}

/**
 * Stateless layout of the admin's Notifications tab: title, All users / Mine chips, and the
 * selected list. Split out so UI tests can drive it directly.
 *
 * @param everyone draws every notification sent to anyone.
 * @param mine draws the admin's own notifications.
 * @param modifier modifier for the screen.
 */
@Composable
fun AdminNotificationsContent(
    everyone: @Composable () -> Unit,
    mine: @Composable () -> Unit,
    modifier: Modifier = Modifier
) {
    var showMine by rememberSaveable { mutableStateOf(false) }
    Column(modifier.fillMaxSize().testTag(AdminNotificationsTags.SCREEN)) {
        Text(
            stringResource(R.string.shell_notifications_title),
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(16.dp)
        )
        Row(
            Modifier.padding(horizontal = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AdminFilterChip(
                label = stringResource(R.string.admin_notifications_all),
                selected = !showMine,
                onClick = { showMine = false },
                tag = AdminNotificationsTags.ALL
            )
            AdminFilterChip(
                label = stringResource(R.string.admin_notifications_mine),
                selected = showMine,
                onClick = { showMine = true },
                tag = AdminNotificationsTags.MINE
            )
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            if (showMine) mine() else everyone()
        }
    }
}

/**
 * Test tags used by UI tests to find elements on the admin's Notifications tab.
 *
 * @property SCREEN the whole tab.
 * @property ALL the All users chip.
 * @property MINE the Mine chip.
 */
object AdminNotificationsTags {
    const val SCREEN = "admin_notifications_screen"
    const val ALL = "admin_notifications_all"
    const val MINE = "admin_notifications_mine"
}
