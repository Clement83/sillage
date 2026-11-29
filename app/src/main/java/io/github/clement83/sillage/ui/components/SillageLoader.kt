package io.github.clement83.sillage.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.clement83.sillage.R
import io.github.clement83.sillage.ui.components.MarkEasing.back
import io.github.clement83.sillage.ui.components.MarkEasing.clamp
import io.github.clement83.sillage.ui.components.MarkEasing.hop
import io.github.clement83.sillage.ui.components.MarkEasing.inOut

/**
 * Sillage's loading animation in the app (#1806, "A"): the pin waits, the trail draws itself up to it,
 * the pines pop up as it passes, the pin hops; then the trail fades from its start and it begins again.
 * For waits of unknown length; a download with a percentage keeps its bar. 48 dp unless sized.
 */
@Composable
fun SillageLoader(modifier: Modifier = Modifier) {
    val ink = MaterialTheme.colorScheme.onSurface
    val pinColor = colorResource(R.color.logo_pin)
    val shapes = remember { MarkShapes() }
    val t by rememberInfiniteTransition(label = "loader").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(LoaderTiming.CYCLE_MS, easing = LinearEasing)),
        label = "loader-time",
    )
    Canvas(modifier.size(48.dp).semantics { progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate }) {
        val frame = LoaderTiming.frame(t)
        scale(size.minDimension / SillageMark.SIZE, pivot = Offset.Zero) {
            drawTrail(shapes, frame.tail, frame.head, ink)
            drawTrees(shapes, frame.trees, ink)
            drawPin(shapes, pinColor, dy = frame.pinDy)
        }
    }
}

/** One frame of the loader: what part of the trail shows, how grown each pine is, how high the pin hops. */
internal class LoaderFrame(val tail: Float, val head: Float, val trees: FloatArray, val pinDy: Float)

/** The loader's cycle, at [frame] time t (0..1): pure, so that it can be tested. */
internal object LoaderTiming {
    const val CYCLE_MS = 2_600
    private const val DRAWN_AT = 0.5f
    private const val FADE_FROM = 0.72f

    fun frame(t: Float): LoaderFrame {
        val head = inOut(clamp(t / DRAWN_AT))
        val tail = inOut(clamp((t - FADE_FROM) / (1 - FADE_FROM)))
        val trees = FloatArray(3) { i ->
            val at = SillageMark.TREE_AT[i]
            back(clamp((head - at) / 0.1f)) * (1 - clamp((tail - at) / 0.06f))
        }
        val pinDy = -46f * hop((head - SillageMark.PIN_AT) / 0.13f) * (1 - tail)
        return LoaderFrame(tail, head, trees, pinDy)
    }
}
