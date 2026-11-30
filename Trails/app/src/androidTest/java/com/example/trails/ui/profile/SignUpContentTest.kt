// Intent tests for Sign up (US 01.09.01).
// OWNER: Aarav (aarav-kapoor-cs) — Identity, Profile & Roles
// Outstanding issues: None currently known.
// AI assistance: Used AI to help write the sign up screen tests.
package com.example.trails.ui.profile

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.trails.ui.theme.TrailsTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SignUpContentTest {

    @get:Rule
    val composeRule = createComposeRule()

    private var signUps = 0
    private var rerolls = 0
    private var policies = 0

    private fun showSignUp(saveState: SaveState = SaveState.Idle) {
        composeRule.setContent {
            TrailsTheme {
                SignUpContent(
                    identity = GeneratedIdentity("Mossy Fox", Mascot.FOX),
                    saveState = saveState,
                    onReroll = { rerolls++ },
                    onSignUp = { signUps++ },
                    onPolicy = { policies++ }
                )
            }
        }
    }

    @Test
    fun signUp_showsTheLogoMascotAndName() {
        showSignUp()
        composeRule.onNodeWithTag(SignUpTags.LOGO).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag(SignUpTags.NAME).performScrollTo().assertTextEquals("Mossy Fox")
        composeRule.onNodeWithTag(SignUpTags.MASCOT).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun startExploring_signsUpWithNothingTyped() {
        showSignUp()
        composeRule.onNodeWithTag(SignUpTags.SIGN_UP).performScrollTo().assertIsEnabled().performClick()
        assertEquals(1, signUps)
    }

    @Test
    fun reroll_asksForAnotherMascotAndName() {
        showSignUp()
        composeRule.onNodeWithContentDescription("Pick a different mascot and name").performScrollTo().performClick()
        assertEquals(1, rerolls)
    }

    @Test
    fun policyLink_opensThePolicy() {
        showSignUp()
        composeRule.onNodeWithTag(SignUpTags.POLICY).performScrollTo().performClick()
        assertEquals(1, policies)
    }

    @Test
    fun saving_disablesTheButtons() {
        showSignUp(saveState = SaveState.Saving)
        composeRule.onNodeWithTag(SignUpTags.SIGN_UP).assertIsNotEnabled()
        composeRule.onNodeWithTag(SignUpTags.REROLL).assertIsNotEnabled()
    }

    @Test
    fun failure_showsTheErrorAndAllowsARetry() {
        showSignUp(saveState = SaveState.Failed("offline"))
        composeRule.onNodeWithTag(SignUpTags.ERROR).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag(SignUpTags.SIGN_UP).performScrollTo().assertIsEnabled()
    }
}
