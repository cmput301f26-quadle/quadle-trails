// OWNER: Zainab (zsaghir) — Admin, Ratings & Policy
// USER STORIES: 03.07.01
// PURPOSE: In-memory ReportRepository seeded from TestReports.
// Outstanding issues: none.
// AI assistance: Used AI (Claude Code) to help write this file.
package com.example.trails.data.fake

import com.example.trails.data.model.Report
import com.example.trails.data.model.ReportStatus
import com.example.trails.data.model.ReportTarget
import com.example.trails.data.repository.ReportRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import java.util.UUID

/**
 * In-memory [ReportRepository] for previews and tests. Changes are lost when the app closes.
 *
 * @param initial reports to start with; defaults to [TestReports.all].
 */
class FakeReportRepository(initial: List<Report> = TestReports.all) : ReportRepository {
    private val reports = MutableStateFlow(initial)

    override fun observeAll(): Flow<List<Report>> =
        reports.map { list -> newestFirst(list) }

    override fun observeForOwner(ownerId: String): Flow<List<Report>> =
        reports.map { list -> newestFirst(list.filter { it.ownerId == ownerId }) }

    override suspend fun save(report: Report) {
        val errors = report.validate()
        require(errors.isEmpty()) { "Invalid report: $errors" }
        val stored = if (report.id.isBlank()) report.copy(id = UUID.randomUUID().toString()) else report
        reports.update { list -> list.filterNot { it.id == stored.id } + stored }
    }

    override suspend fun setStatusForOwner(ownerId: String, from: ReportStatus, to: ReportStatus) {
        reports.update { list ->
            list.map { if (it.ownerId == ownerId && it.status == from) it.copy(status = to) else it }
        }
    }

    /**
     * Finds an OPEN report about exactly one campsite, profile or image.
     *
     * @param targetType what kind of content the report is about.
     * @param ownerId device id of the reported user.
     * @param campsiteId id of the reported campsite; not used for images.
     * @param imageUrl URL of the reported image; only used for images.
     * @return the newest matching report, or null if there is none.
     */
    override suspend fun findOpen(
        targetType: ReportTarget,
        ownerId: String,
        campsiteId: String,
        imageUrl: String?
    ): Report? = newestFirst(reports.value).firstOrNull {
        it.status == ReportStatus.OPEN && it.targetType == targetType && it.ownerId == ownerId &&
            if (targetType == ReportTarget.IMAGE) it.imageUrl == imageUrl else it.campsiteId == campsiteId
    }

    /**
     * Gives one report a new status.
     *
     * @param reportId id of the report to change.
     * @param status the status it is given.
     * @throws NoSuchElementException if no report has that id.
     */
    override suspend fun setStatus(reportId: String, status: ReportStatus) {
        if (reports.value.none { it.id == reportId }) throw NoSuchElementException("Report not found")
        reports.update { list -> list.map { if (it.id == reportId) it.copy(status = status) else it } }
    }

    private fun newestFirst(list: List<Report>) =
        list.sortedByDescending { it.createdAt?.toDate()?.time ?: Long.MIN_VALUE }
}
