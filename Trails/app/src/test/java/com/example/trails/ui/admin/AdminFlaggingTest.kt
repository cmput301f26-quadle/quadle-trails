// OWNER: Zainab (zsaghir) — Admin, Ratings & Policy
// USER STORIES: 03.07.01, 03.01.01, 03.02.01, 03.03.01
// PURPOSE: Unit tests for AdminFlagging, which saves admins' flags as policy reports, and FlagFlow,
//   which runs the flag dialog.
// Outstanding issues: none.
// AI assistance: Used AI (Claude Code) to help write this file.
package com.example.trails.ui.admin

import com.example.trails.data.fake.FakeReportRepository
import com.example.trails.data.model.Campsite
import com.example.trails.data.model.Report
import com.example.trails.data.model.ReportStatus
import com.example.trails.data.model.ReportTarget
import com.example.trails.data.model.User
import com.example.trails.data.repository.ImageFolder
import com.example.trails.data.repository.ReportRepository
import com.example.trails.data.repository.StoredImage
import com.google.firebase.Timestamp
import java.io.IOException
import java.util.Date
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AdminFlaggingTest {

    private val now = Timestamp(Date(1_800_000_000_000L))
    private val admin = "device-jordan"
    private val lakeUrl = "https://example.com/lake.jpg"
    private val priyaUrl = "https://example.com/priya.jpg"
    private val lakeview = Campsite(id = "lake", ownerId = "device-maya", name = "Lakeview", imageUrl = lakeUrl)
    private val maya = User(deviceId = "device-maya", name = "Maya Singh")
    private val priya = User(deviceId = "device-priya", name = "Priya Sharma", profileImageUrl = priyaUrl)

    private val reports = FakeReportRepository(initial = emptyList())
    private val flagging = AdminFlagging(reports) { now }

    private suspend fun flag(
        subject: FlagSubject,
        rule: String = "Accurate listings",
        note: String = "",
        with: AdminFlagging = flagging
    ) = with.flag(subject.target, subject.ownerId, subject.campsiteId, subject.imageUrl, rule, note, admin)

    private suspend fun saved() = reports.observeAll().first()

    private fun daysAgo(days: Long) = Timestamp(Date(now.toDate().time - TimeUnit.DAYS.toMillis(days)))

    private fun images() = buildAdminImages(
        listOf(StoredImage(url = "https://example.com/old.jpg", folder = ImageFolder.CAMPSITES, path = "old.jpg")),
        listOf(lakeview), listOf(maya, priya)
    )

    private fun image(kind: ImageKind) = images().single { it.kind == kind }

    // This checks that flagging a campsite saves one OPEN report against its owner with every field set.
    @Test
    fun flag_campsite_createsOpenReportForOwner() = runBlocking {
        val result = flag(campsiteFlagSubject(lakeview), note = "  Photos are of another site  ")
        assertEquals(FlagResult.Created, result.getOrThrow())
        val report = saved().single()
        assertEquals(
            Report(
                id = report.id, ownerId = "device-maya", campsiteId = "lake",
                reason = "Photos are of another site", ruleBroken = "Accurate listings", reporterCount = 1,
                status = ReportStatus.OPEN, createdAt = now, targetType = ReportTarget.CAMPSITE,
                imageUrl = null, flaggedBy = admin
            ),
            report
        )
    }

    // This checks that a blank note saves the default reason.
    @Test
    fun flag_blankNote_usesDefaultReason() = runBlocking {
        flag(campsiteFlagSubject(lakeview), note = "   ")
        assertEquals("Flagged by an admin", saved().single().reason)
    }

    // This checks that a campsite photo is flagged against the campsite's owner with the campsite's
    // id, and a profile photo against its user with no campsite.
    @Test
    fun flag_image_usesImageOwner() = runBlocking {
        flag(imageFlagSubject(image(ImageKind.CAMPSITE))!!)
        flag(imageFlagSubject(image(ImageKind.PROFILE))!!)
        val byUrl = saved().associateBy { it.imageUrl }
        assertEquals(setOf(lakeUrl, priyaUrl), byUrl.keys)
        assertTrue(byUrl.values.all { it.targetType == ReportTarget.IMAGE })
        assertEquals("device-maya" to "lake", byUrl.getValue(lakeUrl).let { it.ownerId to it.campsiteId })
        assertEquals("device-priya" to "", byUrl.getValue(priyaUrl).let { it.ownerId to it.campsiteId })
    }

    // This checks that an unused file has nobody to flag.
    @Test
    fun imageFlagSubject_unusedFile_isNull() {
        assertNull(imageFlagSubject(image(ImageKind.UNUSED)))
    }

    // This checks that a profile is flagged against its user and has no campsite.
    @Test
    fun flag_profile_hasNoCampsiteId() = runBlocking {
        assertEquals(FlagResult.Created, flag(profileFlagSubject("device-priya")).getOrThrow())
        val report = saved().single()
        assertEquals(ReportTarget.PROFILE, report.targetType)
        assertEquals("device-priya", report.ownerId)
        assertEquals("", report.campsiteId)
    }

    // This checks that flagging the same thing twice keeps one report, but a photo of the same
    // campsite is something else.
    @Test
    fun flag_twice_returnsAlreadyFlagged() = runBlocking {
        flag(campsiteFlagSubject(lakeview))
        assertEquals(FlagResult.AlreadyFlagged, flag(campsiteFlagSubject(lakeview), "Safety").getOrThrow())
        assertEquals("Accurate listings", saved().single().ruleBroken)
        assertEquals(FlagResult.Created, flag(imageFlagSubject(image(ImageKind.CAMPSITE))!!).getOrThrow())
        assertEquals(2, saved().size)
    }

    // This checks that something dismissed earlier can be flagged again.
    @Test
    fun flag_afterDismissed_createsNewReport() = runBlocking {
        flag(campsiteFlagSubject(lakeview))
        reports.setStatus(saved().single().id, ReportStatus.DISMISSED)
        assertEquals(FlagResult.Created, flag(campsiteFlagSubject(lakeview)).getOrThrow())
        assertEquals(2, saved().size)
    }

    // This checks that an open report too old for policy review to list is brought back instead of
    // blocking the flag or adding a second report.
    @Test
    fun flag_oldOpenReport_broughtBackWithoutDuplicate() = runBlocking {
        flag(campsiteFlagSubject(lakeview), with = AdminFlagging(reports) { daysAgo(31) })
        assertEquals(FlagResult.Created, flag(campsiteFlagSubject(lakeview), "Safety").getOrThrow())
        val report = saved().single()
        assertEquals(now, report.createdAt)
        assertEquals("Safety", report.ruleBroken)
    }

    // This checks that an admin can't flag their own profile and nothing is saved.
    @Test
    fun flag_ownProfile_fails() = runBlocking {
        assertTrue(flag(profileFlagSubject(admin)).isFailure)
        assertTrue(saved().isEmpty())
    }

    // This checks that a blank owner, a blank rule or a note over the limit is refused.
    @Test
    fun flag_invalidInput_fails() = runBlocking {
        assertTrue(flag(campsiteFlagSubject(lakeview.copy(ownerId = " "))).isFailure)
        assertTrue(flag(campsiteFlagSubject(lakeview), rule = " ").isFailure)
        assertTrue(flag(campsiteFlagSubject(lakeview), note = "x".repeat(FLAG_NOTE_MAX + 1)).isFailure)
        assertTrue(saved().isEmpty())
    }

    // This checks that a failed save is returned as a failure.
    @Test
    fun flag_saveFails_returnsFailure() = runBlocking {
        val broken = object : ReportRepository by reports {
            override suspend fun save(report: Report) = throw IOException("offline")
        }
        assertTrue(flag(campsiteFlagSubject(lakeview), with = AdminFlagging(broken) { now }).isFailure)
        assertTrue(saved().isEmpty())
    }

    // This checks that a failed look-up is returned as a failure and nothing is saved.
    @Test
    fun flag_lookupFails_returnsFailure() = runBlocking {
        val broken = object : ReportRepository by reports {
            override suspend fun findOpen(
                targetType: ReportTarget, ownerId: String, campsiteId: String, imageUrl: String?
            ): Report? = throw IOException("offline")
        }
        assertTrue(flag(campsiteFlagSubject(lakeview), with = AdminFlagging(broken) { now }).isFailure)
        assertTrue(saved().isEmpty())
    }

    // This checks the dialog's states: open, saved, then already flagged the second time.
    @Test
    fun flagFlow_confirm_doneThenAlreadyFlagged() = runTest(UnconfinedTestDispatcher()) {
        val flow = FlagFlow(this, flagging, admin) { campsiteFlagSubject(lakeview) }
        flow.onConfirm("Safety", "") // dialog isn't open
        assertEquals(FlagState.Idle, flow.state.value)
        flow.onClick()
        assertEquals(FlagState.Choosing, flow.state.value)
        flow.onConfirm("Safety", "")
        assertEquals(FlagState.Done, flow.state.value)
        flow.onClick()
        flow.onConfirm("Safety", "")
        assertEquals(FlagState.AlreadyFlagged, flow.state.value)
        assertEquals(1, saved().size)
    }

    // This checks that while saving, the dialog can't be closed, reopened or confirmed again.
    @Test
    fun flagFlow_saving_ignoresTaps() = runTest(UnconfinedTestDispatcher()) {
        val gate = CompletableDeferred<Unit>()
        val flow = FlagFlow(this, flagging, admin) { gate.await(); campsiteFlagSubject(lakeview) }
        flow.onClick()
        flow.onConfirm("Safety", "")
        flow.onDismiss()
        flow.onClick()
        flow.onConfirm("Safety", "")
        assertEquals(FlagState.Saving, flow.state.value)
        gate.complete(Unit)
        assertEquals(FlagState.Done, flow.state.value)
        assertEquals(1, saved().size)
    }

    // This checks that something that no longer exists ends in Error, can be retried, and dismissed.
    @Test
    fun flagFlow_subjectGone_errorThenDismiss() = runTest(UnconfinedTestDispatcher()) {
        val flow = FlagFlow(this, flagging, admin) { null }
        flow.onClick()
        flow.onConfirm("Safety", "")
        assertEquals(FlagState.Error, flow.state.value)
        flow.onConfirm("Safety", "")
        assertEquals(FlagState.Error, flow.state.value)
        flow.onDismiss()
        assertEquals(FlagState.Idle, flow.state.value)
    }
}
