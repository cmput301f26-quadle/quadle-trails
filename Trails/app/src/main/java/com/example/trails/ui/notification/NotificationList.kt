// OWNER: Kasey (kcstarlight7)
// USER STORIES: US 01.05.01, US 01.05.02, US 01.07.02
// PURPOSE: To display a list of notifications, fetched from the view model.
//          Was written at first when working on sending notifications for confirmation/cancellation of reservations.
// OUTSTANDING ISSUES: None known.
// bugs were fixed by chitkarsh rathi
// edited by chitkarsh rathi for rolling lottery feature for wow factor

package com.example.trails.ui.notification

import android.text.format.DateUtils
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.example.trails.data.AppContainer
import com.example.trails.data.fake.CurrentUser
import com.example.trails.data.model.Campsite
import com.example.trails.data.model.Notification
import com.example.trails.data.model.NotificationType
import com.example.trails.data.model.ReservationStatus
import com.example.trails.data.model.WaitlistEntry
import com.example.trails.data.model.WaitlistStatus
import com.example.trails.data.model.formatRollingDateTime
import com.example.trails.data.repository.ReservationRepository
import com.example.trails.data.repository.WaitlistRepository
import com.example.trails.ui.common.CampsiteImage
import com.example.trails.ui.lottery.millis
import com.example.trails.ui.profile.rememberCamperGate
import com.example.trails.ui.reservation.ReservationList
import com.example.trails.ui.waitlist.WaitlistRoutes
import com.google.firebase.Timestamp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlin.time.Duration.Companion.milliseconds

/**
 * Class for rendering a list of notifications.
 *
 * @property viewModel Notification view model.
 */
class NotificationList {
    val viewModel = NotificationViewModel()

    /**
     * Checks if the current user has any notifications.
     */
    fun emptyCheck() : Boolean {
        return viewModel.fetchAll(CurrentUser.id()).isEmpty()
    }

