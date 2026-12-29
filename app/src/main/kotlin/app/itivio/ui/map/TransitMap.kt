package app.itivio.ui.map

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.dp
import app.itivio.domain.BoundingBox as StopBox
import app.itivio.domain.GeoPoint
import app.itivio.domain.Journey
import app.itivio.domain.Line
import app.itivio.domain.Maneuver
import app.itivio.domain.TransitMode
import app.itivio.domain.WalkFix
import app.itivio.domain.WalkProgress
import app.itivio.domain.WalkRoute
import app.itivio.ui.common.lineColors
import app.itivio.ui.theme.LocalDarkTheme
import app.itivio.ui.walk.icon
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import org.maplibre.compose.camera.CameraAnimation
import org.maplibre.compose.camera.CameraFit
import org.maplibre.compose.camera.CameraMoveReason
import org.maplibre.compose.camera.CameraPosition
import org.maplibre.compose.camera.CameraUpdate
import org.maplibre.compose.camera.CubicBezier
import org.maplibre.compose.expressions.dsl.const
import org.maplibre.compose.layers.LocationIndicatorDefaults
import org.maplibre.compose.layers.LocationIndicatorLayer
import org.maplibre.compose.location.BearingUpdate
import org.maplibre.compose.location.LocationMeasurement
import org.maplibre.compose.location.LocationState
import org.maplibre.compose.location.LocationTrackingEffect
import org.maplibre.compose.location.updateCamera
import org.maplibre.compose.map.MapStyleState
import org.maplibre.compose.map.MaplibreMap
import org.maplibre.compose.map.rememberMapState
import org.maplibre.compose.material3.AttributionButtonDefaults
import org.maplibre.compose.material3.AttributionLinks
import org.maplibre.compose.overlay.LocalViewportInsets
import org.maplibre.compose.overlay.MapOverlay
import org.maplibre.compose.overlay.attributions
import org.maplibre.compose.style.BaseStyle
import org.maplibre.compose.util.DpPadding
import org.maplibre.spatialk.geojson.BoundingBox
import org.maplibre.spatialk.geojson.Position
import org.maplibre.spatialk.units.Bearing
import org.maplibre.spatialk.units.extensions.inDegrees
import org.maplibre.spatialk.units.extensions.inMeters
import kotlin.math.roundToInt
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds

// OpenFreeMap: free OpenStreetMap vector tiles, no API key, no tracking.
// The Liberty layers with the colors of each theme, built by tools/map-style.py. The light
// colors are calm, so the line colors stand out. The OpenFreeMap dark style has too little
// contrast and no stop or place labels.
private const val LIGHT_STYLE = "asset://map/light.json"

private const val DARK_STYLE = "asset://map/dark.json"

/** Europe-wide view until the first location fix or route arrives. */
private val InitialCamera = CameraPosition(center = Position(longitude = 10.0, latitude = 50.0), zoom = 3.5)

/**
 * A transit stop on the map. A tap on it opens its departures. [line] and [mode] are those of the
 * next departure, when the app knows it; the stop then shows as a pin in the line color.
 */
data class MapStop(
    val stopId: String,
    val name: String,
    val point: GeoPoint,
    val line: Line? = null,
    val mode: TransitMode? = null,
)

/** Stops load only at this zoom and closer, where a screen shows a few streets. */
const val MAP_STOPS_MIN_ZOOM = 15.0

/** Walking view: the camera looks ahead, over the next street or two, with the map tilted. */
private const val NAVIGATION_ZOOM = 19.0

private const val NAVIGATION_PITCH = 50.0

/** Walking view: the share of the free map height that sits above the position, under the header. */
private const val NAVIGATION_LOOK_AHEAD = 0.3f

private const val SIGN_MIN_METERS = 12.0

private val NavigationCameraMove = CameraAnimation.Ease(CameraAnimation.Ease.Standard) { easing = CubicBezier.Linear }

/**
 * The persistent map behind every screen. Draws the device position, nearby [stops], the stops
 * of the area in view ([areaStops]), the [journey] legs, and the [destination] marker. [insets] is
 * the area covered by sheets or panes; the camera keeps routes clear of it. Each change of
 * [recenterRequest] moves the camera to the device position. A change of [focus] moves the camera
 * to that point. While [follow] is set, the camera follows the device position and heading; a
 * gesture on the map stops it and calls [onFollowStopped]. [onCameraIdle] gets the area in view
 * each time the camera stops.
 *
 * With [walk], the map is the walking view: the walk replaces the legs of [journey], the part
 * walked is muted, and the position is an arrow. While the camera follows, the map is tilted and
 * turns with the walker, unless [northUp] is set. The position then sits low on the screen, so the
 * walker sees the way ahead. Each change of [overviewRequest] shows the whole journey. [onBearing]
 * gets the bearing of the camera, for the compass. [alternatives] are the routes that the rider did
 * not pick, as thin lines. The first [finishedLegs] legs of [journey] are thin and grey.
 */
