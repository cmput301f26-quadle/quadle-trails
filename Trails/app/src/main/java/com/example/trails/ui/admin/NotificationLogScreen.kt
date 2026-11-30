// OWNER: Zainab (zsaghir) — Admin, Ratings & Policy
// USER STORIES: 03.08.01
// PURPOSE: Admin's read-only log of every notification sent, with search, filter chips and a
//   detail dialog (Figma Scenario 8 · Notification logs).
// Outstanding issues: none.
// AI assistance: Used AI (Claude Code) to help write this file.
package com.example.trails.ui.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.example.trails.R
import com.example.trails.data.fake.TestNotifications
import com.example.trails.data.fake.TestUsers
import com.example.trails.ui.common.TrailsTopBar
import com.example.trails.ui.theme.TrailsTheme

/**
 * Connects [NotificationLogViewModel] to navigation and renders [NotificationLogContent].
 *
 * @param navController used to go back.
 * @param modifier modifier for the screen.
 * @param viewModel supplies the notifications, search text, filter and open notification.
 */
@Composable
fun NotificationLogScreen(
    navController: NavController,
    modifier: Modifier = Modifier,
    viewModel: NotificationLogViewModel = viewModel { NotificationLogViewModel() }
) {
    val state by viewModel.state.collectAsState()
    NotificationLogContent(
        state = state,
        onQueryChange = viewModel::onQueryChange,
        onFilterChange = viewModel::onFilterChange,
        onOpen = viewModel::onOpen,
        onClose = viewModel::onClose,
        onBack = { navController.popBackStack() },
        modifier = modifier
    )
}

/**
 * Stateless Notification logs UI, split out so UI tests can drive it directly.
 *
 * @param state what to show.
 * @param onQueryChange called with the new text when the search field changes.
 * @param onFilterChange called with the chip's filter when a chip is tapped.
 * @param onOpen called with a notification when its card is tapped.
 * @param onClose called when the detail dialog is closed.
 * @param onBack called when the back arrow is tapped.
 * @param modifier modifier for the screen.
 */
@Composable
fun NotificationLogContent(
    state: NotificationLogUiState,
    onQueryChange: (String) -> Unit,
    onFilterChange: (NotificationLogFilter) -> Unit,
    onOpen: (NotificationLogItem) -> Unit,
    onClose: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            TrailsTopBar(
                title = stringResource(R.string.admin_notification_log_title),
                onBack = onBack,
                backTestTag = NotificationLogTags.BACK,
                backContentDescription = stringResource(R.string.admin_notification_log_back)
            )
        }
    ) { padding ->
        NotificationLogBody(state, onQueryChange, onFilterChange, onOpen, onClose, Modifier.padding(padding))
    }
}

/**
 * The log without its top bar, shared by the Notification logs screen and the admin's
 * Notifications tab.
 *
 * @param state what to show.
 * @param onQueryChange called with the new text when the search field changes.
 * @param onFilterChange called with the chip's filter when a chip is tapped.
 * @param onOpen called with a notification when its card is tapped.
 * @param onClose called when the detail dialog is closed.
 * @param modifier modifier for the log.
 */
@Composable
internal fun NotificationLogBody(
    state: NotificationLogUiState,
    onQueryChange: (String) -> Unit,
    onFilterChange: (NotificationLogFilter) -> Unit,
    onOpen: (NotificationLogItem) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp)
    ) {
        when (state) {
            NotificationLogUiState.Loading ->
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(Modifier.testTag(NotificationLogTags.LOADING))
                }
            is NotificationLogUiState.Loaded -> {
                NotificationList(state, onQueryChange, onFilterChange, onOpen)
                state.selected?.let { NotificationDetailDialog(it, onClose) }
            }
        }
    }
}

/** Search, filter chips, count line and the cards (or an empty / no-match message). */
@Composable
private fun NotificationList(
    state: NotificationLogUiState.Loaded,
    onQueryChange: (String) -> Unit,
    onFilterChange: (NotificationLogFilter) -> Unit,
    onOpen: (NotificationLogItem) -> Unit
) {
    OutlinedTextField(
        value = state.query,
        onValueChange = onQueryChange,
        placeholder = { Text(stringResource(R.string.admin_notification_log_search_hint)) },
        singleLine = true,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(NotificationLogTags.SEARCH)
    )
    Row(
        Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        NotificationLogFilter.entries.forEach { filter ->
            AdminFilterChip(
                label = stringResource(filterLabel(filter)),
                selected = filter == state.filter,
                onClick = { onFilterChange(filter) },
                tag = NotificationLogTags.chip(filter)
            )
        }
    }
    Text(
        state.countLine,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .padding(bottom = 12.dp)
            .testTag(NotificationLogTags.COUNT)
    )
    when {
        state.totalCount == 0 ->
            Message(stringResource(R.string.admin_notification_log_empty), NotificationLogTags.EMPTY)
        state.items.isEmpty() ->
            Message(stringResource(R.string.admin_notification_log_no_match), NotificationLogTags.NO_MATCH)
        else -> LazyColumn(
            modifier = Modifier.testTag(NotificationLogTags.LIST),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(bottom = 16.dp)
        ) {
            // Notifications carry no id, so cards are identified by position.
            itemsIndexed(state.items) { index, item ->
                NotificationCard(item, NotificationLogTags.item(index), onClick = { onOpen(item) })
            }
        }
    }
}

