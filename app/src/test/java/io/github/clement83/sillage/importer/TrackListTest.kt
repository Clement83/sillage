package io.github.clement83.sillage.importer

import io.github.clement83.sillage.data.ImportedTrackEntity
import io.github.clement83.sillage.data.KeyMomentEntity
import io.github.clement83.sillage.data.RecordingEntity
import io.github.clement83.sillage.data.RecordingStatus
import io.github.clement83.sillage.geo.Fix
import io.github.clement83.sillage.ui.Format
import org.junit.Assert.assertEquals
import org.junit.Test

class TrackListTest {

    private fun track(id: Long, at: Long, favorite: Boolean = false, hidden: Boolean = false) = ImportedTrackEntity(
        id = id, name = "t$id", importedAt = at, distanceM = 0.0, elevationGainM = 0.0, pointCount = 2,
        favorite = favorite, hidden = hidden,
    )

    @Test
    fun `hearted tracks come first, then the newest`() {
        val sections = TrackList.arrange(
            listOf(track(1, at = 100), track(2, at = 300), track(3, at = 50, favorite = true), track(4, at = 200, favorite = true)),
        )
        assertEquals(listOf(4L, 3L, 2L, 1L), sections.shown.map { it.id })
        assertEquals(emptyList<Long>(), sections.hidden.map { it.id })
    }

    @Test
    fun `hidden tracks are apart, newest first, hearted or not`() {
        val sections = TrackList.arrange(
            listOf(track(1, at = 100, hidden = true), track(2, at = 300), track(3, at = 200, favorite = true, hidden = true)),
        )
        assertEquals(listOf(2L), sections.shown.map { it.id })
        assertEquals(listOf(3L, 1L), sections.hidden.map { it.id })
    }

    private val ride = RecordingEntity(
        id = 7, startedAt = 1_700_000_000_000, status = RecordingStatus.FINISHED, distanceM = 12_300.0, elevationGainM = 25.0,
    )

    @Test
    fun `a ride is named by its title, else its outing, else its start`() {
        assertEquals("Dimanche", RideTrack.name(ride.copy(title = "Dimanche"), outingTitle = "Sortie club"))
        assertEquals("Sortie club", RideTrack.name(ride, outingTitle = "Sortie club"))
        assertEquals(Format.dateTime(ride.startedAt), RideTrack.name(ride, outingTitle = null))
    }

    @Test
    fun `a ride's track keeps its date, distance and climb, and remembers the ride`() {
        val entity = RideTrack.entity(ride, "Dimanche", pointCount = 336)
        assertEquals(ride.startedAt, entity.importedAt)
        assertEquals(12_300.0, entity.distanceM, 0.0)
        assertEquals(25.0, entity.elevationGainM, 0.0)
        assertEquals(336, entity.pointCount)
        assertEquals(7L, entity.recordingId)
        assertEquals(false, entity.favorite)
        assertEquals(false, entity.hidden)
    }

    @Test
    fun `empty segments are dropped and the others numbered from zero`() {
        fun fix(lat: Double) = Fix(time = 0, lat = lat, lon = 5.0, alt = 100.0, accuracy = 5f, speed = null)
        val points = RideTrack.points(3, listOf(emptyList(), listOf(fix(43.0), fix(43.1)), emptyList(), listOf(fix(43.2))))
        assertEquals(listOf(0, 0, 1), points.map { it.segment })
        assertEquals(listOf(43.0, 43.1, 43.2), points.map { it.lat })
        assertEquals(setOf(3L), points.map { it.trackId }.toSet())
    }

    @Test
    fun `key moments become waypoints named like in the exports`() {
        val moments = listOf(
            KeyMomentEntity(recordingId = 7, time = 1, lat = 43.0, lon = 5.0, alt = null),
            KeyMomentEntity(recordingId = 7, time = 2, lat = 43.1, lon = 5.1, alt = 80.0, label = "Vue"),
        )
        val waypoints = RideTrack.waypoints(3, moments, "Moment clé %1\$d")
        assertEquals(listOf("Moment clé 1", "Vue"), waypoints.map { it.name })
        assertEquals(listOf(43.0, 43.1), waypoints.map { it.lat })
    }
}
