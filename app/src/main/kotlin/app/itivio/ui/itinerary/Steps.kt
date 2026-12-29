package app.itivio.ui.itinerary

import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import app.itivio.R
import app.itivio.domain.Leg
import app.itivio.domain.StopTime
import app.itivio.ui.common.Elevation
import app.itivio.ui.common.LineBadge
import app.itivio.ui.common.TimeText
import app.itivio.ui.common.formatDistance
import app.itivio.ui.common.formatDuration
import app.itivio.ui.common.icon
import app.itivio.ui.common.label
import app.itivio.ui.common.markedStringResource
import app.itivio.ui.common.tucked
import java.time.Duration
import java.time.ZoneId

internal enum class StepState { PLANNED, DONE, CURRENT, NEXT, LATER }

internal fun stepState(index: Int, current: Int?): StepState = when {
    current == null -> StepState.PLANNED
    index < current -> StepState.DONE
    index == current -> StepState.CURRENT
    index == current + 1 -> StepState.NEXT
    else -> StepState.LATER
}

internal val StepGap = 8.dp
private val StripInset = 12.dp
private val StripTuck = 20.dp

@Composable
internal fun StepCard(
    state: StepState,
    leg: Leg,
    previous: Leg?,
    transfer: Boolean,
    open: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val current = state == StepState.CURRENT
    val full = open || current || state == StepState.PLANNED
    val strip = !full && state != StepState.DONE
    val next = strip && state == StepState.NEXT
    val color by animateColorAsState(
        when {
            full -> scheme.surfaceBright
            next -> scheme.secondaryContainer
            strip -> scheme.surfaceContainerHigh
            else -> scheme.surfaceContainer
        },
        motion.defaultEffectsSpec(),
        label = "step color",
    )
    val elevation by animateDpAsState(if (current) Elevation.Raised else 0.dp, motion.defaultEffectsSpec(), label = "step elevation")
    val inset by animateDpAsState(if (strip) StripInset else 0.dp, motion.defaultSpatialSpec(), label = "step inset")
    val tuck by animateDpAsState(if (next) StripTuck else 0.dp, motion.defaultSpatialSpec(), label = "step tuck")
    val label = stringResource(R.string.itinerary_current_step)
    Surface(
        color = color,
        contentColor = if (next) scheme.onSecondaryContainer else scheme.onSurface,
        shape = MaterialTheme.shapes.largeIncreased,
        border = if (current) BorderStroke(2.dp, scheme.primary) else null,
        shadowElevation = elevation,
        modifier = modifier
            .zIndex(if (current) 1f else 0f)
            .fillMaxWidth()
            .tucked(if (tuck > 0.dp) tuck + StepGap else 0.dp)
            .padding(horizontal = inset.coerceAtLeast(0.dp))
            .then(if (current) Modifier.semantics { stateDescription = label } else Modifier),
    ) {
        Column(Modifier.animateContentSize(motion.defaultSpatialSpec()).padding(top = tuck.coerceAtLeast(0.dp))) {
            when (state) {
                StepState.DONE -> FinishedRow(leg, open, onToggle)
                StepState.NEXT, StepState.LATER ->
                    AheadRow(leg, previous, transfer, open, accent = if (next) scheme.onSecondaryContainer else Color.Unspecified, onToggle)
                StepState.PLANNED, StepState.CURRENT -> Unit
            }
            if (full) content()
        }
    }
}

@Composable
internal fun FinishedSteps(count: Int, time: StopTime, zone: ZoneId?, open: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    StepRow(
        icon = R.drawable.ic_check,
        text = AnnotatedString(pluralStringResource(R.plurals.itinerary_finished_steps, count, count)),
        time = time, zone = zone, open = open, onToggle = onToggle,
        modifier = modifier.clip(MaterialTheme.shapes.largeIncreased),
    )
}

