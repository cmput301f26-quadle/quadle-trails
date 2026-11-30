// What a campsite's page offers about its lottery: join, switch to Camper first, or manage it (US 01.01.06, 03.11.01).
// OWNER: shared — anyone can add via a small PR reviewed by any teammate.
// Outstanding issues: None currently known.
// AI assistance: Used AI to help write the rules and the messages.
package com.example.trails.ui.waitlist

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.example.trails.R
import com.example.trails.data.AppContainer
import com.example.trails.data.fake.CurrentUser
import com.example.trails.data.model.Campsite
import com.example.trails.data.model.Lottery
import com.example.trails.data.model.Role
import com.example.trails.data.model.includesOwner
import com.example.trails.ui.campsite.CampsiteRoutes
import com.example.trails.ui.discovery.DiscoveryRoutes
import com.example.trails.ui.mascot.LocalMascotGuide
import com.example.trails.ui.mascot.MascotTip
import com.example.trails.ui.profile.effectiveMode
import com.example.trails.ui.profile.rememberCamperGate
import com.google.firebase.Timestamp
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf

/** Whether someone may join a lottery from a campsite's page. */
enum class JoinAccess {
    /** Show Join. */
    ALLOWED,

    /** They host the campsite or share the lottery, in any mode. */
    OWN,

    /** They have to switch to Camper first. */
    NEEDS_CAMPER_MODE
}

/**
 * True if [userId] hosts the campsite or is one of the lottery's owners, and so may not
 * enter it.
 */
fun isOwnLottery(userId: String, campsite: Campsite?, lottery: Lottery?): Boolean =
    userId.isNotBlank() && (campsite?.ownerId == userId || lottery?.includesOwner(userId) == true)

/**
 * Whether [userId] may join from the campsite's page.
 *
 * @param mode the mode they are in.
 */
fun joinAccess(userId: String, mode: Role, campsite: Campsite?, lottery: Lottery?): JoinAccess = when {
    isOwnLottery(userId, campsite, lottery) -> JoinAccess.OWN
    mode != Role.ENTRANT -> JoinAccess.NEEDS_CAMPER_MODE
    else -> JoinAccess.ALLOWED
}

/** Who is looking at the campsite's lottery; the defaults stand in until it is loaded. */
private data class LotteryViewer(
    val loaded: Boolean = false,
    val mode: Role = Role.ENTRANT,
    val lottery: Lottery? = null,
    val hasJoined: Boolean = false
)

/** Watches the viewer; one part failing to load never hides the others. */
@Composable
private fun rememberLotteryViewer(campsite: Campsite): LotteryViewer {
    val me = CurrentUser.id()
    val lotteryId = campsite.activeLotteryId.orEmpty()
    val viewer by remember(me, lotteryId) {
        val lottery = if (lotteryId.isBlank()) flowOf(null) else AppContainer.lotteryRepository.observeById(lotteryId)
        val entry = if (lotteryId.isBlank()) flowOf(null) else AppContainer.waitlistRepository.observeEntry(lotteryId, me)
        combine(
            AppContainer.userRepository.observe(me).catch { emit(null) },
            lottery.catch { emit(null) },
            entry.catch { emit(null) }
        ) { user, found, joined ->
            LotteryViewer(true, user?.let(::effectiveMode) ?: Role.ENTRANT, found, joined != null)
        }
    }.collectAsState(initial = LotteryViewer())
    return viewer
}

/**
 * What to advise a camper about a campsite's lottery.
 *
 * @param lottery the campsite's loaded lottery, or null if it has none.
 * @param hasJoined true if they entered it.
 * @param now the current time.
 */
fun campsiteTip(lottery: Lottery?, hasJoined: Boolean, now: Timestamp = Timestamp.now()): MascotTip = when {
    lottery == null -> MascotTip.CAMPSITE_NO_LOTTERY
    hasJoined -> MascotTip.CAMPSITE_JOINED
    else -> when (registrationWindow(lottery, now)) {
        RegistrationWindow.OPEN -> MascotTip.CAMPSITE_LOTTERY
        RegistrationWindow.NOT_OPEN -> MascotTip.CAMPSITE_SOON
        RegistrationWindow.CLOSED -> MascotTip.CAMPSITE_CLOSED
    }
}

