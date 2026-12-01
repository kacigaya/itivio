package app.itivio.domain

import kotlin.math.abs

internal data class WalkFix(
    val point: GeoPoint,
    val elapsedMillis: Long,
    val accuracyMeters: Double?,
    val speedMetersPerSecond: Double? = null,
    val speedAccuracy: Double? = null,
    val courseDegrees: Double? = null,
    val courseAccuracy: Double? = null,
) {
    val movingCourse: Double?
        get() = courseDegrees?.takeIf {
            it.isFinite() && (speedMetersPerSecond ?: 0.0) >= 0.7 && (courseAccuracy ?: 180.0) <= 35.0
        }

    val isStationary: Boolean
        get() = speedMetersPerSecond?.let { it + (speedAccuracy ?: 0.0) < 0.4 } == true
}

internal enum class WalkPhase { LOCATING, GUIDING, OFF_ROUTE, ARRIVED }

internal data class WalkProgress(
    val phase: WalkPhase = WalkPhase.LOCATING,
    val alongMeters: Double = 0.0,
    val fix: WalkFix? = null,
    val deviationMeters: Double? = null,
    val backtracking: Boolean = false,
)

internal class WalkNavigation(private val route: WalkRoute, private val destination: GeoPoint) {
    var progress = WalkProgress()
        private set

    private var lastFix: WalkFix? = null
    private var lastAcceptedAt: Long? = null
    private var matchedAt: Long? = null
    private var deviation = Evidence()
    private var rejoin = Evidence()
    private var arrival = Evidence()
    private var rejoinAlong: Double? = null
    private var motionAnchor: WalkFix? = null
    private var motionCourse: Double? = null
    private var lastJump: WalkFix? = null
    private var jump = Evidence()
    private var directionAnchor: Double? = null

    fun pause() {
        lastFix = null
        lastJump = null
        jump = Evidence()
        motionAnchor = null
        motionCourse = null
        clearEvidence()
        if (progress.phase != WalkPhase.ARRIVED) progress = progress.copy(phase = WalkPhase.LOCATING)
        progress = progress.copy(fix = null, deviationMeters = null)
    }

    fun update(fix: WalkFix, nowMillis: Long) {
        val accuracy = fix.accuracyMeters ?: return
        if (nowMillis - fix.elapsedMillis !in 0 until FIX_MAX_AGE_MILLIS ||
            !fix.point.valid() || !accuracy.isFinite() || accuracy !in 0.0..MAX_ACCURACY
        ) return
        val previous = lastFix
        if (lastAcceptedAt?.let { fix.elapsedMillis <= it } == true) return
        if (previous != null && !plausible(previous, fix)) {
            val priorJump = lastJump
            if (priorJump != null && fix.elapsedMillis <= priorJump.elapsedMillis) return
            if (priorJump == null || !plausible(priorJump, fix)) jump = Evidence()
            jump = jump.add(fix.elapsedMillis)
            lastJump = fix
            clearEvidence()
            if (!jump.confirmed(2_000, 3)) return
            motionAnchor = null
            motionCourse = null
        }
        lastJump = null
        jump = Evidence()
        lastFix = fix
        lastAcceptedAt = fix.elapsedMillis
        val anchor = motionAnchor
        if (anchor == null || fix.isStationary || fix.elapsedMillis - anchor.elapsedMillis > 15_000) {
            motionAnchor = fix
            motionCourse = null
        } else if (WalkRoute.distance(anchor.point, fix.point) >= maxOf(8.0, accuracy + (anchor.accuracyMeters ?: 0.0))) {
            motionCourse = WalkRoute.bearing(anchor.point, fix.point)
            motionAnchor = fix
        }
        progress = progress.copy(fix = fix)
        if (progress.phase == WalkPhase.ARRIVED || route.lengthMeters <= 0.0) return

        val time = fix.elapsedMillis
        val lastMatch = matchedAt
        val along = progress.alongMeters
        val range = lastMatch?.takeIf { progress.phase != WalkPhase.LOCATING }
            ?.let { walkingRange(time - it).coerceAtMost(35.0) }
        val inner = (accuracy * 0.8).coerceIn(10.0, 20.0)
        val outer = maxOf(16.0, accuracy + 8.0)
        val local = range?.let { route.match(fix.point, maxOf(0.0, along - it), minOf(route.lengthMeters, along + it)) }

        if (local != null && local.distanceMeters <= inner && progress.phase != WalkPhase.OFF_ROUTE) {
            acceptMatch(fix, local, accuracy)
            return
        }

        val nearest = route.match(fix.point) ?: return
        if (nearest.distanceMeters > outer) {
            rejoin = Evidence()
            arrival = Evidence()
            deviation = deviation.add(time)
            if (deviation.confirmed(5_000, 3) || progress.phase == WalkPhase.OFF_ROUTE) {
                progress = progress.copy(phase = WalkPhase.OFF_ROUTE, deviationMeters = nearest.distanceMeters)
            }
            return
        }
        deviation = Evidence()
        progress = if (progress.phase == WalkPhase.OFF_ROUTE) {
            progress.copy(deviationMeters = nearest.distanceMeters)
        } else {
            progress.copy(deviationMeters = null)
        }
        val candidate = local?.takeIf { it.distanceMeters <= inner && it.distanceMeters <= nearest.distanceMeters + 3.0 }
            ?: nearest.takeIf { it.distanceMeters <= inner }?.let { resolve(fix, it, accuracy) }
        if (candidate == null) {
            if (progress.phase != WalkPhase.OFF_ROUTE) {
                rejoin = Evidence()
                arrival = Evidence()
            }
            return
        }

        if (rejoinAlong?.let { abs(it - candidate.alongMeters) > 20.0 } == true) rejoin = Evidence()
        rejoinAlong = candidate.alongMeters
        rejoin = rejoin.add(time)
        if (rejoin.confirmed(1_000, 2)) acceptMatch(fix, candidate, accuracy)
    }

