// UI Controller component displaying campsite rules agreement and confirmed reservation creation (MVVM pattern).
// implements US 01.04.01, US 01.04.02, US 02.11.01
// Outstanding issues: None
// OWNER: Chitkarsh (chitkarshrathi) — Waitlist & Booking
// bugs were fixed by chitkarsh rathi
package com.example.trails.ui.waitlist

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Policy
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.example.trails.data.AppContainer
import com.example.trails.data.fake.CurrentUser
import com.example.trails.data.model.Campsite
import com.example.trails.data.model.Collections
import com.example.trails.data.model.Reservation
import com.example.trails.data.model.ReservationContact
import com.example.trails.data.model.ReservationStatus
import com.example.trails.data.model.WaitlistStatus
import com.example.trails.data.repository.CampsiteRepository
import com.example.trails.data.repository.ReservationContactRepository
import com.example.trails.data.repository.ReservationRepository
import com.example.trails.data.repository.WaitlistRepository
import com.example.trails.ui.campsite.bookedDayKeys
import com.example.trails.ui.campsite.dayKeyToTimestamp
import com.example.trails.ui.campsite.formatStayDates
import com.example.trails.ui.campsite.todayKey
import com.example.trails.ui.common.CampsiteImage
import com.example.trails.ui.common.TrailsTopBar
import com.example.trails.ui.discovery.DiscoveryRoutes
import com.example.trails.ui.mascot.LocalMascotGuide
import com.example.trails.ui.mascot.MascotTip
import com.example.trails.ui.navigation.ShellRoutes
import com.example.trails.ui.notification.NotificationRoutes
import com.example.trails.ui.notification.lotteryResultKey
import com.example.trails.ui.theme.Ember
import com.example.trails.ui.theme.Forest
import com.example.trails.ui.theme.Mist
import com.example.trails.ui.theme.Moss
import com.example.trails.ui.theme.Night
import com.example.trails.ui.theme.NightSurface
import com.example.trails.ui.theme.TrailGreen
import com.example.trails.ui.theme.TrailsTheme
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.util.Date
import java.util.Locale
import java.util.UUID

// standard embedded scrollable rules section matching story 02.11.01
/**
 * Scrollable card and agreement checkbox presenting campsite rules and cancellation policy.
 *
 * Observes [rulesText], [cancellationPolicy], and [isChecked].
 * Triggers [onCheckedChange] when the user toggles the acceptance checkbox.
 *
 * @param rulesText rules text retrieved from the campsite document.
 * @param cancellationPolicy cancellation policy text from the campsite.
 * @param isChecked whether the user has checked the agreement checkbox.
 * @param onCheckedChange callback triggered when the checkbox state changes.
 * @param modifier optional [Modifier] for layout adjustments.
 */
