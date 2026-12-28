package app.itivio.ui.itinerary

import app.itivio.domain.*
import app.itivio.fixtures.FakeRoutingRepository
import app.itivio.fixtures.MainDispatcherRule
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import java.time.Instant

@OptIn(ExperimentalCoroutinesApi::class)
class TrainSelectionViewModelTest {
    @get:Rule val main = MainDispatcherRule()
    private val repository = FakeRoutingRepository()
    private val base = Instant.parse("2026-11-13T15:30:00Z")
    private fun at(minutes: Long) = StopTime(base.plusSeconds(minutes * 60))
    private fun stop(id: String, departure: Long? = null, arrival: Long? = null) =
        Stop(id, GeoPoint(48.0, 2.0), id, departure = departure?.let(::at), arrival = arrival?.let(::at))
    private val line = Line("A", id = "rer-a")
    private val ride = Leg.Transit(TransitMode.RAIL, stop("a", departure = 20), stop("b", arrival = 33), at(20), at(33),
        emptyList(), line, "Boissy", "original", emptyList())
    private val plan = Journey("j", listOf(ride), at(20), at(33), 0)
    private val departure = Departure(stop("a"), line, TransitMode.RAIL, "Chessy", at(4), false, "alternative", tripCode = "QIKI22")
    private fun trip(start: Long, end: Long) = Trip(listOf(stop("a", departure = start), stop("b", arrival = end)))
    private val viewModel by lazy { TripTrackerViewModel(repository) { base } }

    @Test fun `selection updates tracker identity and reset restores original train`() = runTest(main.dispatcher) {
        repository.tripResult = { if (it == "alternative") trip(4, 17) else trip(20, 33) }
        viewModel.journey.launchIn(backgroundScope)
        viewModel.show(plan)
        runCurrent()
        viewModel.selectDeparture(0, departure)
        runCurrent()
        assertEquals("alternative", (viewModel.journey.value!!.legs[0] as Leg.Transit).tripId)
        assertEquals(at(17), viewModel.journey.value!!.arrival)
        assertEquals(setOf(0), viewModel.selection.value.changedLegs)
        assertNull(viewModel.selection.value.loadingLeg)
        repository.tripCalls.clear()
        advanceTimeBy(TripTrackerViewModel.REFRESH_MILLIS)
        runCurrent()
        assertEquals(listOf("alternative"), repository.tripCalls)
        viewModel.resetTrain(0)
        runCurrent()
        assertEquals("original", (viewModel.journey.value!!.legs[0] as Leg.Transit).tripId)
        assertTrue(viewModel.selection.value.changedLegs.isEmpty())
    }

    @Test fun `selecting another visit of the same trip can be reset`() = runTest(main.dispatcher) {
        repository.tripResult = {
            Trip(listOf(stop("a", departure = 4), stop("b", arrival = 17), stop("a", departure = 20), stop("b", arrival = 33)))
        }
        viewModel.journey.launchIn(backgroundScope)
        viewModel.show(plan)
        runCurrent()

        viewModel.selectDeparture(0, departure.copy(tripId = ride.tripId))
        runCurrent()
        assertEquals(at(4), viewModel.journey.value!!.legs[0].start)
        assertEquals(setOf(0), viewModel.selection.value.changedLegs)

        viewModel.resetTrain(0)
        runCurrent()
        assertEquals(at(20), viewModel.journey.value!!.legs[0].start)
        assertTrue(viewModel.selection.value.changedLegs.isEmpty())
    }

    @Test fun `a changed train moves later legs to the first connection and reset restores them`() = runTest(main.dispatcher) {
        val bus = Line("B", id = "bus-b")
        val transfer = Leg.Street(TransitMode.WALK, stop("b"), stop("c"), at(33), at(38), emptyList(), 300.0)
        val second = Leg.Transit(TransitMode.BUS, stop("c", departure = 40), stop("d", arrival = 55), at(40), at(55),
            emptyList(), bus, "End", "second", emptyList())
        val twoLegs = Journey("j2", listOf(ride, transfer, second), at(20), at(55), 1)
        repository.tripResult = { id ->
            when (id) {
                "alternative" -> trip(4, 17)
                "early-bus" -> Trip(listOf(stop("c", departure = 25), stop("d", arrival = 40)))
                "second" -> Trip(listOf(stop("c", departure = 40), stop("d", arrival = 55)))
                else -> trip(20, 33)
            }
        }
        repository.lineResult = {
            listOf(
                Departure(stop("c"), bus, TransitMode.BUS, "End", at(23), true, "gone"),
                Departure(stop("c"), bus, TransitMode.BUS, "End", at(25), false, "early-bus"),
            )
        }
        viewModel.journey.launchIn(backgroundScope)
        viewModel.show(twoLegs)
        runCurrent()

        viewModel.selectDeparture(0, departure)
        runCurrent()
        assertEquals(listOf("c" to base.plusSeconds(22 * 60)), repository.lineCalls)
        assertEquals("early-bus", (viewModel.journey.value!!.legs[2] as Leg.Transit).tripId)
        assertEquals(at(40), viewModel.journey.value!!.arrival)
        assertEquals(setOf(0, 2), viewModel.selection.value.changedLegs)
        assertNull(viewModel.journey.value!!.missedConnectionIndex)
        assertNull(viewModel.selection.value.loadingLeg)

        viewModel.resetTrain(0)
        runCurrent()
        assertEquals(listOf("original", "second"), viewModel.journey.value!!.legs.filterIsInstance<Leg.Transit>().map { it.tripId })
        assertTrue(viewModel.selection.value.changedLegs.isEmpty())

        // A late planned train misses the planned connection, so reset takes the next one.
        repository.lineResult = { listOf(Departure(stop("c"), bus, TransitMode.BUS, "End", at(50), false, "late-bus")) }
        val tripResult = repository.tripResult
        repository.tripResult = { id ->
            when (id) {
                "original" -> trip(20, 37)
                "late-bus" -> Trip(listOf(stop("c", departure = 50), stop("d", arrival = 65)))
                else -> tripResult(id)
            }
        }
        viewModel.selectDeparture(0, departure)
        runCurrent()
        viewModel.resetTrain(0)
        runCurrent()
        assertEquals(listOf("original", "late-bus"), viewModel.journey.value!!.legs.filterIsInstance<Leg.Transit>().map { it.tripId })
        assertEquals(setOf(2), viewModel.selection.value.changedLegs)
        assertNull(viewModel.journey.value!!.missedConnectionIndex)
    }

