// Navigation routing and graph builder for waitlist destinations (Navigation Graph pattern).
// implements US 01.01.06, US 01.02.01, US 01.04.01, US 01.04.02, US 01.04.03, US 02.04.02, US 02.09.01, US 02.11.01
// Outstanding issues: None
// OWNER: Chitkarsh (chitkarshrathi) — Waitlist & Booking
// edited by chitkarsh rathi for campmatch feature for wow factor
package com.example.trails.ui.waitlist

import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.trails.ui.mascot.MascotTip
import com.example.trails.ui.mascot.ShowTip
import com.example.trails.ui.ownernotify.OwnerNotifyRoutes
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.example.trails.ui.navigation.requireArg
import com.example.trails.ui.navigation.requiredId

/**
 * Navigation route constants and route builder helpers for the waitlist flow.
 */
object WaitlistRoutes {
    const val LOTTERY_WAITLIST = "lottery_waitlist/{lotteryId}"
    const val CONFIRM_RESERVATION = "confirm_reservation/{campsiteId}"
    const val WAITLIST_SCREEN = "waitlist_screen/{campsiteId}"
    const val WAITLIST_ENTRANTS = "waitlist_entrants/{lotteryId}"
    const val SELECT_CAMPSITE = "select_campsite/{lotteryId}"
    const val RESERVE_DATES = "reserve_dates/{lotteryId}/{campsiteId}"
    const val CONFIRM_RESERVATION_DETAILS = "confirm_reservation_details/{campsiteId}/{lotteryId}/{startDay}/{endDay}/{guests}"

    fun lotteryWaitlist(lotteryId: String) = "lottery_waitlist/$lotteryId"
    fun confirmReservation(campsiteId: String) = "confirm_reservation/$campsiteId"
    fun waitlistScreen(campsiteId: String) = "waitlist_screen/$campsiteId"
    fun waitlistEntrants(lotteryId: String) = "waitlist_entrants/$lotteryId"
    fun selectCampsite(lotteryId: String) = "select_campsite/$lotteryId"
    fun reserveDates(lotteryId: String, campsiteId: String) = "reserve_dates/$lotteryId/$campsiteId"
    fun confirmReservationWithDetails(
        campsiteId: String,
        lotteryId: String,
        startDay: Long,
        endDay: Long,
        guests: Int
    ) = "confirm_reservation_details/$campsiteId/$lotteryId/$startDay/$endDay/$guests"
}

// based on android developer guide for compose navigation graph
/**
 * Registers waitlist screen destinations into the app's navigation graph.
 *
 * @param navController controller for navigating across destinations.
 */
fun NavGraphBuilder.waitlistGraph(navController: NavController) {
    composable(WaitlistRoutes.LOTTERY_WAITLIST, arguments = listOf(requiredId("lotteryId"))) { entry ->
        LotteryWaitlistScreen(navController, lotteryId = entry.requireArg("lotteryId"))
    }

    composable(WaitlistRoutes.WAITLIST_ENTRANTS, arguments = listOf(requiredId("lotteryId"))) { entry ->
        val lotteryId = entry.requireArg("lotteryId")
        ShowTip(MascotTip.ENTRANTS)
        WaitlistEntrantsScreen(
            lotteryId = lotteryId,
            onBack = { navController.popBackStack() },
            onNotifyClick = { navController.navigate(OwnerNotifyRoutes.compose(lotteryId)) }
        )
    }

    composable(WaitlistRoutes.CONFIRM_RESERVATION, arguments = listOf(requiredId("campsiteId"))) { entry ->
        ConfirmReservationScreen(navController, campsiteId = entry.requireArg("campsiteId"))
    }

    composable(WaitlistRoutes.WAITLIST_SCREEN, arguments = listOf(requiredId("campsiteId"))) { entry ->
        WaitlistScreen(navController, campsiteId = entry.requireArg("campsiteId"))
    }

    composable(WaitlistRoutes.SELECT_CAMPSITE, arguments = listOf(requiredId("lotteryId"))) { entry ->
        SelectCampsiteScreen(navController, lotteryId = entry.requireArg("lotteryId"))
    }

    composable(
        WaitlistRoutes.RESERVE_DATES,
        arguments = listOf(requiredId("lotteryId"), requiredId("campsiteId"))
    ) { entry ->
        ReserveDatesScreen(
            navController = navController,
            lotteryId = entry.requireArg("lotteryId"),
            campsiteId = entry.requireArg("campsiteId")
        )
    }

    composable(
        WaitlistRoutes.CONFIRM_RESERVATION_DETAILS,
        arguments = listOf(
            requiredId("campsiteId"),
            requiredId("lotteryId"),
            requiredId("startDay"),
            requiredId("endDay"),
            requiredId("guests")
        )
    ) { entry ->
        val campsiteId = entry.requireArg("campsiteId")
        val lotteryId = entry.requireArg("lotteryId")
        // The contact details stay in the date screen's ViewModel, so they never go in a route.
        val datesEntry = remember(entry) {
            navController.previousBackStackEntry?.takeIf { it.destination.route == WaitlistRoutes.RESERVE_DATES }
        }
        val form = datesEntry?.let { owner ->
            viewModel<ReserveDatesViewModel>(owner, key = reserveDatesKey(lotteryId, campsiteId)) {
                ReserveDatesViewModel(lotteryId = lotteryId, campsiteId = campsiteId)
            }.uiState.collectAsState().value
        }
        ConfirmReservationScreen(
            navController = navController,
            campsiteId = campsiteId,
            lotteryId = lotteryId,
            contact = BookingContact(form?.name.orEmpty(), form?.email.orEmpty(), form?.phone.orEmpty()),
            startDayKey = entry.requireArg("startDay").toLongOrNull(),
            endDayKey = entry.requireArg("endDay").toLongOrNull(),
            guests = entry.requireArg("guests").toIntOrNull() ?: 1
        )
    }
}
