package io.github.clement83.sillage.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import io.github.clement83.sillage.R
import io.github.clement83.sillage.ui.Format

/** Time · distance · climb, the three numbers shown everywhere a track is. */
@Composable
fun TrackStatsRow(activeMs: Long, distanceM: Double, elevationGainM: Double, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
        Stat(stringResource(R.string.stat_time), Format.duration(activeMs))
        Stat(stringResource(R.string.stat_distance), Format.distance(distanceM))
        Stat(stringResource(R.string.stat_climb), Format.elevation(elevationGainM))
    }
}

/** Average speed · time moving · descent, under [TrackStatsRow] on a ride's screen (#1804). */
@Composable
fun RideDetailsRow(averageSpeed: Double?, movingMs: Long, elevationLossM: Double, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
        Stat(stringResource(R.string.stat_average), averageSpeed?.let { Format.speed(it) } ?: "–", small = true)
        Stat(stringResource(R.string.stat_moving), Format.duration(movingMs), small = true)
        Stat(stringResource(R.string.stat_descent), Format.elevation(elevationLossM), small = true)
    }
}

@Composable
private fun Stat(label: String, value: String, small: Boolean = false) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            value,
            style = if (small) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
        )
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
