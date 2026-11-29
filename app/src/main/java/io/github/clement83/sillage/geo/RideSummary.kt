package io.github.clement83.sillage.geo

/**
 * What a ride's screen shows beyond time, distance and climb (#1804), from the recorded fixes: the
 * same cleaned altitude as the climb, so that the profile and the numbers agree.
 */
data class RideSummary(
    /** Time spent moving: pauses, and stops within a segment, left out. */
    val movingMs: Long,
    val elevationLossM: Double,
    /** Cleaned altitude over distance, at most [MAX_SAMPLES] samples. */
    val profile: List<ProfileSample>,
) {
    /** Metres per second over [distanceM] while moving; null when the ride never moved. */
    fun averageSpeed(distanceM: Double): Double? = if (movingMs < MIN_MOVING_MS) null else distanceM / (movingMs / 1000.0)

    companion object {
        /** Below this (about 1.8 km/h), the bike stands still: GPS speed jitters a little even then. */
        const val MOVING_SPEED = 0.5
        /** Longer gaps between two fixes are judged by the distance covered, not the GPS speed. */
        private const val GAP_MS = 10_000L
        private const val MIN_MOVING_MS = 10_000L
        const val MAX_SAMPLES = 400

        fun of(segments: List<List<Fix>>): RideSummary {
            val stats = TrackStats()
            val samples = ArrayList<ProfileSample>()
            var movingMs = 0L
            for (segment in segments) {
                segment.forEachIndexed { i, fix ->
                    stats.add(fix, newSegment = i == 0)
                    stats.altitudeM?.let { samples += ProfileSample(stats.distanceM, it) }
                    if (i > 0 && isMoving(segment[i - 1], fix)) movingMs += fix.time - segment[i - 1].time
                }
            }
            return RideSummary(movingMs, stats.elevationLossM, thin(samples))
        }

        private fun isMoving(a: Fix, b: Fix): Boolean {
            val dt = b.time - a.time
            if (dt <= 0) return false
            val sa = a.speed
            val sb = b.speed
            val speed = if (dt <= GAP_MS && sa != null && sb != null) {
                (sa + sb) / 2.0
            } else {
                GeoMath.distanceM(a, b) / (dt / 1000.0)
            }
            return speed >= MOVING_SPEED
        }

        /** Every n-th sample and the last one, so that the drawing stays light on a long ride. */
        private fun thin(samples: List<ProfileSample>): List<ProfileSample> {
            if (samples.size <= MAX_SAMPLES) return samples
            val step = (samples.size + MAX_SAMPLES - 1) / MAX_SAMPLES
            val kept = samples.filterIndexed { i, _ -> i % step == 0 }
            return if ((samples.size - 1) % step == 0) kept else kept + samples.last()
        }
    }
}
