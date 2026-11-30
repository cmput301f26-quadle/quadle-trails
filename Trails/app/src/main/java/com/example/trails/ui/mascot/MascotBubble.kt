// The corner popup where a character gives advice, and the Settings rows for them.
// OWNER: shared — anyone can add via a small PR reviewed by any teammate.
// Outstanding issues: None currently known.
// AI assistance: Used AI to help build the bubble.
package com.example.trails.ui.mascot

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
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
import com.example.trails.ui.theme.Forest
import com.example.trails.ui.theme.Night
import com.example.trails.ui.theme.TrailGreen
import com.example.trails.ui.theme.TrailsTheme
import kotlinx.coroutines.delay

/** How long good news and mode switches stay if nobody closes them. */
const val ANNOUNCEMENT_MS = 5_000L

/**
 * The guide's current tip, as a popup. Only the popup itself takes taps. Hidden while the
 * keyboard is open.
 *
 * @param guide decides what to show.
 * @param muted true if this user turned notifications off.
 * @param modifier puts it in a corner.
 */
@Composable
fun MascotPopup(guide: MascotGuide, muted: Boolean, modifier: Modifier = Modifier) {
    val tip = guide.current
    val keyboardOpen = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    if (tip != null && (guide.isAnnouncement || tip.celebrates)) {
        LaunchedEffect(tip) {
            delay(ANNOUNCEMENT_MS)
            if (guide.current == tip) guide.dismiss()
        }
    }
    // Keeps the last tip to draw while the bar slides away.
    var last by remember { mutableStateOf(tip) }
    if (tip != null) last = tip
    AnimatedVisibility(
        visible = tip != null && !keyboardOpen,
        modifier = modifier,
        enter = scaleIn(transformOrigin = TransformOrigin(1f, 1f)) + fadeIn(),
        exit = scaleOut(transformOrigin = TransformOrigin(1f, 1f)) + fadeOut()
    ) {
        last?.let {
            MascotTipContent(
                tip = it,
                text = stringResource(if (muted) it.mutedText else it.text),
                onDismiss = guide::dismiss,
                hop = it.celebrates && !guide.lessAnimation
            )
        }
    }
}

/**
 * A character saying [text]. Tapping either of them closes it. The character stays
 * still beside the text, apart from one hop for good news.
 *
 * @param tip who is speaking.
 * @param text what they say.
 * @param onDismiss called when tapped.
 * @param hop true to hop once.
 */
@Composable
fun MascotTipContent(tip: MascotTip, text: String, onDismiss: () -> Unit, hop: Boolean = false) {
    val lift = remember(tip) { Animatable(0f) }
    LaunchedEffect(tip, hop) {
        if (hop) {
            lift.animateTo(-10f, tween(180))
            lift.animateTo(0f, spring(dampingRatio = Spring.DampingRatioMediumBouncy))
        }
    }
    val shape = RoundedCornerShape(16.dp, 16.dp, 4.dp, 16.dp)
    Row(
        Modifier
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClickLabel = stringResource(R.string.tip_dismiss),
                onClick = onDismiss
            )
            .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }
            .testTag(MascotTags.BUBBLE),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Column(
            Modifier
                .padding(bottom = 28.dp)
                .widthIn(max = 220.dp)
                .shadow(12.dp, shape)
                .background(Color.White, shape)
                .border(3.dp, TrailGreen, shape)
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
        Box(
            Modifier
                .graphicsLayer { translationY = lift.value.dp.toPx() }
                .size(76.dp)
                .shadow(12.dp, CircleShape)
                .background(Forest, CircleShape)
                .border(3.dp, TrailGreen, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Image(painterResource(tip.image), contentDescription = null, modifier = Modifier.fillMaxSize(0.74f))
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
            headlineContent = { Text(stringResource(R.string.tips_less_animation)) },
            supportingContent = { Text(stringResource(R.string.tips_less_animation_body)) },
            trailingContent = {
                Switch(
                    checked = guide.lessAnimation,
                    onCheckedChange = { guide.lessAnimation = it },
                    modifier = Modifier.testTag(MascotTags.LESS_ANIMATION)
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
    const val LESS_ANIMATION = "less_animation_switch"
    const val RESET = "mascot_tips_reset"
}

/** Preview: the frog giving advice. */
@Preview(showBackground = true, backgroundColor = 0xFF0B0F0C)
@Composable
private fun MascotTipPreview() {
    TrailsTheme {
        MascotTipContent(MascotTip.CAMPSITE_LOTTERY, stringResource(R.string.tip_campsite_lottery), onDismiss = {})
    }
}
