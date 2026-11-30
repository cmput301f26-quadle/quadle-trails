// The animated loaders from the Trails brand kit, drawn in Compose.
// OWNER: shared — anyone can add via a small PR reviewed by any teammate.
// Outstanding issues: The kit's SVGs came without their CSS, so the timings here are our own.
// AI assistance: Used AI to help rebuild the brand kit loaders in Compose.
package com.example.trails.ui.common

import androidx.annotation.StringRes
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.trails.R
import com.example.trails.ui.mascot.LocalMascotGuide
import com.example.trails.ui.theme.Forest
import com.example.trails.ui.theme.Mist
import com.example.trails.ui.theme.Night
import com.example.trails.ui.theme.TrailGreen
import com.example.trails.ui.theme.TrailsTheme
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Which loader to show.
 *
 * @property caption the line under it.
 */
enum class TrailsLoader(@StringRes val caption: Int) {
    /** General loading. */
    CAMPFIRE(R.string.loading_campfire),

    /** A lottery draw is running. */
    TICKET(R.string.loading_ticket),

    /** Looking for campsites. */
    COMPASS(R.string.loading_compass)
}

/** How long a wait lasts before its loader appears, so quick loads don't flash one. */
const val LOADER_DELAY_MS = 300L

/**
 * A brand loader with its caption. It keeps its space from the start but stays invisible
 * for [LOADER_DELAY_MS].
 *
 * @param modifier modifier for the loader.
 * @param loader which loader to show.
 */
@Composable
fun TrailsLoading(modifier: Modifier = Modifier, loader: TrailsLoader = TrailsLoader.CAMPFIRE) {
    // Previews never run the delay, so they show it at once.
    val immediate = LocalInspectionMode.current
    var visible by remember { mutableStateOf(immediate) }
    LaunchedEffect(Unit) {
        delay(LOADER_DELAY_MS)
        visible = true
    }
    Column(
        modifier
            .widthIn(min = 160.dp)
            .heightIn(min = 144.dp)
            .semantics(mergeDescendants = true) { progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically)
    ) {
        if (visible) {
            when (loader) {
                TrailsLoader.CAMPFIRE -> Campfire()
                TrailsLoader.TICKET -> Ticket()
                TrailsLoader.COMPASS -> Compass()
            }
            Text(
                stringResource(loader.caption),
                style = MaterialTheme.typography.bodySmall,
                fontFamily = FontFamily.Monospace,
                color = Mist,
                textAlign = TextAlign.Center
            )
        }
    }
}

/** A value that runs from 0 to 1 every [millis]; it stays still when animations are off. */
@Composable
private fun loop(millis: Int): State<Float> {
    if (LocalMascotGuide.current?.lessAnimation == true) return remember { mutableStateOf(0f) }
    return rememberInfiniteTransition(label = "loader").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(millis, easing = LinearEasing), RepeatMode.Restart),
        label = "phase"
    )
}

private fun wave(phase: Float, offset: Float = 0f): Float = sin((phase + offset) * 2f * PI.toFloat())

/** Draws in the SVG's own coordinates, scaled and centred in the canvas. */
private fun DrawScope.inViewBox(width: Float, height: Float, draw: DrawScope.() -> Unit) {
    val factor = minOf(size.width / width, size.height / height)
    withTransform({
        translate((size.width - width * factor) / 2, (size.height - height * factor) / 2)
        scale(factor, factor, Offset.Zero)
    }) { draw() }
}

private fun svgPath(data: String): Path = PathParser().parsePathString(data).toPath()

private class Flame(val path: Path, val color: Color, val offset: Float)
private class Ember(val start: Offset, val radius: Float, val color: Color, val offset: Float)

