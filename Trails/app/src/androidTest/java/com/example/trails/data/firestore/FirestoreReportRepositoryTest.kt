// OWNER: Zainab (zsaghir) — Admin, Ratings & Policy
// USER STORIES: 03.07.01
// PURPOSE: *** LIVE-FIRESTORE TEST *** Saves, finds, changes and deletes one report in the app's real
//   Firestore project, using a random "test-flag-owner-..." owner. Needs internet. Every document it
//   writes is deleted in @After, and so is the anonymous sign-in if this test created it.
// Outstanding issues: if the process is killed mid-test, the report stays until deleted by hand in
//   the Firebase console (its ownerId starts with "test-flag-owner-").
// AI assistance: Used AI (Claude Code) to help write this file.
package com.example.trails.data.firestore

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.trails.data.model.Collections
import com.example.trails.data.model.Report
import com.example.trails.data.model.ReportStatus
import com.example.trails.data.model.ReportTarget
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import java.util.UUID
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** LIVE-FIRESTORE TEST: runs against the real reports collection and cleans up after itself. */
@RunWith(AndroidJUnit4::class)
class FirestoreReportRepositoryTest {

    private val auth = FirebaseAuth.getInstance()
    private val collection = FirebaseFirestore.getInstance().collection(Collections.REPORTS)
    private val repo = FirestoreReportRepository()
    private val ownerId = "test-flag-owner-${UUID.randomUUID()}"
    private val imageUrl = "https://example.com/$ownerId.jpg"
    private var signedInHere = false

    /** Runs [block], failing instead of hanging if Firestore can't be reached. */
    private fun live(block: suspend () -> Unit) = runBlocking { withTimeout(60_000) { block() } }

    private suspend fun stored() =
        collection.whereEqualTo("ownerId", ownerId).get(Source.SERVER).await().documents

    @Before
    fun signIn() = live {
        if (auth.currentUser == null) {
            auth.signInAnonymously().await()
            signedInHere = true
        }
    }

    @After
    fun deleteTestData() = live {
        stored().forEach { it.reference.delete().await() }
        assertTrue("test reports left in Firestore", stored().isEmpty())
        if (signedInHere) auth.currentUser?.delete()?.await()
    }

    // This checks that a saved image report gets an auto id, is found by findOpen with every field
    // intact, is stored with the enum names, and is no longer open after setStatus.
    @Test
    fun saveFindOpenSetStatus_roundTrips() = live {
        val report = Report(
            ownerId = ownerId, campsiteId = "test-flag-campsite", reason = "Live test", ruleBroken = "Other",
            reporterCount = 1, status = ReportStatus.OPEN, createdAt = Timestamp(Timestamp.now().seconds, 0),
            targetType = ReportTarget.IMAGE, imageUrl = imageUrl, flaggedBy = "test-flag-admin"
        )
        assertNull(repo.findOpen(ReportTarget.IMAGE, ownerId, "test-flag-campsite", imageUrl))
        repo.save(report)

        val found = repo.findOpen(ReportTarget.IMAGE, ownerId, "test-flag-campsite", imageUrl)
        assertNotNull(found)
        assertTrue(found!!.id.isNotBlank())
        assertEquals(report.copy(id = found.id), found)

        val fields = collection.document(found.id).get(Source.SERVER).await().data.orEmpty()
        assertEquals(
            setOf(
                "ownerId", "campsiteId", "reason", "ruleBroken", "reporterCount", "status", "createdAt",
                "targetType", "imageUrl", "flaggedBy"
            ),
            fields.keys
        )
        assertEquals("IMAGE", fields["targetType"])
        assertEquals("OPEN", fields["status"])

        repo.setStatus(found.id, ReportStatus.CONTENT_REMOVED)
        assertEquals("CONTENT_REMOVED", stored().single().getString("status"))
        assertNull(repo.findOpen(ReportTarget.IMAGE, ownerId, "test-flag-campsite", imageUrl))
    }

    // This checks that findOpen's campsite and profile queries work too (no composite index needed)
    // and each finds only its own report.
    @Test
    fun findOpen_campsiteAndProfile_findOwnReport() = live {
        val campsite = Report(
            ownerId = ownerId, campsiteId = "test-flag-campsite", reason = "Live test", ruleBroken = "Other",
            createdAt = Timestamp.now(), flaggedBy = "test-flag-admin"
        )
        repo.save(campsite)
        repo.save(campsite.copy(campsiteId = "", targetType = ReportTarget.PROFILE))
        val foundCampsite = repo.findOpen(ReportTarget.CAMPSITE, ownerId, "test-flag-campsite", null)
        val foundProfile = repo.findOpen(ReportTarget.PROFILE, ownerId, "", null)
        assertEquals(ReportTarget.CAMPSITE, foundCampsite?.targetType)
        assertEquals(ReportTarget.PROFILE, foundProfile?.targetType)
    }
}
