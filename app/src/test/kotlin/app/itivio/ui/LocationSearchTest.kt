package app.itivio.ui

import android.app.Application
import android.os.Looper
import androidx.activity.BackEventCompat
import androidx.activity.OnBackPressedDispatcher
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SearchBarState
import androidx.compose.material3.SearchBarValue
import androidx.compose.material3.rememberSearchBarState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import app.itivio.domain.Departure
import app.itivio.domain.GeoPoint
import app.itivio.domain.Line
import app.itivio.domain.LocationKind
import app.itivio.domain.SavedPlaces
import app.itivio.domain.Stop
import app.itivio.domain.StopTime
import app.itivio.domain.TransitMode
import app.itivio.ui.common.UserLocation
import app.itivio.ui.nearby.StopDepartures
import app.itivio.ui.nearby.toLocation
import app.itivio.ui.planner.Endpoint
import app.itivio.ui.search.LocationSearchView
import app.itivio.ui.search.SavedPlacesViewModel
import app.itivio.ui.search.highlightMatch
import app.itivio.ui.search.SearchViewModel
import app.itivio.ui.theme.ItivioTheme
import java.time.Duration
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@OptIn(ExperimentalMaterial3Api::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class LocationSearchTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun `suggestions with blank and repeated IDs remain selectable`() {
        val locations = listOf("First address", "Second address", "Third address", "Fourth address").mapIndexed { index, name ->
            FakeRoutingRepository.location(name).copy(
                id = if (index < 2) "" else "my-location",
                kind = LocationKind.ADDRESS,
            )
        }
        val repository = FakeRoutingRepository().apply { searchResult = { locations } }
        val viewModel = SearchViewModel(repository, UserLocation())
        val places = FakePlacesRepository()
        val placesViewModel = SavedPlacesViewModel(places)
        var picked: Endpoint? = null

        compose.setContent {
            ItivioTheme(dynamicColor = false) {
                val state = rememberSearchBarState()
                val text = rememberTextFieldState("59 Rue de la République")
                LaunchedEffect(Unit) { state.animateToExpanded() }
                LocationSearchView(
                    state, text, "Destination", offerMyLocation = true, onPick = { picked = it },
                    viewModel = viewModel, places = placesViewModel,
                )
            }
        }

        compose.waitUntil(5_000) {
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(350))
            repository.searches.isNotEmpty()
        }
        locations.forEach { compose.onNodeWithText(it.name).assertIsDisplayed() }
        compose.onNodeWithText(locations[1].name).performClick()
        compose.runOnIdle {
            assertEquals(Endpoint.Place(locations[1]), picked)
            assertEquals(listOf(locations[1]), places.saved.value.recents)
        }
    }

    @Test
    fun `an empty query shows saved places and can clear recent searches`() {
        val home = FakeRoutingRepository.location("Rue de Rivoli 12")
        val favorite = FakeRoutingRepository.location("Alexanderplatz", stopId = "s1")
        val recent = FakeRoutingRepository.location("Tempelhofer Feld")
        val places = FakePlacesRepository(SavedPlaces(home = home, favorites = listOf(favorite), recents = listOf(recent)))
        var picked: Endpoint? = null
        showSearch(places) { picked = it }

        compose.onNodeWithText("Home").assertIsDisplayed()
        compose.onNodeWithText(home.name).assertIsDisplayed()
        compose.onNodeWithText(favorite.name).assertIsDisplayed()
        compose.onNodeWithText(recent.name).assertIsDisplayed()

        compose.onNodeWithContentDescription("Clear recent searches").performClick()
        compose.onNodeWithText(recent.name).assertDoesNotExist()
        compose.onNodeWithText(favorite.name).performClick()
        compose.runOnIdle {
            assertEquals(Endpoint.Place(favorite), picked)
            // Saved places are not search history.
            assertTrue(places.saved.value.recents.isEmpty())
        }
    }

    @Test
    fun `the place menu adds a favorite and sets home`() {
        val recent = FakeRoutingRepository.location("Tempelhofer Feld")
        val places = FakePlacesRepository(SavedPlaces(recents = listOf(recent)))
        showSearch(places) {}

        compose.onNodeWithContentDescription("More options for ${recent.name}").performClick()
        compose.onNodeWithText("Add to favorites").performClick()
        // The place is now in the favorites and the recent searches; both rows have a menu.
        compose.onAllNodesWithContentDescription("More options for ${recent.name}")[0].performClick()
        compose.onNodeWithText("Set as home").performClick()

        compose.runOnIdle {
            assertEquals(listOf(recent), places.saved.value.favorites)
            assertEquals(recent, places.saved.value.home)
        }
    }

    @Test
    fun `a set home row makes the next pick the home and keeps the search open`() {
        val recent = FakeRoutingRepository.location("Tempelhofer Feld")
        val places = FakePlacesRepository(SavedPlaces(recents = listOf(recent)))
        var picked: Endpoint? = null
        showSearch(places) { picked = it }

        compose.onNodeWithText("Set home").performClick()
        compose.onNodeWithText(recent.name).performClick()

        compose.runOnIdle {
            assertEquals(recent, places.saved.value.home)
            assertEquals(null, picked)
        }
        compose.onNodeWithText("Home").assertIsDisplayed()
    }

    @Test
    fun `the match of the query is bold and case is ignored`() {
        val name = highlightMatch("Place de la Nation", "nation")
        assertEquals("Place de la Nation", name.text)
        assertEquals(listOf(12 to 18), name.spanStyles.map { it.start to it.end })
        assertTrue(highlightMatch("Nation", "Bastille").spanStyles.isEmpty())
    }

    @Test
    fun `nearby stops are the three nearest and a saved stop is listed once`() {
        fun stop(name: String, meters: Double) = StopDepartures(
            name,
            listOf(Departure(Stop(name, GeoPoint(0.0, 0.0), stationId = name), Line("U2"), TransitMode.SUBWAY, "Ruhleben", StopTime(Instant.EPOCH), false, "t")),
            meters,
        )
        val saved = stop("Saved", 10.0)
        val near = stop("Near", 50.0).toLocation()!!
        val places = FakePlacesRepository(SavedPlaces(favorites = listOf(saved.toLocation()!!)))
        var picked: Endpoint? = null
        showSearch(places, nearby = listOf(stop("Far", 900.0), stop("Last", 1200.0), stop("Middle", 300.0), saved, stop("Near", 50.0))) {
            picked = it
        }

        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Saved"))
        compose.onAllNodesWithText("Saved").assertCountEquals(1)
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Near"))
        compose.onNodeWithText("Near").performClick()
        compose.runOnIdle {
            assertEquals(Endpoint.Place(near), picked)
            assertTrue(places.saved.value.recents.isEmpty())
        }
    }

    @Test
    fun `a back during the collapse reaches the screen beneath`() {
        val viewModel = SearchViewModel(FakeRoutingRepository(), UserLocation())
        val placesViewModel = SavedPlacesViewModel(FakePlacesRepository())
        lateinit var back: OnBackPressedDispatcher
        var search: SearchBarState? = null
        var beneath = 0
        compose.setContent {
            back = checkNotNull(LocalOnBackPressedDispatcherOwner.current).onBackPressedDispatcher
            ItivioTheme(dynamicColor = false) {
                BackHandler { beneath += 1 }
                val state = rememberSearchBarState()
                val text = rememberTextFieldState()
                LaunchedEffect(Unit) { state.animateToExpanded() }
                search = state
                LocationSearchView(
                    state, text, "Destination", offerMyLocation = false, onPick = {},
                    viewModel = viewModel, places = placesViewModel,
                )
            }
        }
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false

        compose.runOnIdle {
            back.dispatchOnBackStarted(BackEventCompat(0f, 0f, 0f, BackEventCompat.EDGE_LEFT))
            back.dispatchOnBackProgressed(BackEventCompat(0f, 0f, 0.5f, BackEventCompat.EDGE_LEFT))
        }
        compose.runOnIdle { back.onBackPressed() }
        compose.mainClock.advanceTimeBy(64)
        compose.runOnIdle {
            val state = checkNotNull(search)
            assertEquals(SearchBarValue.Collapsed, state.targetValue)
            assertTrue(state.progress > 0f)
            assertEquals(0, beneath)
        }

        compose.runOnIdle { back.onBackPressed() }
        compose.runOnIdle { assertEquals(1, beneath) }
    }

    private fun showSearch(places: FakePlacesRepository, nearby: List<StopDepartures> = emptyList(), onPick: (Endpoint) -> Unit) {
        val viewModel = SearchViewModel(FakeRoutingRepository(), UserLocation())
        val placesViewModel = SavedPlacesViewModel(places)
        compose.setContent {
            ItivioTheme(dynamicColor = false) {
                val state = rememberSearchBarState()
                val text = rememberTextFieldState()
                LaunchedEffect(Unit) { state.animateToExpanded() }
                LocationSearchView(
                    state, text, "Destination", offerMyLocation = false, onPick = onPick,
                    viewModel = viewModel, places = placesViewModel, nearby = nearby,
                )
            }
        }
        compose.waitForIdle()
    }
}
