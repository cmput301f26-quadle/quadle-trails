// OWNER: Zainab (zsaghir) — Admin, Ratings & Policy
// USER STORIES: 03.06.01, 03.03.01, 03.07.01
// PURPOSE: Admin's view of one uploaded image, opened from the Images grid: the image large, what
//   it belongs to, a Flag for policy review button, and a Remove image button with its confirmation dialog
//   (Figma Scenario 8 · Image, Remove image?).
// Outstanding issues: none.
// AI assistance: Used AI (Claude Code) to help write this file.
package com.example.trails.ui.admin

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import com.example.trails.R
import com.example.trails.data.fake.TestCampsites
import com.example.trails.data.fake.TestUsers
import com.example.trails.ui.common.TrailsTopBar
import com.example.trails.ui.theme.TrailGreen
import com.example.trails.ui.theme.TrailsTheme

/**
 * Connects [AdminImageViewModel] to navigation and renders [AdminImageContent]. Only the image's
 * URL arrives through navigation. After a removal it tells the Images grid to list Storage again
 * and goes back.
 *
 * @param navController used to go back to the Images grid.
 * @param imageUrl the URL of the image to show, already decoded by Navigation.
 * @param modifier modifier for the screen.
 * @param viewModel loads the image and runs the removal.
 */
@Composable
fun AdminImageScreen(
    navController: NavController,
    imageUrl: String,
    modifier: Modifier = Modifier,
    viewModel: AdminImageViewModel = viewModel(key = imageUrl) { AdminImageViewModel(imageUrl) }
) {
    val state by viewModel.state.collectAsState()
    val flagState by viewModel.flagState.collectAsState()
    LaunchedEffect(viewModel) {
        viewModel.removed.collect {
            navController.previousBackStackEntry?.savedStateHandle?.set(AdminRoutes.IMAGE_REMOVED_RESULT, true)
            navController.popBackStack()
        }
    }
    AdminImageContent(
        state = state,
        onBack = { navController.popBackStack() },
        onRemoveClick = viewModel::onRemoveClick,
        onDismiss = viewModel::onDismiss,
        onConfirmRemove = viewModel::onConfirmRemove,
        flagState = flagState,
        onFlagClick = viewModel::onFlagClick,
        onFlagConfirm = viewModel::onFlagConfirm,
        onFlagDismiss = viewModel::onFlagDismiss,
        modifier = modifier
    )
}

/**
 * Stateless admin Image UI, split out so UI tests can drive it directly.
 *
 * @param state what to show: a spinner, a not-found message, or the image with its removal state.
 * @param onBack called when the back arrow is tapped.
 * @param modifier modifier for the screen.
 * @param onRemoveClick called when "Remove image" is tapped.
 * @param onDismiss called when Cancel is tapped or the dialog is dismissed.
 * @param onConfirmRemove called when Remove is tapped in the dialog.
 * @param flagState where the Flag for policy review flow is (US 03.07.01).
 * @param onFlagClick called when "Flag for policy review" is tapped.
 * @param onFlagConfirm called with the rule and note when Flag is tapped in the dialog.
 * @param onFlagDismiss called when Cancel is tapped or the flag dialog is dismissed.
 */
@Composable
fun AdminImageContent(
    state: AdminImageUiState,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    onRemoveClick: () -> Unit = {},
    onDismiss: () -> Unit = {},
    onConfirmRemove: () -> Unit = {},
    flagState: FlagState = FlagState.Idle,
    onFlagClick: () -> Unit = {},
    onFlagConfirm: (String, String) -> Unit = { _, _ -> },
    onFlagDismiss: () -> Unit = {}
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            TrailsTopBar(
                title = stringResource(R.string.admin_image_title),
                onBack = onBack,
                backTestTag = AdminImageTags.BACK,
                backContentDescription = stringResource(R.string.admin_images_back)
            )
        }
    ) { padding ->
        Box(
            Modifier
                .padding(padding)
                .fillMaxSize()
        ) {
            when (state) {
                AdminImageUiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(Modifier.testTag(AdminImageTags.LOADING))
                }
                AdminImageUiState.NotFound -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        stringResource(R.string.admin_image_not_found),
                        modifier = Modifier.testTag(AdminImageTags.NOT_FOUND)
                    )
                }
                is AdminImageUiState.Loaded -> {
                    ImageDetails(state, onRemoveClick) {
                        // nobody is responsible for an unused file, so there's no one to flag
                        if (imageFlagSubject(state.item) != null) {
                            AdminFlagSection(
                                flagState,
                                enabled = state.removal != ImageRemovalState.Removing,
                                onClick = onFlagClick,
                                onConfirm = onFlagConfirm,
                                onDismiss = onFlagDismiss
                            )
                        }
                    }
                    val removing = state.removal == ImageRemovalState.Removing
                    if (state.removal == ImageRemovalState.Confirming || removing) {
                        val item = state.item
                        AdminRemoveDialog(
                            title = stringResource(R.string.admin_image_remove_title),
                            message = removeImageMessage(
                                item,
                                campsiteName = item.title.takeIf { item.kind == ImageKind.CAMPSITE },
                                ownerName = item.ownerName
                            ),
                            removing = removing,
                            tags = AdminImageTags.dialogTags,
                            onCancel = onDismiss,
                            onRemove = onConfirmRemove
                        )
                    }
                }
            }
        }
    }
}

