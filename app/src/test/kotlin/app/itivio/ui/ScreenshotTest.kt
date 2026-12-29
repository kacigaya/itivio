package app.itivio.ui

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.rememberSearchBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import app.itivio.data.transitous.PlanResponse
import app.itivio.data.transitous.toDomain
import app.itivio.data.transitousJson
import app.itivio.domain.Alert
import app.itivio.domain.Departure
import app.itivio.domain.GeoPoint
import app.itivio.domain.Journey
import app.itivio.domain.JourneyOptions
import app.itivio.domain.Leg
import app.itivio.domain.Line
import app.itivio.domain.PlacesRepository
import app.itivio.domain.SavedPlaces
import app.itivio.domain.Stop
import app.itivio.domain.StopTime
import app.itivio.domain.ThemeMode
import app.itivio.domain.TransitMode
import app.itivio.domain.boardingVisit
import app.itivio.domain.disruptionsOf
import app.itivio.fixtures.FakePlacesRepository
import app.itivio.fixtures.FakeRoutingRepository
import app.itivio.ui.common.LoadState
import app.itivio.ui.common.UserLocation
import app.itivio.ui.disruptions.DisruptionGroups
import app.itivio.ui.disruptions.DisruptionsScreen
import app.itivio.ui.disruptions.disruptions
import app.itivio.ui.explore.ExploreScreen
import app.itivio.ui.itinerary.ItineraryScreen
import app.itivio.ui.nearby.NearbyViewModel
import app.itivio.ui.nearby.StopDepartures
import app.itivio.ui.planner.Endpoint
import app.itivio.ui.planner.PlannerState
import app.itivio.ui.results.JourneyOptionsDialog
import app.itivio.ui.results.LocalTravelClock
import app.itivio.ui.results.ResultsScreen
import app.itivio.ui.results.TravelTimeDialog
import app.itivio.ui.search.LocationSearchView
import app.itivio.ui.search.SavedPlacesViewModel
import app.itivio.ui.search.SearchViewModel
import app.itivio.ui.settings.AboutScreen
import app.itivio.ui.settings.OpenSourceLicensesScreen
import app.itivio.ui.settings.SettingsScreen
import app.itivio.ui.stop.StopScreen
import app.itivio.ui.theme.ItivioTheme
import app.itivio.ui.walk.WalkScreen
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Clock
import java.time.Instant
import java.time.ZoneId

