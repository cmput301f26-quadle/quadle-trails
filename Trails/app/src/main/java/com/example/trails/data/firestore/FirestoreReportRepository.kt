// OWNER: Zainab (zsaghir) — Admin, Ratings & Policy
// USER STORIES: 03.07.01, 03.01.01, 03.02.01, 03.03.01
// PURPOSE: Firestore-backed ReportRepository for the reports collection.
// Outstanding issues:
//  - Needs a live Firestore, so it isn't unit-tested itself; FakeReportRepository and
//    Report.validate() are, and FirestoreReportRepositoryTest (androidTest) checks it live.
//  - Campers have no screen to file reports (no user story covers it), so reports come from
//    admins flagging content or from the Firebase console.
//  - Read errors (e.g. PERMISSION_DENIED) while watching are logged and treated as "no reports" so
//    the app doesn't crash; findOpen and write errors are logged and passed on to the caller.
//  - Documents saved before targetType existed load as campsite reports but findOpen doesn't
//    match them, because the stored field is missing.
// AI assistance: Used AI (Claude Code) to help write this file.
package com.example.trails.data.firestore

import android.util.Log
import com.example.trails.data.model.Collections
import com.example.trails.data.model.Report
import com.example.trails.data.model.ReportStatus
import com.example.trails.data.model.ReportTarget
import com.example.trails.data.repository.ReportRepository
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.Source
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

/**
 * Reads and writes [Report]s in the [Collections.REPORTS] Firestore collection.
 *
 * Firebase is only touched on first use, so creating this class under a JVM unit test
 * never starts Firebase.
 *
 * @param db the Firestore instance; defaults to the app's default instance.
 */
class FirestoreReportRepository(
    db: Lazy<FirebaseFirestore> = lazy { FirebaseFirestore.getInstance() }
) : ReportRepository {

    private val reports by lazy { db.value.collection(Collections.REPORTS) }

    override fun observeAll(): Flow<List<Report>> = observe(reports)

    override fun observeForOwner(ownerId: String): Flow<List<Report>> =
        observe(reports.whereEqualTo("ownerId", ownerId))

    override suspend fun save(report: Report) {
        val errors = report.validate()
        require(errors.isEmpty()) { "Invalid report: $errors" }
        val doc = if (report.id.isBlank()) reports.document() else reports.document(report.id)
        try {
            doc.set(report).await()
        } catch (e: Exception) {
            Log.w(TAG, "Couldn't save report ${doc.id}", e)
            throw e
        }
    }

    /** Updates every matching report in one batch, so they all change or none do. */
    override suspend fun setStatusForOwner(ownerId: String, from: ReportStatus, to: ReportStatus) {
        try {
            val snapshot = reports
                .whereEqualTo("ownerId", ownerId)
                .whereEqualTo("status", from.name)
                .get().await()
            if (snapshot.isEmpty) return
            val batch = reports.firestore.batch()
            snapshot.documents.forEach { batch.update(it.reference, "status", to.name) }
            batch.commit().await()
        } catch (e: Exception) {
            Log.w(TAG, "Couldn't move reports for $ownerId from $from to $to", e)
            throw e
        }
    }

    /**
     * Finds an OPEN report about exactly one campsite, profile or image. Only equality filters, so
     * no composite index is needed. Always asks the server: offline, a default read would answer
     * from the local cache and the save after it would then wait forever instead of failing.
     *
     * @param targetType what kind of content the report is about.
     * @param ownerId device id of the reported user.
     * @param campsiteId id of the reported campsite; not used for images.
     * @param imageUrl URL of the reported image; only used for images.
     * @return the newest matching report, or null if there is none.
     * @throws Exception if the read fails (logged first).
     */
    override suspend fun findOpen(
        targetType: ReportTarget,
        ownerId: String,
        campsiteId: String,
        imageUrl: String?
    ): Report? {
        try {
            val query = reports
                .whereEqualTo("status", ReportStatus.OPEN.name)
                .whereEqualTo("targetType", targetType.name)
                .whereEqualTo("ownerId", ownerId)
            val exact = if (targetType == ReportTarget.IMAGE) query.whereEqualTo("imageUrl", imageUrl)
            else query.whereEqualTo("campsiteId", campsiteId)
            return exact.get(Source.SERVER).await().toObjects(Report::class.java)
                .maxByOrNull { it.createdAt?.toDate()?.time ?: Long.MIN_VALUE }
        } catch (e: Exception) {
            Log.w(TAG, "Couldn't look for an open $targetType report against $ownerId", e)
            throw e
        }
    }

    /**
     * Updates only the status field of one report; fails if the document doesn't exist.
     *
     * @param reportId id of the report to change.
     * @param status the status it is given, stored as its enum name.
     * @throws Exception if no report has that id or the write fails (logged first).
     */
    override suspend fun setStatus(reportId: String, status: ReportStatus) {
        try {
            reports.document(reportId).update("status", status.name).await()
        } catch (e: Exception) {
            Log.w(TAG, "Couldn't set report $reportId to $status", e)
            throw e
        }
    }

    /** Turns a Firestore query into a Flow that re-emits on every change, newest first. */
    private fun observe(query: Query): Flow<List<Report>> = callbackFlow {
        val registration = query.addSnapshotListener { snapshot, error ->
            if (error != null) {
                Log.w(TAG, "Couldn't read reports", error)
                trySend(emptyList())
                close()
                return@addSnapshotListener
            }
            try {
                val list = snapshot?.toObjects(Report::class.java).orEmpty()
                    .sortedByDescending { it.createdAt?.toDate()?.time ?: Long.MIN_VALUE }
                trySend(list)
            } catch (e: Exception) { // a document that doesn't match Report
                Log.w(TAG, "Couldn't read reports", e)
                trySend(emptyList())
            }
        }
        awaitClose { registration.remove() }
    }

    private companion object {
        const val TAG = "FirestoreReportRepo"
    }
}
