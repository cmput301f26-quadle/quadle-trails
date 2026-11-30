// The character and speech bubble that give advice, and the Settings rows for them.
// OWNER: shared — anyone can add via a small PR reviewed by any teammate.
// Outstanding issues: None currently known.
// AI assistance: Used AI to help build the bubble.
package com.example.trails.ui.mascot

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.trails.R
import com.example.trails.ui.theme.Night
import com.example.trails.ui.theme.TrailsTheme
import kotlinx.coroutines.delay

/** How long an announcement stays if nobody closes it. */
const val ANNOUNCEMENT_MS = 5_000L

/**
 * Shows the guide's current tip. Only the character and bubble take taps, so the screen
 * behind stays usable. Hidden while the keyboard is open.
 *
 * @param guide decides what to show.
 * @param muted true if this user turned notifications off.
 * @param modifier positions the bubble.
 */
@Composable
fun MascotOverlay(guide: MascotGuide, muted: Boolean, modifier: Modifier = Modifier) {
    val tip = guide.current
    val keyboardOpen = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    if (tip == null || keyboardOpen) return

    BackHandler { guide.dismiss() }
    if (guide.isAnnouncement) {
        LaunchedEffect(tip) {
            delay(ANNOUNCEMENT_MS)
            guide.endAnnouncement()
        }
    }
    MascotBubble(tip, stringResource(if (muted) tip.mutedText else tip.text), guide::dismiss, modifier)
}

/**
 * A character saying [text]. Tapping either of them closes it.
 *
 * @param tip who is speaking.
 * @param text what they say.
 * @param onDismiss called when tapped.
 * @param modifier positions the bubble.
 */
@Composable
fun MascotBubble(tip: MascotTip, text: String, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    // 8dp up and down over 1.4 s, from the brand kit. Stays still when animations are off.
    val bob by rememberInfiniteTransition(label = "bob").animateFloat(
        initialValue = 0f,
        targetValue = -8f,
        animationSpec = infiniteRepeatable(tween(700), RepeatMode.Reverse),
        label = "bob"
    )
    Row(
        modifier
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClickLabel = stringResource(R.string.tip_dismiss),
                onClick = onDismiss
            )
            .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }
            .testTag(MascotTags.BUBBLE),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Image(
            painterResource(tip.image),
            contentDescription = null,
            modifier = Modifier
                .size(width = 72.dp, height = 84.dp)
                .graphicsLayer { translationY = bob.dp.toPx() }
        )
        Column(
            Modifier
                .padding(bottom = 24.dp)
                .widthIn(max = 260.dp)
                .clip(RoundedCornerShape(16.dp, 16.dp, 16.dp, 4.dp))
                .background(Color.White)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(text, style = MaterialTheme.typography.bodyMedium, color = Night)
            Text(
                stringResource(R.string.tip_tap_to_close),
                style = MaterialTheme.typography.labelSmall,
                color = Night.copy(alpha = 0.65f)
            )
        }
    }
}

/** Settings: tips on or off, and "Show tips again". Nothing is shown without a guide. */
@Composable
fun MascotTipsSetting() {
    val guide = LocalMascotGuide.current ?: return
    var justReset by remember { mutableStateOf(false) }
    Column {
        ListItem(
            headlineContent = { Text(stringResource(R.string.tips_setting)) },
            supportingContent = { Text(stringResource(R.string.tips_setting_body)) },
            trailingContent = {
                Switch(
                    checked = guide.enabled,
                    onCheckedChange = { guide.enabled = it },
                    modifier = Modifier.testTag(MascotTags.SWITCH)
                )
            },
            modifier = Modifier.padding(horizontal = 8.dp)
        )
        ListItem(
            headlineContent = { Text(stringResource(R.string.tips_reset)) },
            supportingContent = if (justReset) {
                { Text(stringResource(R.string.tips_reset_done)) }
            } else {
                null
            },
            modifier = Modifier
                .clickable {
                    guide.reset()
                    justReset = true
                }
                .padding(horizontal = 8.dp)
                .testTag(MascotTags.RESET)
        )
    }
}

/** Test tags for the advice bubble and its settings. */
object MascotTags {
    const val BUBBLE = "mascot_bubble"
    const val SWITCH = "mascot_tips_switch"
    const val RESET = "mascot_tips_reset"
}

/** Preview: the frog giving advice. */
@Preview(showBackground = true, backgroundColor = 0xFF0B0F0C)
@Composable
private fun MascotBubblePreview() {
    TrailsTheme {
        MascotBubble(MascotTip.CAMPSITE_LOTTERY, stringResource(R.string.tip_campsite_lottery), onDismiss = {}, Modifier.padding(16.dp))
    }
}
