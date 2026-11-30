// Shows Device profile and Profile deleted (US 01.09.01, 01.08.01). Sign up is in SignUpScreen.kt.
// OWNER: Aarav (aarav-kapoor-cs) — Identity, Profile & Roles
// Outstanding issues: None currently known.
package com.example.trails.ui.profile

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import com.example.trails.R
import com.example.trails.BuildConfig
import com.example.trails.data.fake.CurrentUser
import com.example.trails.data.fake.TestUsers
import com.example.trails.data.model.Role
import com.example.trails.data.model.User
import com.example.trails.ui.admin.AdminRoutes
import com.example.trails.ui.common.TrailsEmpty
import com.example.trails.ui.common.TrailsLoading
import com.example.trails.ui.common.TrailsTopBar
import com.example.trails.ui.theme.Forest
import com.example.trails.ui.theme.Mist
import com.example.trails.ui.theme.Moss
import com.example.trails.ui.theme.NightSurface
import com.example.trails.ui.theme.TrailGreen
import com.example.trails.ui.theme.TrailsTheme

/**
 * Connects the Device profile screen to its ViewModel and navigation.
 *
 * @param navController used to go back, to Edit profile and to the app policy.
 * @param modifier modifier for the screen.
 * @param viewModel the profile controller.
 */
@Composable
fun DeviceProfileScreen(
    navController: NavController,
    modifier: Modifier = Modifier,
    viewModel: ProfileViewModel = viewModel { ProfileViewModel() }
) {
    val state by viewModel.uiState.collectAsState()
    when (val current = state) {
        is ProfileUiState.Loaded -> DeviceProfileContent(
            user = current.user,
            deviceIdLabel = viewModel.deviceIdLabel,
            onBack = { navController.popBackStack() },
            onManageProfile = { navController.navigate(ProfileRoutes.EDIT_PROFILE) },
            onPolicy = { navController.navigate(AdminRoutes.POLICY) },
            modifier = modifier,
            onUseSampleUser = rememberSampleUserSwitch()
        )
        ProfileUiState.Loading -> ProfileLoadingContent(modifier)
        else -> ProfileErrorContent(viewModel::retry, modifier)
    }
}

/**
 * Device profile: how this profile is tied to the device (US 01.09.01).
 *
 * @param user the profile.
 * @param deviceIdLabel the masked device id.
 * @param onBack called from the back chevron.
 * @param onManageProfile opens Edit profile.
 * @param onPolicy opens the app policy.
 * @param modifier modifier for the screen.
 * @param onUseSampleUser switches to a sample user, or null to hide that list.
 */
@Composable
fun DeviceProfileContent(
    user: User,
    deviceIdLabel: String,
    onBack: () -> Unit,
    onManageProfile: () -> Unit,
    onPolicy: () -> Unit,
    modifier: Modifier = Modifier,
    onUseSampleUser: ((String) -> Unit)? = null
) {
    ProfilePage(
        title = stringResource(R.string.profile_device_profile_title),
        tag = ProfileTags.DEVICE_PROFILE,
        onBack = onBack,
        modifier = modifier
    ) {
        ProfileRow(user, onManageProfile)
        GreenBadge(stringResource(R.string.profile_recognised_badge), withCheck = true)
        GreenCard(stringResource(R.string.profile_no_sign_in_title), stringResource(R.string.profile_no_sign_in_body))
        DeviceIdCard(deviceIdLabel, stringResource(R.string.profile_device_identifier_associated))
        Text(stringResource(R.string.profile_different_device_title), style = MaterialTheme.typography.titleSmall)
        Text(stringResource(R.string.profile_different_device_body), style = MaterialTheme.typography.bodySmall, color = Mist)
        PrimaryButton(stringResource(R.string.profile_manage), onManageProfile, ProfileTags.MANAGE)
        OutlinedButton(
            onClick = onPolicy,
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .testTag(ProfileTags.POLICY)
        ) {
            Text(stringResource(R.string.profile_policy))
        }
        Text(stringResource(R.string.profile_breadcrumb), style = MaterialTheme.typography.labelSmall, color = Mist)
        if (onUseSampleUser != null) SampleUserSwitcher(user.deviceId, onUseSampleUser)
    }
}

/**
 * Switches the app to a sample user and restarts the screen stack, so every screen
 * loads again as that user.
 *
 * @return the switch action, or null when the app does not use sample users.
 */
@Composable
fun rememberSampleUserSwitch(): ((String) -> Unit)? {
    if (!BuildConfig.TESTING_TOOLS || !CurrentUser.canUseSampleUsers) return null
    val context = LocalContext.current
    return { id ->
        CurrentUser.useSampleUser(id)
        context.findActivity()?.let { activity ->
            activity.startActivity(Intent(activity, activity.javaClass))
            activity.finish()
        }
    }
}

private fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/**
 * Lets a tester run the app as one of the sample users in [TestUsers], so every
 * role can be tried without changing code.
 *
 * @param currentId the device id the app runs as, or null if unknown.
 * @param onUseSampleUser called with the chosen sample user's device id.
 */
@Composable
fun SampleUserSwitcher(currentId: String?, onUseSampleUser: (String) -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .border(1.dp, Moss, RoundedCornerShape(12.dp))
            .padding(12.dp)
            .testTag(ProfileTags.SAMPLE_USERS),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(stringResource(R.string.profile_sample_users_title), style = MaterialTheme.typography.titleSmall)
        Text(stringResource(R.string.profile_sample_users_body), style = MaterialTheme.typography.bodySmall, color = Mist)
        TestUsers.all.forEach { sample ->
            FilterChip(
                selected = sample.deviceId == currentId,
                onClick = { onUseSampleUser(sample.deviceId) },
                label = {
                    Text(
                        stringResource(
                            R.string.profile_sheet_subtitle,
                            sample.name,
                            stringResource(modeName(effectiveMode(sample)))
                        )
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(ProfileTags.sampleUser(sample.deviceId))
            )
        }
    }
}

/**
 * Shown after the profile is deleted (US 01.08.01).
 *
 * @param onStartAgain called from "Start again", which leads to Sign up.
 * @param modifier modifier for the screen.
 */
@Composable
fun ProfileDeletedContent(onStartAgain: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxSize()) {
        TrailsTopBar(titleContent = { TitleWithIcon(stringResource(R.string.profile_title)) })
        Box(Modifier.fillMaxSize().testTag(ProfileTags.DELETED), contentAlignment = Alignment.Center) {
            TrailsEmpty(
                image = R.drawable.crew_baldwin,
                title = stringResource(R.string.profile_deleted_title),
                body = stringResource(R.string.profile_deleted_body),
                action = stringResource(R.string.profile_start_again),
                actionTag = ProfileTags.START_AGAIN,
                onAction = onStartAgain
            )
        }
    }
}

/**
 * Spinner shown while the profile loads.
 *
 * @param modifier modifier for the screen.
 */
@Composable
fun ProfileLoadingContent(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize().testTag(ProfileTags.LOADING), contentAlignment = Alignment.Center) {
        TrailsLoading()
    }
}

/**
 * Message and retry button shown when the profile cannot be loaded.
 *
 * @param onRetry called from "Try again".
 * @param modifier modifier for the screen.
 */
@Composable
fun ProfileErrorContent(onRetry: () -> Unit, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize().testTag(ProfileTags.ERROR), contentAlignment = Alignment.Center) {
        TrailsEmpty(
            image = R.drawable.baldwin_puzzled,
            title = stringResource(R.string.profile_error_load),
            body = stringResource(R.string.profile_error_load_body),
            action = stringResource(R.string.profile_retry),
            actionTag = ProfileTags.RETRY,
            onAction = onRetry
        )
    }
}

/**
 * Round profile photo of [user]: their own photo, or their mascot when there is none.
 *
 * @param user whose photo to show; null (e.g. a deleted profile) shows a person icon.
 * @param size the diameter.
 */
@Composable
fun Avatar(user: User?, size: Dp) {
    val shape = Modifier
        .size(size)
        .clip(CircleShape)
        .background(Forest)
    when {
        user == null -> Box(shape, contentAlignment = Alignment.Center) {
            Icon(Icons.Filled.Person, contentDescription = null, tint = TrailGreen, modifier = Modifier.size(size / 2))
        }
        user.profileImageUrl.isNullOrBlank() -> MascotAvatar(Mascot.of(user), size, Modifier.testTag(ProfileTags.mascot(user.deviceId)))
        else -> AsyncImage(
            model = user.profileImageUrl,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = shape
        )
    }
}

/**
 * A mascot in a circle.
 *
 * @param mascot the character.
 * @param size the diameter.
 * @param modifier applied outside the circle, e.g. for a ring.
 */
@Composable
fun MascotAvatar(mascot: Mascot, size: Dp, modifier: Modifier = Modifier) = CrewBadge(mascot.image, size, modifier)

/**
 * A crew character in a circle.
 *
 * @param image the character.
 * @param size the diameter.
 * @param modifier applied outside the circle, e.g. for a ring.
 */
@Composable
fun CrewBadge(@DrawableRes image: Int, size: Dp, modifier: Modifier = Modifier) {
    Box(
        modifier
            .size(size)
            .clip(CircleShape)
            .background(Forest),
        contentAlignment = Alignment.Center
    ) {
        // Small enough that the circle never cuts the moose's antlers.
        Image(painterResource(image), contentDescription = null, modifier = Modifier.fillMaxSize(0.78f))
    }
}

