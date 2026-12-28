package app.itivio.ui.map

import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import app.itivio.R
import app.itivio.domain.GeoPoint
import app.itivio.domain.Journey
import app.itivio.domain.Leg
import app.itivio.domain.TransitMode
import app.itivio.domain.WalkRoute
import app.itivio.ui.common.icon
import kotlinx.coroutines.flow.filter
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import org.maplibre.compose.expressions.ast.Expression
import org.maplibre.compose.expressions.dsl.case
import org.maplibre.compose.expressions.dsl.const
import org.maplibre.compose.expressions.dsl.convertToColor
import org.maplibre.compose.expressions.dsl.feature
import org.maplibre.compose.expressions.dsl.image
import org.maplibre.compose.expressions.dsl.switch
import org.maplibre.compose.expressions.value.IconPitchAlignment
import org.maplibre.compose.expressions.value.IconRotationAlignment
import org.maplibre.compose.expressions.value.ImageValue
import org.maplibre.compose.expressions.value.LineCap
import org.maplibre.compose.expressions.value.LineJoin
import org.maplibre.compose.interaction.ClickResult
import org.maplibre.compose.layers.CircleLayer
import org.maplibre.compose.layers.LineLayer
import org.maplibre.compose.layers.SymbolLayer
import org.maplibre.compose.sources.GeoJsonData
import org.maplibre.compose.sources.rememberGeoJsonSource
import org.maplibre.compose.util.MaplibreComposable
import org.maplibre.spatialk.geojson.Feature
import org.maplibre.spatialk.geojson.FeatureCollection
import org.maplibre.spatialk.geojson.LineString
import org.maplibre.spatialk.geojson.Point
import org.maplibre.spatialk.geojson.Position
import java.util.Locale

@Composable
@MaplibreComposable
internal fun JourneyLayers(journey: Journey, accent: Color, casing: Color, walk: Color) {
    journey.legs.forEachIndexed { index, leg ->
        if (leg.geometry.size < 2) return@forEachIndexed
        key(journey.id, index) {
            val source = rememberGeoJsonSource(GeoJsonData.Features(leg.geometry.toLineString()))
            if (leg is Leg.Transit) {
                LineLayer(
                    id = "leg-$index-casing",
                    source = source,
                    color = const(casing),
                    width = const(9.dp),
                    cap = const(LineCap.Round),
                    join = const(LineJoin.Round),
                )
                LineLayer(
                    id = "leg-$index",
                    source = source,
                    color = const(leg.line.color?.let(::Color) ?: accent),
                    width = const(5.dp),
                    cap = const(LineCap.Round),
                    join = const(LineJoin.Round),
                )
            } else {
                LineLayer(
                    id = "leg-$index",
                    source = source,
                    color = const(if (leg.mode == TransitMode.WALK) walk else accent),
                    width = const(4.dp),
                    dasharray = const(listOf(0.5, 2)),
                    cap = const(LineCap.Round),
                    join = const(LineJoin.Round),
                )
            }
        }
    }
}

/**
 * The walk of the walking view, dotted: the part ahead in [ahead], the part walked in [walked].
 * [walkedMeters] is the distance walked along it.
 */
@Composable
@MaplibreComposable
internal fun WalkLayers(walk: WalkRoute, walkedMeters: Double, ahead: Color, walked: Color, casing: Color) {
    val (done, rest) = remember(walk, walkedMeters) { walk.split(walkedMeters) }
    val doneSource = rememberGeoJsonSource(GeoJsonData.Features(done.toLineString()))
    val restSource = rememberGeoJsonSource(GeoJsonData.Features(rest.toLineString()))
    LineLayer(
        id = "walk-done",
        source = doneSource,
        color = const(walked),
        width = const(5.dp),
        dasharray = const(listOf(0.0, 2.4)),
        cap = const(LineCap.Round),
        join = const(LineJoin.Round),
    )
    // A casing under the dots keeps them clear on busy streets, as the transit lines have.
    LineLayer(
        id = "walk-ahead-casing",
        source = restSource,
        color = const(casing),
        width = const(9.dp),
        // Zero-length dashes with round caps are dots. The period is the same as the dots (12dp),
        // so each dot has its ring.
        dasharray = const(listOf(0.0, 12.0 / 9)),
        cap = const(LineCap.Round),
        join = const(LineJoin.Round),
    )
    LineLayer(
        id = "walk-ahead",
        source = restSource,
        color = const(ahead),
        width = const(6.dp),
        dasharray = const(listOf(0.0, 2.0)),
        cap = const(LineCap.Round),
        join = const(LineJoin.Round),
    )
}

/**
 * The position in the walking view, as an arrow that lies flat on the map and turns to [rotation]
 * degrees from north. Nothing shows before the first fix.
 */
@Composable
@MaplibreComposable
internal fun PuckLayer(position: Position?, rotation: Int, puck: Expression<ImageValue>) {
    val points = remember(position) {
        FeatureCollection(listOfNotNull(position).map { Feature<Point, JsonObject?>(Point(it), null) })
    }
    SymbolLayer(
        id = "walk-puck",
        source = rememberGeoJsonSource(GeoJsonData.Features(points)),
        iconImage = puck,
        iconRotate = const(rotation.toFloat()),
        iconRotationAlignment = const(IconRotationAlignment.Map),
        iconPitchAlignment = const(IconPitchAlignment.Map),
        iconAllowOverlap = const(true),
        iconIgnorePlacement = const(true),
    )
}