@Composable
fun RulesAgreementSection(
    rulesText: String,
    cancellationPolicy: String = "",
    isChecked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val scrollState = rememberScrollState()

    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = "Campsite Rules & Policies",
            style = MaterialTheme.typography.titleMedium,
            color = Color.White,
            modifier = Modifier.padding(bottom = 8.dp)
        )

        // scrollable card displaying house rules and cancellation policy
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 200.dp)
                .background(NightSurface, RoundedCornerShape(8.dp))
                .border(1.dp, Moss, RoundedCornerShape(8.dp))
                .padding(12.dp)
                .verticalScroll(scrollState)
        ) {
            Column {
                if (rulesText.isNotBlank()) {
                    RuleRow(
                        icon = Icons.Default.Policy,
                        title = "Campsite Rules",
                        detail = rulesText
                    )
                }
                if (cancellationPolicy.isNotBlank()) {
                    if (rulesText.isNotBlank()) {
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                    RuleRow(
                        icon = Icons.Default.AccessTime,
                        title = "Cancellation Policy",
                        detail = cancellationPolicy
                    )
                }
                if (rulesText.isBlank() && cancellationPolicy.isBlank()) {
                    Text(
                        text = "Standard park guidelines apply. Treat the campsite with care and respect fellow campers.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Mist
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // checkbox agreement row
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(vertical = 4.dp)
        ) {
            Checkbox(
                checked = isChecked,
                onCheckedChange = onCheckedChange,
                modifier = Modifier.testTag("rules_checkbox"),
                colors = CheckboxDefaults.colors(
                    checkedColor = TrailGreen,
                    checkmarkColor = Night,
                    uncheckedColor = Mist
                )
            )
            Spacer(modifier = Modifier.width(6.dp))
            Column {
                Text(
                    text = "I have read and agree to the campsite rules",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White
                )
                if (isChecked) {
                    Text(
                        text = "Rules accepted. You can now confirm your reservation.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TrailGreen,
                        fontSize = 12.sp
                    )
                } else {
                    Text(
                        text = "Agree to the campsite rules to confirm your reservation.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Mist,
                        fontSize = 12.sp
                    )
                }
            }
        }
    }
}

// helper row for displaying a single rule with icon
// ai helped scaffold this icon and text row helper
@Composable
private fun RuleRow(
    icon: ImageVector,
    title: String,
    detail: String,
    modifier: Modifier = Modifier
) {
    Row(modifier = modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = TrailGreen,
            modifier = Modifier.padding(top = 2.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Column {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                color = Color.White
            )
            Text(
                text = detail,
                style = MaterialTheme.typography.bodySmall,
                color = Mist
            )
        }
    }
}

// screen for confirming reservation with embedded rules agreement section

/**
 * Screen enabling an entrant to review campsite rules, booking summary, and confirm their reservation.
 *
 * Observes asynchronous retrieval of campsite rules and cancellation policy, as well as submission state.
 * Triggers back navigation via [navController] upon cancellation or successful confirmation.
 *
 * @param navController navigation controller for screen transitions.
 * @param campsiteId identifier of the campsite being reserved.
 * @param lotteryId optional identifier of the lottery won.
 * @param startDayKey optional start date day key.
 * @param endDayKey optional end date day key.
 * @param guests party size for the reservation.
 * @param contact who the owner should contact; null when the booking did not ask.
 * @param modifier optional [Modifier] for screen styling.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConfirmReservationScreen(
    navController: NavController,
    campsiteId: String,
    lotteryId: String? = null,
    startDayKey: Long? = null,
    endDayKey: Long? = null,
    guests: Int = 1,
    contact: BookingContact? = null,
    modifier: Modifier = Modifier,
    campsiteRepository: CampsiteRepository = AppContainer.campsiteRepository,
    reservationRepository: ReservationRepository = AppContainer.reservationRepository,
    waitlistRepository: WaitlistRepository = AppContainer.waitlistRepository,
    contactRepository: ReservationContactRepository = AppContainer.reservationContactRepository
) {
    // One id for every attempt, so a retry never leaves a second set of contact details behind.
    val guide = LocalMascotGuide.current
    val reservationId = rememberSaveable { UUID.randomUUID().toString() }
    var isChecked by remember { mutableStateOf(false) }
    var isSubmitting by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var campsite by remember { mutableStateOf<Campsite?>(null) }
    var campsiteRules by remember { mutableStateOf("Loading rules...") }
    var campsiteCancellation by remember { mutableStateOf("") }
    val coroutineScope = rememberCoroutineScope()

    val today = remember { todayKey() }
    val startKey = startDayKey ?: today
    val endKey = endDayKey ?: startKey
    val nights = ((endKey - startKey) + 1).coerceAtLeast(1)
    val pricePerNight = campsite?.pricePerNight ?: 0.0
    val totalPrice = pricePerNight * nights

    LaunchedEffect(campsiteId) {
        try {
            val site = campsiteRepository.getById(campsiteId)
            campsite = site
            campsiteRules = site?.rules ?: "No rules available."
            campsiteCancellation = site?.cancellationPolicy ?: ""
        } catch (_: Exception) {
            campsiteRules = "No rules available."
            campsiteCancellation = ""
        }
    }

    Scaffold(
        topBar = {
            TrailsTopBar(
                title = "Confirm Reservation",
                onBack = { navController.popBackStack() },
                backTestTag = "confirm_reservation_back_button"
            )
        },
        bottomBar = {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = NightSurface,
                shadowElevation = 8.dp
            ) {
                Box(modifier = Modifier.padding(16.dp)) {
                    Button(
                        onClick = {
                            if (isSubmitting) return@Button
                            if (contact != null && !contact.isComplete) {
                                errorMessage = "Your contact details are missing. Go back and fill them in."
                                return@Button
                            }
                            isSubmitting = true
                            coroutineScope.launch {
                                try {
                                    val currentUserId = CurrentUser.id()
                                    val targetLotteryId = lotteryId?.ifBlank { null }
                                        ?: campsite?.activeLotteryId?.ifBlank { null }
                                    val now = Timestamp.now()
                                    val startTimestamp = dayKeyToTimestamp(startKey)
                                    val endTimestamp = dayKeyToTimestamp(endKey)

                                    // Check if user already has an active reservation for overlapping dates
                                    val userReservations = try {
                                        reservationRepository.observeForUser(currentUserId).first()
                                    } catch (_: Exception) {
                                        emptyList()
                                    }

                                    val hasConflict = userReservations.any { existing ->
                                        // a retry must not trip over the booking its first attempt saved
                                        existing.id != reservationId &&
                                            existing.status == ReservationStatus.ACTIVE &&
                                            existing.startDate != null &&
                                            existing.endDate != null &&
                                            maxOf(existing.startDate.seconds, startTimestamp.seconds) <= minOf(existing.endDate.seconds, endTimestamp.seconds)
                                    }

                                    if (hasConflict) {
                                        errorMessage = "You already have an active reservation for overlapping dates."
                                        isSubmitting = false
                                        return@launch
                                    }

                                    // another winner may have booked these days since they were picked
                                    val booked = reservationRepository.observeForCampsite(campsiteId).first()
                                        .filter { it.id != reservationId }
                                    if (bookedDayKeys(booked, campsiteId).any { it in startKey..endKey }) {
                                        errorMessage = "Some of these dates were just booked. Go back and pick others."
                                        return@launch
                                    }

                                    // bug fixed by chitkarsh rathi: calculate final price dynamically to avoid 0 price race condition
                                    val resolvedSite = campsite ?: campsiteRepository.getById(campsiteId)
                                    val resolvedNightlyRate = resolvedSite?.pricePerNight ?: pricePerNight
                                    val computedTotal = resolvedNightlyRate * nights
                                    val finalTotal = if (computedTotal > 0) computedTotal else totalPrice

                                    // create and persist confirmed reservation (story 02.11.01)
                                    val newReservation = Reservation(
                                        id = reservationId,
                                        userId = currentUserId,
                                        campsiteId = campsiteId,
                                        lotteryId = targetLotteryId,
                                        partySize = guests,
                                        startDate = dayKeyToTimestamp(startKey),
                                        endDate = dayKeyToTimestamp(endKey),
                                        totalPrice = finalTotal,
                                        rulesAccepted = true,
                                        rulesAcceptedAt = now,
                                        createdAt = now,
                                        status = ReservationStatus.ACTIVE
                                    )
                                    // Contact first: a confirmed booking always has someone to contact.
                                    if (contact != null) {
                                        contactRepository.save(
                                            ReservationContact(
                                                reservationId = reservationId,
                                                userId = currentUserId,
                                                ownerId = resolvedSite?.ownerId.orEmpty(),
                                                name = contact.name.trim(),
                                                email = contact.email.trim(),
                                                phone = contact.phone.trim()
                                            )
                                        )
                                    }
                                    reservationRepository.save(newReservation)
                                    guide?.announce(MascotTip.BOOKED)

                                    // bug fixed by chitkarsh rathi: update waitlist status and expire invitation link in firestore
                                    if (!targetLotteryId.isNullOrBlank()) {
                                        waitlistRepository.updateStatus(
                                            lotteryId = targetLotteryId,
                                            userId = currentUserId,
                                            status = WaitlistStatus.RESERVED
                                        )
                                        try {
                                            val notifKey = lotteryResultKey(targetLotteryId, currentUserId)
                                            FirebaseFirestore.getInstance().collection(Collections.NOTIFICATIONS).document(notifKey)
                                                .update(
                                                    mapOf(
                                                        "expired" to true,
                                                        "title" to "Lottery Won (Invitation Expired)",
                                                        "content" to "Invitation expired: reservation confirmed."
                                                    )
                                                ).await()
                                        } catch (_: Exception) {}
                                    }

                                    // bug fixed by chitkarsh rathi: return cleanly from booking flow back to notifications or reservations
                                    if (!navController.popBackStack(ShellRoutes.NOTIFICATIONS, inclusive = false)) {
                                        if (!navController.popBackStack(NotificationRoutes.RESERVATION_LIST, inclusive = false)) {
                                            // from My lotteries: skip the date screens, which now say "expired"
                                            if (!navController.popBackStack(DiscoveryRoutes.BROWSE, inclusive = false)) {
                                                navController.popBackStack()
                                            }
                                        }
                                    }
                                } catch (e: Exception) {
                                    // bug fixed by chitkarsh rathi: show user error message on failure
                                    errorMessage = e.message ?: "Failed to confirm reservation. Please check your network connection."
                                } finally {
                                    isSubmitting = false
                                }
                            }
                        },
                        // bug fixed by chitkarsh rathi: button enabled only when campsite is loaded to avoid 0 price race condition
                        enabled = isChecked && !isSubmitting && campsite != null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("confirm_reservation_button"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = TrailGreen,
                            contentColor = Night,
                            disabledContainerColor = Forest,
                            disabledContentColor = Mist.copy(alpha = 0.5f)
                        ),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = "Confirm Reservation",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        },
        containerColor = Night
    ) { innerPadding ->
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
        ) {
            Spacer(modifier = Modifier.height(16.dp))

            if (!errorMessage.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Ember.copy(alpha = 0.15f), RoundedCornerShape(8.dp))
                        .border(1.dp, Ember, RoundedCornerShape(8.dp))
                        .padding(12.dp)
                        .testTag("confirm_reservation_error_banner")
                ) {
                    // bug fixed by chitkarsh rathi: replace force unwrap with safe string call
                    Text(
                        text = errorMessage.orEmpty(),
                        color = Ember,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
            }

            // Booking summary card matching Figma node 367:2870
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(NightSurface, RoundedCornerShape(8.dp))
                    .border(1.dp, Moss, RoundedCornerShape(8.dp))
                    .padding(12.dp)
                    .testTag("confirm_booking_summary_card")
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val imageUrl = campsite?.imageUrl
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(Forest)
                    ) {
                        CampsiteImage(imageUrl, Modifier.fillMaxSize(), contentDescription = campsite?.name)
                    }

                    Spacer(modifier = Modifier.width(10.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = campsite?.name ?: "Loading...",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White
                        )
                        Text(
                            text = campsite?.locationName.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = Mist
                        )
                        if (pricePerNight > 0) {
                            Text(
                                text = "$${pricePerNight.toInt()} / night",
                                style = MaterialTheme.typography.labelMedium,
                                color = TrailGreen
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Stay details rows
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(text = "Dates", style = MaterialTheme.typography.bodySmall, color = Mist)
                    Text(
                        text = "${formatStayDates(startKey, endKey)} · $nights night${if (nights > 1) "s" else ""}",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = Color.White
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(text = "Guests", style = MaterialTheme.typography.bodySmall, color = Mist)
                    Text(
                        text = "$guests guest${if (guests > 1) "s" else ""}",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = Color.White
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(text = "Total", style = MaterialTheme.typography.bodySmall, color = Mist)
                    Text(
                        text = "$${totalPrice.toInt()}",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // embedded rules section (story 02.11.01)
            RulesAgreementSection(
                rulesText = campsiteRules,
                cancellationPolicy = campsiteCancellation,
                isChecked = isChecked,
                onCheckedChange = { isChecked = it }
            )

            // Feedback helper text
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = if (isChecked) {
                    "Rules accepted. You can now confirm your reservation."
                } else {
                    "You must review and accept the campsite rules."
                },
                style = MaterialTheme.typography.bodySmall,
                color = if (isChecked) TrailGreen else Mist.copy(alpha = 0.7f),
                modifier = Modifier.padding(start = 4.dp)
            )

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

// preview of rules agreement section with policies and checkbox
@Preview(showBackground = true, backgroundColor = 0xFF0B0F0C)
@Composable
private fun RulesAgreementSectionPreview() {
    TrailsTheme {
        RulesAgreementSection(
            rulesText = "Quiet hours 10pm-7am. No generators allowed.",
            cancellationPolicy = "Free cancellation up to 7 days before arrival.",
            isChecked = false,
            onCheckedChange = {},
            modifier = Modifier.padding(16.dp)
        )
    }
}