/**
 * Top-bar title with the small green person icon used across the storyboard.
 *
 * @param title the title text.
 */
@Composable
fun TitleWithIcon(title: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(TrailGreen),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Filled.Person, contentDescription = null, tint = Forest, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(10.dp))
        Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
    }
}

/** Page layout shared by the profile screens: top bar, then scrolling content. */
@Composable
internal fun ProfilePage(
    title: String,
    tag: String,
    modifier: Modifier,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    content: @Composable ColumnScope.() -> Unit
) {
    Column(modifier.fillMaxSize()) {
        if (onBack != null) {
            TrailsTopBar(title = title, onBack = onBack, useChevron = true, backTestTag = ProfileTags.BACK, actions = actions)
        } else {
            TrailsTopBar(titleContent = { TitleWithIcon(title) }, actions = actions)
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .testTag(tag),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content
        )
    }
}

@Composable
private fun ProfileRow(user: User, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(NightSurface)
            .border(1.dp, Moss, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(12.dp)
            .testTag(ProfileTags.PROFILE_ROW),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Avatar(user, size = 40.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(user.name, style = MaterialTheme.typography.titleSmall)
            Text(
                stringResource(R.string.profile_on_this_device, stringResource(modeName(effectiveMode(user)))),
                style = MaterialTheme.typography.bodySmall,
                color = Mist
            )
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = Mist)
    }
}

/** Highlighted card with a title and body. */
@Composable
internal fun GreenCard(title: String, body: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Forest)
            .border(1.dp, TrailGreen.copy(alpha = 0.7f), RoundedCornerShape(12.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(title, style = MaterialTheme.typography.titleSmall)
        Text(body, style = MaterialTheme.typography.bodySmall, color = Mist)
    }
}

/** Card showing the masked device id and a hint below it. */
@Composable
internal fun DeviceIdCard(deviceIdLabel: String, hint: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(NightSurface)
            .border(1.dp, Moss, RoundedCornerShape(12.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(stringResource(R.string.profile_device_identifier), style = MaterialTheme.typography.titleSmall)
        Text(deviceIdLabel, style = MaterialTheme.typography.bodyMedium, color = Mist, modifier = Modifier.testTag(ProfileTags.DEVICE_ID))
        Text(hint, style = MaterialTheme.typography.labelSmall, color = Mist)
    }
}

/** Small green label, optionally with a check mark. */
@Composable
internal fun GreenBadge(text: String, withCheck: Boolean = false) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(TrailGreen)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (withCheck) {
            Icon(Icons.Filled.Check, contentDescription = null, tint = Forest, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(4.dp))
        }
        Text(text, style = MaterialTheme.typography.labelMedium, color = Forest)
    }
}

/** Full-width main action button. */
@Composable
internal fun PrimaryButton(text: String, onClick: () -> Unit, tag: String) {
    Button(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp)
            .testTag(tag)
    ) {
        Text(text)
    }
}

/** Test tags for the profile screens. */
object ProfileTags {
    const val LOADING = "profile_loading"
    const val ERROR = "profile_error"
    const val RETRY = "profile_retry"
    const val PROFILE_ROW = "profile_row"
    const val DEVICE_PROFILE = "profile_device_profile"
    const val DEVICE_ID = "profile_device_id"
    const val BACK = "profile_back"
    const val MANAGE = "profile_manage"
    const val POLICY = "profile_policy"
    const val DELETED = "profile_deleted"
    const val START_AGAIN = "profile_start_again"
    const val SAMPLE_USERS = "profile_sample_users"

    /** Tag of the mascot shown for [deviceId], when they have no photo. */
    fun mascot(deviceId: String): String = "profile_mascot_$deviceId"

    /** Tag of the sample user option for [deviceId]. */
    fun sampleUser(deviceId: String): String = "profile_sample_user_$deviceId"
}

private val previewUser = User(
    deviceId = "device-entrant-001", name = "Alex Morgan", email = "alex.morgan@email.com",
    roles = listOf(Role.ENTRANT), activeMode = Role.ENTRANT
)

/** Preview: Device profile. */
@Preview(showBackground = true, backgroundColor = 0xFF0B0F0C)
@Composable
private fun DeviceProfilePreview() {
    TrailsTheme { DeviceProfileContent(previewUser, "QD-••••-7A2F", onBack = {}, onManageProfile = {}, onPolicy = {}) }
}

/** Preview: after deleting the profile. */
@Preview(showBackground = true, backgroundColor = 0xFF0B0F0C)
@Composable
private fun DeletedPreview() {
    TrailsTheme { ProfileDeletedContent(onStartAgain = {}) }
}