/**
 * Advice about this campsite, once each time it is opened, whether as a preview or a page.
 * Not for owners of the campsite or other modes, whose page says what they can do.
 */
@Composable
fun CampsiteAdvice(campsite: Campsite) {
    val guide = LocalMascotGuide.current ?: return // previews and tests of single screens
    val viewer = rememberLotteryViewer(campsite)
    val tip = campsiteTip(viewer.lottery, viewer.hasJoined)
        .takeIf { viewer.loaded && joinAccess(CurrentUser.id(), viewer.mode, campsite, viewer.lottery) == JoinAccess.ALLOWED }
    LaunchedEffect(guide, campsite.id, tip) {
        if (tip != null) guide.adviseCampsite(campsite.id, tip)
    }
}

/**
 * Connects the campsite page to the rules above. Switching to Camper comes back to this
 * campsite.
 *
 * @param navController used to open the waitlist, the campsite and the owner's page.
 * @param campsite the campsite shown; nothing is offered without an active lottery.
 */
@Composable
fun CampsiteLotteryAction(navController: NavController, campsite: Campsite) {
    val lotteryId = campsite.activeLotteryId.orEmpty()
    if (lotteryId.isBlank()) return
    if (LocalInspectionMode.current) { // previews have no Firebase
        JoinLotterySection(navController = navController, campsiteId = campsite.id, knownLotteryId = lotteryId)
        return
    }
    val viewer = rememberLotteryViewer(campsite)
    val asCamper = rememberCamperGate(navController)

    when (val access = joinAccess(CurrentUser.id(), viewer.mode, campsite, viewer.lottery)) {
        JoinAccess.ALLOWED ->
            JoinLotterySection(navController = navController, campsiteId = campsite.id, knownLotteryId = lotteryId)
        else -> JoinBlockedContent(
            access = access,
            mode = viewer.mode,
            onManage = { navController.navigate(CampsiteRoutes.ownerCampsite(campsite.id)) },
            onSwitch = { asCamper { navController.navigate(DiscoveryRoutes.campsiteDetails(campsite.id)) } }
        )
    }
}

/**
 * Shown instead of Join.
 *
 * @param access why joining is not offered.
 * @param mode the mode they are in; Manage is only offered to someone who is hosting.
 * @param onManage opens the owner's page for the campsite.
 * @param onSwitch asks to switch to Camper.
 */
@Composable
fun JoinBlockedContent(access: JoinAccess, mode: Role, onManage: () -> Unit, onSwitch: () -> Unit) {
    Column(
        Modifier.padding(vertical = 8.dp).testTag(JoinBlockedTags.MESSAGE),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        val message = when {
            access == JoinAccess.OWN -> R.string.join_own_campsite
            mode == Role.ADMIN -> R.string.join_wrong_mode_admin
            else -> R.string.join_wrong_mode_owner
        }
        Text(stringResource(message), style = MaterialTheme.typography.bodyMedium)
        if (access == JoinAccess.NEEDS_CAMPER_MODE) {
            Button(onClick = onSwitch, modifier = Modifier.testTag(JoinBlockedTags.SWITCH)) {
                Text(stringResource(R.string.camper_gate_confirm))
            }
        } else if (mode == Role.OWNER) {
            OutlinedButton(onClick = onManage, modifier = Modifier.testTag(JoinBlockedTags.MANAGE)) {
                Text(stringResource(R.string.join_own_manage))
            }
        }
    }
}

/** Test tags for [JoinBlockedContent]. */
object JoinBlockedTags {
    const val MESSAGE = "join_blocked"
    const val SWITCH = "join_blocked_switch"
    const val MANAGE = "join_blocked_manage"
}
