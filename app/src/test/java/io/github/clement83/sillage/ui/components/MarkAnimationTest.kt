package io.github.clement83.sillage.ui.components

import io.github.clement83.sillage.ui.LaunchTiming
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.hypot

class MarkAnimationTest {

    @Test
    fun `the centre line runs from the bottom-left end of the trail to its top-right end`() {
        val start = MarkLine.at(0f)
        val end = MarkLine.at(1f)
        assertEquals(SillageMark.LINE_X.first(), start.x, 0.01f)
        assertEquals(SillageMark.LINE_Y.first(), start.y, 0.01f)
        assertEquals(SillageMark.LINE_X.last(), end.x, 0.01f)
        assertTrue("starts low on the left", start.x < 300 && start.y > 850)
        assertTrue("ends high on the right", end.x > 750 && end.y < 350)
    }

    @Test
    fun `walking the centre line covers it evenly`() {
        val points = (0..200).map { MarkLine.at(it / 200f) }
        val steps = points.zipWithNext { a, b -> hypot(b.x - a.x, b.y - a.y) }
        val expected = MarkLine.length / 200
        assertTrue(steps.all { it <= expected * 1.05f })
    }

    @Test
    fun `the loader draws the trail, holds it, then fades it from its start`() {
        val start = LoaderTiming.frame(0f)
        assertEquals(0f, start.head, 0f)
        assertTrue("only the pin at first", start.trees.all { it < 1e-4f })
        val drawn = LoaderTiming.frame(0.6f)
        assertEquals(1f, drawn.head, 1e-4f)
        assertEquals(0f, drawn.tail, 1e-4f)
        assertTrue("pines up once the trail has passed", drawn.trees.all { it > 0.99f })
        assertEquals(1f, LoaderTiming.frame(1f).tail, 1e-4f)
        assertTrue("pines gone with the trail", LoaderTiming.frame(1f).trees.all { it < 0.01f })
    }

    @Test
    fun `the loader's pin hops as the trail passes under it, and only then`() {
        val hops = (0..100).map { LoaderTiming.frame(it / 100f).pinDy }
        assertTrue(hops.all { it <= 0f })
        val highest = hops.indexOf(hops.min()) / 100f
        val head = LoaderTiming.frame(highest).head
        assertTrue("hops after the trail reaches the pin", head > SillageMark.PIN_AT)
    }

    @Test
    fun `the launch screen starts as its window, the pin alone, and ends on the written word`() {
        val first = LaunchTiming.frame(0f)
        assertEquals(0f, first.head, 0f)
        assertEquals(0f, first.move, 0f)
        assertEquals(0f, first.fly, 0f)
        assertEquals(0f, first.hop, 0f)
        assertTrue(first.letters.all { it == 0f })
        val written = LaunchTiming.frame(LaunchTiming.WRITTEN_MS.toFloat())
        assertEquals(1f, written.head, 1e-4f)
        assertEquals(1f, written.move, 1e-4f)
        assertEquals(1f, written.fly, 1e-4f)
        assertTrue(written.letters.all { it == 1f })
        assertEquals(0f, written.hop, 0.5f)
    }

    @Test
    fun `the letters come in one after the other, the trail being drawn first`() {
        val mid = LaunchTiming.frame(1_350f)
        assertTrue(mid.letters.toList().zipWithNext().all { (a, b) -> a >= b })
        assertEquals(1f, mid.head, 1e-4f)
    }

    @Test
    fun `while the map loads the pin hops on its i and comes back to rest`() {
        val hops = (0..100).map { LaunchTiming.frame(LaunchTiming.WRITTEN_MS + it * 10f).hop }
        assertTrue(hops.maxOrNull()!! > 10f)
        assertEquals(0f, LaunchTiming.frame(LaunchTiming.WAITING_END_MS.toFloat()).hop, 0.01f)
    }
}
