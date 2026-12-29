package app.itivio.ui.itinerary

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.itivio.R
import app.itivio.domain.BoardingVisit
import app.itivio.domain.Departure
import app.itivio.domain.boardingVisit
import app.itivio.ui.common.Skeleton
import app.itivio.ui.common.SkeletonText
import app.itivio.ui.common.clockMinutesUntil
import app.itivio.ui.common.formatDelay
import app.itivio.ui.common.formatDuration
import app.itivio.ui.common.formatTime
import java.time.Duration
import java.time.Instant

/**
 * The next departures of the leg's line at the boarding stop, as a list of connected rows. A
 * tap on a row selects that train. The selected row has the secondary color, a round shape, and
 * a "Your train" label, so it needs no radio button.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun TrainDepartures(
    departures: List<Departure>, selectedVisit: BoardingVisit?, now: Instant,
    loading: Boolean, canSelect: Boolean, changed: Boolean, failed: Boolean,
    onSelect: (Departure) -> Unit, onReset: () -> Unit,
    departuresLoading: Boolean = false,
    onRetry: () -> Unit = {},
) {
    val scheme = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().selectableGroup(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(Modifier.fillMaxWidth().padding(start = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.itinerary_next_departures), style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold, color = scheme.onSurfaceVariant, modifier = Modifier.weight(1f).padding(vertical = 6.dp))
            if (loading) LoadingIndicator(Modifier.size(32.dp).clearAndSetSemantics {})
            if (changed) TextButton(onClick = onReset, enabled = canSelect) { Text(stringResource(R.string.itinerary_reset_train)) }
        }
        if (loading) {
            Text(stringResource(R.string.itinerary_changing_train),
                style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 4.dp, bottom = 6.dp).semantics { liveRegion = LiveRegionMode.Polite })
        } else if (failed) {
            Surface(
                color = scheme.errorContainer,
                contentColor = scheme.onErrorContainer,
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                ) {
                    Icon(painterResource(R.drawable.ic_warning), contentDescription = null, modifier = Modifier.size(20.dp))
                    Text(stringResource(R.string.itinerary_change_train_failed), style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite })
                    TextButton(onClick = onRetry, enabled = canSelect) { Text(stringResource(R.string.retry)) }
                }
            }
        }
        // The first and the last row have the round corners of the list. The selected row is round on all sides.
        val outer = MaterialTheme.shapes.large.topStart
        val inner = MaterialTheme.shapes.extraSmall.topStart
        if (departuresLoading) {
            TrainRowsSkeleton(outer, inner)
            return@Column
        }
        departures.forEachIndexed { index, departure ->
            val selected = selectedVisit != null && departure.boardingVisit == selectedVisit
            val top = if (selected || index == 0) outer else inner
            val bottom = if (selected || index == departures.lastIndex) outer else inner
            Surface(
                selected = selected,
                onClick = { onSelect(departure) },
                enabled = canSelect && !departure.cancelled && !departure.tripId.isNullOrBlank(),
                modifier = Modifier.fillMaxWidth().semantics { role = Role.RadioButton },
                color = if (selected) scheme.secondary else scheme.surfaceContainerHighest,
                contentColor = if (selected) scheme.onSecondary else scheme.onSurface,
                shape = MaterialTheme.shapes.large.copy(topStart = top, topEnd = top, bottomEnd = bottom, bottomStart = bottom),
            ) { TrainRow(departure, selected, now) }
        }
    }
}

/**
 * One train: the destination, the platform, the arrival at the alighting stop with the time on
 * board, and the delay in words. The clock time is the heavy number; a live departure in the
 * next hour also shows its countdown.
 */
