package app.itivio.ui.itinerary

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.TextButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalIconButton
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
import androidx.compose.ui.layout.IntrinsicMeasurable
import androidx.compose.ui.layout.IntrinsicMeasureScope
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.layout.MultiContentMeasurePolicy
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import kotlin.math.roundToInt
import app.itivio.R
import app.itivio.domain.Alert
import app.itivio.domain.BoardingHint
import app.itivio.domain.BoardingVisit
import app.itivio.domain.boardingVisit
import app.itivio.domain.Departure
import app.itivio.domain.Journey
import app.itivio.domain.Leg
import app.itivio.domain.Stop
import app.itivio.domain.TransitMode
import app.itivio.ui.common.IconTile
import app.itivio.ui.common.JourneyStatusTag
import app.itivio.ui.common.LegChain
import app.itivio.ui.common.LineBadge
import app.itivio.ui.common.MapPanel
import app.itivio.ui.common.PaneCorner
import app.itivio.ui.common.Skeleton
import app.itivio.ui.common.SkeletonText
import app.itivio.ui.common.Tag
import app.itivio.ui.common.TimeText
import app.itivio.ui.common.amountText
import app.itivio.ui.common.clockMinutesUntil
import app.itivio.ui.common.formatDelay
import app.itivio.ui.common.formatDistance
import app.itivio.ui.common.formatDuration
import app.itivio.ui.common.formatTime
import app.itivio.ui.common.icon
import app.itivio.ui.common.label
import app.itivio.ui.common.lineColors
import app.itivio.ui.common.markedStringResource
import java.time.Duration
import java.time.Instant
import androidx.compose.runtime.remember
import java.time.ZoneId
import androidx.compose.foundation.layout.Spacer
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenu
import app.itivio.domain.ReminderScheduler
import app.itivio.domain.Reminder

val ItineraryPeekHeight = 320.dp
private val RailWidth = 32.dp
private val RailStroke: Dp = 6.dp
private val ListMargin = 16.dp

/**
 * The steps of [journey]. [now] drives the tracker: the status tag and the outline around the
 * step in progress. [lineTimes] gives the next departures of each transit leg's line, by leg index.
 * [boarding] gives where to board each transit leg's train, by leg index, or null while it loads.
 * The boarding hints and the first line times of all legs appear together; until then, each
 * leg shows a skeleton of its departures.
 * [onWalk] opens the walking view of a walk.
 */
