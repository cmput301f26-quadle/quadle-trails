// Intent tests for Sign up and the signed-in screen (US 01.09.01, 01.07.03, 01.08.02).
// OWNER: Aarav (aarav-kapoor-cs) — Identity, Profile & Roles
// Outstanding issues: None currently known.
// AI assistance: Used AI to help write the sign up screen tests.
package com.example.trails.ui.profile

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.trails.data.model.User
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
    private var photoPicks = 0

    /** Shows Sign up with a form that updates as the test types, like the real screen. */
    private fun showSignUp(saveState: SaveState = SaveState.Idle, photo: String? = null) {
        composeRule.setContent {
            var form by remember { mutableStateOf(ProfileForm()) }
            TrailsTheme {
                SignUpContent(
                    form = form,
                    errors = ProfileFormErrors(),
                    saveState = saveState,
                    deviceIdLabel = "QD-••••-7A2F",
                    photoUri = photo,
                    onNameChange = { form = form.copy(name = it) },
                    onEmailChange = { form = form.copy(email = it) },
                    onPhoneChange = { form = form.copy(phone = it) },
                    onPickPhoto = { photoPicks++ },
                    onRemovePhoto = {},
                    onSignUp = { signUps++ }
                )
            }
        }
    }

    @Test
    fun signUp_showsTheFormAndNoPasswordMessage() {
        showSignUp()
        composeRule.onNodeWithTag(SignUpTags.SCREEN).assertIsDisplayed()
        composeRule.onNodeWithText("No username or password").assertIsDisplayed()
        composeRule.onNodeWithTag(SignUpTags.NAME).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag(SignUpTags.EMAIL).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag(SignUpTags.PHONE).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun signUp_isDisabledUntilNameAndEmailAreFilled() {
        showSignUp()
        composeRule.onNodeWithTag(SignUpTags.SIGN_UP).performScrollTo().assertIsNotEnabled()
        composeRule.onNodeWithTag(SignUpTags.NAME).performScrollTo().performTextInput("Aarav Kapoor")
        composeRule.onNodeWithTag(SignUpTags.SIGN_UP).performScrollTo().assertIsNotEnabled()
        composeRule.onNodeWithTag(SignUpTags.EMAIL).performScrollTo().performTextInput("aarav@example.com")
        composeRule.onNodeWithTag(SignUpTags.SIGN_UP).performScrollTo().assertIsEnabled().performClick()
        assertEquals(1, signUps)
    }

    @Test
    fun signUp_photoOpensThePicker() {
        showSignUp()
        composeRule.onNodeWithTag(SignUpTags.ADD_PHOTO).performScrollTo().performClick()
        assertEquals(1, photoPicks)
    }

    @Test
    fun signUp_failureShowsTheError() {
        showSignUp(saveState = SaveState.Failed("offline"))
        composeRule.onNodeWithTag(SignUpTags.ERROR).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun signedIn_showsNameFirebaseMethodAndDeviceId() {
        val aarav = User(deviceId = "uid-7a2f", name = "Aarav Kapoor", email = "aarav@example.com")
        composeRule.setContent { TrailsTheme { SignedInContent(aarav, "QD-••••-7A2F", onContinue = { signUps++ }) } }
        composeRule.onNodeWithTag(SignUpTags.SIGNED_IN_GREETING).assertTextContains("Aarav Kapoor", substring = true)
        composeRule.onNodeWithText("Signed in with Firebase anonymous sign-in").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag(ProfileTags.DEVICE_ID).performScrollTo().assertTextContains("QD-••••-7A2F")
        composeRule.onNodeWithTag(SignUpTags.CONTINUE).performScrollTo().performClick()
        assertEquals(1, signUps)
    }
}