    @Test fun `reset restores walking directions when original platforms are confirmed`() = runTest(main.dispatcher) {
        val geometry = listOf(GeoPoint(48.0, 2.0), GeoPoint(48.001, 2.001))
        val from = ride.from.copy(stationId = "station-a")
        val walk = Leg.Street(TransitMode.WALK, stop("origin"), from, at(18), at(20), geometry, 90.0)
        val original = plan.copy(legs = listOf(walk, ride.copy(from = from)), departure = at(18))
        repository.tripResult = { id ->
            if (id == "alternative") Trip(listOf(stop("other-platform", departure = 4).copy(stationId = "station-a"), stop("b", arrival = 17)))
            else Trip(listOf(from, stop("b", arrival = 33)))
        }
        viewModel.journey.launchIn(backgroundScope)
        viewModel.show(original)
        runCurrent()
        viewModel.selectDeparture(1, departure.copy(stop = from))
        runCurrent()
        assertTrue(viewModel.journey.value!!.legs[0].geometry.isEmpty())
        assertEquals(setOf(1), viewModel.selection.value.platformChangedLegs)
        viewModel.resetTrain(1)
        runCurrent()
        assertEquals(geometry, viewModel.journey.value!!.legs[0].geometry)
        assertTrue(viewModel.selection.value.platformChangedLegs.isEmpty())
    }

    @Test fun `network failure and incompatible trip keep the current train`() = runTest(main.dispatcher) {
        viewModel.journey.launchIn(backgroundScope)
        viewModel.show(plan)
        runCurrent()
        repository.tripResult = { throw RoutingException.Offline() }
        viewModel.selectDeparture(0, departure)
        runCurrent()
        assertEquals(plan, viewModel.journey.value)
        assertEquals(0, viewModel.selection.value.failedLeg)
        assertEquals(departure, viewModel.selection.value.failedDeparture)
        repository.tripResult = { Trip(emptyList()) }
        viewModel.selectDeparture(0, departure)
        runCurrent()
        assertEquals(plan, viewModel.journey.value)
        assertEquals(0, viewModel.selection.value.failedLeg)
        assertNull(viewModel.selection.value.loadingLeg)
    }

    @Test fun `cancelled departures and missing trip IDs cannot be selected`() = runTest(main.dispatcher) {
        viewModel.journey.launchIn(backgroundScope)
        viewModel.show(plan)
        runCurrent()
        repository.tripCalls.clear()
        viewModel.selectDeparture(0, departure.copy(cancelled = true))
        viewModel.selectDeparture(0, departure.copy(tripId = null))
        runCurrent()
        assertTrue(repository.tripCalls.isEmpty())
        assertTrue(viewModel.selection.value.changedLegs.isEmpty())
    }

    @Test fun `latest selection cancels a pending switch`() = runTest(main.dispatcher) {
        viewModel.journey.launchIn(backgroundScope)
        viewModel.show(plan)
        runCurrent()
        val pending = CompletableDeferred<Trip>()
        repository.tripResult = { if (it == "alternative") pending.await() else trip(6, 19) }
        viewModel.selectDeparture(0, departure)
        runCurrent()
        assertEquals(0, viewModel.selection.value.loadingLeg)
        viewModel.selectDeparture(0, departure.copy(tripId = "newest", time = at(6)))
        runCurrent()
        pending.complete(trip(4, 17))
        runCurrent()
        assertEquals("newest", (viewModel.journey.value!!.legs[0] as Leg.Transit).tripId)
    }

    @Test fun `showing a different plan cancels selection and clears overrides`() = runTest(main.dispatcher) {
        viewModel.journey.launchIn(backgroundScope)
        viewModel.show(plan)
        runCurrent()
        val pending = CompletableDeferred<Trip>()
        repository.tripResult = { if (it == "alternative") pending.await() else Trip(emptyList()) }
        viewModel.selectDeparture(0, departure)
        runCurrent()
        val other = plan.copy(id = "other")
        viewModel.show(other)
        runCurrent()
        pending.complete(trip(4, 17))
        runCurrent()
        assertEquals(other, viewModel.journey.value)
        assertNull(viewModel.selection.value.loadingLeg)
        assertTrue(viewModel.selection.value.changedLegs.isEmpty())
    }

    @Test fun `returning from background keeps the selected train`() = runTest(main.dispatcher) {
        repository.tripResult = { if (it == "alternative") trip(4, 17) else trip(20, 33) }
        val collector = viewModel.journey.launchIn(backgroundScope)
        viewModel.show(plan)
        runCurrent()
        viewModel.selectDeparture(0, departure)
        runCurrent()
        collector.cancel()
        advanceTimeBy(5_001)
        runCurrent()
        viewModel.show(plan)
        viewModel.journey.launchIn(backgroundScope)
        runCurrent()
        assertEquals("alternative", (viewModel.journey.value!!.legs[0] as Leg.Transit).tripId)
        assertEquals(setOf(0), viewModel.selection.value.changedLegs)
    }
}
