// Sign up on a new device: a made-up name, a mascot and one button, nothing to type (US 01.09.01).
// OWNER: Aarav (aarav-kapoor-cs) — Identity, Profile & Roles
// Outstanding issues: None currently known.
// AI assistance: Used AI to help build the one-tap sign up screen.
package com.example.trails.ui.profile

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.trails.R
import com.example.trails.ui.admin.GuidelinesContent
import com.example.trails.ui.admin.PolicyContent
import com.example.trails.ui.admin.appPolicyCards
import com.example.trails.ui.admin.campingGuidelineCards
import com.example.trails.ui.theme.TrailsTheme

/** What Sign up is showing; the policy opens over it because there is no nav graph yet. */
private enum class SignUpPage { SIGN_UP, POLICY, GUIDELINES }

/**
 * Connects Sign up to the profile ViewModel. Shown whenever this device has no profile.
 *
 * @param viewModel the profile controller for this device.
 * @param modifier modifier for the screen.
 */
@Composable
fun SignUpScreen(viewModel: ProfileViewModel, modifier: Modifier = Modifier) {
    val identity by viewModel.signUpIdentity.collectAsState()
    val saveState by viewModel.signUpState.collectAsState()
    var page by rememberSaveable { mutableStateOf(SignUpPage.SIGN_UP) }

    BackHandler(enabled = page != SignUpPage.SIGN_UP) {
        page = if (page == SignUpPage.GUIDELINES) SignUpPage.POLICY else SignUpPage.SIGN_UP
    }

    when (page) {
        SignUpPage.SIGN_UP -> SignUpContent(
            identity = identity,
            saveState = saveState,
            onReroll = viewModel::onReroll,
            onSignUp = viewModel::onSignUpClicked,
            onPolicy = { page = SignUpPage.POLICY },
            modifier = modifier
        )
        SignUpPage.POLICY -> PolicyContent(
            cards = appPolicyCards,
            onBack = { page = SignUpPage.SIGN_UP },
            onGuidelinesClick = { page = SignUpPage.GUIDELINES },
            onBackToSettings = { page = SignUpPage.SIGN_UP },
            modifier = modifier,
            fromSettings = false
        )
        SignUpPage.GUIDELINES -> GuidelinesContent(
            cards = campingGuidelineCards,
            onBack = { page = SignUpPage.POLICY },
            onBackToPolicy = { page = SignUpPage.POLICY },
            modifier = modifier
        )
    }
}

/**
 * Stateless Sign up: the logo, the mascot and name this camper starts with, and one button.
 *
 * @param identity the made-up name and mascot.
 * @param saveState progress of signing up.
 * @param onReroll asks for a different name and mascot.
 * @param onSignUp called from "Start exploring".
 * @param onPolicy opens the app policy.
 * @param modifier modifier for the screen.
 */
@Composable
fun SignUpContent(
    identity: GeneratedIdentity,
    saveState: SaveState,
    onReroll: () -> Unit,
    onSignUp: () -> Unit,
    onPolicy: () -> Unit,
    modifier: Modifier = Modifier
) {
    // Saved counts as busy too: the app opens a moment later, once the profile arrives.
    val busy = saveState == SaveState.Saving || saveState == SaveState.Saved
    val muted = MaterialTheme.colorScheme.onSurfaceVariant

    BoxWithConstraints(
        modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .testTag(SignUpTags.SCREEN)
    ) {
        Column(
            // At least as tall as the screen, so the button sits at the bottom, but it can
            // still scroll on small screens and with large text.
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .heightIn(min = maxHeight)
                .padding(horizontal = 24.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Image(
                    painterResource(R.drawable.trails_mark),
                    contentDescription = null,
                    modifier = Modifier.size(96.dp)
                )
                Spacer(Modifier.size(24.dp))
                Image(
                    painterResource(R.drawable.trails_wordmark),
                    contentDescription = stringResource(R.string.signup_title),
                    modifier = Modifier
                        .height(60.dp)
                        .semantics { heading() }
                        .testTag(SignUpTags.LOGO)
                )
                Spacer(Modifier.size(16.dp))
                Text(
                    stringResource(R.string.signup_tagline),
                    style = MaterialTheme.typography.bodyLarge,
                    color = muted,
                    textAlign = TextAlign.Center
                )
            }

            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                MascotAvatar(
                    identity.mascot,
                    size = 104.dp,
                    modifier = Modifier
                        .border(2.dp, MaterialTheme.colorScheme.primary, CircleShape)
                        .padding(4.dp)
                        .testTag(SignUpTags.MASCOT)
                )
                Spacer(Modifier.size(12.dp))
                Text(stringResource(R.string.signup_name_label), style = MaterialTheme.typography.bodyMedium, color = muted)
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Spacer(Modifier.size(48.dp)) // balances the button, so the name stays centered
                    Text(
                        identity.name,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .semantics { liveRegion = LiveRegionMode.Polite }
                            .testTag(SignUpTags.NAME)
                    )
                    IconButton(onClick = onReroll, enabled = !busy, modifier = Modifier.testTag(SignUpTags.REROLL)) {
                        Icon(Icons.Filled.Refresh, contentDescription = stringResource(R.string.signup_reroll))
                    }
                }
                Spacer(Modifier.size(24.dp))
                if (saveState is SaveState.Failed) {
                    Text(
                        stringResource(R.string.signup_error),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .semantics { liveRegion = LiveRegionMode.Polite }
                            .testTag(SignUpTags.ERROR)
                    )
                    Spacer(Modifier.size(12.dp))
                }
                Button(
                    onClick = onSignUp,
                    enabled = !busy,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .testTag(SignUpTags.SIGN_UP)
                ) {
                    Text(
                        stringResource(if (busy) R.string.signup_signing_up else R.string.signup_button),
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                Spacer(Modifier.size(16.dp))
                Text(
                    stringResource(R.string.signup_device_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = muted,
                    textAlign = TextAlign.Center
                )
                TextButton(onClick = onPolicy, enabled = !busy, modifier = Modifier.testTag(SignUpTags.POLICY)) {
                    Text(
                        stringResource(R.string.signup_policy),
                        style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

/** Test tags for Sign up. */
object SignUpTags {
    const val SCREEN = "signup"
    const val LOGO = "signup_logo"
    const val MASCOT = "signup_mascot"
    const val NAME = "signup_name"
    const val REROLL = "signup_reroll"
    const val SIGN_UP = "signup_button"
    const val POLICY = "signup_policy"
    const val ERROR = "signup_error"
}

/** Preview: Sign up on a new device. */
@Preview(showBackground = true, backgroundColor = 0xFF0B0F0C, widthDp = 390, heightDp = 844)
@Composable
private fun SignUpPreview() {
    TrailsTheme {
        SignUpContent(GeneratedIdentity("Mossy Fox", Mascot.FOX), SaveState.Idle, onReroll = {}, onSignUp = {}, onPolicy = {})
    }
}

/** Preview: signing up failed, on a small screen. */
@Preview(showBackground = true, backgroundColor = 0xFF0B0F0C, widthDp = 320, heightDp = 568)
@Composable
private fun SignUpFailedPreview() {
    TrailsTheme {
        SignUpContent(GeneratedIdentity("Northern Raccoon", Mascot.RACCOON), SaveState.Failed(null), onReroll = {}, onSignUp = {}, onPolicy = {})
    }
}
