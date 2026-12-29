package app.itivio.ui.walk

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.zIndex
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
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
import app.itivio.domain.CompassDirection
import app.itivio.domain.Leg
import app.itivio.domain.Maneuver
import app.itivio.domain.WalkInstruction
import app.itivio.domain.WalkPhase
import app.itivio.domain.WalkProgress
import app.itivio.domain.WalkRoute
import app.itivio.ui.common.Elevation
import app.itivio.ui.common.IconTile
import app.itivio.ui.common.MapButton
import app.itivio.ui.common.MapPanel
import app.itivio.ui.common.amountText
import app.itivio.ui.common.formatDistance
import app.itivio.ui.common.formatDuration
import app.itivio.ui.common.formatTime
import app.itivio.ui.common.markedStringResource
import app.itivio.ui.common.tucked
import java.time.Duration
import java.time.Instant
import androidx.annotation.DrawableRes

// Drag handle, the summary row, and the progress bar.
val WalkPeekHeight = 156.dp

/** The provider default for walks, used when a leg has no distance or no duration. */
private const val DEFAULT_METERS_PER_SECOND = 1.2

/** The round map buttons (compass, recenter): one size, with `CircleShape`, so they read as one group. */
private val MapButtonSize = 56.dp

private val InstructionTuck = 28.dp

@Composable
internal fun WalkScreen(
    wide: Boolean,
    leg: Leg.Street,
    route: WalkRoute,
    progress: WalkProgress,
    locationGranted: Boolean,
    following: Boolean,
    now: Instant,
    onClose: () -> Unit,
    onRecenter: () -> Unit,
    onRequestLocation: () -> Unit,
    onReplan: () -> Unit,
    northUp: Boolean = false,
    bearing: () -> Float = { 0f },
    onNorthUp: () -> Unit = {},
    onOverview: () -> Unit = {},
) {
    val along = progress.alongMeters
    val index = route.nextInstructionIndex(along)
    val destination = leg.to.name.ifBlank { stringResource(R.string.walk_destination) }

    // Turn-by-turn use needs the screen; the view runs only while the app is on screen.
    val view = LocalView.current
    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }

    MapPanel(
        wide = wide,
        peekHeight = WalkPeekHeight,
        header = {
            route.instructions.getOrNull(index)?.let { instruction ->
                val distance = if (instruction.maneuver == Maneuver.DEPART) instruction.lengthMeters else instruction.startMeters - along
                val thenMeters =
                    if (instruction.maneuver == Maneuver.DEPART) instruction.lengthMeters
                    else (instruction.startMeters + instruction.lengthMeters - along).coerceAtLeast(0.0)
                InstructionCard(instruction, distance, destination, route.instructions.getOrNull(index + 1), thenMeters)
            }
            when {
                !locationGranted -> Banner(
                    R.drawable.ic_my_location, stringResource(R.string.walk_no_location), null,
                    stringResource(R.string.allow_location), onRequestLocation,
                )
                progress.phase == WalkPhase.OFF_ROUTE -> Banner(
                    R.drawable.ic_warning, stringResource(R.string.walk_off_route),
                    progress.deviationMeters?.let { stringResource(R.string.walk_off_route_distance, formatDistance(it)) },
                    stringResource(R.string.walk_replan), onReplan,
                )
            }
        },
        controls = {
            if (locationGranted) {
                CompassButton(northUp, bearing, onNorthUp)
                if (!following) {
                    MapButton(onClick = onRecenter, size = MapButtonSize) {
                        Icon(painterResource(R.drawable.ic_my_location), contentDescription = stringResource(R.string.walk_recenter))
                    }
                }
            }
        },
    ) {
        val remaining = (route.lengthMeters - along).coerceAtLeast(0.0)
        val seconds = leg.duration.seconds
        val speed = if (leg.distanceMeters > 0 && seconds > 0) leg.distanceMeters / seconds else DEFAULT_METERS_PER_SECOND
        val left = Duration.ofSeconds((remaining / speed).toLong())
        val done = if (route.lengthMeters > 0) (along / route.lengthMeters).toFloat().coerceIn(0f, 1f) else 0f
        Summary(left, remaining, now.plus(left), leg, done, onClose, onOverview)
        LazyColumn(contentPadding = PaddingValues(bottom = 16.dp)) {
            itemsIndexed(route.instructions) { position, instruction ->
                InstructionRow(instruction, destination, current = position == index)
            }
        }
    }
}

