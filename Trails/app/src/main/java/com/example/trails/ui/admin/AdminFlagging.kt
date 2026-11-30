// OWNER: Zainab (zsaghir) — Admin, Ratings & Policy
// USER STORIES: 03.07.01, 03.01.01, 03.02.01, 03.03.01
// PURPOSE: Lets an administrator flag a campsite, profile or image as a policy violation: works out
//   who is responsible for it, saves one OPEN report for policy review, and holds the flag dialog's
//   progress for the admin Campsite, Profile and Image pages.
// Outstanding issues:
//   - Looking for an existing report and saving a new one are separate steps, so two admins flagging
//     the same thing at the same moment can create two reports.
//   - If the connection drops after the check but before the save, Firestore queues the save and the
//     dialog stays on Saving until the connection is back.
// AI assistance: Used AI (Claude Code) to help write this file.
package com.example.trails.ui.admin

import com.example.trails.data.AppContainer
import com.example.trails.data.model.Campsite
import com.example.trails.data.model.Report
import com.example.trails.data.model.ReportStatus
import com.example.trails.data.model.ReportTarget
import com.example.trails.data.repository.ReportRepository
import com.google.firebase.Timestamp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** The longest note an admin can add to a flag. */
const val FLAG_NOTE_MAX = 300

/** The report's reason when the admin flags something without writing a note. */
const val FLAG_DEFAULT_REASON = "Flagged by an admin"

/** What happened when an admin flagged something. */
enum class FlagResult {
    /** A report is now waiting in policy review. */
    Created,

    /** An open report about it was already in policy review, so nothing was saved. */
    AlreadyFlagged
}

/** Where the Flag for policy review flow is. */
enum class FlagState {
    /** No dialog open and nothing to show. */
    Idle,

    /** The dialog is open, waiting for a rule and Flag or Cancel. */
    Choosing,

    /** The admin tapped Flag; the dialog stays open and is disabled. */
    Saving,

    /** The report was saved; the dialog is closed and a message is shown. */
    Done,

    /** It was already in policy review; the dialog is closed and a message is shown. */
    AlreadyFlagged,

    /** Saving failed; the dialog stays open with an error so the admin can try again. */
    Error
}

/**
 * The thing being flagged and the user responsible for it.
 *
 * @property target what kind of content it is.
 * @property ownerId device id of the responsible user, whose policy review it goes to.
 * @property campsiteId id of the campsite it is, or whose photo it is; blank if neither.
 * @property imageUrl the image's URL, or null if it isn't an image.
 */
data class FlagSubject(
    val target: ReportTarget,
    val ownerId: String,
    val campsiteId: String = "",
    val imageUrl: String? = null
)

/**
 * What flagging a campsite reports.
 *
 * @param campsite the campsite being flagged.
 * @return the campsite, against its owner.
 */
fun campsiteFlagSubject(campsite: Campsite): FlagSubject =
    FlagSubject(ReportTarget.CAMPSITE, campsite.ownerId, campsiteId = campsite.id)

/**
 * What flagging a profile reports.
 *
 * @param userId device id of the user being flagged.
 * @return the profile, against that user and with no campsite.
 */
fun profileFlagSubject(userId: String): FlagSubject = FlagSubject(ReportTarget.PROFILE, userId)

/**
 * What flagging an image reports, using the ownership worked out by [buildAdminImages].
 *
 * @param item the image being flagged.
 * @return the image, against the campsite's owner (with the campsite's id) or the user whose profile
 *   photo it is; null for an unused file, which nobody is responsible for.
 */
fun imageFlagSubject(item: AdminImageItem): FlagSubject? =
    item.ownerId?.takeIf { it.isNotBlank() }?.let {
        FlagSubject(ReportTarget.IMAGE, it, campsiteId = item.campsiteId.orEmpty(), imageUrl = item.url)
    }

/**
 * Saves administrators' flags as policy reports. Plain class with no Android parts, so it can be
 * unit-tested with fakes.
 *
 * @param reportRepository where policy reports are stored.
 * @param now the current time, saved as when the report was filed.
 */
