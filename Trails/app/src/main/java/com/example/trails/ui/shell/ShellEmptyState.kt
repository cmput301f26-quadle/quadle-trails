// OWNER: Zainab (zsaghir) — App shell
// PURPOSE: Shared layout for an empty tab: shared top bar plus a centred icon, title and hint.
// Outstanding issues: none.
package com.example.trails.ui.shell

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.trails.ui.common.TrailsEmpty
import com.example.trails.ui.common.TrailsTopBar

/**
 * A tab with nothing to list yet: [TrailsTopBar] with no back arrow, then a centred
 * character, a title and one muted hint line.
 *
 * @param title top bar title, e.g. "Notifications".
 * @param image the character that hosts the tab.
 * @param message the empty-state title, e.g. "No notifications yet".
 * @param hint the muted line under [message].
 * @param screenTag test tag for the whole screen.
 * @param messageTag test tag for [message].
 * @param modifier modifier for the screen.
 * @param showTitle false when the screen around it already has a header.
 */
@Composable
internal fun ShellEmptyState(
    title: String,
    @DrawableRes image: Int,
    message: String,
    hint: String,
    screenTag: String,
    messageTag: String,
    modifier: Modifier = Modifier,
    showTitle: Boolean = true
) {
    Column(
        modifier
            .fillMaxSize()
            .testTag(screenTag)
    ) {
        if (showTitle) TrailsTopBar(title = title)
        Box(
            Modifier
                .weight(1f)
                .padding(horizontal = 32.dp)
                .fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            TrailsEmpty(image = image, title = message, body = hint, titleTag = messageTag)
        }
    }
}