@Composable
fun ItineraryScreen(
    wide: Boolean,
    journey: Journey,
    now: Instant,
    lineTimes: Map<Int, List<Departure>>,
    onBack: () -> Unit,
    onWalk: (legIndex: Int) -> Unit,
    selection: TrainSelectionState = TrainSelectionState(),
    onSelectDeparture: (Int, Departure) -> Unit = { _, _ -> },
    onResetTrain: (Int) -> Unit = {},
    boarding: Map<Int, BoardingHint>? = emptyMap(),
    reminder: Reminder? = null,
    /** Sets the reminder with a lead time in minutes, or removes it with null. Null hides the button. */
    onRemind: ((Int?) -> Unit)? = null,
    /** False when Android will deliver the reminder late, because the app may not set exact alarms. */
    exactAlarmsAllowed: Boolean = true,
    /** Opens the Android screen where the rider allows exact alarms. */
    onAllowExactAlarms: (() -> Unit)? = null,
    /** Why Android shows no reminder, when the notification permission is off. */
    reminderNotice: String? = null,
) {
    val currentLeg = journey.currentLegIndex(now)
    val pending = boarding == null || journey.legs.withIndex().any { (index, leg) ->
        leg is Leg.Transit && leg.from.stopId != null && index !in lineTimes
    }
    MapPanel(
        wide = wide,
        peekHeight = ItineraryPeekHeight,
        header = {
            FilledTonalIconButton(onClick = onBack) {
                Icon(painterResource(R.drawable.ic_arrow_back), contentDescription = stringResource(R.string.back))
            }
        },
    ) {
        LazyColumn(
            // The pane adds 8 dp above its content; 8 more gives the summary the same margin on each side.
            contentPadding = PaddingValues(start = ListMargin, end = ListMargin, top = if (wide) 8.dp else 0.dp, bottom = ListMargin),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item(key = "summary") {
                Summary(journey, now, wide, reminder, onRemind.takeIf { journey.departure.best > now }, exactAlarmsAllowed, onAllowExactAlarms, reminderNotice)
            }
            if (journey.missedConnectionIndex != null) {
                item(key = "missed_connection") {
                    Surface(color = MaterialTheme.colorScheme.errorContainer, shape = MaterialTheme.shapes.large) {
                        Text(stringResource(R.string.itinerary_missed_connection), style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(16.dp).semantics { liveRegion = LiveRegionMode.Polite })
                    }
                }
            }
            itemsIndexed(journey.legs, key = { index, _ -> index }) { index, leg ->
                Step(current = index == currentLeg, card = leg is Leg.Transit) {
                    when (leg) {
                        is Leg.Transit -> TransitLegItem(
                            leg, lineTimes[index].orEmpty(), now, boarding?.get(index),
                            pending = pending,
                            loading = selection.loadingLeg == index,
                            departuresLoading = pending && leg.from.stopId != null,
                            canSelect = selection.loadingLeg == null,
                            changed = index in selection.changedLegs,
                            platformChanged = index in selection.platformChangedLegs,
                            failed = selection.failedLeg == index,
                            onSelect = { onSelectDeparture(index, it) },
                            onRetry = { selection.failedDeparture?.let { onSelectDeparture(index, it) } },
                            onReset = { onResetTrain(index) },
                        )
                        is Leg.Street -> StreetLegItem(leg, onWalk = { onWalk(index) }.takeIf { leg.hasWalkingView })
                    }
                }
            }
            item(key = "arrive") {
                val last = journey.legs.last()
                Step(current = false, card = false) { Arrival(last) }
            }
        }
    }
}

/**
 * One step of the journey. A transit step is a card. The step in progress has an outline, like
 * the active card of a trip tracker. Its semantics state the same, so the outline is not the only
 * signal.
 */
@Composable
private fun Step(current: Boolean, card: Boolean, content: @Composable () -> Unit) {
    val label = stringResource(R.string.itinerary_current_step)
    Surface(
        color = if (card) MaterialTheme.colorScheme.surfaceContainerHigh else Color.Transparent,
        shape = MaterialTheme.shapes.largeIncreased,
        border = if (current) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
        modifier = Modifier.fillMaxWidth().then(if (current) Modifier.semantics { stateDescription = label } else Modifier),
        content = content,
    )
}

/**
 * The hero card: the tracker status, the duration, the times, and the legs of the journey. In the
 * [wide] pane it sits in the corner, so its radius is the pane corner minus the margin.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Summary(
    journey: Journey,
    now: Instant,
    wide: Boolean,
    reminder: Reminder?,
    onRemind: ((Int?) -> Unit)?,
    exactAlarmsAllowed: Boolean,
    onAllowExactAlarms: (() -> Unit)?,
    reminderNotice: String?,
) {
    val scheme = MaterialTheme.colorScheme
    val departure = formatTime(journey.departure.best, journey.legs.first().from.zone)
    val arrival = formatTime(journey.arrival.best, journey.legs.last().to.zone)
    Surface(
        color = scheme.primaryContainer,
        contentColor = scheme.onPrimaryContainer,
        shape = if (wide) RoundedCornerShape(PaneCorner - ListMargin) else MaterialTheme.shapes.extraLarge,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                JourneyStatusTag(journey, now)
                Tag(
                    R.drawable.ic_sync_alt,
                    if (journey.transfers == 0) stringResource(R.string.no_transfers)
                    else pluralStringResource(R.plurals.transfers, journey.transfers, journey.transfers),
                )
                if (journey.walkingMeters > 0) {
                    val distance = formatDistance(journey.walkingMeters)
                    val description = stringResource(R.string.walk_distance, distance)
                    Tag(R.drawable.ic_directions_walk, distance, Modifier.clearAndSetSemantics { contentDescription = description })
                }
            }
            // The times move below the duration when both do not fit, so "26 min" never breaks.
            FlowRow(
                horizontalArrangement = Arrangement.SpaceBetween,
                itemVerticalAlignment = Alignment.Bottom,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    amountText(formatDuration(journey.duration), unitScale = 0.5f),
                    style = MaterialTheme.typography.displayMedium,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.padding(end = 12.dp).semantics { heading() },
                )
                val range = stringResource(R.string.time_range, departure, arrival)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.padding(bottom = 8.dp).clearAndSetSemantics { contentDescription = range },
                ) {
                    Text(departure, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Icon(painterResource(R.drawable.ic_arrow_forward), contentDescription = null, modifier = Modifier.size(16.dp))
                    Text(arrival, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
            }
            LegChain(journey)
            onRemind?.let {
                ReminderButton(reminder, journey.legs.first().from.zone, exactAlarmsAllowed, onAllowExactAlarms, it)
                reminderNotice?.let { notice ->
                    Text(notice, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}

/**
 * Sets a reminder to leave: a menu of lead times. The button shows the time of the reminder once
 * it is set. The reminder follows the live times while the itinerary is on screen. When Android
 * allows no exact alarms, the menu offers the screen where the rider can allow them.
 */
