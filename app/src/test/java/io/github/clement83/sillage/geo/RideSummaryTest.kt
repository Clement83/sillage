package io.github.clement83.sillage.geo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RideSummaryTest {

    private val metrePerDegree = 111_320.0

    /** One fix a second from [startS], [speed] m/s north, at [alt] (seconds since start → metres). */
    private fun ride(startS: Long, seconds: Int, speed: Double, fromLat: Double = 43.0, alt: (Long) -> Double = { 100.0 }) =
        (0..seconds).map { i ->
            val t = startS + i
            Fix(time = t * 1000, lat = fromLat + i * speed / metrePerDegree, lon = 5.0, alt = alt(t), accuracy = 4f, speed = speed.toFloat())
        }

    @Test
    fun `stops within a segment are not moving time`() {
        val go = ride(0, 60, 5.0)
        val stop = ride(61, 60, 0.0, fromLat = go.last().lat).map { it.copy(speed = 0.1f) }
        val again = ride(122, 60, 5.0, fromLat = stop.last().lat)
        val summary = RideSummary.of(listOf(go + stop + again))
        assertEquals(122_000.0, summary.movingMs.toDouble(), 2_000.0)
    }

    @Test
    fun `pauses between segments are not moving time`() {
        val summary = RideSummary.of(listOf(ride(0, 60, 5.0), ride(1_000, 60, 5.0, fromLat = 43.01)))
        assertEquals(120_000L, summary.movingMs)
    }

    @Test
    fun `a long gap is judged by the distance covered`() {
        fun fix(s: Long, lat: Double) = Fix(time = s * 1000, lat = lat, lon = 5.0, accuracy = 4f)
        val moved = RideSummary.of(listOf(listOf(fix(0, 43.0), fix(60, 43.0 + 300 / metrePerDegree))))
        val stood = RideSummary.of(listOf(listOf(fix(0, 43.0), fix(60, 43.0 + 5 / metrePerDegree))))
        assertEquals(60_000L, moved.movingMs)
        assertEquals(0L, stood.movingMs)
        assertNull(stood.averageSpeed(5.0))
    }

    @Test
    fun `average speed is over the moving time`() {
        val summary = RideSummary(movingMs = 3_600_000, elevationLossM = 0.0, profile = emptyList())
        assertEquals(15_000.0 / 3600, summary.averageSpeed(15_000.0)!!, 1e-9)
    }

    @Test
    fun `descent is counted like the climb, on the cleaned altitude`() {
        // Flat while the receiver warms up, up 100 m, flat, down 60 m, flat again so that the smoothing settles.
        val alt = { t: Long ->
            when {
                t < 60 -> 100.0
                t < 460 -> 100.0 + (t - 60) * 0.25
                t < 700 -> 200.0
                t < 1_000 -> 200.0 - (t - 700) * 0.2
                else -> 140.0
            }
        }
        val summary = RideSummary.of(listOf(ride(0, 1_300, 3.0, alt = alt)))
        assertEquals(60.0, summary.elevationLossM, 6.0)
        assertEquals(200.0, summary.profile.maxOf { it.alt }, 3.0)
    }

    @Test
    fun `a long ride's profile stays light and ends at the full distance`() {
        val fixes = ride(0, 3 * 3600, 4.0)
        val stats = TrackStats().apply { fixes.forEachIndexed { i, f -> add(f, newSegment = i == 0) } }
        val profile = RideSummary.of(listOf(fixes)).profile
        assertTrue(profile.size <= RideSummary.MAX_SAMPLES + 1)
        assertEquals(stats.distanceM, profile.last().distanceM, 1e-6)
        assertTrue(profile.zipWithNext().all { (a, b) -> b.distanceM >= a.distanceM })
    }

    @Test
    fun `no profile while the receiver warms up`() {
        assertTrue(RideSummary.of(listOf(ride(0, 20, 5.0))).profile.isEmpty())
    }
}
