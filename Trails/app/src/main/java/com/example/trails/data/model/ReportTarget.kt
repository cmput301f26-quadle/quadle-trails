// OWNER: Zainab (zsaghir) — Admin, Ratings & Policy
// USER STORIES: 03.07.01, 03.01.01, 03.02.01, 03.03.01
// PURPOSE: What kind of content a policy report is about.
// Outstanding issues: none.
// AI assistance: Used AI (Claude Code) to help write this file.
package com.example.trails.data.model

/** What a [Report] is about. Stored in Firestore as the enum name. */
enum class ReportTarget {
    /** A campsite listing. */
    CAMPSITE,

    /** A user's profile. */
    PROFILE,

    /** An uploaded image: a campsite's photo or a user's profile photo. */
    IMAGE
}