@Composable
private fun InstructionCard(instruction: WalkInstruction, meters: Double, destination: String, then: WalkInstruction?, thenMeters: Double) {
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val card = MaterialTheme.shapes.extraLarge
    Column(Modifier.fillMaxWidth()) {
        Surface(
            color = scheme.primaryContainer,
            contentColor = scheme.onPrimaryContainer,
            shape = card,
            shadowElevation = Elevation.Floating,
            modifier = Modifier.fillMaxWidth().zIndex(1f),
        ) {
            AnimatedContent(
                targetState = instruction to meters,
                transitionSpec = {
                    (slideInVertically(motion.defaultSpatialSpec()) { it } + fadeIn(motion.defaultEffectsSpec()))
                        .togetherWith(slideOutVertically(motion.defaultSpatialSpec()) { -it } + fadeOut(motion.fastEffectsSpec()))
                },
                contentKey = { it.first },
                label = "instruction",
                modifier = Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
            ) { (shown, distance) ->
                val leaving = transition.targetState == EnterExitState.PostExit
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.fillMaxWidth().then(if (leaving) Modifier.clearAndSetSemantics {} else Modifier).padding(12.dp),
                ) {
                    Surface(color = scheme.primary, contentColor = scheme.onPrimary, shape = MaterialTheme.shapes.largeIncreased) {
                        Icon(painterResource(shown.maneuver.icon()), contentDescription = null, modifier = Modifier.padding(14.dp).size(44.dp))
                    }
                    Column(Modifier.weight(1f)) {
                        if (shown.maneuver != Maneuver.ARRIVE || distance > 0) {
                            // The distance is the largest text on the screen: a walker reads it at a glance.
                            Text(
                                amountText(formatDistance(distance.coerceAtLeast(0.0)), unitScale = 0.55f),
                                style = MaterialTheme.typography.displaySmall,
                                fontWeight = FontWeight.ExtraBold,
                            )
                        }
                        Text(instructionText(shown, destination), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Medium)
                    }
                }
            }
        }
        if (then != null) {
            val distance = formatDistance(thenMeters)
            val description = stringResource(R.string.walk_then_in_instruction, distance, instructionText(then, destination))
            Surface(
                color = scheme.secondaryContainer,
                contentColor = scheme.onSecondaryContainer,
                shape = card,
                shadowElevation = Elevation.Raised,
                modifier = Modifier
                    .tucked(InstructionTuck)
                    .padding(horizontal = 16.dp)
                    .fillMaxWidth()
                    .clearAndSetSemantics { contentDescription = description },
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = InstructionTuck + 8.dp, bottom = 10.dp),
                ) {
                    Text(stringResource(R.string.walk_then_in, distance), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Icon(painterResource(then.maneuver.icon()), contentDescription = null, modifier = Modifier.size(24.dp))
                }
            }
        }
    }
}

/**
 * Turns the map between "north up" and "turn with the walker". The arrow points north on the
 * screen, so it turns with the map.
 */
@Composable
private fun CompassButton(northUp: Boolean, bearing: () -> Float, onClick: () -> Unit) {
    MapButton(onClick = onClick, size = MapButtonSize, contentColor = MaterialTheme.colorScheme.error) {
        Icon(
            painterResource(R.drawable.ic_navigation),
            contentDescription = stringResource(if (northUp) R.string.walk_heading_up else R.string.walk_north_up),
            modifier = Modifier.graphicsLayer { rotationZ = -bearing() },
        )
    }
}

/**
 * A problem with the walk: an icon, the [title], an optional [detail], and a full-width button.
 * The button has its own line, so long text in French or at large sizes keeps the full width.
 */
@Composable
private fun Banner(@DrawableRes icon: Int, title: String, detail: String?, action: String, onAction: () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
        shape = MaterialTheme.shapes.large,
        shadowElevation = Elevation.Floating,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(painterResource(icon), contentDescription = null, modifier = Modifier.size(20.dp))
                Column(Modifier.weight(1f)) {
                    // Only the title is a live region: the distance changes with each position.
                    Text(
                        title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                    detail?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
                }
            }
            Button(onClick = onAction, modifier = Modifier.fillMaxWidth()) { Text(action) }
        }
    }
}

