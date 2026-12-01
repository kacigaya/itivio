package app.itivio.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WalkNavigationTest {
    private fun point(x: Int, y: Int = 0) = GeoPoint(y / 111_320.0, x / 111_320.0)
    private val straight = WalkRoute.of(emptyList(), listOf(point(0), point(200)))

    private class Trace(route: WalkRoute, destination: GeoPoint) {
        val navigation = WalkNavigation(route, destination)
        val phase get() = navigation.progress.phase
        val along get() = navigation.progress.alongMeters
        private var time = 1_000L

        fun fix(
            point: GeoPoint,
            seconds: Long = 1,
            accuracy: Double? = 5.0,
            speed: Double? = null,
            ageMillis: Long = 0,
            course: Double? = null,
        ) {
            time += seconds * 1_000
            navigation.update(WalkFix(point, time - ageMillis, accuracy, speed, courseDegrees = course, courseAccuracy = 10.0), time)
        }
    }

    private fun trace(route: WalkRoute = straight, destination: GeoPoint = route.points.last()) = Trace(route, destination)

    @Test
    fun `walking from the middle at different speeds updates progress and confirms arrival`() {
        val trace = trace()
        trace.fix(point(80))
        trace.fix(point(82))
        assertEquals(WalkPhase.GUIDING, trace.phase)
        assertEquals(82.0, trace.along, 0.1)
        for (x in 83..120) trace.fix(point(x))
        for (x in 122..188 step 2) trace.fix(point(x))
        assertEquals(188.0, trace.along, 5.0)
        assertEquals(WalkPhase.GUIDING, trace.phase)
        trace.fix(point(192))
        trace.fix(point(196))
        assertEquals(WalkPhase.ARRIVED, trace.phase)
        trace.fix(point(209), seconds = 5)
        assertEquals(WalkPhase.ARRIVED, trace.phase)
    }

    @Test
    fun `stationary traffic stop and crossing preserve progress until the walker moves along the route`() {
        val trace = trace()
        repeat(2) { trace.fix(point(70)) }
        repeat(180) { trace.fix(point(70 + it % 11 - 5, it % 7 - 3), speed = 0.0) }
        assertEquals(70.0, trace.along, 0.1)
        for (y in 1..12) trace.fix(point(70, y))
        for (y in 11 downTo 0) trace.fix(point(70, y))
        assertEquals(WalkPhase.GUIDING, trace.phase)
        assertEquals(70.0, trace.along, 0.1)
    }

    @Test
    fun `brief detour stays guided and a sustained parallel street holds progress until rejoin`() {
        val trace = trace()
        repeat(2) { trace.fix(point(40)) }
        for (y in listOf(8, 16, 21, 16, 8, 0)) trace.fix(point(40, y))
        assertEquals(WalkPhase.GUIDING, trace.phase)
        for (y in 0..25 step 5) trace.fix(point(40, y))
        for (x in 42..46 step 2) trace.fix(point(x, 25))
        assertEquals(WalkPhase.GUIDING, trace.phase)
        trace.fix(point(50, 25))
        assertEquals(WalkPhase.OFF_ROUTE, trace.phase)
        assertEquals(40.0, trace.along, 0.1)
        for (y in 20 downTo 0 step 5) trace.fix(point(60, y))
        assertEquals(WalkPhase.GUIDING, trace.phase)
        assertEquals(60.0, trace.along, 0.1)
    }

    @Test
    fun `crossing a later segment does not skip the intervening turns`() {
        val path = WalkRoute.of(emptyList(), listOf(point(0), point(100), point(100, 80), point(45, 80), point(45, -40)))
        val trace = trace(path)
        repeat(2) { trace.fix(point(0)) }
        for (x in 2..46 step 2) trace.fix(point(x, if (x == 46) 3 else 0))
        val independentNearest = requireNotNull(path.match(point(46, 3))).alongMeters
        assertTrue(independentNearest - trace.along > 200.0)
        assertEquals(46.0, trace.along, 5.0)
        assertEquals(WalkPhase.GUIDING, trace.phase)
    }

    @Test
    fun `movement resolves nearby opposite branches when opening a walk midroute`() {
        val path = WalkRoute.of(emptyList(), listOf(point(0), point(200), point(200, 6), point(0, 6)))
        val trace = trace(path)
        repeat(3) { trace.fix(point(100, 3), accuracy = 8.0) }
        assertEquals(WalkPhase.LOCATING, trace.phase)
        for (x in 98 downTo 72 step 2) trace.fix(point(x, 3), accuracy = 8.0)
        assertEquals(WalkPhase.GUIDING, trace.phase)
        assertTrue(trace.along > 300.0)
    }

    @Test
    fun `missing a turn needs sustained evidence before leaving the route`() {
        val corner = WalkRoute.of(emptyList(), listOf(point(0), point(80), point(80, 100)))
        val trace = trace(corner)
        repeat(2) { trace.fix(point(70)) }
        for (x in 72..104 step 2) trace.fix(point(x))
        assertEquals(WalkPhase.GUIDING, trace.phase)
        trace.fix(point(106))
        trace.fix(point(108))
        assertEquals(WalkPhase.OFF_ROUTE, trace.phase)
        assertEquals(80.0, trace.along, 5.0)
    }

    @Test
    fun `band fixes while off route keep the deviation and rejoin across the band`() {
        val trace = trace()
        repeat(2) { trace.fix(point(40)) }
        for (y in 20..48 step 4) trace.fix(point(40, y))
        assertEquals(WalkPhase.OFF_ROUTE, trace.phase)
        assertEquals(48.0, trace.navigation.progress.deviationMeters ?: -1.0, 0.5)
        trace.fix(point(40, 32))
        trace.fix(point(40, 24))
        trace.fix(point(40, 15))
        assertEquals(WalkPhase.OFF_ROUTE, trace.phase)
        assertEquals(15.0, trace.navigation.progress.deviationMeters ?: -1.0, 0.5)
        trace.fix(point(40, 8))
        trace.fix(point(40, 12))
        trace.fix(point(40, 8))
        assertEquals(WalkPhase.GUIDING, trace.phase)
        assertNull(trace.navigation.progress.deviationMeters)
        assertEquals(40.0, trace.along, 0.1)
    }

    @Test
    fun `a shortcut can rejoin far ahead after leaving the route`() {
        val path = WalkRoute.of(emptyList(), listOf(point(0), point(100), point(100, 70), point(0, 70)))
        val trace = trace(path)
        repeat(2) { trace.fix(point(20)) }
        for (y in 2..70 step 2) trace.fix(point(20, y))
        assertEquals(WalkPhase.GUIDING, trace.phase)
        assertEquals(250.0, trace.along, 5.0)
    }

    @Test
    fun `turning back updates remaining distance and asks the walker to turn around`() {
        val trace = trace()
        repeat(2) { trace.fix(point(90)) }
        for (x in 88 downTo 56 step 2) trace.fix(point(x))
        assertTrue(trace.navigation.progress.backtracking)
        assertEquals(56.0, trace.along, 5.0)
        for (x in 58..76 step 2) trace.fix(point(x))
        assertFalse(trace.navigation.progress.backtracking)
    }

    @Test
    fun `bad fixes and a teleport cannot advance or complete a walk`() {
        val trace = trace()
        repeat(2) { trace.fix(point(40)) }
        trace.fix(point(200))
        trace.fix(point(200), accuracy = 90.0)
        trace.fix(point(200), accuracy = null)
        trace.fix(point(200), ageMillis = 10_000)
        assertEquals(40.0, trace.along, 0.1)
        assertEquals(point(40), trace.navigation.progress.fix?.point)
        trace.navigation.pause()
        assertEquals(WalkPhase.LOCATING, trace.phase)
        assertEquals(40.0, trace.along, 0.1)
        assertNull(trace.navigation.progress.fix)
    }

    @Test
    fun `resume acquires the current branch instead of restoring a nearby old branch`() {
        val path = WalkRoute.of(emptyList(), listOf(point(0), point(200), point(200, 6), point(0, 6)))
        val trace = trace(path)
        repeat(2) { trace.fix(point(20)) }
        assertEquals(20.0, trace.along, 0.1)
        trace.navigation.pause()
        trace.fix(point(30, 6), seconds = 30)
        assertEquals(WalkPhase.LOCATING, trace.phase)
        trace.fix(point(28, 6))
        assertEquals(WalkPhase.GUIDING, trace.phase)
        assertEquals(378.0, trace.along, 1.0)
    }

    @Test
    fun `reopening needs new evidence and keeps completed walks in the same session`() {
        val trace = trace()
        repeat(4) { trace.fix(point(198)) }
        assertEquals(WalkPhase.ARRIVED, trace.phase)
        trace.navigation.pause()
        trace.fix(point(20))
        assertEquals(WalkPhase.ARRIVED, trace.phase)
    }

    @Test
    fun `a brief pass or a mismatched entrance cannot complete the walk`() {
        val passing = trace()
        repeat(2) { passing.fix(point(188)) }
        passing.fix(point(198))
        passing.fix(point(215), seconds = 4)
        assertEquals(WalkPhase.GUIDING, passing.phase)

        val offsetDestination = trace(destination = point(200, 30))
        repeat(8) { offsetDestination.fix(point(200)) }
        assertEquals(WalkPhase.GUIDING, offsetDestination.phase)
    }
}