@Composable
private fun TrainRow(departure: Departure, selected: Boolean, now: Instant) {
    val scheme = MaterialTheme.colorScheme
    val zone = departure.stop.zone
    // On the selected row, each text uses the content color: the accent colors have too little contrast there.
    val secondary = if (selected) scheme.onSecondary else scheme.onSurfaceVariant
    val best = formatTime(departure.time.best, zone)
    val scheduled = formatTime(departure.time.scheduled, zone)
    val delay = departure.time.delay?.let { formatDelay(it) }
    val late = delay != null && departure.time.best > departure.time.scheduled
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.heightIn(min = 56.dp).padding(horizontal = 12.dp, vertical = 10.dp)) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            if (selected) Text(stringResource(R.string.itinerary_your_train), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
            Text(departure.headsign ?: departure.line.name,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                color = if (departure.cancelled) secondary else Color.Unspecified,
                textDecoration = if (departure.cancelled) TextDecoration.LineThrough else null,
                maxLines = 2, overflow = TextOverflow.Ellipsis)
            val track = departure.stop.track?.let { stringResource(R.string.itinerary_track, it) }
            val arrival = departure.alightTime?.takeUnless { departure.cancelled }
            val arrivalTime = arrival?.let { formatTime(it.best, zone) }
            val onBoard = arrival?.let { formatDuration(Duration.between(departure.time.best, it.best)) }
            val arrivalText = arrival?.let { stringResource(R.string.itinerary_train_arrival, arrivalTime.orEmpty(), onBoard.orEmpty()) }
            val arrivalLabel = arrival?.let { stringResource(R.string.itinerary_train_arrival_description, arrivalTime.orEmpty(), onBoard.orEmpty()) }
            if (track != null || arrivalText != null) {
                Text(listOfNotNull(track, arrivalText).joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = secondary,
                    modifier = Modifier.clearAndSetSemantics { contentDescription = listOfNotNull(track, arrivalLabel).joinToString(", ") })
            }
            val notice = if (departure.cancelled) stringResource(R.string.cancelled) else delay?.takeIf { late }
            if (notice != null) {
                // A pill on the selected row; plain error text has enough contrast on the other rows.
                Surface(
                    color = if (selected) scheme.errorContainer else Color.Transparent,
                    contentColor = if (selected) scheme.onErrorContainer else scheme.error,
                    shape = CircleShape,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = if (selected) Modifier.padding(start = 6.dp, end = 8.dp, top = 2.dp, bottom = 2.dp) else Modifier) {
                        Icon(painterResource(R.drawable.ic_warning), contentDescription = null, modifier = Modifier.size(14.dp))
                        Text(notice, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        val minutes = clockMinutesUntil(now, departure.time.best)
        val live = departure.time.isRealtime && !departure.cancelled
        val countdown = if (live && minutes < 60) {
            if (minutes <= 0) stringResource(R.string.nearby_now) else stringResource(R.string.duration_min, minutes.toInt())
        } else null
        val liveLabel = stringResource(R.string.live)
        val scheduledLabel = stringResource(R.string.scheduled)
        val wasLabel = stringResource(R.string.scheduled_time_was, scheduled)
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp),
            modifier = Modifier.clearAndSetSemantics {
                contentDescription = listOfNotNull(best, if (live) liveLabel else scheduledLabel, wasLabel.takeIf { best != scheduled }, countdown).joinToString(", ")
            }) {
            // The planned time is above the new time: two 12-hour times do not fit side by side.
            if (best != scheduled && !departure.cancelled) {
                Text(scheduled, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Light, color = secondary,
                    textDecoration = TextDecoration.LineThrough)
            }
            Text(best, style = MaterialTheme.typography.titleMedium,
                fontWeight = if (departure.cancelled) FontWeight.Normal else FontWeight.ExtraBold,
                color = when {
                    departure.cancelled -> secondary
                    late && !selected -> scheme.error
                    else -> Color.Unspecified
                },
                textDecoration = if (departure.cancelled) TextDecoration.LineThrough else null)
            if (live) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    val tint = if (selected) scheme.onSecondary else scheme.tertiary
                    Icon(painterResource(R.drawable.ic_sensors), contentDescription = null, tint = tint, modifier = Modifier.size(14.dp))
                    Text(countdown ?: liveLabel, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = tint)
                }
            }
        }
    }
}

/** The placeholder of the [TrainRow] list, with its connected shapes. */
@Composable
private fun TrainRowsSkeleton(outer: CornerSize, inner: CornerSize) {
    val type = MaterialTheme.typography
    Skeleton(spacing = 2.dp, label = stringResource(R.string.itinerary_loading_departures)) {
        repeat(SKELETON_TRAINS) { index ->
            val top = if (index == 0) outer else inner
            val bottom = if (index == SKELETON_TRAINS - 1) outer else inner
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                shape = MaterialTheme.shapes.large.copy(topStart = top, topEnd = top, bottomEnd = bottom, bottomStart = bottom),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.heightIn(min = 56.dp).padding(horizontal = 12.dp, vertical = 10.dp)) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        // Headsigns have different lengths; equal bars would read as a table.
                        SkeletonText(type.bodyLarge, Modifier.fillMaxWidth(if (index % 2 == 0) 0.65f else 0.45f))
                        SkeletonText(type.bodySmall, Modifier.fillMaxWidth(0.4f))
                    }
                    SkeletonText(type.titleMedium, Modifier.width(48.dp))
                }
            }
        }
    }
}

private const val SKELETON_TRAINS = 3