    /**
     * Renders a list of notifications of the current user.
     *
     * @param navController An instance of the navigation controller, in order to move to the reservation list screen if needed.
     * @param items The notifications to render; defaults to the ones already loaded for the current user.
     * @param reservationRepository Optional repository to observe active reservations to expire invitation links dynamically.
     */
    @Composable
    fun RenderList(
        navController: NavController,
        items: List<Notification> = viewModel.fetchAll(CurrentUser.id()),
        reservationRepository: ReservationRepository = AppContainer.reservationRepository,
        waitlistRepository: WaitlistRepository = AppContainer.waitlistRepository
    ) {
        // bug fixed by chitkarsh rathi: observe user reservations to expire lottery booking links if already booked
        val userReservations by reservationRepository
            .observeForUser(CurrentUser.id())
            .collectAsState(initial = emptyList())

        val bookedLotteryIds = remember(userReservations) {
            userReservations
                .filter { it.status == ReservationStatus.ACTIVE && !it.lotteryId.isNullOrBlank() }
                .mapNotNull { it.lotteryId }
                .toSet()
        }

        // Booking is a camper action, so an owner or admin is asked to switch first.
        val asCamper = rememberCamperGate(navController)

        // bug fixed by chitkarsh rathi: render all notifications without collapsing identical titles or lottery ids
        Column(modifier = Modifier.fillMaxSize())
        {
            for (item in items) {
                val targetLotteryId = item.lotteryId.ifBlank { item.related?.lotteryId.orEmpty() }
                // rolling lottery feature: treat notifications past their deadline timestamp as expired
                val isTimedOut = item.expiresAt != null && item.expiresAt.toDate().time <= System.currentTimeMillis()
                val isExpired = item.expired ||
                    isTimedOut ||
                    (targetLotteryId.isNotBlank() && bookedLotteryIds.contains(targetLotteryId)) ||
                    item.title.contains("expired", ignoreCase = true) ||
                    item.content.contains("expired", ignoreCase = true)

                when (item.type) {
                    NotificationType.LOTTERY_LOST -> LotteryLostCard(
                        target = item,
                        waitlistRepository = waitlistRepository,
                        toReservations = {
                            navController.navigate(
                                NotificationRoutes.RESERVATION_LIST
                            )
                        }
                    )

                    // bug fixed by chitkarsh rathi: wire lottery single to reserve dates and mark expired if already booked
                    NotificationType.LOTTERY_SINGLE -> LotteryWinCard(
                        target = item,
                        actionButtonText = if (isExpired) "Expired" else "Select Dates",
                        isExpired = isExpired,
                        onActionClick = {
                            if (!isExpired) {
                                val targetCampsiteId = item.campsiteId.ifBlank { item.related?.campsiteId.orEmpty() }
                                if (targetLotteryId.isNotBlank() && targetCampsiteId.isNotBlank()) {
                                    asCamper { navController.navigate(WaitlistRoutes.reserveDates(targetLotteryId, targetCampsiteId)) }
                                } else if (targetLotteryId.isNotBlank()) {
                                    asCamper { navController.navigate(WaitlistRoutes.selectCampsite(targetLotteryId)) }
                                } else {
                                    navController.navigate(NotificationRoutes.RESERVATION_LIST)
                                }
                            }
                        }
                    )

                    // bug fixed by chitkarsh rathi: wire lottery multi to choose site and mark expired if already booked
                    NotificationType.LOTTERY_MULTI -> LotteryWinCard(
                        target = item,
                        actionButtonText = if (isExpired) "Expired" else "Choose Site",
                        isExpired = isExpired,
                        onActionClick = {
                            if (!isExpired) {
                                if (targetLotteryId.isNotBlank()) {
                                    asCamper { navController.navigate(WaitlistRoutes.selectCampsite(targetLotteryId)) }
                                } else {
                                    navController.navigate(NotificationRoutes.RESERVATION_LIST)
                                }
                            }
                        }
                    )

                    NotificationType.RESERVE_CONFIRM -> ReserveCard(item, false) {
                        navController.navigate(
                            NotificationRoutes.RESERVATION_LIST
                        )
                    }

                    NotificationType.RESERVE_CANCEL -> ReserveCard(item, true) {
                        navController.navigate(
                            NotificationRoutes.RESERVATION_LIST
                        )
                    }

                    NotificationType.OWNER_MESSAGE -> LotteryWinCard(item)

                    NotificationType.IMAGE_REMOVED,
                    NotificationType.PROFILE_REMOVED,
                    NotificationType.CAMPSITE_REMOVED,
                    NotificationType.RATING_REMOVED,
                    NotificationType.REVIEW_REMOVED -> LotteryWinCard(item)
                }
            }
        }
    }

