package io.github.clement83.sillage.ui.components

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin

/** The mark's shapes as Compose paths (#1806), parsed once per screen. Everything is in the mark's 1024 units. */
internal class MarkShapes {
    val trail: List<Path> = SillageMark.TRAIL.map(::parse)
    val trees: List<Path> = SillageMark.TREES.map(::parse)
    val pin: Path = parse(SillageMark.PIN).apply { fillType = PathFillType.EvenOdd }
    val letters: List<Path> = SillageMark.LETTERS.map(::parse)

    private fun parse(d: String) = PathParser().parsePathString(d).toPath()
}

/** A point of the trail's centre line and the trail's half width there. */
internal data class LinePoint(val x: Float, val y: Float, val r: Float)

/** The trail's centre line, walked by length: pure, so that the reveal can be tested. */
internal object MarkLine {
    private val cum = FloatArray(SillageMark.LINE_X.size).also { c ->
        for (i in 1 until c.size) {
            c[i] = c[i - 1] + hypot(SillageMark.LINE_X[i] - SillageMark.LINE_X[i - 1], SillageMark.LINE_Y[i] - SillageMark.LINE_Y[i - 1])
        }
    }
    val length: Float get() = cum.last()

    /** The point at [f] of the length (0 = bottom-left end, 1 = top-right end). */
    fun at(f: Float): LinePoint {
        val s = f.coerceIn(0f, 1f) * length
        var i = 1
        while (i < cum.size - 1 && cum[i] < s) i++
        val k = ((s - cum[i - 1]) / (cum[i] - cum[i - 1]).coerceAtLeast(1e-6f)).coerceIn(0f, 1f)
        fun lerp(a: FloatArray) = a[i - 1] + k * (a[i] - a[i - 1])
        return LinePoint(lerp(SillageMark.LINE_X), lerp(SillageMark.LINE_Y), lerp(SillageMark.LINE_R))
    }
}

/** The easings of the mark's animations, shared by the loader and the launch screen. */
internal object MarkEasing {
    fun clamp(v: Float) = v.coerceIn(0f, 1f)
    fun inOut(t: Float) = if (t < 0.5f) 4 * t * t * t else 1 - (-2 * t + 2).pow(3) / 2
    fun out(t: Float) = 1 - (1 - t).pow(3)

    /** Overshoots a little, then settles: a pine popping up. */
    fun back(t: Float): Float {
        val c = 1.9f
        return 1 + (c + 1) * (t - 1).pow(3) + c * (t - 1).pow(2)
    }

    /** 0 → 1 → 0: a hop. */
    fun hop(t: Float) = sin(PI * clamp(t)).toFloat()
}

/**
 * The trail between [tail] and [head] (fractions of its length): the whole trail, with grain [specks]
 * cut out of it, kept only under strokes along its centre line, each as wide as the trail there.
 */
internal fun DrawScope.drawTrail(shapes: MarkShapes, tail: Float, head: Float, color: Color, specks: ImageBitmap? = null) {
    if (head <= tail + 1e-4f) return
    val bounds = Rect(0f, 0f, SillageMark.SIZE, SillageMark.SIZE)
    val canvas = drawContext.canvas
    canvas.saveLayer(bounds, Paint())
    shapes.trail.forEach { drawPath(it, color) }
    specks?.let {
        val side = SillageMark.SIZE.toInt()
        drawImage(it, IntOffset.Zero, IntSize(it.width, it.height), IntOffset.Zero, IntSize(side, side), blendMode = BlendMode.DstOut)
    }
    canvas.saveLayer(bounds, Paint().apply { blendMode = BlendMode.DstIn })
    val steps = max(8, ceil((head - tail) * 120).toInt())
    var prev = MarkLine.at(tail)
    for (step in 1..steps) {
        val p = MarkLine.at(tail + (head - tail) * step / steps)
        drawLine(
            Color.Black,
            Offset(prev.x, prev.y),
            Offset(p.x, p.y),
            strokeWidth = 2 * (max(prev.r, p.r) * 1.6f + 6f),
            cap = StrokeCap.Round,
        )
        prev = p
    }
    canvas.restore()
    canvas.restore()
}

/** The pines, each grown to its [scales] from its foot. */
internal fun DrawScope.drawTrees(shapes: MarkShapes, scales: FloatArray, color: Color) {
    shapes.trees.forEachIndexed { i, tree ->
        val s = scales[i]
        if (s <= 0.001f) return@forEachIndexed
        val (fx, fy) = SillageMark.TREE_FEET[i]
        scale(s, s, pivot = Offset(fx, fy)) { drawPath(tree, color) }
    }
}

/** The pin moved by ([dx], [dy]) and scaled by [scale] around its tip. */
internal fun DrawScope.drawPin(shapes: MarkShapes, color: Color, dx: Float = 0f, dy: Float = 0f, scale: Float = 1f) {
    translate(dx, dy) {
        scale(scale, scale, pivot = Offset(SillageMark.PIN_TIP_X, SillageMark.PIN_TIP_Y)) { drawPath(shapes.pin, color) }
    }
}

/** Dark specks for the trail's worn look, as in the icon: the same ones every time. */
internal fun speckBitmap(side: Int = 512): ImageBitmap {
    val bitmap = ImageBitmap(side, side)
    val canvas = Canvas(bitmap)
    val paint = Paint().apply { color = Color.Black }
    var seed = 7L
    fun rnd(): Float {
        seed = seed * 16807 % 2147483647
        return seed / 2147483647f
    }
    val unit = side / SillageMark.SIZE
    repeat(1400) { canvas.drawCircle(Offset(rnd() * side, rnd() * side), (1.2f + rnd() * 2.6f) * unit, paint) }
    return bitmap
}
