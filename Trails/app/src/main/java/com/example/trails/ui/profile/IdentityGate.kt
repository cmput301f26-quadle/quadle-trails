// Recognizes the device, then opens the app or, on a new device, Sign up (US 01.09.01).
// OWNER: Aarav (aarav-kapoor-cs) — Identity, Profile & Roles
// Outstanding issues: None currently known.
package com.example.trails.ui.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.trails.R
import com.example.trails.ui.theme.TrailsTheme

/**
 * Shows [content] once the user's identity is established and this device has a profile;
 * a new device signs up first. When the identity changes, for example after a profile is
 * deleted, everything is rebuilt from scratch so no screen keeps the old id.
 *
 * @param viewModel establishes the identity.
 * @param content the app.
 */
@Composable
fun IdentityGate(
    viewModel: IdentityViewModel = viewModel { IdentityViewModel() },
    content: @Composable () -> Unit
) {
    val state by viewModel.state.collectAsState()
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        when (val current = state) {
            IdentityState.Starting -> IdentityStartingContent()
            is IdentityState.Failed -> IdentityFailedContent(onRetry = viewModel::retry)
            is IdentityState.Ready -> key(current.id) { SignUpOrApp(current.id, content) }
        }
    }
}

/**
 * Opens the app straight away when this device has a profile, and shows Sign up when it
 * has none. Once open the app stays open, so "Profile deleted" is not replaced by Sign up
 * before the user has seen it.
 */
@Composable
private fun SignUpOrApp(id: String, content: @Composable () -> Unit) {
    val profile: ProfileViewModel = viewModel(key = "identity-$id") { ProfileViewModel(deviceId = id) }
    val state by profile.uiState.collectAsState()
    var opened by rememberSaveable { mutableStateOf(false) }

    if (opened || state is ProfileUiState.Loaded) {
        LaunchedEffect(Unit) { opened = true }
        content()
        return
    }
    when (state) {
        is ProfileUiState.Error -> ProfileErrorContent(onRetry = profile::retry)
        ProfileUiState.NoProfile, ProfileUiState.Deleted -> SignUpScreen(profile)
        else -> ProfileLoadingContent()
    }
}

/**
 * Shown while the identity is being established.
 *
 * @param modifier modifier for the screen.
 */
@Composable
fun IdentityStartingContent(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp)
            .testTag(IdentityGateTags.STARTING),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        CircularProgressIndicator()
        Text(
            stringResource(R.string.identity_starting),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/**
 * Shown when the identity could not be established.
 *
 * @param onRetry called when the user taps "Try again".
 * @param modifier modifier for the screen.
 */
@Composable
fun IdentityFailedContent(onRetry: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp)
            .testTag(IdentityGateTags.FAILED),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            stringResource(R.string.identity_failed_title),
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center
        )
        Text(
            stringResource(R.string.identity_failed_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Button(onClick = onRetry, modifier = Modifier.testTag(IdentityGateTags.RETRY)) {
            Text(stringResource(R.string.identity_retry))
        }
    }
}

/** Test tags for the identity gate. */
object IdentityGateTags {
    const val STARTING = "identity_starting"
    const val FAILED = "identity_failed"
    const val RETRY = "identity_retry"
}

/** Preview of the loading state. */
@Preview(showBackground = true)
@Composable
private fun IdentityStartingPreview() {
    TrailsTheme { IdentityStartingContent() }
}

/** Preview of the failed state. */
@Preview(showBackground = true)
@Composable
private fun IdentityFailedPreview() {
    TrailsTheme { IdentityFailedContent(onRetry = {}) }
}