@Composable
private fun ReminderButton(
    reminder: Reminder?,
    zone: ZoneId?,
    exactAlarmsAllowed: Boolean,
    onAllowExactAlarms: (() -> Unit)?,
    onRemind: (Int?) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    Box {
        FilledTonalButton(onClick = { open = true }, contentPadding = ButtonDefaults.ButtonWithIconContentPadding) {
            Icon(painterResource(R.drawable.ic_notifications), contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
            Spacer(Modifier.width(ButtonDefaults.IconSpacing))
            Text(
                if (reminder != null) stringResource(R.string.reminder_set, formatTime(reminder.at, zone))
                else stringResource(R.string.reminder_remind_me),
            )
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            ReminderScheduler.LEAD_MINUTES.forEach { lead ->
                DropdownMenuItem(
                    text = {
                        Text(if (lead == 0) stringResource(R.string.reminder_lead_now) else pluralStringResource(R.plurals.reminder_lead, lead, lead))
                    },
                    onClick = {
                        open = false
                        onRemind(lead)
                    },
                    trailingIcon = if (reminder?.leadMinutes == lead) {
                        { Icon(painterResource(R.drawable.ic_check), contentDescription = null) }
                    } else null,
                )
            }
            if (reminder != null) {
                DropdownMenuItem(text = { Text(stringResource(R.string.reminder_none)) }, onClick = {
                    open = false
                    onRemind(null)
                })
            }
            // Android 14 and later deny exact alarms by default, so the reminder can come late.
            if (!exactAlarmsAllowed && onAllowExactAlarms != null) {
                DropdownMenuItem(text = { Text(stringResource(R.string.reminder_allow_exact)) }, onClick = {
                    open = false
                    onAllowExactAlarms()
                })
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TransitLegItem(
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

/**
 * The service alerts of a leg in one banner. It shows the first alert and the number of the
 * others; a tap shows them all.
 */
@Composable
internal fun AlertBanner(alerts: List<Alert>) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val more = alerts.size - 1
    Surface(
        color = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .clickable(
                    enabled = more > 0,
                    onClickLabel = stringResource(if (expanded) R.string.itinerary_hide_alerts else R.string.itinerary_show_alerts),
                ) { expanded = !expanded }
                .padding(start = 12.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
        ) {
            Icon(painterResource(R.drawable.ic_warning), contentDescription = null, modifier = Modifier.size(20.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                (if (expanded) alerts else alerts.take(1)).forEach { alert ->
                    Text(
                        alert.header,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = if (expanded || more == 0) Int.MAX_VALUE else 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (more > 0) {
                val description = pluralStringResource(R.plurals.results_more_alerts, more, more)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.clearAndSetSemantics { contentDescription = description },
                ) {
                    Text(
                        stringResource(R.string.itinerary_more_alerts, more),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Icon(
                        painterResource(R.drawable.ic_expand_more),
                        contentDescription = null,
                        modifier = Modifier.size(20.dp).rotate(if (expanded) 180f else 0f),
                    )
                }
            }
        }
    }
}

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

/** A walk with a route on the map can open the walking view. */
private val Leg.Street.hasWalkingView: Boolean get() = mode == TransitMode.WALK && geometry.size >= 2

@Composable
private fun StreetLegItem(leg: Leg.Street, onWalk: (() -> Unit)?) {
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
private fun Arrival(last: Leg) {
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
 * The stop name with its time at the end of the same line. When both do not fit, the time moves
 * below the name, so a long name keeps the full width and does not break early. Internal for the
 * wrap test.
 */
@Composable
internal fun NameAndTime(name: @Composable () -> Unit, time: @Composable () -> Unit) {
    Layout(contents = listOf(name, time), measurePolicy = NameAndTimeMeasurePolicy)
}

/**
 * The stack measurement of [NameAndTime]: both on one line, or the time under the name. The
 * intrinsic heights report the stacked sum, because [StopRow] sizes its rail with
 * `IntrinsicSize.Min`; the default max-of-children policy would stop the rail above the time.
 */
private object NameAndTimeMeasurePolicy : MultiContentMeasurePolicy {
    private val Name = 0
    private val Time = 1

    override fun MeasureScope.measure(measurables: List<List<Measurable>>, constraints: Constraints): MeasureResult {
        val gap = 12.dp.roundToPx()
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val timePlaceable = measurables[Time].first().measure(loose)
        val nameMeasurable = measurables[Name].first()
        val besideWidth = constraints.maxWidth - gap - timePlaceable.width
        val oneLine = nameMeasurable.maxIntrinsicWidth(constraints.maxHeight) <= besideWidth
        val namePlaceable = nameMeasurable.measure(loose.copy(maxWidth = if (oneLine) besideWidth else constraints.maxWidth))
        return if (oneLine) {
            val width = constraints.maxWidth
            val height = maxOf(namePlaceable.height, timePlaceable.height)
            layout(width, height) {
                namePlaceable.placeRelative(0, (height - namePlaceable.height) / 2)
                timePlaceable.placeRelative(width - timePlaceable.width, (height - timePlaceable.height) / 2)
            }
        } else {
            val nameHeight = namePlaceable.height
            layout(constraints.maxWidth, nameHeight + timePlaceable.height) {
                namePlaceable.placeRelative(0, 0)
                timePlaceable.placeRelative(0, nameHeight)
            }
        }
    }

    override fun IntrinsicMeasureScope.minIntrinsicWidth(measurables: List<List<IntrinsicMeasurable>>, height: Int): Int =
        maxOf(measurables[Name].first().minIntrinsicWidth(height), measurables[Time].first().minIntrinsicWidth(height))

    override fun IntrinsicMeasureScope.maxIntrinsicWidth(measurables: List<List<IntrinsicMeasurable>>, height: Int): Int =
        measurables[Name].first().maxIntrinsicWidth(height) + 12.dp.roundToPx() + measurables[Time].first().maxIntrinsicWidth(height)

    /** The height at [width]: both beside, or the name over the time. */
    private fun IntrinsicMeasureScope.heightAt(measurables: List<List<IntrinsicMeasurable>>, width: Int): Int {
        val time = measurables[Time].first()
        val timeWidth = time.maxIntrinsicWidth(Constraints.Infinity)
        val besideWidth = width - 12.dp.roundToPx() - timeWidth
        val oneLine = measurables[Name].first().maxIntrinsicWidth(Constraints.Infinity) <= besideWidth
        return if (oneLine) {
            maxOf(measurables[Name].first().maxIntrinsicHeight(besideWidth), time.maxIntrinsicHeight(timeWidth))
        } else {
            measurables[Name].first().maxIntrinsicHeight(width) + time.maxIntrinsicHeight(timeWidth)
        }
    }

    override fun IntrinsicMeasureScope.minIntrinsicHeight(measurables: List<List<IntrinsicMeasurable>>, width: Int): Int =
        heightAt(measurables, width)

    override fun IntrinsicMeasureScope.maxIntrinsicHeight(measurables: List<List<IntrinsicMeasurable>>, width: Int): Int =
        heightAt(measurables, width)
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