/**
 * The image large, its kind chip, what it belongs to, [flagSection] and the Remove image button,
 * with any error above them.
 *
 * @param state the image to show.
 * @param onRemoveClick called when "Remove image" is tapped.
 * @param flagSection the Flag for policy review button (US 03.07.01).
 */
@Composable
private fun ImageDetails(
    state: AdminImageUiState.Loaded,
    onRemoveClick: () -> Unit,
    flagSection: @Composable () -> Unit
) {
    val item = state.item
    Column(Modifier.fillMaxSize().padding(horizontal = 24.dp)) {
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(vertical = 8.dp)
        ) {
            AsyncImage(
                model = item.url,
                contentDescription = item.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainer)
                    .testTag(AdminImageTags.IMAGE)
            )
            Spacer(Modifier.height(16.dp))
            AdminChip(stringResource(kindLabel(item.kind)), TrailGreen)
            Spacer(Modifier.height(12.dp))
            Text(item.title, style = MaterialTheme.typography.titleLarge)
            Text(
                imageOwnerLine(item),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag(AdminImageTags.OWNER)
            )
        }
        if (state.removal == ImageRemovalState.Error) {
            Text(
                stringResource(R.string.admin_image_remove_error),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
                    .testTag(AdminImageTags.ERROR)
            )
        }
        flagSection()
        AdminRemoveButton(
            label = stringResource(R.string.admin_image_remove),
            tag = AdminImageTags.REMOVE_BUTTON,
            enabled = state.removal != ImageRemovalState.Removing,
            onClick = onRemoveClick
        )
    }
}

/** String resource for the kind chip. */
private fun kindLabel(kind: ImageKind): Int = when (kind) {
    ImageKind.CAMPSITE -> R.string.admin_image_kind_campsite
    ImageKind.PROFILE -> R.string.admin_image_kind_profile
    ImageKind.UNUSED -> R.string.admin_image_kind_unused
}

/** Test tags used by UI tests to find elements on this screen. */
object AdminImageTags {
    const val BACK = "admin_image_back"
    const val LOADING = "admin_image_loading"
    const val NOT_FOUND = "admin_image_not_found"
    const val IMAGE = "admin_image_image"
    const val OWNER = "admin_image_owner"
    const val REMOVE_BUTTON = "admin_image_remove"
    const val ERROR = "admin_image_error"
    const val DIALOG = "admin_image_dialog"
    const val DIALOG_MESSAGE = "admin_image_dialog_message"
    const val DIALOG_CANCEL = "admin_image_dialog_cancel"
    const val DIALOG_REMOVE = "admin_image_dialog_remove"

    /** The dialog's tags, bundled for [AdminRemoveDialog]. */
    internal val dialogTags = AdminRemoveDialogTags(DIALOG, DIALOG_MESSAGE, DIALOG_CANCEL, DIALOG_REMOVE)
}

/** The sample Banff campsite's photo, as the admin sees it. */
private fun previewCampsitePhoto(): AdminImageItem =
    buildAdminImages(emptyList(), TestCampsites.all, TestUsers.all).first { it.kind == ImageKind.CAMPSITE }

/** Design-time preview of a campsite photo, for comparing against Scenario 8. */
@Preview(showBackground = true, heightDp = 800)
@Composable
private fun AdminImageCampsitePreview() {
    TrailsTheme {
        AdminImageContent(state = AdminImageUiState.Loaded(previewCampsitePhoto()), onBack = {})
    }
}

/** Design-time preview of the "Remove image?" dialog for a campsite photo. */
@Preview(showBackground = true, heightDp = 800)
@Composable
private fun AdminImageRemoveDialogPreview() {
    TrailsTheme {
        AdminImageContent(
            state = AdminImageUiState.Loaded(previewCampsitePhoto(), ImageRemovalState.Confirming),
            onBack = {}
        )
    }
}

/** Design-time preview of a removal that failed. */
@Preview(showBackground = true, heightDp = 800)
@Composable
private fun AdminImageRemoveErrorPreview() {
    TrailsTheme {
        AdminImageContent(
            state = AdminImageUiState.Loaded(previewCampsitePhoto(), ImageRemovalState.Error),
            onBack = {}
        )
    }
}

/** Design-time preview of an image that no longer exists. */
@Preview(showBackground = true, heightDp = 800)
@Composable
private fun AdminImageNotFoundPreview() {
    TrailsTheme {
        AdminImageContent(state = AdminImageUiState.NotFound, onBack = {})
    }
}