    /**
     * Helper function to render a card for a lottery win notification.
     *
     * @param target Notification to render.
     * @param actionButtonText Optional button text for winner booking action.
     * @param isExpired Whether the booking invitation has expired or has already been booked.
     * @param onActionClick Lambda invoked when the winner action button is clicked.
     */
    @Composable
    private fun LotteryWinCard(
        target: Notification,
        actionButtonText: String? = null,
        isExpired: Boolean = false,
        onActionClick: (() -> Unit)? = null
    ) {
        val relativeTime = DateUtils.getRelativeTimeSpanString(target.timestamp.millis() as Long, System.currentTimeMillis(),
            DateUtils.MINUTE_IN_MILLIS)

        OutlinedCard(
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.outlinedCardColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer
            ),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
            modifier = Modifier
                .padding(vertical = 5.dp)
                .fillMaxWidth()
                .padding(horizontal = 10.dp)
        ) {
            Column(modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(top = 15.dp)
                .padding(bottom = 12.dp))
            {
                Row(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = target.title,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        lineHeight = 1.5.em
                    )
                }
                Spacer(modifier = Modifier.size(10.dp))
                Row(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = target.content,
                        fontSize = 12.sp,
                        color = Color.Gray,
                        lineHeight = 2.em
                    )
                }
                Spacer(modifier = Modifier.size(10.dp))
                // bug fixed by chitkarsh rathi: add action button matching figma node 367:2409 to navigate to booking flow
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = buildString {
                            append(relativeTime.toString())
                            if (!isExpired && target.expiresAt != null) {
                                append(" · Respond by ")
                                append(formatRollingDateTime(target.expiresAt.toDate().time))
                            }
                        },
                        fontSize = 12.sp,
                        color = Color.Gray,
                        fontStyle = FontStyle.Italic
                    )
                    if (!actionButtonText.isNullOrBlank() && onActionClick != null) {
                        if (isExpired) {
                            OutlinedButton(
                                shape = RoundedCornerShape(5.dp),
                                border = BorderStroke(1.dp, Color(0xFF666666)),
                                onClick = {},
                                enabled = false,
                                colors = ButtonDefaults.buttonColors(
                                    disabledContainerColor = Color(0xFF2A2A2A),
                                    disabledContentColor = Color(0xFF888888)
                                ),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp),
                                modifier = Modifier.height(30.dp).testTag("lottery_action_button")
                            ) {
                                Text(
                                    text = actionButtonText,
                                    color = Color(0xFF888888),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        } else {
                            OutlinedButton(
                                shape = RoundedCornerShape(5.dp),
                                border = BorderStroke(1.dp, Color(0xFF1EB155)),
                                onClick = onActionClick,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFF1E4234)
                                ),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp),
                                modifier = Modifier.height(30.dp).testTag("lottery_action_button")
                            ) {
                                Text(
                                    text = actionButtonText,
                                    color = Color(0xFF21AB55),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    /**
     * Helper function to render a card for a lottery lost notification.
     *
     * @param target Notification to render.
     * @param toReservations Lambda for the "My Reservations" button.
     */
    @Composable
    private fun LotteryLostCard(
        target: Notification,
        waitlistRepository: WaitlistRepository = AppContainer.waitlistRepository,
        toReservations: () -> Unit
    ) {
        val relativeTime = DateUtils.getRelativeTimeSpanString(target.timestamp.millis() as Long, System.currentTimeMillis(),
            DateUtils.MINUTE_IN_MILLIS)
        // rolling lottery feature: observe waitlist entry for rollingpool notices so camper stays by default or can withdraw
        val isRollingNotice = target.lotteryId.isNotBlank() &&
            (target.expiresAt != null || target.title.contains("Not picked yet", ignoreCase = true))
        val entryState by remember(target.lotteryId) {
            if (isRollingNotice) waitlistRepository.observeEntry(target.lotteryId, CurrentUser.id())
            else kotlinx.coroutines.flow.flowOf(null)
        }.collectAsState(
            initial = WaitlistEntry(
                userId = CurrentUser.id(),
                lotteryId = target.lotteryId,
                status = WaitlistStatus.LOST
            )
        )
        var pulledOutManually by remember(target.lotteryId) { mutableStateOf(false) }
        val scope = rememberCoroutineScope()
        val cutoffClosed = target.expiresAt != null && target.expiresAt.toDate().time <= System.currentTimeMillis()
        val inRollingPool = isRollingNotice && !pulledOutManually && !cutoffClosed &&
            (entryState?.status == WaitlistStatus.LOST || entryState?.status == WaitlistStatus.WAITING)

        OutlinedCard(
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.outlinedCardColors(
                containerColor = MaterialTheme.colorScheme.background
            ),
            border = BorderStroke(
                1.dp,
                if (inRollingPool) Color(0xFF1EB155) else MaterialTheme.colorScheme.error
            ),
            modifier = Modifier
                .padding(vertical = 5.dp)
                .fillMaxWidth()
                .padding(horizontal = 10.dp)
        ) {
            Column(modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(top = 15.dp)
                .padding(bottom = if (isRollingNotice) 12.dp else 5.dp))
            {
                Row(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = target.title,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        lineHeight = 1.5.em
                    )
                }
                Spacer(modifier = Modifier.size(10.dp))
                Row(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = target.content,
                        fontSize = 12.sp,
                        color = Color.Gray,
                        lineHeight = 2.em
                    )
                }
                Spacer(modifier = Modifier.size(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = relativeTime.toString(),
                        fontSize = 12.sp,
                        color = Color.Gray,
                        fontStyle = FontStyle.Italic
                    )
                    if (isRollingNotice) {
                        when {
                            cutoffClosed -> {
                                Text(
                                    text = "Rolling closed",
                                    fontSize = 12.sp,
                                    color = Color(0xFF888888),
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            entryState?.status == WaitlistStatus.WON || entryState?.status == WaitlistStatus.RESERVED -> {
                                Text(
                                    text = "Promoted!",
                                    fontSize = 12.sp,
                                    color = Color(0xFF21AB55),
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            inRollingPool -> {
                                OutlinedButton(
                                    shape = RoundedCornerShape(5.dp),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                                    onClick = {
                                        pulledOutManually = true
                                        scope.launch {
                                            runCatching {
                                                waitlistRepository.leaveWaitlist(target.lotteryId, CurrentUser.id())
                                            }
                                        }
                                    },
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp),
                                    modifier = Modifier.height(30.dp).testTag("rolling_withdraw_button")
                                ) {
                                    Text(
                                        text = "Withdraw",
                                        color = MaterialTheme.colorScheme.error,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                            else -> {
                                Text(
                                    text = "Withdrawn",
                                    fontSize = 12.sp,
                                    color = Color(0xFF888888),
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    /**
     * Helper function to render a card for a reservation notification.
     *
     * @param target Notification to render.
     * @param cancel Whether or not this reservation was canceled, true for canceled, false for active.
     * @param toReservations Lambda for the "My Reservations" button.
     */
    @Composable
    private fun ReserveCard(target: Notification, cancel: Boolean, toReservations: () -> Unit) {
        val relativeTime = DateUtils.getRelativeTimeSpanString(target.timestamp.millis() as Long, System.currentTimeMillis(),
            DateUtils.MINUTE_IN_MILLIS)

        var campsite : Campsite? by remember { mutableStateOf(null) }
        LaunchedEffect(target.related) {
            val campsiteId = target.related?.campsiteId ?: return@LaunchedEffect
            withTimeoutOrNull(10_000L.milliseconds) {
                while (campsite == null) {
                    campsite = AppContainer.campsiteRepository.getById(campsiteId)
                    delay(2_000L.milliseconds)
                }
            }
        }
        val context = LocalContext.current

        val backgroundColor = if (cancel) { MaterialTheme.colorScheme.background } else { MaterialTheme.colorScheme.primaryContainer }
        val borderColor = if (cancel) { MaterialTheme.colorScheme.error } else { MaterialTheme.colorScheme.primary }

        OutlinedCard(
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.outlinedCardColors(
                containerColor = backgroundColor
            ),
            border = BorderStroke(2.dp, borderColor),
            modifier = Modifier
                .padding(vertical = 10.dp)
                .padding(horizontal = 15.dp)
        ) {
            Column(modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(top = 15.dp)
                .padding(bottom = 12.dp))
            {
                Row(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = target.title,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        lineHeight = 1.5.em
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (target.related != null) {
                        // bug fixed by chitkarsh rathi: campsite photo contained with fixed dimensions and rounded corners matching figma 367:3077
                        Column(
                            modifier = Modifier.padding(end = 12.dp)
                        ) {
                            CampsiteImage(
                                url = campsite?.imageUrl,
                                contentDescription = "Image of the campsite",
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .border(
                                        1.dp,
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.3f),
                                        RoundedCornerShape(8.dp)
                                    )
                            )
                        }
                    }
                    Column(
                        modifier = Modifier.weight(1f)
                    ) {
                        Row(modifier = Modifier.fillMaxWidth()) {
                            campsite?.name?.let {
                                Text(
                                    text = it,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold,
                                    lineHeight = 1.5.em
                                )
                            }
                        }
                        Row(modifier = Modifier.fillMaxWidth()) {
                            campsite?.locationName?.let {
                                Text(
                                    text = it,
                                    fontSize = 12.sp,
                                    color = Color.Gray
                                )
                            }
                        }
                        Row(modifier = Modifier.fillMaxWidth()) {
                            target.related?.startDate?.let {
                                Text(
                                    text = "${ReservationList().timestampToString(target.related.startDate, target.related.endDate!!)} · ${daysBetween(target.related.startDate, target.related.endDate)} nights",
                                    fontSize = 12.sp,
                                )
                            }
                        }
                        // bug fixed by chitkarsh rathi: calculate total price fallback if total price is 0.0 or not set
                        val nights = if (target.related?.startDate != null && target.related.endDate != null) daysBetween(target.related.startDate, target.related.endDate) else 1
                        val computedPrice = (campsite?.pricePerNight ?: 0.0) * nights
                        val finalPrice = if ((target.related?.totalPrice ?: 0.0) > 0.0) target.related?.totalPrice ?: 0.0 else computedPrice
                        val priceText = if (finalPrice % 1.0 == 0.0) "$${finalPrice.toInt()} total" else "$${"%.2f".format(finalPrice)} total"
                        val party = target.related?.partySize ?: 1
                        val partyText = if (party == 1) "1 guest" else "$party guests"
                        Row(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = "$partyText · $priceText",
                                fontSize = 12.sp,
                                color = Color.Gray
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        shape = RoundedCornerShape(5.dp),
                        border = BorderStroke(1.dp, Color(0xFF1EB155)),
                        onClick = { toReservations() },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF1E4234)
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                        modifier = Modifier.height(30.dp).testTag("my_reservations")
                    ) {
                        Text(text = "My Reservations", color = Color.White)
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    OutlinedButton(
                        shape = RoundedCornerShape(5.dp),
                        border = BorderStroke(1.dp, Color(0xFF1EB155)),
                        onClick = {
                            target.related?.let { related ->
                                ReservationList().saveCsv(
                                    context = context,
                                    target = related,
                                    campsiteName = campsite?.name ?: "Campsite",
                                )
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                        modifier = Modifier.height(30.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Download,
                            contentDescription = "Download",
                            tint = Color(0xFF21AB55),
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.size(3.dp))
                        Text(text = "CSV", color = Color(0xFF21AB55), fontSize = 12.sp)
                    }
                }
                Row(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = relativeTime.toString(),
                        fontSize = 12.sp,
                        color = Color.Gray,
                        fontStyle = FontStyle.Italic
                    )
                }
            }
        }
    }

    /**
     * Helper function to calculate days between two timestamps.
     * Not private because ReservationList also uses it.
     *
     * @param startDate Start of the date range to calculate.
     * @param endDate End of the date range to calculate.
     *
     * @return Amount of days between the dates, as Int.
     */
    fun daysBetween(startDate: Timestamp, endDate: Timestamp): Int {
        val startInstant = Instant.ofEpochSecond(startDate.seconds, startDate.nanoseconds.toLong())
        val endInstant = Instant.ofEpochSecond(endDate.seconds, endDate.nanoseconds.toLong())
        val dateStarting = startInstant.atZone(ZoneId.systemDefault()).toLocalDate()
        val dateEnding = endInstant.atZone(ZoneId.systemDefault()).toLocalDate()

        return ChronoUnit.DAYS.between(dateStarting, dateEnding).toInt()
    }
}