@Composable
internal fun TransitMap(
    locationState: LocationState,
    journey: Journey?,
    destination: GeoPoint?,
    stops: List<MapStop>,
    insets: PaddingValues,
    recenterRequest: Int,
    modifier: Modifier = Modifier,
    areaStops: List<MapStop> = emptyList(),
    focus: GeoPoint? = null,
    follow: Boolean = false,
    walk: WalkRoute? = null,
    walkProgress: WalkProgress? = null,
    northUp: Boolean = false,
    overviewRequest: Int = 0,
    results: Boolean = false,
    alternatives: List<Journey> = emptyList(),
    finishedLegs: Int = 0,
    onBearing: (Double) -> Unit = {},
    onStop: (MapStop) -> Unit = {},
    onFollowStopped: () -> Unit = {},
    onCameraIdle: (StopBox, Double) -> Unit = { _, _ -> },
) {
    val scheme = MaterialTheme.colorScheme
    val style = if (LocalDarkTheme.current) DARK_STYLE else LIGHT_STYLE
    val currentOnStop by rememberUpdatedState(onStop)
    val pins = stops.map { stop ->
        val (container, content) = stop.line?.let { lineColors(it) } ?: (scheme.secondaryContainer to scheme.onSecondaryContainer)
        StopPin(stop, container, content)
    }
    val walkedMeters by rememberUpdatedState(walkProgress?.alongMeters?.toInt() ?: 0)
    val fix by rememberUpdatedState(walkProgress?.fix)
    val puckRotation by remember(walk, locationState) {
        derivedStateOf {
            val heading = locationState.lastHeading?.takeIf {
                (it.accuracy?.inDegrees ?: 180.0) in 0.0..35.0 && Clock.System.now() - it.measuredAt in 0.seconds..3.seconds
            }?.bearing?.let { (it - Bearing.North).inDegrees }
            (fix?.movingCourse ?: heading ?: walk?.directionAt(walkedMeters.toDouble()) ?: 0.0).roundToInt()
        }
    }
    val puckPosition by remember {
        derivedStateOf { fix?.point?.let { Position(longitude = it.longitude, latitude = it.latitude) } }
    }
    val puck = navigationPuck(fill = scheme.primary, border = scheme.surface, arrow = scheme.onPrimary)
    val along = walkProgress?.alongMeters ?: 0.0
    val turn = walk?.let { route ->
        val next = route.nextInstructionIndex(along)
        route.instructions.getOrNull(if (route.instructions.getOrNull(next)?.maneuver == Maneuver.DEPART) next + 1 else next)
    }
    val destinationName = journey?.legs?.lastOrNull()?.to?.name?.ifBlank { null }
    val sign = turn?.let {
        turnSign(
            it.maneuver.icon(), if (it.maneuver == Maneuver.ARRIVE) destinationName else it.streetName,
            fill = scheme.primary, content = scheme.onPrimary, border = scheme.surface,
        )
    }
    val mapState = rememberMapState(baseStyle = BaseStyle.Uri(style), initialCameraPosition = InitialCamera) {
        // Layers declared here render above the base style and follow recomposition.
        if (alternatives.isNotEmpty()) AlternativeLayer(alternatives, scheme.outline)
        StopsLayer("area-stops", areaStops, fill = scheme.surface, stroke = scheme.outline, minZoom = MAP_STOPS_MIN_ZOOM - 0.5) { currentOnStop(it) }
        StopPinsLayer("stops", pins, casing = scheme.surface) { currentOnStop(it) }
        LocationIndicatorLayer(
            id = "user",
            locationState = locationState,
            accuracyRadiusColor = scheme.primary.copy(alpha = 0.2f),
            accuracyRadiusBorderColor = scheme.primary.copy(alpha = 0.4f),
            // The border uses the surface, as the stop pins do. A white border merges with a light primary in dark schemes.
            topImage = LocationIndicatorDefaults.topImage(color = scheme.primary, borderColor = scheme.surface),
            bearingImage = LocationIndicatorDefaults.bearingImage(color = scheme.primary),
            visible = walk == null,
        )
        if (walk != null) {
            WalkLayers(walk, walkedMeters.toDouble(), turn?.startMeters ?: walk.lengthMeters, ahead = scheme.primary, walked = scheme.outline, casing = scheme.surface)
        } else if (journey != null) {
            // A walk drawn alone, as in the walking view, is the route to follow: it gets the accent.
            val walk = if (journey.isStreetOnly) scheme.primary else scheme.onSurfaceVariant
            JourneyLayers(journey, accent = scheme.primary, casing = scheme.surface, walk = walk, past = scheme.outline, finished = finishedLegs)
        }
        EndpointLayer(journey, destination, fill = scheme.primary, stroke = scheme.surface)
        if (walk != null && turn != null && sign != null && turn.startMeters - along > SIGN_MIN_METERS) {
            SignLayer(walk.pointAt(turn.startMeters), sign)
        }
        if (walk != null) PuckLayer(puckPosition, puckRotation, puck)
    }
    // While the camera follows the walker, a larger top inset puts the position low on the screen.
    var mapHeight by remember { mutableStateOf(0.dp) }
    val density = LocalDensity.current
    val direction = LocalLayoutDirection.current
    val viewport = if (walk != null && follow) {
        val top = insets.calculateTopPadding()
        val free = (mapHeight - top - insets.calculateBottomPadding()).coerceAtLeast(0.dp)
        PaddingValues(
            start = insets.calculateStartPadding(direction),
            top = top + free * NAVIGATION_LOOK_AHEAD,
            end = insets.calculateEndPadding(direction),
            bottom = insets.calculateBottomPadding(),
        )
    } else {
        insets
    }
    MaplibreMap(
        modifier = modifier.onSizeChanged { mapHeight = with(density) { it.height.toDp() } },
        state = mapState,
        viewportInsets = viewport,
        overlay = { MapCredits(mapState.style) },
    )

    val routeCameraFit = remember { RouteCameraFit() }
    LaunchedEffect(journey?.id, walk != null) {
        val moveImmediately = routeCameraFit.moveImmediately(journey?.id, results, walking = walk != null)
        // While the camera follows the walker, a fit to the route would fight it.
        if (follow) return@LaunchedEffect
        val box = journey?.bounds() ?: return@LaunchedEffect
        val fit = CameraFit(fitPadding = DpPadding(48.dp, 48.dp, 48.dp, 48.dp))
        if (moveImmediately) mapState.fitCameraToBounds(box, fit) else mapState.animateCameraToBounds(box, fit)
    }
    LaunchedEffect(recenterRequest) {
        if (recenterRequest == 0) return@LaunchedEffect
        val here = snapshotFlow { locationState.lastLocation?.position }.filterNotNull().first()
        mapState.animateCamera(CameraUpdate(center = here, zoom = maxOf(mapState.cameraPosition.zoom, 15.0)))
    }
    LaunchedEffect(focus) {
        val point = focus ?: return@LaunchedEffect
        mapState.animateCamera(
            CameraUpdate(center = Position(longitude = point.longitude, latitude = point.latitude), zoom = maxOf(mapState.cameraPosition.zoom, 16.0)),
        )
    }
    LaunchedEffect(overviewRequest) {
        if (overviewRequest == 0) return@LaunchedEffect
        val box = journey?.bounds() ?: return@LaunchedEffect
        mapState.animateCameraToBounds(box, CameraFit(fitPadding = DpPadding(48.dp, 48.dp, 48.dp, 48.dp)))
    }
    // Out of the walking view with no route to fit, the map stands flat with north up again.
    LaunchedEffect(walk == null) {
        if (walk != null || journey != null) return@LaunchedEffect
        val camera = mapState.cameraPosition
        if (camera.pitch != 0.0 || camera.bearing != 0.0) mapState.animateCamera(CameraUpdate(bearing = 0.0, pitch = 0.0))
    }
    // Keyed on the first fix too: after process death, the view opens before the position is known.
    val hasFix = locationState.lastLocation != null
    val navigation = walk != null
    LaunchedEffect(follow, hasFix, navigation) {
        if (!follow || navigation) return@LaunchedEffect
        val here = locationState.lastLocation?.position ?: return@LaunchedEffect
        mapState.animateCamera(CameraUpdate(center = here, zoom = maxOf(mapState.cameraPosition.zoom, 17.0)))
    }
    LocationTrackingEffect(locationState, enabled = follow && !navigation, trackBearing = true) {
        updateCamera(mapState, updateBearing = BearingUpdate.TrackAutomatic)
    }
    // The walking view moves the camera with the position and the arrow. One update sets all of
    // the camera: a second animation at the same time would cancel the first.
    LaunchedEffect(follow, navigation, northUp) {
        if (!follow || !navigation) return@LaunchedEffect
        snapshotFlow { puckPosition to puckRotation }
            .distinctUntilChanged()
            .collectLatest { (here, rotation) ->
                if (here == null) return@collectLatest
                val update = if (northUp) {
                    CameraUpdate(center = here, zoom = NAVIGATION_ZOOM, bearing = 0.0, pitch = 0.0)
                } else {
                    CameraUpdate(center = here, zoom = NAVIGATION_ZOOM, bearing = rotation.toDouble(), pitch = NAVIGATION_PITCH)
                }
                mapState.animateCamera(update, NavigationCameraMove)
            }
    }
    val currentOnBearing by rememberUpdatedState(onBearing)
    LaunchedEffect(mapState) {
        snapshotFlow { mapState.cameraPosition.bearing }.distinctUntilChanged().collect { currentOnBearing(it) }
    }
    val currentOnFollowStopped by rememberUpdatedState(onFollowStopped)
    LaunchedEffect(mapState, follow) {
        if (!follow) return@LaunchedEffect
        snapshotFlow { mapState.isCameraMoving && mapState.cameraMoveReason == CameraMoveReason.Gesture }
            .filter { it }
            .collect { currentOnFollowStopped() }
    }
    val currentOnCameraIdle by rememberUpdatedState(onCameraIdle)
    LaunchedEffect(mapState) {
        snapshotFlow { if (mapState.isCameraMoving) null else mapState.viewport }
            .filterNotNull()
            .collect { viewport ->
                val bounds = viewport.visibleBounds
                currentOnCameraIdle(StopBox(bounds.south, bounds.west, bounds.north, bounds.east), viewport.cameraPosition.zoom)
            }
    }
    // First fix: move from the overview to the user once, unless a route is already shown or the
    // camera follows the walker.
    LaunchedEffect(hasFix) {
        val here = locationState.lastLocation?.position ?: return@LaunchedEffect
        if (journey == null && !follow) mapState.animateCamera(CameraUpdate(center = here, zoom = 15.0))
    }
}

