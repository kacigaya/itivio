package app.itivio.ui.walk

import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.itivio.domain.GeoPoint
import app.itivio.domain.JourneyOptions
import app.itivio.domain.JourneyRequest
import app.itivio.domain.Leg
import app.itivio.domain.Location
import app.itivio.domain.LocationKind
import app.itivio.domain.RoutingException
import app.itivio.domain.RoutingRepository
import app.itivio.domain.TransitMode
import app.itivio.domain.WalkFix
import app.itivio.domain.WalkNavigation
import app.itivio.domain.WalkPhase
import app.itivio.domain.WalkProgress
import app.itivio.domain.WalkRoute
import app.itivio.domain.WalkStep
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

internal data class WalkSessionKey(
    val journeyId: String,
    val legIndex: Int,
    val fromStopId: String?,
    val from: GeoPoint,
    val toStopId: String?,
    val to: GeoPoint,
    val geometry: List<GeoPoint>,
    val steps: List<WalkStep>,
    val options: JourneyOptions,
)

internal data class ActiveWalk(
    val key: WalkSessionKey,
    val leg: Leg.Street,
    val route: WalkRoute,
    val progress: WalkProgress = WalkProgress(),
)

internal class WalkNavigationViewModel(
    private val repository: RoutingRepository,
    private val elapsedMillis: () -> Long = SystemClock::elapsedRealtime,
) : ViewModel() {
    private val _walk = MutableStateFlow<ActiveWalk?>(null)
    val walk = _walk.asStateFlow()

    private var navigation: WalkNavigation? = null
    private var reroute: Job? = null
    private var expiry: Job? = null
    private var lastRequest: Long? = null
    private var observing = false

    fun open(key: WalkSessionKey, leg: Leg.Street) {
        if (_walk.value?.key != key) {
            close()
            val route = WalkRoute.of(leg.steps, leg.geometry)
            navigation = WalkNavigation(route, key.to)
            _walk.value = ActiveWalk(key, leg, route)
        }
        observing = true
    }

    fun pause(key: WalkSessionKey) {
        if (_walk.value?.key != key) return
        observing = false
        expireFix()
        expiry?.cancel()
    }

    fun close() {
        _walk.value?.key?.let(::pause)
        navigation = null
        _walk.value = null
        lastRequest = null
    }

    fun location(key: WalkSessionKey, fix: WalkFix) {
        val active = _walk.value?.takeIf { observing && it.key == key } ?: return
        val tracker = navigation ?: return
        val now = elapsedMillis()
        tracker.update(fix, now)
        val progress = tracker.progress
        if (progress == active.progress) return
        _walk.value = active.copy(progress = progress)

        expiry?.cancel()
        expiry = viewModelScope.launch {
            delay(WalkNavigation.FIX_MAX_AGE_MILLIS - (now - fix.elapsedMillis))
            expireFix()
        }
        if (progress.phase != WalkPhase.OFF_ROUTE || progress.deviationMeters == null) {
            reroute?.cancel()
        } else {
            request(active, fix, now)
        }
    }

    private fun expireFix() {
        reroute?.cancel()
        val active = _walk.value ?: return
        val tracker = navigation ?: return
        tracker.pause()
        _walk.value = active.copy(progress = tracker.progress)
    }

    private fun request(active: ActiveWalk, fix: WalkFix, now: Long) {
        if (reroute?.isActive == true || lastRequest?.let { now - it < MIN_INTERVAL_MILLIS } == true) return
        lastRequest = now
        val end = active.leg.to
        val request = JourneyRequest(
            from = Location("walk-reroute-from", "", LocationKind.ADDRESS, fix.point),
            to = Location(end.stopId ?: "walk-reroute-to", end.name, if (end.stopId != null) LocationKind.STOP else LocationKind.ADDRESS, end.point, stopId = end.stopId),
            options = active.key.options,
        )
        reroute = viewModelScope.launch {
            try {
                val candidates = repository.planJourneys(request).journeys
                ensureActive()
                val current = _walk.value?.takeIf { observing && it.key == active.key && it.route === active.route } ?: return@launch
                val latest = current.progress.fix ?: return@launch
                val responseTime = elapsedMillis()
                if (current.progress.phase != WalkPhase.OFF_ROUTE || current.progress.deviationMeters == null ||
                    responseTime - latest.elapsedMillis !in 0 until WalkNavigation.FIX_MAX_AGE_MILLIS
                ) return@launch
                for (journey in candidates) {
                    val leg = journey.legs.singleOrNull() as? Leg.Street ?: continue
                    if (leg.mode != TransitMode.WALK) continue
                    if (end.stopId != null && leg.to.stopId != null && leg.to.stopId != end.stopId) continue
                    val path = WalkRoute.of(leg.steps, leg.geometry)
                    val entry = path.match(latest.point, toMeters = minOf(50.0, path.lengthMeters)) ?: continue
                    if (entry.distanceMeters > 20.0 || WalkRoute.distance(path.points.last(), end.point) > 35.0) continue
                    val tracker = WalkNavigation(path, active.key.to)
                    tracker.update(latest, responseTime)
                    navigation = tracker
                    _walk.value = ActiveWalk(active.key, leg.copy(to = end), path, tracker.progress)
                    break
                }
            } catch (_: RoutingException) {
            }
        }
    }

    companion object {
        const val MIN_INTERVAL_MILLIS = 20_000L
    }
}
