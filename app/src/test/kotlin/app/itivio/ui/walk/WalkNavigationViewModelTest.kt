package app.itivio.ui.walk

import app.itivio.domain.GeoPoint
import app.itivio.domain.Journey
import app.itivio.domain.JourneyOptions
import app.itivio.domain.JourneyPage
import app.itivio.domain.Leg
import app.itivio.domain.RoutingException
import app.itivio.domain.Stop
import app.itivio.domain.StopTime
import app.itivio.domain.TransitMode
import app.itivio.domain.WalkFix
import app.itivio.domain.WalkPhase
import app.itivio.fixtures.FakeRoutingRepository
import app.itivio.fixtures.MainDispatcherRule
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import java.time.Instant

@OptIn(ExperimentalCoroutinesApi::class)
class WalkNavigationViewModelTest {
    @get:Rule val main = MainDispatcherRule()

    private val repository = FakeRoutingRepository()
    private var elapsed = 1_000L
    private val viewModel by lazy { WalkNavigationViewModel(repository) { elapsed } }

    private fun point(x: Int, y: Int = 0) = GeoPoint(y / 111_320.0, x / 111_320.0)
    private val time = StopTime(Instant.parse("2026-11-14T21:00:00Z"))
    private val end = Stop("Station", point(200), stopId = "station")
    private val start = Stop("Start", point(0), stopId = "start")
    private val planned = Leg.Street(TransitMode.WALK, start, end, time, time, listOf(start.point, end.point), 200.0)
    private val key = WalkSessionKey("journey", 0, start.stopId, start.point, end.stopId, end.point,
        planned.geometry, planned.steps, JourneyOptions(wheelchair = true))
    private val here = point(70, 30)

    private fun walk(from: GeoPoint = here, mode: TransitMode = TransitMode.WALK, to: Stop = end) =
        planned.copy(mode = mode, from = Stop("", from), to = to, geometry = listOf(from, to.point))

    private fun page(vararg legs: List<Leg>) =
        JourneyPage(legs.mapIndexed { i, it -> Journey("j$i", it, time, time, 0) })

    private fun fix(point: GeoPoint, seconds: Long = 1, activeKey: WalkSessionKey = key) {
        elapsed += seconds * 1_000
        viewModel.location(activeKey, WalkFix(point, elapsed, 5.0))
    }

    private fun deviate() {
        viewModel.open(key, planned)
        repeat(6) { fix(here) }
    }

    @Test
    fun `confirmed deviation replaces only this walk and keeps its destination and accessibility option`() = runTest(main.dispatcher) {
        repository.planResult = { page(listOf(walk(mode = TransitMode.BIKE)), listOf(walk())) }
        deviate()
        runCurrent()

        val request = repository.plans.single()
        assertEquals(here, request.from.point)
        assertEquals("station", request.to.stopId)
        assertEquals(end.point, request.to.point)
        assertEquals(key.options, request.options)
        assertNull(request.time)
        assertEquals(walk(), viewModel.walk.value?.leg)
    }

    @Test
    fun `offline keeps the plan and retries only on fresh fixes at least twenty seconds apart`() = runTest(main.dispatcher) {
        repository.planResult = { throw RoutingException.Offline() }
        deviate()
        runCurrent()
        assertEquals(planned, viewModel.walk.value?.leg)
        repeat(19) { fix(here); runCurrent() }
        assertEquals(1, repository.plans.size)
        fix(here)
        runCurrent()
        assertEquals(2, repository.plans.size)

        elapsed += 8_000
        advanceTimeBy(8_001)
        assertEquals(WalkPhase.LOCATING, viewModel.walk.value?.progress?.phase)
        assertNull(viewModel.walk.value?.progress?.fix)
        advanceTimeBy(60_000)
        assertEquals(2, repository.plans.size)
    }

    @Test
    fun `backgrounding prevents publication even if a response ignores cancellation`() = runTest(main.dispatcher) {
        val response = CompletableDeferred<JourneyPage>()
        repository.planResult = { withContext(NonCancellable) { response.await() } }
        deviate()
        runCurrent()
        viewModel.pause(key)
        response.complete(page(listOf(walk())))
        runCurrent()
        assertEquals(planned, viewModel.walk.value?.leg)
        assertEquals(WalkPhase.LOCATING, viewModel.walk.value?.progress?.phase)
        viewModel.open(key, planned)
        fix(here)
        runCurrent()
        assertEquals(1, repository.plans.size)
    }

    @Test
    fun `returning to the route cancels a pending reroute`() = runTest(main.dispatcher) {
        val response = CompletableDeferred<JourneyPage>()
        repository.planResult = { withContext(NonCancellable) { response.await() } }
        deviate()
        runCurrent()
        for (y in 25 downTo 0 step 5) fix(point(70, y))
        assertEquals(WalkPhase.GUIDING, viewModel.walk.value?.progress?.phase)
        response.complete(page(listOf(walk())))
        runCurrent()
        assertEquals(planned, viewModel.walk.value?.leg)
    }

    @Test
    fun `a band fix while off route keeps a pending reroute and accepts its response`() = runTest(main.dispatcher) {
        val response = CompletableDeferred<JourneyPage>()
        repository.planResult = { withContext(NonCancellable) { response.await() } }
        deviate()
        runCurrent()
        fix(point(70, 15))
        fix(point(70, 12))
        assertEquals(WalkPhase.OFF_ROUTE, viewModel.walk.value?.progress?.phase)
        assertEquals(12.0, viewModel.walk.value?.progress?.deviationMeters ?: -1.0, 0.5)
        assertEquals(1, repository.plans.size)
        response.complete(page(listOf(walk())))
        runCurrent()
        assertEquals(walk(), viewModel.walk.value?.leg)
    }

    @Test
    fun `a new platform or leg index clears earlier results and evidence`() = runTest(main.dispatcher) {
        repository.planResult = { page(listOf(walk())) }
        deviate()
        runCurrent()
        assertEquals(walk(), viewModel.walk.value?.leg)

        val platform = end.copy(point = point(200, 30), stopId = "platform")
        val revised = planned.copy(to = platform, geometry = listOf(start.point, platform.point))
        val revisedKey = key.copy(to = platform.point, toStopId = platform.stopId, geometry = revised.geometry)
        viewModel.open(revisedKey, revised)
        assertEquals(revised, viewModel.walk.value?.leg)
        assertEquals(WalkPhase.LOCATING, viewModel.walk.value?.progress?.phase)

        viewModel.open(key.copy(legIndex = 2), planned)
        fix(here, activeKey = key)
        assertEquals(2, viewModel.walk.value?.key?.legIndex)
        assertNull(viewModel.walk.value?.progress?.fix)
    }

    @Test
    fun `a delayed response from a location left behind is discarded`() = runTest(main.dispatcher) {
        val response = CompletableDeferred<JourneyPage>()
        repository.planResult = { response.await() }
        deviate()
        runCurrent()
        for (y in 35..85 step 5) fix(point(70, y))
        response.complete(page(listOf(walk())))
        runCurrent()
        assertEquals(planned, viewModel.walk.value?.leg)
    }

    @Test
    fun `an empty path or a path that ends at a different stop does not replace the walk`() = runTest(main.dispatcher) {
        val wrongEnd = end.copy(point = point(500, 500))
        repository.planResult = { page(listOf(walk().copy(geometry = emptyList())), listOf(walk(to = wrongEnd))) }
        deviate()
        runCurrent()
        assertEquals(planned, viewModel.walk.value?.leg)
    }
}
