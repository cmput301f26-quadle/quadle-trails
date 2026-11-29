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
    IMAGE_REMOVED
}