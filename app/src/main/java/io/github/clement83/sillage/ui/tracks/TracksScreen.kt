package io.github.clement83.sillage.ui.tracks

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.FileOpen
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Card
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.clement83.sillage.R
import io.github.clement83.sillage.data.ImportedTrackEntity
import io.github.clement83.sillage.importer.TrackList
import io.github.clement83.sillage.ui.Format
import io.github.clement83.sillage.ui.appContainer
import kotlinx.coroutines.launch

@Composable
fun TracksScreen(onOpen: (Long) -> Unit) {
    val container = appContainer()
    val dao = container.database.tracks()
    val flow = remember { dao.observeAll() }
    val tracks by flow.collectAsStateWithLifecycle(initialValue = null)
    val sections = remember(tracks) { tracks?.let(TrackList::arrange) }
    var showHidden by rememberSaveable { mutableStateOf(false) }
    // Many apps and storage providers mislabel GPX/KML: accept any file, the parser decides.
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) container.appScope.launch { container.tracks.import(uri) }
    }
    fun favorite(track: ImportedTrackEntity) = container.appScope.launch { dao.setFavorite(track.id, !track.favorite) }
    fun hide(track: ImportedTrackEntity, hidden: Boolean) = container.appScope.launch { dao.setHidden(track.id, hidden) }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            Text(
                stringResource(R.string.tracks_title),
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 8.dp),
            )
            when {
                sections == null -> Unit
                sections.shown.isEmpty() && sections.hidden.isEmpty() ->
                    Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                        Text(
                            stringResource(R.string.tracks_empty),
                            textAlign = TextAlign.Center,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                else -> LazyColumn(
                    contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 88.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(sections.shown, key = { it.id }) { track ->
                        TrackCard(track, onClick = { onOpen(track.id) }, Modifier.animateItem()) {
                            IconButton(onClick = { favorite(track) }) {
                                if (track.favorite) {
                                    Icon(
                                        Icons.Filled.Favorite,
                                        contentDescription = stringResource(R.string.track_unfavorite),
                                        tint = MaterialTheme.colorScheme.error,
                                    )
                                } else {
                                    Icon(Icons.Outlined.FavoriteBorder, contentDescription = stringResource(R.string.track_favorite))
                                }
                            }
                            IconButton(onClick = { hide(track, true) }) {
                                Icon(Icons.Outlined.VisibilityOff, contentDescription = stringResource(R.string.track_hide))
                            }
                        }
                    }
                    if (sections.hidden.isNotEmpty()) {
                        item(key = "hidden") {
                            Row(
                                Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable { showHidden = !showHidden }
                                    .padding(horizontal = 4.dp).animateItem(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    stringResource(R.string.tracks_hidden, sections.hidden.size),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f),
                                )
                                Icon(
                                    if (showHidden) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        if (showHidden) {
                            items(sections.hidden, key = { it.id }) { track ->
                                TrackCard(track, onClick = { onOpen(track.id) }, Modifier.animateItem()) {
                                    IconButton(onClick = { hide(track, false) }) {
                                        Icon(Icons.Outlined.Visibility, contentDescription = stringResource(R.string.track_unhide))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        ExtendedFloatingActionButton(
            onClick = { picker.launch(arrayOf("*/*")) },
            icon = { Icon(Icons.Outlined.FileOpen, contentDescription = null) },
            text = { Text(stringResource(R.string.tracks_import)) },
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
        )
    }
}

@Composable
private fun TrackCard(
    track: ImportedTrackEntity,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit,
) {
    Card(modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Row(Modifier.padding(start = 12.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(track.name, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Text(Format.distance(track.distanceM), style = MaterialTheme.typography.bodyMedium)
                    Text(
                        stringResource(R.string.stat_climb) + " " + Format.elevation(track.elevationGainM),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
            actions()
        }
    }
}
