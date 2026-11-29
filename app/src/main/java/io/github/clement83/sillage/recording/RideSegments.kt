package io.github.clement83.sillage.recording

import io.github.clement83.sillage.data.RecordingDao
import io.github.clement83.sillage.geo.CleanTrack
import io.github.clement83.sillage.geo.Fix
import io.github.clement83.sillage.geo.TrailSnapper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** A ride's fixes, one list per segment, as recorded. */
suspend fun RecordingDao.rawSegments(recordingId: Long): List<List<Fix>> =
    points(recordingId).groupBy { it.segment }.toSortedMap().values.map { seg -> seg.map { it.toFix() } }

/** A ride's fixes per segment, cleaned (#1795) when [smooth]: what is sent and reused as a track. */
suspend fun RecordingDao.segments(recordingId: Long, smooth: Boolean, trails: () -> TrailSnapper): List<List<Fix>> {
    val raw = rawSegments(recordingId)
    return if (smooth) withContext(Dispatchers.Default) { CleanTrack(trails).feed(raw) } else raw
}
