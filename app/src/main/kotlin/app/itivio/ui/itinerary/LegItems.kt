package app.itivio.ui.itinerary

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.itivio.R
import app.itivio.domain.BoardingHint
import app.itivio.domain.Departure
import app.itivio.domain.Leg
import app.itivio.domain.Stop
import app.itivio.domain.boardingVisit
import app.itivio.ui.common.AlertBanner
import app.itivio.ui.common.IconTile
import app.itivio.ui.common.LineBadge
import app.itivio.ui.common.Tag
import app.itivio.ui.common.TimeText
import app.itivio.ui.common.clockMinutesUntil
import app.itivio.ui.common.formatDistance
import app.itivio.ui.common.formatDuration
import app.itivio.ui.common.icon
import app.itivio.ui.common.label
import app.itivio.ui.common.lineColors
import app.itivio.ui.common.markedStringResource
import java.time.Instant
import kotlin.math.roundToInt

private val RailWidth = 32.dp
private val RailStroke: Dp = 6.dp

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TransitLegItem(
    leg: Leg.Transit, departures: List<Departure>, now: Instant, boarding: BoardingHint?, pending: Boolean,
    loading: Boolean, departuresLoading: Boolean, canSelect: Boolean, changed: Boolean, platformChanged: Boolean, failed: Boolean,
    onSelect: (Departure) -> Unit, onReset: () -> Unit, onRetry: () -> Unit,
) {
    val (lineColor, _) = lineColors(leg.line)
    var expanded by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.padding(start = 8.dp, end = 16.dp, top = 8.dp, bottom = 8.dp)) {
        StopRow(
            stop = leg.from,
            time = { TimeText(leg.start, leg.from.zone, emphasized = true) },
            rail = { RailDot(lineColor, top = false, bottom = true) },
            caption = leg.from.track?.let { stringResource(R.string.itinerary_track, it) },
        )
        Row(Modifier.height(IntrinsicSize.Min)) {
            Rail(lineColor)
            Column(Modifier.padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    LineBadge(leg.line, leg.mode)
                    Column(Modifier.weight(1f)) {
                        leg.headsign?.let {
                            Text(
                                markedStringResource(R.string.itinerary_towards, it),
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Light,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
                if (leg.cancelled) {
                    Text(
                        stringResource(R.string.cancelled),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                    )
                }
                AnimatedVisibility(!pending && boarding?.part != null, enter = reveal(), exit = conceal()) {
                    boarding?.let { hint -> hint.part?.let { BoardingRow(hint, it) } }
                }
                if (leg.alerts.isNotEmpty()) AlertBanner(leg.alerts)
                if (platformChanged) {
                    Text(stringResource(R.string.itinerary_platform_changed), style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                }
                // Line times refresh once a minute; drop the ones that left since.
                val upcoming = departures.filter { clockMinutesUntil(now, it.time.best) >= 0 }
                AnimatedVisibility(
                    upcoming.isNotEmpty() || loading || departuresLoading || failed || changed,
                    enter = reveal(), exit = conceal(),
                ) {
                    TrainDepartures(upcoming, leg.boardingVisit, now, loading, canSelect, changed, failed, onSelect, onReset,
                        departuresLoading = departuresLoading, onRetry = onRetry)
                }
                val stops = leg.intermediateStops
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    Tag(R.drawable.ic_schedule, formatDuration(leg.duration), color = MaterialTheme.colorScheme.surfaceContainerHighest)
                    if (stops.isNotEmpty()) {
                        StopsToggle(count = stops.size + 1, expanded = expanded, onClick = { expanded = !expanded })
                    }
                }
                AnimatedVisibility(expanded) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        stops.forEach { stop ->
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                (stop.departure ?: stop.arrival)?.let { TimeText(it, stop.zone) }
                                Text(stop.name, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
        StopRow(
            stop = leg.to,
            time = { TimeText(leg.end, leg.to.zone) },
            rail = { RailDot(lineColor, top = true, bottom = false) },
            caption = leg.to.track?.let { stringResource(R.string.itinerary_track, it) },
            emphasized = false,
        )
        AnimatedVisibility(!pending && boarding?.exit != null, enter = reveal(), exit = conceal()) {
            boarding?.exit?.let { ExitRow(it, Modifier.padding(start = RailWidth, top = 8.dp)) }
        }
    }
}

/** Extras of a leg fade in as their space opens, with the springs of the theme. */
@Composable
private fun reveal(): EnterTransition {
    val motion = MaterialTheme.motionScheme
    return fadeIn(motion.defaultEffectsSpec()) + expandVertically(motion.defaultSpatialSpec())
}

@Composable
private fun conceal(): ExitTransition {
    val motion = MaterialTheme.motionScheme
    return fadeOut(motion.fastEffectsSpec()) + shrinkVertically(motion.fastSpatialSpec())
}

/** The number of stops of a leg. A tap shows or hides the stops between boarding and alighting. */
@Composable
private fun StopsToggle(count: Int, expanded: Boolean, onClick: () -> Unit) {
    Surface(onClick = onClick, color = MaterialTheme.colorScheme.surfaceContainerHighest, shape = CircleShape) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            modifier = Modifier.heightIn(min = 28.dp).padding(start = 10.dp, end = 6.dp),
        ) {
            Text(
                pluralStringResource(R.plurals.itinerary_stops, count, count),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Icon(
                painterResource(R.drawable.ic_expand_more),
                contentDescription = stringResource(if (expanded) R.string.itinerary_hide_stops else R.string.itinerary_show_stops),
                modifier = Modifier.size(18.dp).rotate(if (expanded) 180f else 0f),
            )
        }
    }
}

@Composable
internal fun StreetLegItem(leg: Leg.Street, onWalk: (() -> Unit)?) {
    val label = stringResource(leg.mode.label())
    val duration = formatDuration(leg.duration)
    val distance = if (leg.distanceMeters > 0) formatDistance(leg.distanceMeters) else null
    // The icon names the mode on screen; a screen reader gets the word.
    val description = if (distance != null) {
        stringResource(R.string.street_leg, label, distance, duration)
    } else {
        stringResource(R.string.street_leg_no_distance, label, duration)
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        IconTile(leg.mode.icon())
        Text(
            buildAnnotatedString {
                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(distance ?: duration) }
                if (distance != null) append(" · ").also { append(duration) }
            },
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Light,
            modifier = Modifier.weight(1f).clearAndSetSemantics { contentDescription = description },
        )
        if (onWalk != null) {
            val open = stringResource(R.string.walk_open)
            Button(
                onClick = onWalk,
                contentPadding = ButtonDefaults.ButtonWithIconContentPadding,
                modifier = Modifier.semantics { contentDescription = open },
            ) {
                Icon(painterResource(R.drawable.ic_navigation), contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
                Text(stringResource(R.string.walk_open_short), modifier = Modifier.padding(start = ButtonDefaults.IconSpacing).clearAndSetSemantics {})
            }
        }
    }
}

/** The last stop of the journey, with the arrival time. */
@Composable
internal fun Arrival(last: Leg) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        IconTile(R.drawable.ic_flag, color = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary)
        Column(Modifier.weight(1f)) {
            Text(
                last.to.name.ifBlank { stringResource(R.string.search_my_location) },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            Text(
                stringResource(R.string.itinerary_arrive),
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Light,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        TimeText(last.end, last.to.zone, emphasized = true)
    }
}

@Composable
private fun StopRow(
    stop: Stop,
    time: @Composable () -> Unit,
    rail: @Composable () -> Unit,
    caption: String?,
    emphasized: Boolean = true,
) {
    Row(Modifier.height(IntrinsicSize.Min).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(RailWidth).fillMaxHeight(), contentAlignment = Alignment.Center) { rail() }
        Column(Modifier.weight(1f).padding(vertical = 6.dp)) {
            NameAndTime(
                name = {
                    Text(
                        // "My location" has no name.
                        stop.name.ifBlank { stringResource(R.string.search_my_location) },
                        style = if (emphasized) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyLarge,
                        fontWeight = if (emphasized) FontWeight.Bold else FontWeight.Medium,
                    )
                },
                time = time,
            )
            caption?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Light,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/**
 * The rail between two stops. It and [RailDot] draw at the same pixel position: each part
 * centers on its own box of [RailWidth], so they must use the same rounding to line up.
 */
@Composable
private fun Rail(color: Color) {
    Canvas(Modifier.width(RailWidth).fillMaxHeight()) { drawRail(color, 0f, size.height) }
}

/** A stop marker on the rail, with rail segments above and/or below it. */
@Composable
private fun RailDot(color: Color, top: Boolean, bottom: Boolean) {
    val hole = MaterialTheme.colorScheme.surfaceContainerHigh
    Canvas(Modifier.fillMaxSize()) {
        val center = size.height / 2
        if (top) drawRail(color, 0f, center)
        if (bottom) drawRail(color, center, size.height)
        val dot = Offset(railX(), center)
        drawCircle(color, radius = 9.dp.toPx(), center = dot)
        drawCircle(hole, radius = 4.dp.toPx(), center = dot)
    }
}

/** The center of the rail, on a whole pixel, so the segments of each box meet without a step. */
private fun DrawScope.railX(): Float = (size.width / 2).roundToInt().toFloat()

private fun DrawScope.drawRail(color: Color, from: Float, to: Float) {
    val stroke = RailStroke.toPx().roundToInt().toFloat()
    val left = railX() - (stroke / 2).roundToInt()
    drawRect(color, topLeft = Offset(left, from), size = Size(stroke, to - from))
}