/**
 * Compares panels without the native map in light and dark, at normal and 200% text size.
 * Reference images live in src/test/screenshots; differences go to build/outputs/roborazzi/.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "en-rUS-w411dp-h891dp-xxhdpi", application = Application::class)
open class ScreenshotTest {
    @get:Rule val compose = createComposeRule()

    private val places = FakePlacesRepository()

    @Before
    fun koin() {
        startKoin {
            modules(module {
                single { UserLocation() }
                single<app.itivio.domain.RoutingRepository> { FakeRoutingRepository() }
                single<PlacesRepository> { places }
                viewModelOf(::SearchViewModel)
                viewModelOf(::SavedPlacesViewModel)
            })
        }
    }

    @After
    fun stop() = stopKoin()

    @OptIn(ExperimentalRoborazziApi::class)
    private fun capture(name: String, prepare: () -> Unit = {}, content: @Composable () -> Unit) {
        var dark by mutableStateOf(false)
        val fontScale = RuntimeEnvironment.getFontScale()
        compose.mainClock.autoAdvance = false
        compose.setContent {
            ItivioTheme(darkTheme = dark, dynamicColor = false) {
                // Stands in for the map so sheet edges stay visible.
                val density = LocalDensity.current
                CompositionLocalProvider(
                    LocalDensity provides Density(density.density, fontScale),
                    LocalTravelClock provides Clock.fixed(t0, berlin),
                ) {
                    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceDim)) { content() }
                }
            }
        }
        prepare()
        for (theme in listOf("light", "dark")) {
            dark = theme == "dark"
            val variant = theme + if (fontScale >= 2f) "_large" else ""
            Snapshot.sendApplyNotifications()
            compose.mainClock.advanceTimeBy(1_000)
            assertNamedActions()
            compose.onRoot().captureRoboImage(
                "src/test/screenshots/${name}_$variant.png",
                roborazziOptions = RoborazziOptions(
                    compareOptions = RoborazziOptions.CompareOptions(
                        outputDirectoryPath = "build/outputs/roborazzi",
                        // ARM64 and x86_64 differ at a few antialiased edge pixels: clock hands, the avatar clip, and icons.
                        changeThreshold = when (name) {
                            "results/travel_time" -> 0.00005f
                            "settings/about" -> 0.0006f
                            else -> 0f
                        },
                    ),
                ),
            )
        }
    }

    private fun assertNamedActions() {
        fun named(node: SemanticsNode): Boolean =
            node.config.getOrNull(SemanticsProperties.ContentDescription)?.any { it.isNotBlank() } == true ||
                node.config.getOrNull(SemanticsProperties.Text)?.any { it.text.isNotBlank() } == true ||
                node.config.getOrNull(SemanticsProperties.EditableText) != null ||
                node.children.any(::named)
        val actions = compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.OnClick)).fetchSemanticsNodes()
        actions.forEach { node -> org.junit.Assert.assertTrue("Unnamed action: ${node.config}", named(node)) }
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Test
    fun search() = capture("search/search") {
        val state = rememberSearchBarState()
        val text = rememberTextFieldState()
        LaunchedEffect(Unit) { state.animateToExpanded() }
        LocationSearchView(state, text, "Destination", offerMyLocation = true, onPick = {})
    }

    @Test
    fun searchNearby() = capture("search/search_nearby") {
        val state = rememberSearchBarState()
        val text = rememberTextFieldState()
        LaunchedEffect(Unit) { state.animateToExpanded() }
        // The fixture stops have no IDs; a nearby stop needs one to be a place.
        val nearby = sampleDepartures.map { group ->
            group.copy(departures = group.departures.map { it.copy(stop = it.stop.copy(stopId = group.name)) })
        }
        LocationSearchView(state, text, "Destination", offerMyLocation = false, onPick = {}, nearby = nearby)
    }

    @Test
    fun explore() = capture("home/explore") {
        ExploreScreen(
            wide = false, locationGranted = false, nearby = LoadState.Idle, now = t0,
            disruptions = LoadState.Ready(DisruptionGroups()),
            onRequestLocation = {}, onRecenter = {}, onRetryNearby = {}, onDestination = {}, onStop = {}, onSettings = {},
        )
    }

    /** A wide window keeps its Disruptions page, so its home has one list with a title. */
    @Test
    fun exploreWide() = capture("home/explore_wide") {
        ExploreScreen(
            wide = true, locationGranted = true, nearby = LoadState.Ready(sampleDepartures), now = t0,
            onRequestLocation = {}, onRecenter = {}, onRetryNearby = {}, onDestination = {}, onStop = {}, onSettings = {},
        )
    }

    @Test
    fun homeDisruptions() = capture(
        "home/home_disruptions",
        prepare = {
            // A semantics action leaves no touch ripple in the image.
            compose.onNodeWithText("Disruptions").performSemanticsAction(SemanticsActions.OnClick)
            compose.mainClock.advanceTimeBy(2_000)
        },
    ) {
        ExploreScreen(
            wide = false, locationGranted = true, nearby = LoadState.Ready(sampleDepartures), now = t0,
            disruptions = LoadState.Ready(sampleDisruptions()),
            onRequestLocation = {}, onRecenter = {}, onRetryNearby = {}, onDestination = {}, onStop = {}, onSettings = {},
        )
    }

    @Test
    fun exploreSaved() {
        places.saved.value = SavedPlaces(
            home = FakeRoutingRepository.location("Rue de Rivoli 12"),
            favorites = listOf(FakeRoutingRepository.location("S+U Alexanderplatz"), FakeRoutingRepository.location("Tempelhofer Feld")),
        )
        capture("home/explore_saved") {
            ExploreScreen(
                wide = false, locationGranted = true, nearby = LoadState.Ready(sampleDepartures), now = t0,
                disruptions = LoadState.Ready(sampleDisruptions()),
                onRequestLocation = {}, onRecenter = {}, onRetryNearby = {}, onDestination = {}, onStop = {}, onSettings = {},
                shortcutTimes = mapOf(app.itivio.domain.Shortcut.HOME to java.time.Duration.ofMinutes(32)),
            )
        }
    }

    @Test
    fun nearby() = capture("home/nearby") {
        ExploreScreen(
            wide = false, locationGranted = true, nearby = LoadState.Ready(sampleDepartures), now = t0,
            disruptions = LoadState.Ready(DisruptionGroups()),
            onRequestLocation = {}, onRecenter = {}, onRetryNearby = {}, onDestination = {}, onStop = {}, onSettings = {},
        )
    }

    @Test
    fun homeScrolled() = capture(
        "home/home_scrolled",
        prepare = {
            compose.onNode(
                SemanticsMatcher.keyIsDefined(SemanticsActions.ScrollToIndex) and
                    SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange) and
                    hasAnyDescendant(hasText("Alexanderplatz", substring = true)),
            ).performSemanticsAction(SemanticsActions.ScrollToIndex) { it(2) }
            compose.mainClock.advanceTimeBy(2_000)
        },
    ) {
        ExploreScreen(
            wide = false, locationGranted = true, now = t0,
            nearby = LoadState.Ready((1..3).flatMap { round -> sampleDepartures.map { it.renamed("${it.name} $round") } }),
            disruptions = LoadState.Ready(DisruptionGroups()),
            onRequestLocation = {}, onRecenter = {}, onRetryNearby = {}, onDestination = {}, onStop = {}, onSettings = {},
        )
    }

    private fun StopDepartures.renamed(name: String) =
        copy(name = name, departures = departures.map { it.copy(stop = it.stop.copy(name = name)) })

    @Test
    fun nearbyLoading() = capture("home/nearby_loading") {
        ExploreScreen(
            wide = false, locationGranted = true, nearby = LoadState.Loading, now = t0,
            disruptions = LoadState.Loading,
            onRequestLocation = {}, onRecenter = {}, onRetryNearby = {}, onDestination = {}, onStop = {}, onSettings = {},
        )
    }

    @Test
    fun resultsArriveBy() = capture("results/results_arrive_by") {
        ResultsScreen(
            wide = false,
            now = t0.minusSeconds(240),
            state = PlannerState(
                optionsLoaded = true,
                destination = Endpoint.Place(FakeRoutingRepository.location("Potsdamer Platz")),
                time = t0.plusSeconds(26 * 3600),
                arriveBy = true,
                results = LoadState.Ready(sampleJourneys),
            ),
            onBack = {}, onOrigin = {}, onDestination = {}, onSwap = {}, onTime = { _, _ -> }, onOptions = {}, onSort = {},
            onSelect = {}, onOpen = {}, onRetry = {},
        )
    }

    @Test
    fun travelTimeDialog() = capture("results/travel_time") {
        TravelTimeDialog(time = null, arriveBy = false, onDismiss = {}, onConfirm = { _, _ -> })
    }

    @Test
    fun journeyOptionsDialog() = capture("results/journey_options") {
        JourneyOptionsDialog(
            options = JourneyOptions(excludedModes = setOf(TransitMode.COACH, TransitMode.FERRY), maxTransfers = 1),
            onDismiss = {},
            onConfirm = {},
        )
    }

    @Test
    fun results() = capture("results/results") {
        ResultsScreen(
            wide = false,
            now = t0.minusSeconds(240),
            state = PlannerState(
                optionsLoaded = true,
                origin = Endpoint.MyLocation,
                destination = Endpoint.Place(FakeRoutingRepository.location("Potsdamer Platz")),
                options = JourneyOptions(maxTransfers = 1),
                results = LoadState.Ready(sampleJourneys),
            ),
            onBack = {}, onOrigin = {}, onDestination = {}, onSwap = {}, onTime = { _, _ -> }, onOptions = {}, onSort = {},
            onSelect = {}, onOpen = {}, onRetry = {},
        )
    }

    @Test
    fun resultsOffline() = capture("results/results_offline") {
        ResultsScreen(
            wide = false,
            now = t0.minusSeconds(240),
            state = PlannerState(
                optionsLoaded = true,
                destination = Endpoint.Place(FakeRoutingRepository.location("Potsdamer Platz")),
                results = LoadState.Failed(app.itivio.ui.common.Failure.OFFLINE),
            ),
            onBack = {}, onOrigin = {}, onDestination = {}, onSwap = {}, onTime = { _, _ -> }, onOptions = {}, onSort = {},
            onSelect = {}, onOpen = {}, onRetry = {},
        )
    }

    @Test
    fun resultsEmpty() = capture("results/results_empty") {
        ResultsScreen(
            wide = false,
            now = t0.minusSeconds(240),
            state = PlannerState(
                optionsLoaded = true,
                destination = Endpoint.Place(FakeRoutingRepository.location("Potsdamer Platz")),
                options = JourneyOptions(maxTransfers = 0),
                results = LoadState.Ready(emptyList()),
            ),
            onBack = {}, onOrigin = {}, onDestination = {}, onSwap = {}, onTime = { _, _ -> }, onOptions = {}, onSort = {},
            onSelect = {}, onOpen = {}, onRetry = {},
        )
    }

    @Test
    fun resultsLoading() = capture("results/results_loading") {
        ResultsScreen(
            wide = false,
            now = t0.minusSeconds(240),
            state = PlannerState(
                optionsLoaded = true,
                destination = Endpoint.Place(FakeRoutingRepository.location("Potsdamer Platz")),
                results = LoadState.Loading,
            ),
            onBack = {}, onOrigin = {}, onDestination = {}, onSwap = {}, onTime = { _, _ -> }, onOptions = {}, onSort = {},
            onSelect = {}, onOpen = {}, onRetry = {},
        )
    }

    @Test
    fun itinerary() = capture("itinerary/itinerary") { Itinerary(wide = false) }

    // The pane shows the steps below the sheet fold: the walk in progress and the strips of the later legs.
    @Test
    fun itineraryWide() = capture("itinerary/itinerary_wide") { Itinerary(wide = true) }

    @Test
    fun itineraryPlanned() = capture("itinerary/itinerary_planned") { Itinerary(wide = true, now = t0.minusSeconds(60)) }

    @Test
    fun itineraryRiding() = capture("itinerary/itinerary_riding") { Itinerary(wide = true, now = t0.plusSeconds(600)) }

    @Test
    fun itineraryHistory() = capture("itinerary/itinerary_history") { Itinerary(wide = true, now = t0.plusSeconds(1_200)) }

    @Composable
    private fun Itinerary(wide: Boolean, now: Instant = t0.plusSeconds(120)) {
        val line = Line("U2", color = 0xFFDA421E.toInt(), textColor = 0xFFFFFFFF.toInt())
        fun u2(min: Long, liveDelay: Long?, trip: String) =
            Departure(stop("S+U Alexanderplatz", "2"), line, TransitMode.SUBWAY, "Ruhleben", at(min, liveDelay), false, trip)
        ItineraryScreen(
            wide = wide,
            journey = sampleJourneys.first(),
            now = now,
            lineTimes = mapOf(1 to listOf(u2(6, 2, "t1"), u2(11, null, "t4"), u2(16, null, "t5")), 3 to emptyList()),
            onBack = {},
            onWalk = {},
            boarding = mapOf(
                1 to app.itivio.domain.BoardingHint(app.itivio.domain.TrainPart.FRONT, sampleJourneys.first().legs[3] as Leg.Transit),
                3 to app.itivio.domain.BoardingHint(app.itivio.domain.TrainPart.REAR, null, sampleExit),
            ),
        )
    }

    // Before the departure, with a reminder 5 minutes before it.
    @Test
    fun itineraryReminder() = capture("itinerary/itinerary_reminder") {
        val journey = sampleJourneys.first()
        ItineraryScreen(
            wide = true,
            journey = journey,
            now = t0.minusSeconds(600),
            lineTimes = mapOf(1 to emptyList(), 3 to emptyList()),
            onBack = {},
            onWalk = {},
            reminder = app.itivio.domain.Reminder(journey.id, 5, journey.departure.best.minusSeconds(300)),
            onRemind = {},
        )
    }

    // The boarding hints and the line times have not arrived: each leg shows its departures skeleton.
    @Test
    fun itineraryLoading() = capture("itinerary/itinerary_loading") {
        val journey = sampleJourneys.first().let { sample ->
            sample.copy(legs = sample.legs.mapIndexed { index, leg ->
                if (leg is Leg.Transit) leg.copy(from = leg.from.copy(stopId = "stop-$index")) else leg
            })
        }
        ItineraryScreen(
            wide = true, journey = journey, now = t0.plusSeconds(120),
            lineTimes = emptyMap(), onBack = {}, onWalk = {}, boarding = null,
        )
    }

    @Test
    fun boardingPositions() = capture("itinerary/boarding") {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val transfer = sampleJourneys.first().legs[3] as Leg.Transit
            val front = app.itivio.domain.TrainPart.FRONT
            val middle = app.itivio.domain.TrainPart.MIDDLE
            val rear = app.itivio.domain.TrainPart.REAR
            app.itivio.ui.itinerary.BoardingRow(app.itivio.domain.BoardingHint(front, transfer), front)
            app.itivio.ui.itinerary.BoardingRow(app.itivio.domain.BoardingHint(middle, null, sampleExit), middle)
            app.itivio.ui.itinerary.BoardingRow(app.itivio.domain.BoardingHint(rear, null), rear)
            CompositionLocalProvider(androidx.compose.material3.LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
                app.itivio.ui.itinerary.ExitRow(sampleExit)
            }
        }
    }

    @Test
    fun stopBoard() = capture("stop/stop") {
        StopScreen(
            wide = false,
            name = "S+U Alexanderplatz",
            departures = LoadState.Ready(
                sampleDepartures.flatMap { it.departures }.mapIndexed { index, departure ->
                    if (index == 2) departure.copy(alerts = listOf(Alert("S5: no service to Strausberg Nord until Sunday", ""))) else departure
                },
            ),
            now = t0,
            favorite = true,
            onBack = {}, onDirections = {}, onToggleFavorite = {}, onRetry = {},
            onAddWidget = {},
        )
    }

    @Test
    fun stopLoading() = capture("stop/stop_loading") {
        StopScreen(
            wide = false, name = "S+U Alexanderplatz", departures = LoadState.Loading, now = t0, favorite = false,
            onBack = {}, onDirections = {}, onToggleFavorite = {}, onRetry = {},
        )
    }

    @Test
    fun disruptionsLoading() = capture("disruptions/disruptions_loading") {
        DisruptionsScreen(state = LoadState.Loading, now = t0, onRetry = {})
    }

    @Test
    fun disruptions() = capture("disruptions/disruptions") {
        DisruptionsScreen(state = LoadState.Ready(sampleDisruptions()), now = t0, onRetry = {})
    }

    private fun sampleDisruptions(): DisruptionGroups {
        val departures = transitousJson.decodeFromString<app.itivio.data.transitous.StoptimesResponse>(
            requireNotNull(javaClass.getResource("/transitous/stoptimes-alerts.json")).readText(),
        ).stopTimes.map { it.toDomain() }
        val saved = disruptionsOf(departures.filter { it.line.name != "57" })
        return DisruptionGroups(saved, disruptionsOf(departures, shown = saved.map { it.alert }.toSet()))
    }

    @Test
    fun disruptionDeck() = capture("disruptions/disruption_deck") {
        val bus = listOf(app.itivio.domain.AffectedLine(Line("69"), TransitMode.BUS))
        fun alert(header: String) = app.itivio.domain.Disruption(
            Alert(header, "", effect = app.itivio.domain.AlertEffect.DETOUR), listOf("Bastille"), bus,
        )
        val headers = listOf("Rue de Rivoli is closed", "The stop at Saint-Paul moves", "Fewer buses on Sunday")
        androidx.compose.material3.Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
            androidx.compose.foundation.lazy.LazyColumn(Modifier.fillMaxSize()) {
                disruptions(LoadState.Ready(DisruptionGroups(saved = headers.map(::alert), nearby = headers.take(2).map(::alert))), t0, {}, compact = true)
            }
        }
    }

    @Test
    fun disruptionsEmpty() = capture("disruptions/disruptions_empty") {
        DisruptionsScreen(state = LoadState.Ready(DisruptionGroups()), now = t0, onRetry = {})
    }

    @Test
    fun trainChoices() = capture("itinerary/train_choices") {
        app.itivio.ui.itinerary.TrainDepartures(
            departures = sampleTrains,
            selectedVisit = sampleTrains.firstOrNull { it.tripId == "d1" }?.boardingVisit, now = t0,
            loading = false, canSelect = true, changed = true, failed = false,
            onSelect = {}, onReset = {},
        )
    }

    @Test
    fun trainChoicesLoading() = capture("itinerary/train_choices_loading") {
        app.itivio.ui.itinerary.TrainDepartures(
            departures = emptyList(), selectedVisit = null, now = t0,
            loading = false, canSelect = true, changed = false, failed = false,
            onSelect = {}, onReset = {}, departuresLoading = true,
        )
    }

    @Test
    fun trainChoicesFailed() = capture("itinerary/train_choices_failed") {
        app.itivio.ui.itinerary.TrainDepartures(
            departures = ruhlebenTrains.take(3).map { it.withArrival() },
            selectedVisit = ruhlebenTrains.take(3).firstOrNull { it.tripId == "d1" }?.boardingVisit, now = t0,
            loading = false, canSelect = true, changed = false, failed = true,
            onSelect = {}, onReset = {},
        )
    }

    @Test
    fun settings() = capture("settings/settings") {
        SettingsScreen(
            theme = ThemeMode.SYSTEM, options = JourneyOptions(),
            onBack = {}, onTheme = {}, onOptions = {}, onClearRecents = {}, onDeleteAll = {}, onAbout = {},
        )
    }

    @Test
    fun settingsAlerts() = capture("settings/settings_alerts") {
        SettingsScreen(
            theme = ThemeMode.SYSTEM, options = JourneyOptions(),
            onBack = {}, onTheme = {}, onOptions = {}, onClearRecents = {}, onDeleteAll = {}, onAbout = {},
            disruptionAlerts = true,
        )
    }

    @Test
    fun about() = capture("settings/about") { AboutScreen(version = "0.8.0", onBack = {}, onLicense = { _, _ -> }, onLicenses = {}) }

    @Test
    fun licenses() = capture("settings/licenses") { OpenSourceLicensesScreen(onBack = {}, onOpen = { _, _ -> }) }

    @Test
    fun walk() = capture("walk/walk") { Walk(position = { it.points[it.points.size / 3] }) }

    @Test
    fun walkOffRoute() = capture("walk/walk_off_route") { Walk(position = { GeoPoint(52.5275, 13.372) }) }

    @Test
    fun walkWide() = capture("walk/walk_wide") { Walk(position = { it.points[it.points.size / 3] }, wide = true) }

    /** The first walk of the Berlin fixture, from Invalidenstraße to the platforms of the main station. */
    @Composable
    private fun Walk(position: (app.itivio.domain.WalkRoute) -> GeoPoint, wide: Boolean = false) {
        val leg = transitousJson.decodeFromString<PlanResponse>(
            requireNotNull(javaClass.getResource("/transitous/plan.json")).readText(),
        ).toDomain(toName = "Berlin Hbf").journeys.first().legs.first() as Leg.Street
        val path = app.itivio.domain.WalkRoute.of(leg.steps, leg.geometry)
        val navigation = app.itivio.domain.WalkNavigation(path, leg.to.point)
        val here = position(path)
        for (second in 0L..6L) {
            val time = second * 1_000
            navigation.update(app.itivio.domain.WalkFix(here, time, 5.0), time)
        }
        WalkScreen(
            wide = wide,
            leg = leg,
            route = path,
            progress = navigation.progress,
            locationGranted = true,
            following = false,
            now = t0,
            onClose = {}, onRecenter = {}, onRequestLocation = {}, onReplan = {},
        )
    }

    @Test
    fun resultsWide() = capture("results/results_wide") {
        ResultsScreen(
            wide = true,
            now = t0.minusSeconds(240),
            state = PlannerState(
                optionsLoaded = true,
                destination = Endpoint.Place(FakeRoutingRepository.location("Potsdamer Platz")),
                results = LoadState.Ready(sampleJourneys),
            ),
            onBack = {}, onOrigin = {}, onDestination = {}, onSwap = {}, onTime = { _, _ -> }, onOptions = {}, onSort = {},
            onSelect = {}, onOpen = {}, onRetry = {},
        )
    }

    @Test
    fun singleLongAlertIsFullyReadable() {
        val header = "The station is closed for maintenance. Use the temporary bus stop on the other side of the main road. ".repeat(4)
        compose.setContent {
            ItivioTheme { app.itivio.ui.common.AlertBanner(listOf(Alert(header, ""))) }
        }
        val layouts = mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
        compose.onNodeWithText(header).performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult) {
            it(layouts)
        }
        org.junit.Assert.assertTrue(layouts.single().lineCount > 2)
        org.junit.Assert.assertFalse(layouts.single().hasVisualOverflow)
    }

    private companion object {
        val berlin: ZoneId = ZoneId.of("Europe/Berlin")
        val t0: Instant = Instant.parse("2026-11-09T07:58:00Z")
        fun at(min: Long, liveDelay: Long? = null) =
            StopTime(t0.plusSeconds(min * 60), liveDelay?.let { t0.plusSeconds((min + it) * 60) })
        fun stop(name: String, track: String? = null) = Stop(name, GeoPoint(52.5, 13.4), track = track, zone = berlin)

        /** The destination arrival of a train choice: 21 minutes after its time, live when the departure is. */
        fun Departure.withArrival() =
            copy(alightTime = StopTime(time.scheduled.plusSeconds(1_260), time.estimated?.plusSeconds(1_260)))

        val sampleDepartures: List<StopDepartures> = NearbyViewModel.group(
            listOf(
                Departure(stop("S+U Alexanderplatz", "2"), Line("U2", color = 0xFFDA421E.toInt(), textColor = 0xFFFFFFFF.toInt()),
                    TransitMode.SUBWAY, "Ruhleben", at(2, 1), false, "d1"),
                Departure(stop("S+U Alexanderplatz", "1"), Line("U2", color = 0xFFDA421E.toInt(), textColor = 0xFFFFFFFF.toInt()),
                    TransitMode.SUBWAY, "Pankow", at(4), false, "d2"),
                Departure(stop("S+U Alexanderplatz", "12"), Line("S5", color = 0xFFEB7405.toInt()),
                    TransitMode.SUBURBAN, "Strausberg Nord", at(7, 0), false, "d3"),
                Departure(stop("Alexanderplatz/Memhardstr."), Line("M2", color = 0xFFBE1414.toInt()),
                    TransitMode.TRAM, "Heinersdorf", at(3, 2), false, "d4"),
                Departure(stop("Alexanderplatz/Memhardstr."), Line("M4", color = 0xFFBE1414.toInt()),
                    TransitMode.TRAM, "Hackescher Markt", at(9), true, "d5"),
                Departure(stop("Alexanderplatz/Memhardstr."), Line("N5"),
                    TransitMode.BUS, "Hellersdorf", at(75), false, "d6"),
            ),
            from = GeoPoint(52.5013, 13.4),
        )

        /** U2 trains towards Ruhleben, the only ones a leg can offer: late and selected, planned, live, and cancelled. */
        val ruhlebenTrains: List<Departure> = sampleDepartures.first().departures.first().let { train ->
            listOf(
                train,
                train.copy(tripId = "d2", time = at(7)),
                train.copy(tripId = "d3", time = at(14, 0)),
                train.copy(tripId = "d7", time = at(19), cancelled = true),
            )
        }

        /** Train choices in each state. Each has its arrival. */
        val sampleTrains: List<Departure> =
            (ruhlebenTrains.take(1).map { it.copy(time = StopTime(it.time.scheduled, it.time.scheduled.plusSeconds(600))) } +
                ruhlebenTrains.drop(1))
                .map { it.withArrival() }

        val sampleExit = app.itivio.domain.StationExit("50147981", "3", "r. M. Chasles", GeoPoint(52.509, 13.376))

        val sampleJourneys: List<Journey> = listOf(
            Journey(
                id = "1",
                legs = listOf(
                    Leg.Street(TransitMode.WALK, stop("Start"), stop("S+U Alexanderplatz"), at(0), at(4), emptyList(), 320.0),
                    Leg.Transit(
                        TransitMode.SUBWAY, stop("S+U Alexanderplatz", "2"), stop("U Stadtmitte"), at(6, 2), at(13, 2),
                        emptyList(), Line("U2", color = 0xFFDA421E.toInt(), textColor = 0xFFFFFFFF.toInt()),
                        "Ruhleben", "t1", listOf(stop("U Klosterstr."), stop("U Märkisches Museum"), stop("U Spittelmarkt")),
                    ),
                    Leg.Street(TransitMode.WALK, stop("U Stadtmitte"), stop("U Stadtmitte (U6)"), at(15), at(18), emptyList(), 180.0),
                    Leg.Transit(
                        TransitMode.BUS, stop("U Stadtmitte (U6)", "B"), stop("Potsdamer Platz"), at(19), at(26),
                        emptyList(), Line("M41", color = 0xFFA5027D.toInt()), "Sonnenallee", "t2", emptyList(),
                        alerts = listOf(
                            Alert("Diversion at Potsdamer Platz because of road works", "The stop moves 50 m."),
                            Alert("Lift out of service at U Stadtmitte", ""),
                        ),
                    ),
                ),
                departure = at(0), arrival = at(26), transfers = 1,
            ),
            Journey(
                id = "2",
                legs = listOf(
                    Leg.Street(TransitMode.WALK, stop("Start"), stop("Alexanderplatz"), at(3), at(8), emptyList(), 420.0),
                    Leg.Transit(
                        TransitMode.SUBURBAN, stop("S Alexanderplatz", "1"), stop("S Potsdamer Platz"), at(10), at(22),
                        emptyList(), Line("S1"), "Wannsee", "t3", emptyList(),
                    ),
                ),
                departure = at(3), arrival = at(22), transfers = 0,
            ),
            Journey(
                id = "3",
                legs = listOf(
                    Leg.Street(TransitMode.WALK, stop("Start"), stop("Alexanderplatz"), at(13), at(18), emptyList(), 420.0),
                    Leg.Transit(
                        TransitMode.SUBURBAN, stop("S Alexanderplatz", "1"), stop("S Potsdamer Platz"), at(20), at(32),
                        emptyList(), Line("S1"), "Wannsee", "t4", emptyList(),
                    ),
                ),
                departure = at(13), arrival = at(32), transfers = 0,
            ),
        )
    }
}

/** A separate Android configuration also scales text in dialog windows. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "en-rUS-w411dp-h891dp-xxhdpi", application = Application::class)
class LargeScreenshotTest : ScreenshotTest() {
    @Before
    fun useLargeText() = RuntimeEnvironment.setFontScale(2f)

    @After
    fun restoreTextSize() = RuntimeEnvironment.setFontScale(1f)
}