/** The position in the walking view: an arrow on a disc, with a border that keeps it clear of the route. */
@Composable
internal fun navigationPuck(fill: Color, border: Color, arrow: Color): Expression<ImageValue> {
    val icon = painterResource(R.drawable.ic_navigation)
    val painter = remember(icon, fill, border, arrow) { PuckPainter(icon, fill, border, arrow) }
    return image(painter, size = DpSize(PuckSize, PuckSize))
}

private val PuckSize = 40.dp

private class PuckPainter(
    private val icon: Painter,
    private val fill: Color,
    private val border: Color,
    private val arrow: Color,
) : Painter() {
    override val intrinsicSize: Size = Size.Unspecified

    override fun DrawScope.onDraw() {
        val radius = size.minDimension / 2
        drawCircle(border, radius)
        drawCircle(fill, radius * 0.85f)
        val inner = size * 0.6f
        translate(left = (size.width - inner.width) / 2, top = (size.height - inner.height) / 2) {
            with(icon) { draw(inner, colorFilter = ColorFilter.tint(arrow)) }
        }
    }
}

@Composable
@MaplibreComposable
internal fun StopsLayer(
    id: String,
    stops: List<MapStop>,
    fill: Color,
    stroke: Color,
    minZoom: Double = 0.0,
    onStop: (MapStop) -> Unit,
) {
    val source = rememberGeoJsonSource(GeoJsonData.Features(remember(stops) { stops.toFeatures() }))
    CircleLayer(
        id = id,
        source = source,
        minZoom = minZoom.toFloat(),
        color = const(fill),
        radius = const(5.dp),
        strokeColor = const(stroke),
        strokeWidth = const(2.dp),
        // The rings are small; the padding gives the finger a larger target.
        hitPadding = 12.dp,
        onClick = { features ->
            val stopId = features.firstNotNullOfOrNull { it.properties?.get("id")?.jsonPrimitive?.contentOrNull }
            val stop = stops.firstOrNull { it.stopId == stopId }
            if (stop == null) ClickResult.Pass else ClickResult.Consume.also { onStop(stop) }
        },
    )
}

/** A [MapStop] with the colors of its pin. */
internal data class StopPin(val stop: MapStop, val container: Color, val content: Color)

/**
 * Stops as pins: a disc in the color of the line, with the icon of the mode. The icons are SDF
 * images, so each pin can tint its icon with the text color of its line.
 */
@Composable
@MaplibreComposable
internal fun StopPinsLayer(id: String, pins: List<StopPin>, casing: Color, onStop: (MapStop) -> Unit) {
    val features = remember(pins) {
        FeatureCollection(
            pins.map { pin ->
                Feature(
                    Point(Position(longitude = pin.stop.point.longitude, latitude = pin.stop.point.latitude)),
                    buildJsonObject {
                        put("id", pin.stop.stopId)
                        put("color", pin.container.toCss())
                        put("content", pin.content.toCss())
                        put("mode", (pin.stop.mode ?: TransitMode.OTHER).name)
                    },
                )
            },
        )
    }
    val source = rememberGeoJsonSource(GeoJsonData.Features(features))
    CircleLayer(
        id = id,
        source = source,
        color = feature.get("color").convertToColor(),
        radius = const(11.dp),
        strokeColor = const(casing),
        strokeWidth = const(2.dp),
        // The disc is 26dp with its casing; the padding brings the target to about 48dp.
        hitPadding = 11.dp,
        onClick = { features ->
            val stopId = features.firstNotNullOfOrNull { it.properties?.get("id")?.jsonPrimitive?.contentOrNull }
            val stop = pins.firstOrNull { it.stop.stopId == stopId }?.stop
            if (stop == null) ClickResult.Pass else ClickResult.Consume.also { onStop(stop) }
        },
    )
    val icons = TransitMode.entries.filter { it.isTransit }.map { mode -> case(mode.name, pinIcon(mode)) }
    SymbolLayer(
        id = "$id-icons",
        source = source,
        iconImage = switch(feature.get("mode"), *icons.toTypedArray(), fallback = pinIcon(TransitMode.OTHER)),
        iconColor = feature.get("content").convertToColor(),
        // A pin always shows its icon, also when it sits on a label of the base map.
        iconAllowOverlap = const(true),
        iconIgnorePlacement = const(true),
    )
}

@Composable
private fun pinIcon(mode: TransitMode) = image(painterResource(mode.icon()), size = DpSize(14.dp, 14.dp), drawAsSdf = true)

private fun Color.toCss(): String = String.format(Locale.ROOT, "#%06X", toArgb() and 0xFFFFFF)

private fun List<MapStop>.toFeatures() = FeatureCollection(
    map {
        Feature(
            Point(Position(longitude = it.point.longitude, latitude = it.point.latitude)),
            buildJsonObject { put("id", it.stopId) },
        )
    },
)

@Composable
@MaplibreComposable
internal fun EndpointLayer(journey: Journey?, destination: GeoPoint?, fill: Color, stroke: Color) {
    val start = journey?.legs?.firstOrNull()?.from?.point
    val end = journey?.legs?.lastOrNull()?.to?.point ?: destination
    val endpoints = remember(start, end) { listOfNotNull(start, end) }
    val source = rememberGeoJsonSource(GeoJsonData.Features(endpoints.toPoints()))
    CircleLayer(
        id = "endpoints",
        source = source,
        color = const(fill),
        radius = const(7.dp),
        strokeColor = const(stroke),
        strokeWidth = const(3.dp),
    )
}

private fun List<GeoPoint>.toLineString() =
    LineString(map { Position(longitude = it.longitude, latitude = it.latitude) })

private fun List<GeoPoint>.toPoints() = FeatureCollection(
    map { Feature<Point, JsonObject?>(Point(Position(longitude = it.longitude, latitude = it.latitude)), null) },
)