internal class RouteCameraFit {
    private var hadJourney = false
    private var wasWalking = false

    fun moveImmediately(journeyId: String?, results: Boolean, walking: Boolean): Boolean {
        val immediate = (wasWalking && !walking) || (results && hadJourney)
        hadJourney = journeyId != null
        wasWalking = walking
        return immediate
    }
}

internal fun LocationMeasurement.toFix(elapsedMillis: Long) = WalkFix(
    elapsedMillis = elapsedMillis,
    point = GeoPoint(position.latitude, position.longitude),
    accuracyMeters = horizontalAccuracy?.inMeters,
    courseDegrees = course?.let { (it - Bearing.North).inDegrees },
    speedMetersPerSecond = distancePerSecond?.inMeters,
    speedAccuracy = distancePerSecondAccuracy?.inMeters,
    courseAccuracy = courseAccuracy?.inDegrees,
)

/**
 * The map credits. They stay behind the info button until the user opens them. The library
 * button starts open on each launch and covers the map above the sheet.
 */
@Composable
private fun MapCredits(style: MapStyleState) {
    val credits by remember(style) { derivedStateOf { style.attributions() } }
    var expanded by rememberSaveable { mutableStateOf(false) }
    val insets = LocalViewportInsets.current
    Box(
        Modifier
            .fillMaxSize()
            .padding(insets)
            .consumeWindowInsets(insets)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(MapOverlay.Spacing),
    ) {
        if (credits.isEmpty()) return@Box
        Surface(
            color = if (expanded) MaterialTheme.colorScheme.surfaceContainerHigh else Color.Transparent,
            shape = CircleShape,
            modifier = Modifier.align(Alignment.BottomEnd),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (expanded) {
                    AttributionLinks(
                        credits,
                        textStyle = MaterialTheme.typography.bodySmall.copy(color = LocalContentColor.current),
                        modifier = Modifier.weight(1f, fill = false).padding(start = 16.dp),
                    )
                }
                AttributionButtonDefaults.button { expanded = !expanded }
            }
        }
    }
}

private fun Journey.bounds(): BoundingBox? {
    val points = legs.flatMap { leg -> leg.geometry.ifEmpty { listOf(leg.from.point, leg.to.point) } }
    if (points.isEmpty()) return null
    return BoundingBox(
        west = points.minOf { it.longitude },
        south = points.minOf { it.latitude },
        east = points.maxOf { it.longitude },
        north = points.maxOf { it.latitude },
    )
}
