// Sign up on a new device and the one-time "You're signed in" screen (US 01.09.01, 01.07.03, 01.08.02).
// OWNER: Aarav (aarav-kapoor-cs) — Identity, Profile & Roles
// Outstanding issues: None currently known.
// AI assistance: Used AI to help build the sign up form and signed-in confirmation screens.
package com.example.trails.ui.profile

import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.trails.R
import com.example.trails.data.model.User
import com.example.trails.ui.common.rememberImagePicker
import com.example.trails.ui.theme.Ember
import com.example.trails.ui.theme.Mist
import com.example.trails.ui.theme.TrailGreen
import com.example.trails.ui.theme.TrailsTheme

/**
 * Connects Sign up to the profile ViewModel. Shown whenever this device has no profile,
 * so nobody reaches the campsites without signing up.
 *
 * @param viewModel the profile controller for this device.
 * @param onSignUpPressed called when Sign up is pressed, before the profile is saved.
 * @param modifier modifier for the screen.
 * @param currentId the device id the app runs as, to mark it in the sample user list.
 * @param onUseSampleUser switches to a sample user, or null to hide that list.
 */
@Composable
fun SignUpScreen(
    viewModel: ProfileViewModel,
    onSignUpPressed: () -> Unit = {},
    modifier: Modifier = Modifier,
    currentId: String? = null,
    onUseSampleUser: ((String) -> Unit)? = null
) {
    val form by viewModel.form.collectAsState()
    val errors by viewModel.errors.collectAsState()
    val saveState by viewModel.saveState.collectAsState()
    val photo by viewModel.signUpPhoto.collectAsState()
    val pickPhoto = rememberImagePicker(viewModel::onSignUpPhotoPicked)

    SignUpContent(
        form = form,
        errors = errors,
        saveState = saveState,
        deviceIdLabel = viewModel.deviceIdLabel,
        photoUri = photo,
        onNameChange = viewModel::onNameChange,
        onEmailChange = viewModel::onEmailChange,
        onPhoneChange = viewModel::onPhoneChange,
        onPickPhoto = pickPhoto,
        onRemovePhoto = viewModel::onSignUpPhotoRemoved,
        onSignUp = {
            onSignUpPressed()
            viewModel.onSignUpClicked()
        },
        modifier = modifier,
        currentId = currentId,
        onUseSampleUser = onUseSampleUser
    )
}

/**
 * Stateless Sign up form: optional photo, name, email and optional phone. Sign up stays
 * disabled until name and email have text.
 *
 * @param form the values typed in.
 * @param errors validation problems to show under the fields.
 * @param saveState progress of signing up.
 * @param deviceIdLabel the masked device id the profile will be saved under.
 * @param photoUri the picked photo, or null.
 * @param onNameChange called as the name is typed.
 * @param onEmailChange called as the email is typed.
 * @param onPhoneChange called as the phone is typed.
 * @param onPickPhoto opens the photo picker.
 * @param onRemovePhoto clears the picked photo.
 * @param onSignUp called from "Sign up".
 * @param modifier modifier for the screen.
 * @param currentId the device id the app runs as, to mark it in the sample user list.
 * @param onUseSampleUser switches to a sample user, or null to hide that list.
 */
