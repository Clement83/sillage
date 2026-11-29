package io.github.clement83.sillage.importer

import android.content.Context
import io.github.clement83.sillage.R
import io.github.clement83.sillage.data.ImportedPointEntity
import io.github.clement83.sillage.data.ImportedTrackDao
import io.github.clement83.sillage.data.ImportedTrackEntity
import io.github.clement83.sillage.data.ImportedWaypointEntity
import io.github.clement83.sillage.data.KeyMomentEntity
import io.github.clement83.sillage.data.OutingDao
import io.github.clement83.sillage.data.RecordingDao
import io.github.clement83.sillage.data.RecordingEntity
import io.github.clement83.sillage.data.RecordingStatus
import io.github.clement83.sillage.geo.Fix
import io.github.clement83.sillage.geo.TrailSnapper
import io.github.clement83.sillage.recording.segments
import io.github.clement83.sillage.settings.SettingsRepository
import io.github.clement83.sillage.ui.Format
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Rides recorded in Sillage, kept as tracks (#1803) so that they can be followed like an import. The
 * track is a copy: renaming or deleting it leaves the ride alone, and the other way round.
 */
class RideTracks(
    private val context: Context,
    private val recordings: RecordingDao,
    private val tracks: ImportedTrackDao,
    private val outings: OutingDao,
    private val settings: SettingsRepository,
    private val trails: () -> TrailSnapper,
) {
    private val mutex = Mutex()

    /** Adds the finished ride [recordingId] to the tracks, once. */
    suspend fun add(recordingId: Long): Unit = mutex.withLock {
        if (tracks.hasRecording(recordingId)) return
        val recording = recordings.get(recordingId)?.takeIf { it.status == RecordingStatus.FINISHED } ?: return
        val segments = recordings.segments(recordingId, settings.smoothTrack.first(), trails).filter { it.isNotEmpty() }
        if (segments.sumOf { it.size } < 2) return
        val outingTitle = recording.outingId?.let { outings.get(it) }?.title
        val moments = recordings.keyMoments(recordingId)
        val defaultName = context.getString(R.string.key_moment_default_name)
        tracks.insertAll(
            RideTrack.entity(recording, RideTrack.name(recording, outingTitle), segments.sumOf { it.size }),
            points = { id -> RideTrack.points(id, segments) },
            waypoints = { id -> RideTrack.waypoints(id, moments, defaultName) },
        )
    }

    /** Once, the rides recorded before rides became tracks. */
    suspend fun addPast() {
        if (settings.pastRidesTracked.first()) return
        for (recording in recordings.finished()) add(recording.id)
        settings.setPastRidesTracked()
    }
}

/** How a ride becomes a track (#1803). */
object RideTrack {
    /** The ride's own title, else its outing's, else when it started, as the history shows it. */
    fun name(recording: RecordingEntity, outingTitle: String?): String =
        recording.title ?: outingTitle ?: Format.dateTime(recording.startedAt)

    /** Dated by the ride's start, with the ride's own distance and climb (cleaner than the track's). */
    fun entity(recording: RecordingEntity, name: String, pointCount: Int) = ImportedTrackEntity(
        name = name,
        importedAt = recording.startedAt,
        distanceM = recording.distanceM,
        elevationGainM = recording.elevationGainM,
        pointCount = pointCount,
        recordingId = recording.id,
    )

    /** Empty segments dropped, the others numbered from 0. */
    fun points(trackId: Long, segments: List<List<Fix>>): List<ImportedPointEntity> =
        segments.filter { it.isNotEmpty() }.flatMapIndexed { index, seg ->
            seg.map { ImportedPointEntity(trackId = trackId, segment = index, lat = it.lat, lon = it.lon, alt = it.alt) }
        }

    /** Key moments become waypoints, named like in the exports. */
    fun waypoints(trackId: Long, moments: List<KeyMomentEntity>, defaultName: String): List<ImportedWaypointEntity> =
        moments.mapIndexed { i, m ->
            ImportedWaypointEntity(trackId = trackId, name = m.label ?: defaultName.format(i + 1), lat = m.lat, lon = m.lon, alt = m.alt)
        }
}
