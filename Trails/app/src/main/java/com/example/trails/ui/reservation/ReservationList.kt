// OWNER: Kasey (kcstarlight7) - Reservations
// USER STORIES: US 01.06.01, 01.06.02, 01.07.01
// PURPOSE: To display a list of user reservations, and render all buttons related, including the cancellation.
// Outstanding issues: None known.
// bugs were fixed by chitkarsh rathi

package com.example.trails.ui.reservation

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material3.AlertDialogDefaults
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.navigation.NavController
import com.example.trails.R
import com.example.trails.data.AppContainer
import com.example.trails.data.fake.CurrentUser
import com.example.trails.data.model.Campsite
import com.example.trails.data.model.Reservation
import com.example.trails.data.model.ReservationStatus
import com.example.trails.ui.common.CampsiteImage
import com.example.trails.ui.common.TrailsTopBar
import com.example.trails.ui.notification.NotificationList
import com.example.trails.ui.shell.ShellEmptyState
import com.example.trails.ui.theme.TrailsTheme
import com.github.doyaaaaaken.kotlincsv.dsl.csvWriter
import com.google.firebase.Timestamp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlin.time.Duration.Companion.milliseconds

@Composable
fun ReservationScreen(navController: NavController) {
    // one list (and one view model watching reservations) per screen, not one per redraw
    remember { ReservationList() }.ShowList()
}

/**
 * Class to render list of reservations.
 *
 * @property viewModel A reservation view model.
 */
class ReservationList {
    private val viewModel by lazy { ReservationViewModel() }

    /**
     * Renders a list of reservations for the current user.
     *
     * @param showTitle false when the screen around it already has a header.
     */
    @Composable
    fun ShowList(showTitle: Boolean = true) {
        // tab index: 0 = Active, 1 = Past; open on Active
        var showingActive by remember { mutableIntStateOf(0) }
        var list by remember {mutableStateOf<List<Reservation>>(listOf())}
        LaunchedEffect(CurrentUser.id()) {
            viewModel.userReserveListener().collect {
                list = it
            }
        }
        if (list.isEmpty()) {
            ShellEmptyState(
                title = "My Reservations",
                image = R.drawable.crew_baldwin,
                message = "No reservations yet",
                hint = "Your bookings will appear here.",
                screenTag = ReservationTags.EMPTY_SCREEN,
                messageTag = ReservationTags.EMPTY_TEXT,
                modifier = Modifier,
                showTitle = showTitle,
            )
        } else {
            Column(modifier = Modifier.fillMaxSize()) {
                if (showTitle) {
                    TrailsTopBar(
                        title = "My Reservations"
                    )
                }
                SecondaryTabRow(
                    modifier = Modifier
                        .padding(15.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(8.dp)),
                    selectedTabIndex = showingActive,
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.primary,
                    indicator = @Composable {
                        TabRowDefaults.SecondaryIndicator(
                            Modifier
                                .tabIndicatorOffset(showingActive, matchContentSize = false)
                                .fillMaxHeight().padding(5.dp).clip(RoundedCornerShape(size = 8.dp)).zIndex(-1f)
                        )
                    },
                    divider = @Composable { HorizontalDivider() },
                ) { listOf("Active", "Past").forEachIndexed { index, title ->
                    Tab(
                        modifier = Modifier.zIndex(1f),
                        selected = showingActive == index,
                        onClick = { showingActive = index },
                        text = {
                            if (showingActive == index) {
                                if (title == "Active") {
                                    Text(
                                        text = title,
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.testTag(ReservationTags.CHOSEN_ACTIVE_TAB))
                                } else {
                                    Text(
                                        text = title,
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.testTag(ReservationTags.CHOSEN_PAST_TAB))
                                }
                            } else {
                                if (title == "Active") {
                                    Text(
                                        text = title,
                                        color = Color.Gray,
                                        modifier = Modifier.testTag(ReservationTags.PASSIVE_ACTIVE_TAB))
                                } else {
                                    Text(
                                        text = title,
                                        color = Color.Gray,
                                        modifier = Modifier.testTag(ReservationTags.PASSIVE_PAST_TAB))
                                }
                            }
                        }
                    )
                }
                }
                LazyColumn(modifier = Modifier) {
                    items(list) { item ->
                        println(item.id)
                        // Active: still ACTIVE and not over; Past: finished, cancelled or rejected
                        if ((showingActive == 0) == isActiveReservation(item)) {
                            ReservationItem(item)
                        }
                    }
                }
            }
        }
    }

