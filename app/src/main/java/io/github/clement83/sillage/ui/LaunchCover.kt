package io.github.clement83.sillage.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.unit.dp
import io.github.clement83.sillage.R
import io.github.clement83.sillage.ui.components.MarkEasing.back
import io.github.clement83.sillage.ui.components.MarkEasing.clamp
import io.github.clement83.sillage.ui.components.MarkEasing.hop
import io.github.clement83.sillage.ui.components.MarkEasing.inOut
import io.github.clement83.sillage.ui.components.MarkEasing.out
import io.github.clement83.sillage.ui.components.MarkShapes
import io.github.clement83.sillage.ui.components.SillageMark
import io.github.clement83.sillage.ui.components.drawPin
import io.github.clement83.sillage.ui.components.drawTrail
import io.github.clement83.sillage.ui.components.drawTrees
import io.github.clement83.sillage.ui.components.speckBitmap
import kotlin.math.min

/** Size of the mark when the app opens: the same as the launch window's picture (`launch_pin`). */
private val MARK_START = 192.dp
private const val FADE_OUT_MS = 300
/** Never longer than this, even if the map does not say it is drawn (no network, no tiles). */
private const val MAX_MS = 5_000L

/**
 * The first frame of the app (#1806, "B"), over the map while it loads. It starts as the launch
 * window's picture (the pin alone), then the trail draws itself up to the pin, the S slides left and
 * "illage" is written beside it, and the pin flies over to dot the i: "Sillage". Once the word is
 * written and the map [ready], it fades out and calls [onDone]; while the map is not ready, the pin
 * hops now and then.
 */
@Composable
fun LaunchCover(ready: Boolean, onDone: () -> Unit) {
    val background = colorResource(R.color.logo_background)
    val ink = colorResource(R.color.logo_ink)
    val pinColor = colorResource(R.color.logo_pin)
    val isReady by rememberUpdatedState(ready)
    val shapes = remember { MarkShapes() }
    val specks = remember { speckBitmap() }
    val clock = remember { Animatable(0f) }
    val cover = remember { Animatable(1f) }
    val startPx = with(LocalDensity.current) { MARK_START.toPx() }

    LaunchedEffect(Unit) {
        val start = withFrameMillis { it }
        clock.animateTo(LaunchTiming.WRITTEN_MS.toFloat(), tween(LaunchTiming.WRITTEN_MS, easing = LinearEasing))
        while (!isReady && withFrameMillis { it } - start < MAX_MS) {
            // Still loading: let the pin hop once in a while, so that the screen does not look stuck.
            clock.snapTo(LaunchTiming.WRITTEN_MS.toFloat())
            clock.animateTo(LaunchTiming.WAITING_END_MS.toFloat(), tween(LaunchTiming.WAITING_HOP_MS, easing = LinearEasing))
        }
        cover.animateTo(0f, tween(FADE_OUT_MS))
        onDone()
    }

    Canvas(
        Modifier.fillMaxSize().graphicsLayer { alpha = cover.value }.background(background)
            // The map under it must not take taps it cannot show yet.
            .pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent() } },
    ) {
        val f = LaunchTiming.frame(clock.value)
        // From the mark alone, centred, to the whole word, centred and as wide as 86 % of the screen.
        val u0 = startPx / SillageMark.SIZE
        val u1 = min(size.width * 0.86f / SillageMark.WORD_WIDTH, size.height * 0.5f / SillageMark.SIZE)
        val x0 = (size.width - SillageMark.SIZE * u0) / 2
        val y0 = (size.height - SillageMark.SIZE * u0) / 2
        val x1 = (size.width - SillageMark.WORD_WIDTH * u1) / 2 - SillageMark.WORD_LEFT * u1
        val y1 = size.height / 2 - 600f * u1
        val u = u0 + (u1 - u0) * f.move
        translate(x0 + (x1 - x0) * f.move, y0 + (y1 - y0) * f.move) {
            scale(u, pivot = Offset.Zero) {
                drawTrail(shapes, 0f, f.head, ink, specks)
                drawTrees(shapes, f.trees, ink)
                shapes.letters.forEachIndexed { i, letter ->
                    val show = f.letters[i]
                    if (show > 0f) translate(0f, (1 - out(show)) * 40f) { drawPath(letter, ink, alpha = show) }
                }
                drawPin(
                    shapes,
                    pinColor,
                    dx = (SillageMark.DOT_X - SillageMark.PIN_TIP_X) * f.fly,
                    dy = (SillageMark.DOT_Y - SillageMark.PIN_TIP_Y) * f.fly - 90f * hop(f.fly) - f.hop,
                    scale = 1 - (1 - SillageMark.DOT_SCALE) * f.fly,
                )
            }
        }
    }
}

/** One frame of the launch screen. */
internal class LaunchFrame(
    /** How much of the trail is drawn (0..1). */
    val head: Float,
    val trees: FloatArray,
    /** From the mark alone (0) to the word (1). */
    val move: Float,
    /** How far each letter of "illage" has come in. */
    val letters: FloatArray,
    /** From the pin on the trail (0) to the dot of the i (1). */
    val fly: Float,
    /** How high the pin hops, in the mark's units. */
    val hop: Float,
)

/** The launch screen's timeline, in milliseconds: pure, so that it can be tested. */
internal object LaunchTiming {
    private const val DRAW_MS = 800f
    private const val MOVE_FROM = 850f
    private const val MOVE_MS = 450f
    private const val LETTERS_FROM = 1_200f
    private const val LETTER_STEP = 60f
    private const val LETTER_MS = 260f
    private const val FLY_FROM = 1_350f
    private const val FLY_MS = 450f
    private const val LAND_MS = 250f

    /** The word is written and the pin has landed. */
    const val WRITTEN_MS = 2_100
    /** While waiting for the map: one hop of the pin on its i, then a rest. */
    const val WAITING_HOP_MS = 1_000
    const val WAITING_END_MS = WRITTEN_MS + WAITING_HOP_MS

    fun frame(ms: Float): LaunchFrame {
        val head = inOut(clamp(ms / DRAW_MS))
        val trees = FloatArray(3) { i -> back(clamp((head - SillageMark.TREE_AT[i]) / 0.1f)) }
        val fly = inOut(clamp((ms - FLY_FROM) / FLY_MS))
        val landing = (ms - FLY_FROM - FLY_MS) / LAND_MS
        val hop = when {
            // On the trail, as the trail reaches it.
            fly == 0f -> 46f * hop((head - SillageMark.PIN_AT) / 0.13f)
            // Landing on the i, then a smaller hop every so often while the map loads.
            ms < WRITTEN_MS -> 24f * hop(landing)
            else -> 18f * hop((ms - WRITTEN_MS) / 300f)
        }
        return LaunchFrame(
            head = head,
            trees = trees,
            move = inOut(clamp((ms - MOVE_FROM) / MOVE_MS)),
            letters = FloatArray(SillageMark.LETTERS.size) { i -> clamp((ms - LETTERS_FROM - i * LETTER_STEP) / LETTER_MS) },
            fly = fly,
            hop = hop,
        )
    }
}
