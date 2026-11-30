// Intent tests for the mode strip, the join messages and the advice bar (US 01.01.06, 03.11.01).
// OWNER: shared — anyone can add via a small PR reviewed by any teammate.
// Outstanding issues: None currently known.
// AI assistance: Used AI to help write the tests.
package com.example.trails.ui.profile

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.trails.data.model.Role
import com.example.trails.ui.mascot.MascotTipContent
import com.example.trails.ui.mascot.MascotTags
import com.example.trails.ui.mascot.MascotTip
import com.example.trails.ui.theme.TrailsTheme
import com.example.trails.ui.waitlist.JoinAccess
import com.example.trails.ui.waitlist.JoinBlockedContent
import com.example.trails.ui.waitlist.JoinBlockedTags
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ModeStripContentTest {

    @get:Rule
    val composeRule = createComposeRule()

    private var taps = 0

    @Test
    fun strip_namesTheMode_andSwitches() {
        composeRule.setContent { TrailsTheme { ModeStripContent(Role.OWNER, onSwitch = { taps++ }) } }
        composeRule.onNodeWithText("Hosting mode").assertIsDisplayed()
        composeRule.onNodeWithTag(ModeStripTags.SWITCH).performClick()
        assertEquals(1, taps)
    }

    @Test
    fun ownCampsite_offersManageOnlyWhileHosting() {
        composeRule.setContent {
            TrailsTheme { JoinBlockedContent(JoinAccess.OWN, Role.OWNER, onManage = { taps++ }, onSwitch = {}) }
        }
        composeRule.onNodeWithTag(JoinBlockedTags.SWITCH).assertDoesNotExist()
        composeRule.onNodeWithTag(JoinBlockedTags.MANAGE).performClick()
        assertEquals(1, taps)
    }

    @Test
    fun ownCampsite_asCamper_offersNothing() {
        composeRule.setContent {
            TrailsTheme { JoinBlockedContent(JoinAccess.OWN, Role.ENTRANT, onManage = {}, onSwitch = {}) }
        }
        composeRule.onNodeWithTag(JoinBlockedTags.MANAGE).assertDoesNotExist()
        composeRule.onNodeWithTag(JoinBlockedTags.SWITCH).assertDoesNotExist()
    }

    @Test
    fun wrongMode_offersSwitch() {
        composeRule.setContent {
            TrailsTheme { JoinBlockedContent(JoinAccess.NEEDS_CAMPER_MODE, Role.OWNER, onManage = {}, onSwitch = { taps++ }) }
        }
        composeRule.onNodeWithTag(JoinBlockedTags.SWITCH).performClick()
        assertEquals(1, taps)
    }

    @Test
    fun tip_closesWhenTapped() {
        composeRule.setContent { TrailsTheme { MascotTipContent(MascotTip.BROWSE, "Hello", onDismiss = { taps++ }) } }
        composeRule.onNodeWithTag(MascotTags.BUBBLE).performClick()
        assertEquals(1, taps)
    }
}
