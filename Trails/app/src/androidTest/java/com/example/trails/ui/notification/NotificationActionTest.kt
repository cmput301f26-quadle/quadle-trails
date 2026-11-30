// bugs were fixed by chitkarsh rathi
// OWNER: Chitkarsh (chitkarshrathi) — Notifications Action Buttons Test
// PURPOSE: Verify that lottery win notifications render action buttons matching Figma 367:2409.
// OUTSTANDING ISSUES: None.

package com.example.trails.ui.notification

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.navigation.compose.rememberNavController
import com.example.trails.data.model.Notification
import com.example.trails.data.model.NotificationType
import com.example.trails.ui.theme.TrailsTheme
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class NotificationActionTest {

    @get:Rule
    val composeRule = createComposeRule()

    // bug fixed by chitkarsh rathi: verify single-site win notification shows Select Dates button
    @Test
    fun lotterySingleWin_showsSelectDatesButton() {
        var clicked = false
        val singleWin = Notification(
            recipient = "test-user",
            title = "You've won the lottery for Banff",
            content = "Select your dates to complete booking.",
            type = NotificationType.LOTTERY_SINGLE,
            lotteryId = "lottery-1",
            campsiteId = "campsite-1",
            timestamp = Timestamp.now()
        )

        composeRule.setContent {
            val navController = rememberNavController()
            TrailsTheme {
                NotificationList().RenderList(
                    navController = navController,
                    items = listOf(singleWin)
                )
            }
        }

        composeRule.onNodeWithText("Select Dates").assertIsDisplayed()
    }

    // bug fixed by chitkarsh rathi: verify multi-site win notification shows Choose Site button
    @Test
    fun lotteryMultiWin_showsChooseSiteButton() {
        val multiWin = Notification(
            recipient = "test-user",
            title = "You're a multi site winner!",
            content = "Select which campsite and dates to book.",
            type = NotificationType.LOTTERY_MULTI,
            lotteryId = "lottery-multi",
            campsiteId = "campsite-1",
            timestamp = Timestamp.now()
        )

        composeRule.setContent {
            val navController = rememberNavController()
            TrailsTheme {
                NotificationList().RenderList(
                    navController = navController,
                    items = listOf(multiWin)
                )
            }
        }

        composeRule.onNodeWithText("Choose Site").assertIsDisplayed()
    }
}