    /**
     * Helper to render each reservation item.
     * Uses a LaunchedEffect to fetch information about the related campsite, will timeout after 10 seconds.
     *
     * @param target Reservation to render a card about.
     */
    @Composable
    private fun ReservationItem(target: Reservation) {
        var campsite : Campsite? by remember { mutableStateOf(null) }
        LaunchedEffect(target.campsiteId) {
            withTimeoutOrNull(10_000L.milliseconds) {
                while (campsite == null) {
                    campsite = AppContainer.campsiteRepository.getById(target.campsiteId)
                    delay(2_000L.milliseconds)
                }
            }
        }
        var cancelling : Boolean by remember { mutableStateOf(false) }
        val dateString = timestampToString(target.startDate!!, target.endDate!!)
        val context = LocalContext.current
        var csvSave : Boolean by remember { mutableStateOf(false) }
        OutlinedCard(
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.outlinedCardColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer
            ),
            border = BorderStroke(2.dp, MaterialTheme.colorScheme.primary),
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
                Row(
                    modifier =
                        Modifier
                ) {
                    // bug fixed by chitkarsh rathi: define campsite photo container matching figma 367:3077 to prevent leaking
                    Column(
                        modifier = Modifier
                            .padding(top = 5.dp, bottom = 5.dp, end = 12.dp)
                    ) {
                        CampsiteImage(
                            url = campsite?.imageUrl,
                            contentDescription = "Image of the campsite",
                            modifier = Modifier
                                .size(64.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f), RoundedCornerShape(8.dp))
                        )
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
                            Text(
                                text = "$dateString · ${NotificationList().daysBetween(target.startDate, target.endDate)} nights",
                                fontSize = 12.sp,
                            )
                        }
                        // bug fixed by chitkarsh rathi: fallback to calculated campsite rate if reservation total price is 0
                        val nights = NotificationList().daysBetween(target.startDate, target.endDate)
                        val calculatedPrice = (campsite?.pricePerNight ?: 0.0) * nights
                        val finalPrice = if (target.totalPrice > 0.0) target.totalPrice else calculatedPrice
                        val priceText = if (finalPrice % 1.0 == 0.0) "$${finalPrice.toInt()} total" else "$${"%.2f".format(finalPrice)} total"
                        Row(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = "${target.partySize} guests · $priceText",
                                fontSize = 12.sp,
                                color = Color.Gray
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth().padding(top = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    //left aligned, highlight
                    //bg brighter than card
                    val badge = reservationBadge(target)
                    val badgeColor = if (badge == "Cancelled" || badge == "Rejected") MaterialTheme.colorScheme.error else Color(0xFF21AB55)
                    OutlinedButton(
                        shape = RoundedCornerShape(5.dp),
                        border = BorderStroke(1.dp, badgeColor),
                        onClick = {},
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF1E4234)
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                        modifier = Modifier.height(30.dp)
                    ) {
                        Text(text = badge, color = badgeColor, fontSize = 12.sp)
                    }
                    Spacer(modifier = Modifier.weight(1f))

                    // only upcoming, still-active stays can be cancelled
                    if (isActiveReservation(target)) {
                    OutlinedButton(
                        shape = RoundedCornerShape(5.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                        onClick = {
                            cancelling = true
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                        modifier = Modifier.height(30.dp)
                    ) {
                        Text(text = "Cancel", color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
                    }

                    Spacer(modifier = Modifier.size(7.dp))
                    }

                    OutlinedButton(
                        shape = RoundedCornerShape(5.dp),
                        border = BorderStroke(1.dp, Color(0xFF1EB155)),
                        onClick = {
                            csvSave = true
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
            }
            if (cancelling) {
                CancelConfirmation(
                    reservation = target,
                    campsiteName = campsite?.name,
                    dateString = dateString,
                    exitDialog = { cancelling = false }
                )
            }

            if (csvSave) {
                saveCsv(
                    context = context,
                    target = target,
                    campsiteName = campsite?.name ?: "Campsite",
                )
                csvSave = false
            }
        }
    }

    /**
     * Helper for when user wants to cancel a reservation.
     *
     * @param reservation The related reservation.
     * @param campsiteName The name of the campsite of this reservation.
     * @param dateString String of the dates of the reservation, so the related calculations don't need to be called again.
     * @param exitDialog Lambda for exiting/returning from the dialog without actually cancelling.
     */
    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    fun CancelConfirmation(
        reservation: Reservation,
        campsiteName: String?,
        dateString: String?,
        exitDialog: () -> Unit
    ) {
        val scope = rememberCoroutineScope()
        var cancelFailed by remember { mutableStateOf(false) }
        var saving by remember { mutableStateOf(false) }
        BasicAlertDialog(onDismissRequest = { }) {
            Surface(
                modifier = Modifier
                    .wrapContentWidth()
                    .wrapContentHeight(),
                shape = RoundedCornerShape(15.dp),
                color = AlertDialogDefaults.containerColor,
                tonalElevation = AlertDialogDefaults.TonalElevation,
                border = BorderStroke(2.dp, Color(0xFF1EB155))
            ) {
                Column(modifier = Modifier
                    .padding(18.dp)
                    .padding(horizontal = 3.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color(0xFF000000))
                                .size(40.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.DeleteOutline,
                                contentDescription = "delete",
                                tint = Color(0xFF1EB155)
                            )
                        }
                        Spacer(modifier = Modifier.size(10.dp))
                        Text(
                            text = "Cancel reservation?",
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp
                        )
                    }
                    Row(modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp)) {
                        Text(
                            text = "$campsiteName · $dateString\nYour refund follows the campsite's\ncancellation policy.",
                            color = Color.Gray

                        )
                    }
                    if (cancelFailed) {
                        Text(
                            text = "Couldn't cancel. Check your connection and try again.",
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(bottom = 12.dp)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        OutlinedButton(
                            shape = RoundedCornerShape(5.dp),
                            border = BorderStroke(1.dp, Color(0xFF1EB155)),
                            onClick = {
                                exitDialog()
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.onPrimary
                            )
                        ) {
                            Text(
                                text = "Keep Stay",
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFFFFFFF)
                            )
                        }
                        Spacer(modifier = Modifier.size(5.dp))
                        OutlinedButton(
                            shape = RoundedCornerShape(5.dp),
                            border = BorderStroke(1.dp, Color(0xFF1EB155)),
                            enabled = !saving,
                            onClick = {
                                saving = true
                                cancelFailed = false
                                scope.launch {
                                    try {
                                        AppContainer.reservationRepository.updateStatus(reservation.id, ReservationStatus.CANCELLED)
                                        exitDialog()
                                    } catch (e: CancellationException) {
                                        throw e
                                    } catch (_: Exception) {
                                        cancelFailed = true
                                        saving = false
                                    }
                                }
                                //TODO: (maybe) add pop up/toast/some sort of message informing user of cancellation?
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error
                            )
                        ) {
                            Text(
                                text = "Cancel Stay",
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onError
                            )
                        }
                    }
                }
            }
        }
    }


    /**
     * Helper to save the .csv of a reservation.
     * Not private due to NotificationList also using it.
     *
     * @param context Local context to operate in.
     * @param target The reservation to save information about.
     * @param campsiteName The name of the campsite related to this reservation.
     */
    fun saveCsv(
        context: Context,
        target: Reservation,
        campsiteName: String
    ) {
        val row = listOf(
            listOf(
                "Campsite", "PartySize", "StartDate", "EndDate", "Price", "Status"
            ) + listOf(
                campsiteName, target.partySize, csvTimestamp(target.startDate!!), csvTimestamp(target.endDate!!), target.totalPrice, target.status
            ))

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val contentValues = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, "reservation_export.csv")
                put(MediaStore.MediaColumns.MIME_TYPE, "text/csv")
                put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
            }

            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, contentValues)

            uri?.let { fileUri ->
                resolver.openOutputStream(fileUri)?.use { outputStream ->
                    csvWriter().writeAll(row, outputStream)
                }
            }
        } else {
            val downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            val file = File(downloadsDir, "reservation_export.csv")

            csvWriter().writeAll(row, file, append = false)
        }
    }

    /**
     * Helper for timestamp to insert into a .csv file.
     *
     * @param target Timestamp to convert/format.
     * @param timeZone Timezone used to format dates; defaults to device timezone.
     *
     * @return A string version of [target], in YYYY/MM/DD form.
     */
    // bug fixed by chitkarsh rathi: use device default timezone so dates match device-local midnight across utc and dst
    fun csvTimestamp(
        target: Timestamp,
        timeZone: TimeZone = TimeZone.getDefault()
    ) : String {
        val format = SimpleDateFormat("yyyy/MM/dd", Locale.US)
        format.timeZone = timeZone
        return format.format(target.toDate())
    }

    /**
     * Helper function to convert a date range into a string representation.
     * Not private due to NotificationList also using/needing it.
     *
     * Will handle any different year or same month scenarios. Such as: (YYYY/DD/DD)
     * 2026-12-30 to 2027-01-02 -> Dec. 30, 2026 - Jan. 2, 2027.
     * 2026-07-11 to 2026-07-14 -> July 11 - 14, 2026.
     *
     * @param start Start of the date range to convert.
     * @param end End of the date range to convert.
     * @param timeZone Timezone used to format dates; defaults to device timezone.
     */
    // bug fixed by chitkarsh rathi: use device default timezone so stays match device-local saved dates on utc emulators
    fun timestampToString(
        start: Timestamp,
        end: Timestamp,
        timeZone: TimeZone = TimeZone.getDefault()
    ) : String {
        val startDate = start.toDate()
        val endDate = end.toDate()
        val bothYearShowing = SimpleDateFormat("MMM dd, yyyy", Locale.US).apply { this.timeZone = timeZone }
        val normalFormat = SimpleDateFormat("MMM dd", Locale.US).apply { this.timeZone = timeZone }
        val sameMonth = SimpleDateFormat("dd", Locale.US).apply { this.timeZone = timeZone }

        val calendar = Calendar.getInstance(timeZone)
        calendar.time = startDate
        val startYear = calendar.get(Calendar.YEAR)
        val startMonth = calendar.get(Calendar.MONTH)
        calendar.time = endDate
        val endYear = calendar.get(Calendar.YEAR)
        val endMonth = calendar.get(Calendar.MONTH)

        return if (startYear != endYear) {
            "${bothYearShowing.format(startDate)} - ${bothYearShowing.format(endDate)}"
        } else if (startMonth == endMonth) {
            "${normalFormat.format(startDate)} - ${sameMonth.format(endDate)}, $endYear"
        } else {
            "${normalFormat.format(startDate)} - ${normalFormat.format(endDate)}, $endYear"
        }
    }
}