/** String resource for a chip's label. */
private fun filterLabel(filter: NotificationLogFilter): Int = when (filter) {
    NotificationLogFilter.ALL -> R.string.admin_notification_log_filter_all
    NotificationLogFilter.LOTTERY -> R.string.admin_notification_log_filter_lottery
    NotificationLogFilter.BOOKING -> R.string.admin_notification_log_filter_booking
    NotificationLogFilter.OWNER_MESSAGES -> R.string.admin_notification_log_filter_owner_messages
    NotificationLogFilter.MODERATION -> R.string.admin_notification_log_filter_moderation
}

/** Card: title, recipient and content on the left, type chip and time on the right. */
@Composable
private fun NotificationCard(item: NotificationLogItem, tag: String, onClick: () -> Unit) {
    OutlinedCard(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(tag)
    ) {
        Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    item.notification.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    stringResource(R.string.admin_notification_log_recipient, item.recipientName),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                // Booking notifications are stored with no content.
                if (item.notification.content.isNotBlank()) {
                    Text(
                        item.notification.content,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                TypeChip(item.typeLabel)
                Text(
                    item.timeLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/** Small outlined pill with the notification's type; smaller than AdminChip so it fits a card. */
@Composable
private fun TypeChip(label: String) {
    Text(
        label,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier
            .border(1.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(50))
            .padding(horizontal = 8.dp, vertical = 3.dp)
    )
}

/** Read-only dialog with one notification in full; Close is its only button. */
@Composable
private fun NotificationDetailDialog(item: NotificationLogItem, onClose: () -> Unit) {
    val notification = item.notification
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(notification.title) },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TypeChip(item.typeLabel)
                Text(stringResource(R.string.admin_notification_log_recipient, item.recipientName))
                Text(fullTimeLabel(notification.timestamp))
                reservationDatesLabel(notification.related)?.let {
                    Text(stringResource(R.string.admin_notification_log_dates, it))
                }
                if (notification.content.isNotBlank()) {
                    Text(notification.content, color = MaterialTheme.colorScheme.onSurface)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onClose, modifier = Modifier.testTag(NotificationLogTags.DETAIL_CLOSE)) {
                Text(stringResource(R.string.admin_notification_log_close))
            }
        },
        modifier = Modifier.testTag(NotificationLogTags.DETAIL)
    )
}

/** Centred message used for the empty and no-match states. */
@Composable
private fun Message(text: String, tag: String) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(text, modifier = Modifier.testTag(tag))
    }
}

/**
 * Test tags used by UI tests to find elements on this screen.
 *
 * @property BACK the back arrow.
 * @property SEARCH the search field.
 * @property COUNT the count line.
 * @property LIST the list of cards.
 * @property EMPTY the message shown when there are no notifications.
 * @property NO_MATCH the message shown when no notification matches.
 * @property LOADING the spinner.
 * @property DETAIL the detail dialog.
 * @property DETAIL_CLOSE the dialog's Close button.
 */
object NotificationLogTags {
    const val BACK = "notification_log_back"
    const val SEARCH = "notification_log_search"
    const val COUNT = "notification_log_count"
    const val LIST = "notification_log_list"
    const val EMPTY = "notification_log_empty"
    const val NO_MATCH = "notification_log_no_match"
    const val LOADING = "notification_log_loading"
    const val DETAIL = "notification_log_detail"
    const val DETAIL_CLOSE = "notification_log_detail_close"

    /**
     * Tag for one filter chip.
     *
     * @param filter the chip's filter.
     * @return the chip's test tag.
     */
    fun chip(filter: NotificationLogFilter) = "notification_log_chip_${filter.name}"

    /**
     * Tag for one card.
     *
     * @param index the card's position in the list, from 0.
     * @return the card's test tag.
     */
    fun item(index: Int) = "notification_log_item_$index"
}

/** Design-time preview with the sample notifications, for comparing against Scenario 8. */
@Preview(showBackground = true, heightDp = 800)
@Composable
private fun NotificationLogContentPreview() {
    TrailsTheme {
        NotificationLogContent(
            state = buildNotificationLogState(
                TestNotifications.getAll(), TestUsers.all, "", NotificationLogFilter.ALL
            ),
            onQueryChange = {}, onFilterChange = {}, onOpen = {}, onClose = {}, onBack = {}
        )
    }
}

/** Design-time preview with the detail dialog open. */
@Preview(showBackground = true, heightDp = 800)
@Composable
private fun NotificationLogDetailPreview() {
    val log = buildNotificationLogState(
        TestNotifications.getAll(), TestUsers.all, "", NotificationLogFilter.ALL
    )
    TrailsTheme {
        NotificationLogContent(
            state = log.copy(selected = log.items.first()),
            onQueryChange = {}, onFilterChange = {}, onOpen = {}, onClose = {}, onBack = {}
        )
    }
}
