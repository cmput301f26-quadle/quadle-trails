// OWNER: Zainab (zsaghir) — Admin, Ratings & Policy
// USER STORIES: 03.06.01, 03.03.01
// PURPOSE: Admin grid of every uploaded image with All / Campsites / Profiles chips and a caption
//   saying what each one belongs to (Figma Scenario 8 · Images); a tile opens the Image page.
// Outstanding issues: no Flagged chip, since there is no flag data yet.
// AI assistance: Used AI (Claude Code) to help write this file.
package com.example.trails.ui.admin

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import com.example.trails.R
import com.example.trails.data.fake.TestCampsites
import com.example.trails.data.fake.TestUsers
import com.example.trails.ui.common.TrailsTopBar
import com.example.trails.ui.theme.TrailsTheme

/**
 * Connects [AdminImagesViewModel] to navigation and renders [AdminImagesContent]. When the Image
 * page reports a removal, Storage is listed again so the removed file leaves the grid.
 *
 * @param navController used to go back and to open an image's page.
 * @param resultHandle this destination's saved state, where the Image page leaves
 *   [AdminRoutes.IMAGE_REMOVED_RESULT]; null to skip listening (e.g. in previews).
 * @param modifier modifier for the screen.
 * @param viewModel supplies the images and the selected filter.
 */
@Composable
fun AdminImagesScreen(
    navController: NavController,
    resultHandle: SavedStateHandle? = null,
    modifier: Modifier = Modifier,
    viewModel: AdminImagesViewModel = viewModel { AdminImagesViewModel() }
) {
    val state by viewModel.state.collectAsState()
    LaunchedEffect(resultHandle) {
        val handle = resultHandle ?: return@LaunchedEffect
        handle.getStateFlow(AdminRoutes.IMAGE_REMOVED_RESULT, false).collect { removed ->
            if (removed) {
                viewModel.refresh()
                handle[AdminRoutes.IMAGE_REMOVED_RESULT] = false
            }
        }
    }
    AdminImagesContent(
        state = state,
        onFilterChange = viewModel::onFilterChange,
        // Only the URL is passed; the Image page loads the rest itself.
        onOpenImage = { url -> navController.navigate(AdminRoutes.adminImage(url)) },
        onBack = { navController.popBackStack() },
        modifier = modifier
    )
}

/**
 * Stateless admin Images UI, split out so UI tests can drive it directly.
 *
 * @param state what to show: a spinner or the images.
 * @param onFilterChange called with the chip's filter when a chip is tapped.
 * @param onOpenImage called with an image's URL when its tile is tapped.
 * @param onBack called when the back arrow is tapped.
 * @param modifier modifier for the screen.
 */
@Composable
fun AdminImagesContent(
    state: AdminImagesUiState,
    onFilterChange: (ImageFilter) -> Unit,
    onOpenImage: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            TrailsTopBar(
                title = stringResource(R.string.admin_images_title),
                onBack = onBack,
                backTestTag = AdminImagesTags.BACK,
                backContentDescription = stringResource(R.string.admin_images_back)
            )
        }
    ) { padding ->
        Column(
            Modifier
                .padding(padding)
                .fillMaxSize()
                .padding(horizontal = 24.dp)
        ) {
            when (state) {
                AdminImagesUiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(Modifier.testTag(AdminImagesTags.LOADING))
                }
                is AdminImagesUiState.Loaded -> ImageGrid(state, onFilterChange, onOpenImage)
            }
        }
    }
}

/** Filter chips, the count line and the 2-column grid (or the empty message). */
@Composable
private fun ImageGrid(
    state: AdminImagesUiState.Loaded,
    onFilterChange: (ImageFilter) -> Unit,
    onOpenImage: (String) -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        ImageFilter.entries.forEach { filter ->
            AdminFilterChip(
                label = stringResource(filterLabel(filter)),
                selected = filter == state.filter,
                onClick = { onFilterChange(filter) },
                tag = AdminImagesTags.chip(filter)
            )
        }
    }
    Text(
        state.countLine,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .padding(bottom = 12.dp)
            .testTag(AdminImagesTags.COUNT)
    )
    if (state.items.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(stringResource(R.string.admin_images_empty), modifier = Modifier.testTag(AdminImagesTags.EMPTY))
        }
        return
    }
    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        contentPadding = PaddingValues(bottom = 16.dp),
        modifier = Modifier.testTag(AdminImagesTags.GRID)
    ) {
        itemsIndexed(state.items, key = { _, item -> item.url }) { index, item ->
            ImageTile(item, index, onClick = { onOpenImage(item.url) })
        }
    }
}

/** String resource for a chip's label. */
private fun filterLabel(filter: ImageFilter): Int = when (filter) {
    ImageFilter.ALL -> R.string.admin_images_filter_all
    ImageFilter.CAMPSITES -> R.string.admin_images_filter_campsites
    ImageFilter.PROFILES -> R.string.admin_images_filter_profiles
}

/** Square rounded image with its two caption lines under it; the whole tile is tappable. */
@Composable
private fun ImageTile(item: AdminImageItem, index: Int, onClick: () -> Unit) {
    Column(
        Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .testTag(AdminImagesTags.tile(index))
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
        )
        Text(
            item.title,
            style = MaterialTheme.typography.titleSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 6.dp)
        )
        Text(
            item.subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** Test tags used by UI tests to find elements on this screen. */
object AdminImagesTags {
    const val BACK = "admin_images_back"
    const val LOADING = "admin_images_loading"
    const val GRID = "admin_images_grid"
    const val COUNT = "admin_images_count"
    const val EMPTY = "admin_images_empty"

    /**
     * Tag for one filter chip.
     *
     * @param filter the chip's filter.
     * @return the chip's test tag.
     */
    fun chip(filter: ImageFilter) = "admin_images_chip_${filter.name}"

    /**
     * Tag for one tile in the grid.
     *
     * @param index the tile's position in the shown list, from 0.
     * @return the tile's test tag.
     */
    fun tile(index: Int) = "admin_images_tile_$index"
}

/** Design-time preview with the sample campsites and users, for comparing against Scenario 8. */
@Preview(showBackground = true, heightDp = 800)
@Composable
private fun AdminImagesContentPreview() {
    TrailsTheme {
        AdminImagesContent(
            state = buildAdminImagesState(emptyList(), TestCampsites.all, TestUsers.all, ImageFilter.ALL),
            onFilterChange = {}, onOpenImage = {}, onBack = {}
        )
    }
}

/** Design-time preview of the empty state. */
@Preview(showBackground = true, heightDp = 800)
@Composable
private fun AdminImagesEmptyPreview() {
    TrailsTheme {
        AdminImagesContent(
            state = buildAdminImagesState(emptyList(), emptyList(), emptyList(), ImageFilter.ALL),
            onFilterChange = {}, onOpenImage = {}, onBack = {}
        )
    }
}
