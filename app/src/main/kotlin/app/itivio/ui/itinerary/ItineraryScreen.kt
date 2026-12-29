package app.itivio.ui.itinerary

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.itivio.R
import app.itivio.domain.BoardingHint
import app.itivio.domain.Departure
import app.itivio.domain.Journey
import app.itivio.domain.Leg
import app.itivio.domain.Reminder
import app.itivio.domain.ReminderScheduler
import app.itivio.domain.TransitMode
import app.itivio.ui.common.JourneyStatusTag
import app.itivio.ui.common.LegChain
import app.itivio.ui.common.MapButton
import app.itivio.ui.common.MapPanel
import app.itivio.ui.common.PaneCorner
import app.itivio.ui.common.Tag
import app.itivio.ui.common.amountText
import app.itivio.ui.common.formatDistance
import app.itivio.ui.common.formatDuration
import app.itivio.ui.common.formatTime
import java.time.Instant
import java.time.ZoneId

val ItineraryPeekHeight = 320.dp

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
    val finished = currentLeg ?: 0
    val folded = finished >= 2
    var historyOpen by rememberSaveable { mutableStateOf(false) }
    val opened = rememberSaveable(saver = listSaver(save = { it.toList() }, restore = { it.toMutableStateList() })) { mutableStateListOf<String>() }
    val shown = journey.legs.withIndex().filter { !folded || historyOpen || it.index >= finished }
    val listState = rememberLazyListState()
    var followed by remember { mutableStateOf(currentLeg) }
    LaunchedEffect(currentLeg) {
        if (followed == currentLeg) return@LaunchedEffect
        followed = currentLeg
        historyOpen = false
        if (currentLeg == null || listState.isScrollInProgress) return@LaunchedEffect
        val layout = listState.layoutInfo
        val visible = layout.visibleItemsInfo.any {
            it.key == currentLeg && it.offset >= layout.viewportStartOffset && it.offset + it.size <= layout.viewportEndOffset
        }
        val above = 1 + (if (journey.missedConnectionIndex != null) 1 else 0) + (if (folded) 1 else currentLeg)
        if (!visible) listState.animateScrollToItem(above)
    }
    MapPanel(
        wide = wide,
        peekHeight = ItineraryPeekHeight,
        header = {
            MapButton(onClick = onBack) {
                Icon(painterResource(R.drawable.ic_arrow_back), contentDescription = stringResource(R.string.back))
            }
        },
    ) {
        LazyColumn(
            state = listState,
            // The pane adds 8 dp above its content; 8 more gives the summary the same margin on each side.
            contentPadding = PaddingValues(start = ListMargin, end = ListMargin, top = if (wide) 8.dp else 0.dp, bottom = ListMargin),
            verticalArrangement = Arrangement.spacedBy(StepGap),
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
            if (folded) {
                item(key = "history") {
                    val last = journey.legs[finished - 1]
                    FinishedSteps(
                        finished, last.end, last.to.zone, open = historyOpen, onToggle = { historyOpen = !historyOpen },
                        modifier = Modifier.animateItem(),
                    )
                }
            }
            items(shown, key = { it.index }) { (index, leg) ->
                val troubled = index == journey.missedConnectionIndex || (leg is Leg.Transit && leg.cancelled)
                val state = stepState(index, currentLeg).let { if (troubled && (it == StepState.NEXT || it == StepState.LATER)) StepState.PLANNED else it }
                val id = if (state == StepState.DONE) "done-$index" else "ahead-$index"
                StepCard(
                    state = state,
                    leg = leg,
                    previous = journey.legs.getOrNull(index - 1),
                    transfer = journey.legs.take(index).any { it is Leg.Transit },
                    open = id in opened,
                    onToggle = { if (!opened.remove(id)) opened.add(id) },
                    modifier = Modifier.animateItem(),
                ) {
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
                Arrival(journey.legs.last())
            }
        }
    }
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

/** A walk with a route on the map can open the walking view. */
private val Leg.Street.hasWalkingView: Boolean get() = mode == TransitMode.WALK && geometry.size >= 2