/**
 * The close button, the remaining time with the remaining distance and the arrival time, and the
 * button that shows the full route. The wavy bar shows the part of the walk that is done ([done], 0 to 1).
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Summary(
    left: Duration,
    meters: Double,
    arrival: Instant,
    leg: Leg.Street,
    done: Float,
    onClose: () -> Unit,
    onOverview: () -> Unit,
) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilledIconButton(
                onClick = onClose,
                shape = CircleShape,
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                ),
                modifier = Modifier.size(56.dp),
            ) {
                Icon(painterResource(R.drawable.ic_close), contentDescription = stringResource(R.string.walk_close))
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.weight(1f).semantics(mergeDescendants = true) {},
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        amountText(formatDuration(left)),
                        style = MaterialTheme.typography.headlineLarge,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.semantics { heading() },
                    )
                    Icon(
                        painterResource(R.drawable.ic_directions_walk),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
                val muted = MaterialTheme.colorScheme.onSurfaceVariant
                // Wraps with large text: the arrival time is never cut.
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(formatDistance(meters), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, maxLines = 1)
                    Text("·", style = MaterialTheme.typography.bodyMedium, color = muted, modifier = Modifier.clearAndSetSemantics {})
                    Text(
                        markedStringResource(R.string.walk_arrival, formatTime(arrival, leg.to.zone ?: leg.from.zone)),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Light,
                        color = muted,
                    )
                }
            }
            FilledTonalIconButton(onClick = onOverview, shape = CircleShape, modifier = Modifier.size(56.dp)) {
                Icon(painterResource(R.drawable.ic_map), contentDescription = stringResource(R.string.walk_overview))
            }
        }
        val progressLabel = stringResource(R.string.walk_progress)
        LinearWavyProgressIndicator(
            progress = { done },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp).semantics { contentDescription = progressLabel },
        )
    }
}

@Composable
private fun InstructionRow(instruction: WalkInstruction, destination: String, current: Boolean) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}.padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        if (current) {
            IconTile(instruction.maneuver.icon(), color = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary)
        } else {
            IconTile(instruction.maneuver.icon(), color = MaterialTheme.colorScheme.surfaceContainerHighest, contentColor = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(
            instructionText(instruction, destination),
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = if (current) FontWeight.Bold else FontWeight.Normal,
            modifier = Modifier.weight(1f),
        )
        if (instruction.lengthMeters > 0) {
            Text(
                formatDistance(instruction.lengthMeters),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Light,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** The instruction in words. Without a street name, the text names only the maneuver. */
@Composable
internal fun instructionText(instruction: WalkInstruction, destination: String): String {
    val street = instruction.streetName
    return when (instruction.maneuver) {
        Maneuver.DEPART -> {
            val heading = instruction.heading?.let { stringResource(it.label()) }
            when {
                heading != null && street != null -> stringResource(R.string.walk_depart_heading_street, heading, street)
                heading != null -> stringResource(R.string.walk_depart_heading, heading)
                street != null -> stringResource(R.string.walk_depart_street, street)
                else -> stringResource(R.string.walk_depart)
            }
        }
        Maneuver.ARRIVE -> stringResource(R.string.walk_arrive, destination)
        Maneuver.STAIRS -> stringResource(R.string.walk_stairs)
        Maneuver.ELEVATOR -> stringResource(R.string.walk_elevator)
        else -> {
            val (plain, onto) = instruction.maneuver.texts()
            if (street != null) stringResource(onto, street) else stringResource(plain)
        }
    }
}

private fun Maneuver.texts(): Pair<Int, Int> = when (this) {
    Maneuver.STRAIGHT -> R.string.walk_continue to R.string.walk_continue_street
    Maneuver.SLIGHT_LEFT -> R.string.walk_slight_left to R.string.walk_slight_left_street
    Maneuver.LEFT -> R.string.walk_left to R.string.walk_left_street
    Maneuver.SHARP_LEFT -> R.string.walk_sharp_left to R.string.walk_sharp_left_street
    Maneuver.SLIGHT_RIGHT -> R.string.walk_slight_right to R.string.walk_slight_right_street
    Maneuver.RIGHT -> R.string.walk_right to R.string.walk_right_street
    Maneuver.SHARP_RIGHT -> R.string.walk_sharp_right to R.string.walk_sharp_right_street
    else -> R.string.walk_u_turn to R.string.walk_u_turn_street
}

internal fun Maneuver.icon(): Int = when (this) {
    Maneuver.DEPART -> R.drawable.ic_navigation
    Maneuver.STRAIGHT -> R.drawable.ic_straight
    Maneuver.SLIGHT_LEFT -> R.drawable.ic_turn_slight_left
    Maneuver.LEFT -> R.drawable.ic_turn_left
    Maneuver.SHARP_LEFT -> R.drawable.ic_turn_sharp_left
    Maneuver.SLIGHT_RIGHT -> R.drawable.ic_turn_slight_right
    Maneuver.RIGHT -> R.drawable.ic_turn_right
    Maneuver.SHARP_RIGHT -> R.drawable.ic_turn_sharp_right
    Maneuver.U_TURN -> R.drawable.ic_u_turn_left
    Maneuver.STAIRS -> R.drawable.ic_stairs
    Maneuver.ELEVATOR -> R.drawable.ic_elevator
    Maneuver.ARRIVE -> R.drawable.ic_flag
}

private fun CompassDirection.label(): Int = when (this) {
    CompassDirection.NORTH -> R.string.walk_north
    CompassDirection.NORTHEAST -> R.string.walk_northeast
    CompassDirection.EAST -> R.string.walk_east
    CompassDirection.SOUTHEAST -> R.string.walk_southeast
    CompassDirection.SOUTH -> R.string.walk_south
    CompassDirection.SOUTHWEST -> R.string.walk_southwest
    CompassDirection.WEST -> R.string.walk_west
    CompassDirection.NORTHWEST -> R.string.walk_northwest
}