    private fun acceptMatch(fix: WalkFix, match: WalkMatch, accuracy: Double) {
        val along = if (matchedAt == null || progress.phase != WalkPhase.GUIDING ||
            (!fix.isStationary && abs(match.alongMeters - progress.alongMeters) >= maxOf(3.0, accuracy * if (fix.movingCourse != null || motionCourse != null) 0.5 else 1.0))
        ) match.alongMeters else progress.alongMeters
        var backward = progress.backtracking
        val directionReference = directionAnchor
        if (directionReference == null || abs(along - progress.alongMeters) > 35.0) {
            directionAnchor = along
            backward = false
        } else if (!backward) {
            directionAnchor = maxOf(directionReference, along)
            backward = directionReference - along >= 18.0
            if (backward) directionAnchor = along
        } else {
            directionAnchor = minOf(directionReference, along)
            if (along - directionReference >= 8.0) {
                backward = false
                directionAnchor = along
            }
        }
        matchedAt = fix.elapsedMillis
        deviation = Evidence()
        rejoin = Evidence()

        val end = route.points.last()
        val nearDestination = WalkRoute.distance(fix.point, destination) <= 20.0
        val nearEnd = accuracy <= 12.0 && route.lengthMeters - match.alongMeters <= 12.0 &&
            WalkRoute.distance(fix.point, end) <= 12.0 && nearDestination
        arrival = if (nearEnd) arrival.add(fix.elapsedMillis) else Evidence()
        progress = if (arrival.confirmed(2_000, 3)) {
            progress.copy(phase = WalkPhase.ARRIVED, alongMeters = route.lengthMeters, deviationMeters = null)
        } else {
            progress.copy(phase = WalkPhase.GUIDING, alongMeters = along, deviationMeters = null, backtracking = backward)
        }
    }

    private fun resolve(fix: WalkFix, candidate: WalkMatch, accuracy: Double): WalkMatch? {
        val before = route.match(fix.point, toMeters = candidate.alongMeters - 30.0)
        val after = route.match(fix.point, fromMeters = candidate.alongMeters + 30.0)
        val matches = listOfNotNull(candidate, before, after)
            .filter { it.distanceMeters <= candidate.distanceMeters + maxOf(3.0, accuracy * 0.6) }
        if (matches.size == 1) return candidate
        val course = fix.movingCourse ?: motionCourse
        if (course != null) {
            matches.singleOrNull { match ->
                val direction = route.directionAt(match.alongMeters) ?: return@singleOrNull false
                abs((course - direction + 540) % 360 - 180) <= 55.0
            }?.let { return it }
        }
        return matches.singleOrNull { matchedAt == null && it.alongMeters <= 10.0 && it.distanceMeters <= 8.0 }
    }

    private fun plausible(previous: WalkFix, next: WalkFix): Boolean =
        WalkRoute.distance(previous.point, next.point) <=
            (next.accuracyMeters ?: 0.0) + (previous.accuracyMeters ?: 0.0) +
            walkingRange(next.elapsedMillis - previous.elapsedMillis)

    private fun clearEvidence() {
        deviation = Evidence()
        rejoin = Evidence()
        arrival = Evidence()
        rejoinAlong = null
    }

    private data class Evidence(val since: Long = 0, val last: Long = 0, val count: Int = 0) {
        fun add(time: Long) =
            if (count == 0 || time - last >= FIX_MAX_AGE_MILLIS) Evidence(time, time, 1)
            else copy(last = time, count = count + 1)

        fun confirmed(millis: Long, samples: Int) = count >= samples && last - since >= millis
    }

    companion object {
        const val FIX_MAX_AGE_MILLIS = 8_000L
        private const val MAX_ACCURACY = 25.0

        private fun walkingRange(millis: Long) = 8.0 + millis.coerceAtLeast(0) * 0.0035

        private fun GeoPoint.valid() = latitude in -90.0..90.0 && longitude in -180.0..180.0
    }
}
