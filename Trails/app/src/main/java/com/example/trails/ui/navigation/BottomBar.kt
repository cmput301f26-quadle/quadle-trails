// Bottom navigation bar shown on every screen; its colour and Home tab follow the mode.
// OWNER: Zainab (zsaghir) — App shell
// Outstanding issues: none; shown on every screen by TrailsApp.
package com.example.trails.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import com.example.trails.R
import com.example.trails.data.model.Role
import com.example.trails.ui.profile.modeColor
import com.example.trails.ui.theme.Mist
import com.example.trails.ui.theme.NightSurface
import com.example.trails.ui.theme.TrailsTheme

/**
 * Stateless bottom bar: draws one icon per [BottomNavTab] and reports taps.
 * It knows nothing about navigation; the caller decides what a tap does.
 *
 * @param selected the tab to show as selected, or null to select none.
 * @param onTabClick called with the tab the user tapped.
 * @param modifier modifier for the bar.
 * @param mode the current mode, for the accent colour and the Home tab.
 */
@Composable
fun BottomBarContent(
    selected: BottomNavTab?,
    onTabClick: (BottomNavTab) -> Unit,
    modifier: Modifier = Modifier,
    mode: Role = Role.ENTRANT
) {
    val accent = modeColor(mode)
    NavigationBar(
        containerColor = NightSurface,
        modifier = modifier.testTag(BottomBarTags.BAR)
    ) {
        BottomNavTab.entries.forEach { tab ->
            val (icon, label) = tab.iconAndLabel(mode)
            NavigationBarItem(
                selected = tab == selected,
                onClick = { onTabClick(tab) },
                icon = { Icon(icon, contentDescription = null) },
                label = { Text(stringResource(label), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = accent,
                    selectedTextColor = accent,
                    unselectedIconColor = Mist.copy(alpha = 0.7f),
                    unselectedTextColor = Mist.copy(alpha = 0.7f),
                    indicatorColor = Color.Transparent
                ),
                modifier = Modifier.testTag(BottomBarTags.tab(tab))
            )
        }
    }
}

/** Which icon and label each tab uses. Home is named and drawn after the mode. */
@Composable
private fun BottomNavTab.iconAndLabel(mode: Role): Pair<Painter, Int> = when (this) {
    BottomNavTab.HOME -> when (mode) {
        Role.ENTRANT -> rememberVectorPainter(Icons.Filled.Explore) to R.string.nav_home_camper
        Role.OWNER -> rememberVectorPainter(Icons.Filled.Key) to R.string.nav_home_owner
        Role.ADMIN -> rememberVectorPainter(Icons.Filled.Shield) to R.string.nav_home_admin
    }
    BottomNavTab.NOTIFICATIONS -> painterResource(R.drawable.ic_nav_notifications) to R.string.nav_notifications
    BottomNavTab.MESSAGES -> painterResource(R.drawable.ic_nav_messages) to R.string.nav_messages
    BottomNavTab.SETTINGS -> painterResource(R.drawable.ic_nav_settings) to R.string.nav_settings
}

/**
 * Test tags used by UI tests to find the bottom bar and its tabs.
 *
 * @property BAR tag on the whole bar.
 */
object BottomBarTags {
    const val BAR = "bottom_bar"

    /**
     * Tag for one tab's item.
     *
     * @param tab the tab.
     * @return the tag on that tab's item.
     */
    fun tab(tab: BottomNavTab) = "bottom_bar_tab_${tab.name.lowercase()}"
}

/** Design-time preview with Home selected, for comparing against the Figma bottom bar. */
@Preview
@Composable
private fun BottomBarHomePreview() {
    TrailsTheme { BottomBarContent(selected = BottomNavTab.HOME, onTabClick = {}) }
}

/** Design-time preview with Settings selected. */
@Preview
@Composable
private fun BottomBarSettingsPreview() {
    TrailsTheme { BottomBarContent(selected = BottomNavTab.SETTINGS, onTabClick = {}, mode = Role.OWNER) }
}
