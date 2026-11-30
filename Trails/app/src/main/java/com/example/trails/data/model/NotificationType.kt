// OWNER: Kasey (kcstarlight7)
// USER STORIES: Anything related to notifications sending/receiving.
// PURPOSE: For defining the notification types that will/can be sent.
// OUTSTANDING ISSUES: None known.

package com.example.trails.data.model

enum class NotificationType {
    RESERVE_CONFIRM,
    RESERVE_CANCEL,
    LOTTERY_SINGLE,
    LOTTERY_MULTI,
    LOTTERY_LOST,

    /** A message an owner sent to everyone on a lottery's waitlist (US 02.10.01). */
    OWNER_MESSAGE,

    /** An admin removed the user's campsite or profile photo for breaking the app policy (US 03.03.01). */
    IMAGE_REMOVED,

    /** An admin removed the user's profile for breaking the app policy (US 03.02.01, 03.07.01). */
    PROFILE_REMOVED,

    /** Tells an admin they removed a campsite (US 03.01.01). */
    CAMPSITE_REMOVED,

    /** Tells an admin they removed a campsite rating (US 03.09.01). */
    RATING_REMOVED,

    /** Tells an admin they removed the text of a campsite review (US 03.10.01). */
    REVIEW_REMOVED
}