/**
 * Tags for testing screens.
 */
/**
 * Whether [reservation] goes in the Active tab: still ACTIVE and not over yet. Everything else
 * (finished, cancelled by the camper, rejected by the owner) goes in Past (US 01.06.01, 01.06.02).
 * Written in assistance with Claude AI by Anthropic.
 *
 * @param reservation the reservation to place.
 * @param now the current time; replaceable in tests.
 */
fun isActiveReservation(reservation: Reservation, now: Timestamp = Timestamp.now()): Boolean =
    reservation.status == ReservationStatus.ACTIVE && reservation.endDate?.let { it > now } == true

/**
 * The status badge on a reservation card: Confirmed, Completed, Cancelled or Rejected.
 * Written in assistance with Claude AI by Anthropic.
 *
 * @param reservation the reservation shown.
 * @param now the current time; replaceable in tests.
 */
fun reservationBadge(reservation: Reservation, now: Timestamp = Timestamp.now()): String = when (reservation.status) {
    ReservationStatus.CANCELLED -> "Cancelled"
    ReservationStatus.REJECTED -> "Rejected"
    else -> if (isActiveReservation(reservation, now)) "Confirmed" else "Completed"
}

object ReservationTags {
    const val EMPTY_SCREEN = "empty_reservations"
    const val EMPTY_TEXT = "empty_reservations_text"
    const val CHOSEN_ACTIVE_TAB = "chosen_active_reservations"
    const val CHOSEN_PAST_TAB = "chosen_past_reservations"
    const val PASSIVE_ACTIVE_TAB = "passive_active_reservations"
    const val PASSIVE_PAST_TAB = "passive_past_reservations"
}

@Preview(showBackground = true, backgroundColor = 0xFF0B0F0C)
@Composable
private fun ReservationListPreview() {
    TrailsTheme { ReservationList().ShowList() }
}