@Composable
private fun FinishedRow(leg: Leg, open: Boolean, onToggle: () -> Unit) {
    val mode = stringResource(leg.mode.label())
    val name = if (leg is Leg.Transit) stringResource(R.string.line_description, mode, leg.line.name).trim() else mode
    val place = leg.to.name.ifBlank { stringResource(R.string.search_my_location) }
    StepRow(
        icon = leg.mode.icon(),
        text = AnnotatedString(stringResource(R.string.itinerary_step_to, name, place)),
        time = leg.end, zone = leg.to.zone, open = open, onToggle = onToggle,
    )
}

@Composable
private fun AheadRow(leg: Leg, previous: Leg?, transfer: Boolean, open: Boolean, accent: Color, onToggle: () -> Unit) {
    val alerts = (leg as? Leg.Transit)?.alerts.orEmpty()
    val text = when (leg) {
        is Leg.Transit -> leg.headsign?.let { markedStringResource(R.string.itinerary_towards, it) } ?: AnnotatedString(leg.to.name)
        is Leg.Street -> buildAnnotatedString {
            val duration = formatDuration(leg.duration)
            val distance = if (leg.distanceMeters > 0) formatDistance(leg.distanceMeters) else null
            withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(distance ?: duration) }
            if (distance != null) append(" · $duration")
        }
    }
    StepRow(
        icon = leg.mode.icon().takeIf { leg is Leg.Street },
        leg = leg as? Leg.Transit,
        title = aheadTitle(leg, previous, transfer),
        text = text,
        alerts = alerts.size,
        accent = accent,
        time = leg.start, zone = leg.from.zone, open = open, onToggle = onToggle,
    )
}

@Composable
private fun aheadTitle(leg: Leg, previous: Leg?, transfer: Boolean): String? {
    if (leg !is Leg.Transit) {
        return (previous as? Leg.Transit)?.let { stringResource(R.string.itinerary_get_off_at, it.to.name) }
    }
    val place = stringResource(if (transfer) R.string.itinerary_change_at else R.string.itinerary_board_at, leg.from.name)
    val wait = previous?.let { Duration.between(it.end.best, leg.start.best) }?.takeIf { it.toMinutes() >= 1 }
    return listOfNotNull(place, wait?.let { formatDuration(it).replace(' ', '\u00A0') }).joinToString(" · ")
}

@Composable
private fun StepRow(
    @DrawableRes icon: Int?,
    text: AnnotatedString,
    time: StopTime,
    zone: ZoneId?,
    open: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    title: String? = null,
    leg: Leg.Transit? = null,
    alerts: Int = 0,
    accent: Color = Color.Unspecified,
) {
    val turn by animateFloatAsState(if (open) 180f else 0f, MaterialTheme.motionScheme.fastSpatialSpec(), label = "step chevron")
    val chevron: @Composable () -> Unit = {
        Icon(painterResource(R.drawable.ic_expand_more), contentDescription = null, modifier = Modifier.graphicsLayer { rotationZ = turn })
    }
    Column(
        verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
        modifier = modifier
            .fillMaxWidth()
            .clickable(
                onClickLabel = stringResource(if (open) R.string.itinerary_hide_step else R.string.itinerary_show_step),
                role = Role.Button,
                onClick = onToggle,
            )
            .heightIn(min = 48.dp)
            .padding(start = 16.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
    ) {
        if (title != null) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                if (alerts > 0) {
                    val description = pluralStringResource(R.plurals.disruption_count, alerts, alerts)
                    Icon(
                        painterResource(R.drawable.ic_warning),
                        contentDescription = description,
                        tint = accent.takeOrElse { MaterialTheme.colorScheme.error },
                        modifier = Modifier.size(20.dp),
                    )
                }
                chevron()
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            icon?.let { Icon(painterResource(it), contentDescription = null, modifier = Modifier.size(20.dp)) }
            leg?.let { LineBadge(it.line, it.mode) }
            Box(Modifier.weight(1f)) {
                NameAndTime(
                    name = {
                        Text(text, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Light, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    },
                    time = { TimeText(time, zone, emphasized = true, color = accent) },
                )
            }
            if (title == null) chevron()
        }
    }
}
