// OWNER: Zainab (zsaghir) — Admin, Ratings & Policy
// USER STORIES: 03.07.01, 03.01.01, 03.02.01, 03.03.01
// PURPOSE: A report that a user broke an app rule with a campsite, their profile or an image,
//          stored in the reports collection. Follows the Report CRC card on the wiki.
// Outstanding issues: none.
// AI assistance: Used AI (Claude Code) to help write this file.
package com.example.trails.data.model

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId

/**
 * A report that a user broke an app rule, reviewed by an admin (US 03.07.01). Every field has a
 * default, so documents saved before a field was added still load.
 *
 * @property id Firestore document id.
 * @property ownerId Device id of the reported user: the campsite's or image's owner, or the profile's user.
 * @property campsiteId Id of the campsite the report is about, or whose photo it is about; blank
 *   for a profile or a profile photo.
 * @property reason What was reported, e.g. "Misleading photos"; for an admin's flag, their note.
 * @property ruleBroken The app rule the owner broke, e.g.
 *   "Accurate listings · photos and details must match the campsite".
 * @property reporterCount How many campers made this same report; at least 1.
 * @property status Where the report stands in the admin's review.
 * @property createdAt When the report was first filed.
 * @property targetType What the report is about; reports saved before this field are about a campsite.
 * @property imageUrl URL of the reported image, or null if the report isn't about an image.
 * @property flaggedBy Device id of the admin who flagged it, or blank if campers reported it.
 */
data class Report(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val campsiteId: String = "",
    val reason: String = "",
    val ruleBroken: String = "",
    val reporterCount: Int = 1,
    val status: ReportStatus = ReportStatus.OPEN,
    val createdAt: Timestamp? = null,
    val targetType: ReportTarget = ReportTarget.CAMPSITE,
    val imageUrl: String? = null,
    val flaggedBy: String = ""
) {
    /**
     * Checks the fields a report needs before it's saved. The campsite is only required for a
     * campsite report, and the image URL only for an image report.
     * Kept as a function rather than init checks because Firestore builds objects from defaults.
     *
     * @return error messages keyed by field name; empty if the report can be saved.
     */
    fun validate(): Map<String, String> = buildMap {
        if (ownerId.isBlank()) put("ownerId", "Reported owner is required")
        if (targetType == ReportTarget.CAMPSITE && campsiteId.isBlank()) {
            put("campsiteId", "Reported campsite is required")
        }
        if (targetType == ReportTarget.IMAGE && imageUrl.isNullOrBlank()) {
            put("imageUrl", "Reported image is required")
        }
        if (reason.isBlank()) put("reason", "Reason is required")
        if (ruleBroken.isBlank()) put("ruleBroken", "Rule broken is required")
        if (reporterCount < 1) put("reporterCount", "At least 1 camper must have reported it")
    }
}