class AdminFlagging(
    private val reportRepository: ReportRepository = AppContainer.reportRepository,
    private val now: () -> Timestamp = { Timestamp.now() }
) {
    /**
     * Flags a campsite, profile or image for policy review (US 03.07.01). If it already has an open
     * report that policy review still lists, nothing is saved. An open report too old to be listed
     * (see [REPORT_WINDOW_DAYS]) is brought back with this flag's details instead of adding a
     * second one.
     *
     * @param target what kind of content is flagged.
     * @param ownerId device id of the user responsible for it.
     * @param campsiteId id of the campsite it is, or whose photo it is; blank if neither.
     * @param imageUrl the image's URL, or null if it isn't an image.
     * @param ruleBroken the app rule the admin chose.
     * @param note the admin's note; trimmed, and [FLAG_DEFAULT_REASON] is used if it's blank.
     * @param adminId device id of the admin doing the flagging.
     * @return what happened, or a failure (with nothing saved) if [ownerId] or [ruleBroken] is blank,
     *   the note is longer than [FLAG_NOTE_MAX], it's the admin's own profile, the report isn't
     *   valid, or a read or write fails.
     */
    suspend fun flag(
        target: ReportTarget,
        ownerId: String,
        campsiteId: String,
        imageUrl: String?,
        ruleBroken: String,
        note: String,
        adminId: String
    ): Result<FlagResult> = try {
        require(ownerId.isNotBlank()) { "Nobody is responsible for this" }
        require(target != ReportTarget.PROFILE || ownerId != adminId) { "An admin can't flag their own profile" }
        require(ruleBroken.isNotBlank()) { "Rule broken is required" }
        val reason = note.trim().ifEmpty { FLAG_DEFAULT_REASON }
        require(reason.length <= FLAG_NOTE_MAX) { "Note is too long" }

        val time = now()
        val existing = reportRepository.findOpen(target, ownerId, campsiteId, imageUrl)
        if (existing != null && isInReportWindow(existing, time)) {
            Result.success(FlagResult.AlreadyFlagged)
        } else {
            reportRepository.save(
                Report(
                    id = existing?.id.orEmpty(),
                    ownerId = ownerId,
                    campsiteId = campsiteId,
                    reason = reason,
                    ruleBroken = ruleBroken,
                    reporterCount = 1,
                    status = ReportStatus.OPEN,
                    createdAt = time,
                    targetType = target,
                    imageUrl = imageUrl,
                    flaggedBy = adminId
                )
            )
            Result.success(FlagResult.Created)
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }
}

/**
 * Runs the Flag for policy review flow for one admin page; shared by the Campsite, Profile and
 * Image ViewModels.
 *
 * @param scope the ViewModel's scope, which saving runs in.
 * @param flagging saves the report.
 * @param adminId device id of the signed-in admin.
 * @param subject looks up what is being flagged when the admin confirms; null if it's gone or
 *   nobody is responsible for it.
 */
class FlagFlow(
    private val scope: CoroutineScope,
    private val flagging: AdminFlagging,
    private val adminId: String,
    private val subject: suspend () -> FlagSubject?
) {
    private val _state = MutableStateFlow(FlagState.Idle)

    /** Where the flow is; starts as Idle. */
    val state: StateFlow<FlagState> = _state.asStateFlow()

    /** Opens the dialog; ignored while saving. */
    fun onClick() {
        if (_state.value != FlagState.Saving) _state.value = FlagState.Choosing
    }

    /** Closes the dialog after Cancel or a tap outside; ignored while saving. */
    fun onDismiss() {
        if (_state.value != FlagState.Saving) _state.value = FlagState.Idle
    }

    /**
     * Saves the flag; ignored unless the dialog is open and nothing is being saved.
     *
     * @param rule the app rule the admin chose.
     * @param note the admin's note, possibly blank.
     */
    fun onConfirm(rule: String, note: String) {
        if (_state.value != FlagState.Choosing && _state.value != FlagState.Error) return
        _state.value = FlagState.Saving
        scope.launch {
            val found = subject()
            val result = found?.let {
                flagging.flag(it.target, it.ownerId, it.campsiteId, it.imageUrl, rule, note, adminId)
            }
            _state.value = when (result?.getOrNull()) {
                FlagResult.Created -> FlagState.Done
                FlagResult.AlreadyFlagged -> FlagState.AlreadyFlagged
                null -> FlagState.Error
            }
        }
    }
}