@Composable
private fun Campfire() {
    val phase by loop(1_200)
    val flames = remember {
        listOf(
            Flame(svgPath("M60 30 C68 46 82 56 82 74 C82 88 72 96 60 96 C48 96 38 88 38 74 C38 62 48 54 51 42 C54 50 57 52 60 30 Z"), Color(0xFFF87171), 0f),
            Flame(svgPath("M60 44 C66 56 74 62 74 76 C74 87 68 94 60 94 C52 94 46 87 46 76 C46 66 54 60 60 44 Z"), Color(0xFFF59E0B), 0.3f),
            Flame(svgPath("M60 62 C64 70 68 74 68 80 C68 88 64 92 60 92 C56 92 52 88 52 80 C52 74 57 70 60 62 Z"), Color(0xFFFDE68A), 0.6f)
        )
    }
    val embers = remember {
        listOf(
            Ember(Offset(48f, 60f), 2f, Color(0xFFFBBF24), 0f),
            Ember(Offset(68f, 56f), 1.6f, Color(0xFFF59E0B), 0.33f),
            Ember(Offset(58f, 50f), 1.8f, Color(0xFFFDE68A), 0.66f)
        )
    }
    Canvas(Modifier.size(104.dp)) {
        inViewBox(120f, 120f) {
            embers.forEach { ember ->
                val p = (phase + ember.offset) % 1f
                drawCircle(ember.color, ember.radius, ember.start - Offset(0f, 30f * p), alpha = 1f - p)
            }
            flames.forEach { flame ->
                val flicker = wave(phase, flame.offset)
                scale(1f - 0.03f * flicker, 1f + 0.06f * flicker, Offset(60f, 96f)) { drawPath(flame.path, flame.color) }
            }
            val log = Size(60f, 9f)
            rotate(10f, Offset(60f, 98f)) { drawRoundRect(Color(0xFF8B5A3C), Offset(30f, 94f), log, CornerRadius(4.5f)) }
            rotate(-10f, Offset(60f, 98f)) { drawRoundRect(Color(0xFF6F4630), Offset(30f, 94f), log, CornerRadius(4.5f)) }
        }
    }
}

@Composable
private fun Ticket() {
    val phase by loop(1_600)
    val ticket = remember { svgPath("M4 6 H68 V18 A6 6 0 0 0 68 30 V42 H4 V30 A6 6 0 0 0 4 18 Z") }
    val tent = remember { svgPath("M34 36 L46 14 L58 36 Z") }
    val door = remember { svgPath("M46 25 L42 36 L50 36 Z") }
    Canvas(Modifier.size(width = 125.dp, height = 104.dp)) {
        inViewBox(120f, 100f) {
            withTransform({
                translate(24f, 10f)
                scale(cos(phase * 2f * PI.toFloat()), 1f, Offset(36f, 24f)) // seen edge-on twice per turn
            }) {
                drawPath(ticket, TrailGreen)
                drawLine(Night, Offset(24f, 9f), Offset(24f, 39f), 2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(3f, 3f)))
                drawCircle(Night, 4f, Offset(14f, 24f))
                drawPath(tent, Night)
                drawPath(door, TrailGreen)
            }
            listOf(50f, 60f, 70f).forEachIndexed { i, x ->
                val lift = wave(phase, -0.15f * i)
                drawCircle(TrailGreen, 3f, Offset(x, 84f - 3f * lift), alpha = 0.65f + 0.35f * lift)
            }
        }
    }
}

@Composable
private fun Compass() {
    val phase by loop(2_400)
    val north = remember { svgPath("M50 22 L58 50 L42 50 Z") }
    val south = remember { svgPath("M50 78 L58 50 L42 50 Z") }
    val ticks = remember { svgPath("M50 12 L50 20 M50 80 L50 88 M12 50 L20 50 M80 50 L88 50") }
    Canvas(Modifier.size(96.dp)) {
        inViewBox(100f, 100f) {
            val center = Offset(50f, 50f)
            drawCircle(Forest, 44f, center)
            drawCircle(TrailGreen, 44f, center, style = Stroke(4f))
            drawPath(ticks, Mist, style = Stroke(3f, cap = StrokeCap.Round))
            // Swings like a needle that is settling.
            rotate(28f * wave(phase) + 10f * wave(phase * 2f), center) {
                drawPath(north, Color(0xFFF87171))
                drawPath(south, Color.White)
            }
            drawCircle(Night, 4f, center)
        }
    }
}

/** Preview: the three loaders. */
@Preview(showBackground = true, backgroundColor = 0xFF0B0F0C)
@Composable
private fun TrailsLoadingPreview() {
    TrailsTheme {
        Row { TrailsLoader.entries.forEach { TrailsLoading(loader = it) } }
    }
}
