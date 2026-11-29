package io.github.clement83.sillage.importer

import io.github.clement83.sillage.data.ImportedTrackEntity

/** The Tracks screen's two sections (#1803). */
data class TrackSections(val shown: List<ImportedTrackEntity>, val hidden: List<ImportedTrackEntity>)

object TrackList {
    /** Hearted tracks first, then the newest first; hidden tracks apart, newest first. */
    fun arrange(tracks: List<ImportedTrackEntity>): TrackSections {
        val (hidden, shown) = tracks.partition { it.hidden }
        return TrackSections(
            shown = shown.sortedWith(compareByDescending<ImportedTrackEntity> { it.favorite }.thenByDescending { it.importedAt }),
            hidden = hidden.sortedByDescending { it.importedAt },
        )
    }
}