@Composable
fun SignUpContent(
    form: ProfileForm,
    errors: ProfileFormErrors,
    saveState: SaveState,
    deviceIdLabel: String,
    photoUri: String?,
    onNameChange: (String) -> Unit,
    onEmailChange: (String) -> Unit,
    onPhoneChange: (String) -> Unit,
    onPickPhoto: () -> Unit,
    onRemovePhoto: () -> Unit,
    onSignUp: () -> Unit,
    modifier: Modifier = Modifier,
    currentId: String? = null,
    onUseSampleUser: ((String) -> Unit)? = null
) {
    val saving = saveState == SaveState.Saving

    ProfilePage(
        title = stringResource(R.string.signup_screen_title),
        tag = SignUpTags.SCREEN,
        modifier = modifier
    ) {
        Image(
            painter = painterResource(R.drawable.sample_campsite_hinton),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth()
                .height(110.dp)
                .clip(RoundedCornerShape(12.dp))
                .testTag(ProfileTags.HERO)
        )
        Text(stringResource(R.string.profile_welcome_title), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
        Text(stringResource(R.string.signup_body), style = MaterialTheme.typography.bodyMedium, color = Mist)
        GreenCard(stringResource(R.string.profile_no_password_title), stringResource(R.string.signup_no_password_body))

        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                Modifier
                    .size(96.dp)
                    .clip(CircleShape)
                    .clickable(enabled = !saving, onClick = onPickPhoto)
                    .border(2.dp, TrailGreen, CircleShape)
                    .padding(4.dp)
                    .testTag(SignUpTags.PHOTO),
                contentAlignment = Alignment.Center
            ) {
                Avatar(photoUri, size = 86.dp)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onPickPhoto, enabled = !saving, modifier = Modifier.testTag(SignUpTags.ADD_PHOTO)) {
                    Text(
                        stringResource(if (photoUri == null) R.string.signup_add_photo else R.string.profile_change_photo),
                        style = MaterialTheme.typography.labelMedium
                    )
                }
                if (photoUri != null) {
                    TextButton(onClick = onRemovePhoto, enabled = !saving, modifier = Modifier.testTag(SignUpTags.REMOVE_PHOTO)) {
                        Text(stringResource(R.string.profile_remove_photo), style = MaterialTheme.typography.labelMedium, color = Ember)
                    }
                }
            }
        }

        ProfileField(stringResource(R.string.profile_name_label), form.name, errors.name, onNameChange, SignUpTags.NAME)
        ProfileField(
            stringResource(R.string.profile_email_label), form.email, errors.email, onEmailChange,
            SignUpTags.EMAIL, KeyboardType.Email
        )
        ProfileField(
            stringResource(R.string.profile_phone_label), form.phone, errors.phone, onPhoneChange,
            SignUpTags.PHONE, KeyboardType.Phone
        )

        if (saveState is SaveState.Failed) {
            StatusText(stringResource(R.string.signup_error), SignUpTags.ERROR, Ember)
        }
        Button(
            onClick = onSignUp,
            enabled = !saving && canSubmitSignUp(form),
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .testTag(SignUpTags.SIGN_UP)
        ) {
            Text(stringResource(if (saving) R.string.signup_signing_up else R.string.signup_button))
        }

        DeviceIdCard(deviceIdLabel, stringResource(R.string.signup_device_hint))
        if (onUseSampleUser != null) SampleUserSwitcher(currentId, onUseSampleUser)
    }
}

/**
 * Shown once, right after signing up: confirms the profile is saved and that the device
 * was signed in with Firebase anonymous sign-in (US 01.09.01).
 *
 * @param user the new profile.
 * @param deviceIdLabel the masked device id; its last four characters match the Firebase UID.
 * @param onContinue called from "Continue to campsites".
 * @param modifier modifier for the screen.
 */
@Composable
fun SignedInContent(
    user: User,
    deviceIdLabel: String,
    onContinue: () -> Unit,
    modifier: Modifier = Modifier
) {
    ProfilePage(
        title = stringResource(R.string.signed_in_screen_title),
        tag = SignUpTags.SIGNED_IN,
        modifier = modifier
    ) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Avatar(user.profileImageUrl, size = 96.dp)
        }
        Text(
            stringResource(R.string.signed_in_title, user.name),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .testTag(SignUpTags.SIGNED_IN_GREETING)
        )
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            GreenBadge(stringResource(R.string.signed_in_badge), withCheck = true)
        }
        GreenCard(stringResource(R.string.signed_in_method_title), stringResource(R.string.signed_in_method_body))
        DeviceIdCard(deviceIdLabel, stringResource(R.string.signed_in_device_hint))
        Text(stringResource(R.string.signed_in_next_time), style = MaterialTheme.typography.bodySmall, color = Mist)
        PrimaryButton(stringResource(R.string.signed_in_continue), onContinue, SignUpTags.CONTINUE)
    }
}

/** Test tags for Sign up and the signed-in screen. */
object SignUpTags {
    const val SCREEN = "signup"
    const val PHOTO = "signup_photo"
    const val ADD_PHOTO = "signup_add_photo"
    const val REMOVE_PHOTO = "signup_remove_photo"
    const val NAME = "signup_name"
    const val EMAIL = "signup_email"
    const val PHONE = "signup_phone"
    const val SIGN_UP = "signup_button"
    const val ERROR = "signup_error"
    const val SIGNED_IN = "signed_in"
    const val SIGNED_IN_GREETING = "signed_in_greeting"
    const val CONTINUE = "signed_in_continue"
}

/** Preview: Sign up on a new device. */
@Preview(showBackground = true, backgroundColor = 0xFF0B0F0C)
@Composable
private fun SignUpPreview() {
    TrailsTheme {
        SignUpContent(
            form = ProfileForm(name = "Aarav Kapoor"), errors = ProfileFormErrors(), saveState = SaveState.Idle,
            deviceIdLabel = "QD-••••-7A2F", photoUri = null, onNameChange = {}, onEmailChange = {},
            onPhoneChange = {}, onPickPhoto = {}, onRemovePhoto = {}, onSignUp = {}
        )
    }
}

/** Preview: right after signing up. */
@Preview(showBackground = true, backgroundColor = 0xFF0B0F0C)
@Composable
private fun SignedInPreview() {
    TrailsTheme {
        SignedInContent(
            User(deviceId = "d", name = "Aarav Kapoor", email = "aarav@example.com"),
            "QD-••••-7A2F",
            onContinue = {}
        )
    }
}
