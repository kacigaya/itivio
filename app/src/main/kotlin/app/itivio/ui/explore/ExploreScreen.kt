package app.itivio.ui.explore

import androidx.annotation.DrawableRes
import androidx.activity.compose.PredictiveBackHandler
import androidx.annotation.StringRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Badge
import androidx.compose.runtime.derivedStateOf
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.zIndex
import app.itivio.ui.common.Elevation
import app.itivio.ui.common.shadowBelow
import app.itivio.ui.disruptions.DisruptionGroups
import app.itivio.ui.disruptions.disruptions
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.input.clearText
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SearchBar
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.SearchBarValue
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.itivio.R
import app.itivio.ui.search.CoveredBySearch
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.LayoutCoordinates
import app.itivio.domain.Location
import app.itivio.domain.SavedPlaces
import app.itivio.domain.Shortcut
import app.itivio.domain.savedKey
import app.itivio.ui.common.LoadState
import app.itivio.ui.common.MapPanel
import app.itivio.ui.nearby.StopDepartures
import app.itivio.ui.nearby.nearbyDepartures
import app.itivio.ui.planner.Endpoint
import app.itivio.ui.search.LocationInputField
import app.itivio.ui.search.LocationSearchView
import app.itivio.ui.search.SavedPlacesViewModel
import app.itivio.ui.search.setLabelRes
import app.itivio.ui.search.iconRes
import app.itivio.ui.search.labelRes
import app.itivio.ui.search.rememberLocationSearchBarState
import app.itivio.ui.search.rememberLocationTextState
import java.time.Instant
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.launch
import org.koin.compose.viewmodel.koinViewModel
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.heading
import androidx.compose.material3.Surface
import androidx.compose.material3.Button
import androidx.compose.ui.platform.LocalDensity
import app.itivio.ui.common.formatDuration
import app.kit.theme.KitEasing
import java.time.Duration

// Drag handle, search row, shortcut chips, title, and the first departures.
val ExplorePeekHeight = 344.dp

// How far the home pages move during a back gesture, as a part of one page. Less than half, so
// the page on screen stays the current page until the user completes the gesture.
private const val BackPreviewFraction = 0.3f

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExploreScreen(
    wide: Boolean,
    locationGranted: Boolean,
    nearby: LoadState<List<StopDepartures>>,
    now: Instant,
    onRequestLocation: () -> Unit,
    onRecenter: () -> Unit,
    onRetryNearby: () -> Unit,
    /** Null when the window has its own Disruptions page; the sheet then shows only the departures. */
    disruptions: LoadState<DisruptionGroups>? = null,
    onRetryDisruptions: () -> Unit = {},
    onDestination: (Endpoint) -> Unit,
    onStop: (Location) -> Unit,
    onSettings: () -> Unit,
    places: SavedPlacesViewModel = koinViewModel(),
    /** The travel time to each set shortcut, when the rider turned it on in the settings. */
    shortcutTimes: Map<Shortcut, Duration> = emptyMap(),
) {
    val searchBarState = rememberLocationSearchBarState()
    val textState = rememberLocationTextState()
    val scope = rememberCoroutineScope()
    val saved by places.saved.collectAsStateWithLifecycle()
    // Set while the search view picks a place for an empty Home or Work chip, not a destination.
    var assigning by rememberSaveable { mutableStateOf<Shortcut?>(null) }
    LaunchedEffect(searchBarState) {
        snapshotFlow { searchBarState.currentValue }.collect { if (it == SearchBarValue.Collapsed) assigning = null }
    }
    val placeholder = stringResource(
        when (assigning) {
            Shortcut.HOME -> R.string.shortcut_search_home
            Shortcut.WORK -> R.string.shortcut_search_work
            null -> R.string.search_where_to
        },
    )

    var bar by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val pager = rememberPagerState { HomePage.entries.size }
    val lists = HomePage.entries.map { rememberLazyListState() }
    val paged = disruptions != null
    val lifted by remember(paged) { derivedStateOf { lists[if (paged) pager.currentPage else 0].canScrollBackward } }
    val headerColor by animateColorAsState(
        if (lifted) scheme.surfaceContainerHigh else scheme.surfaceContainer, motion.defaultEffectsSpec(), label = "header color",
    )
    val headerElevation by animateDpAsState(
        if (lifted) Elevation.Raised else 0.dp, motion.defaultEffectsSpec(), label = "header elevation",
    )

    CoveredBySearch(searchBarState) {
        MapPanel(wide = wide, peekHeight = ExplorePeekHeight, containerColor = headerColor) {
            // Search and locate sit on the sheet, in reach of the thumb. They stay in place while the list scrolls.
            Column(Modifier.zIndex(1f).shadowBelow(headerElevation).background(headerColor)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(start = 16.dp, top = if (wide) 8.dp else 0.dp, end = 16.dp),
                ) {
                    SearchBar(
                        state = searchBarState,
                        inputField = {
                            LocationInputField(textState, searchBarState, placeholder, onBack = null, trailing = {
                                IconButton(onClick = onSettings) {
                                    Icon(painterResource(R.drawable.ic_settings), contentDescription = stringResource(R.string.settings_title))
                                }
                            })
                        },
                        colors = SearchBarDefaults.colors(containerColor = scheme.surfaceBright),
                        shadowElevation = Elevation.Raised - headerElevation,
                        modifier = Modifier.weight(1f).onPlaced { bar = it },
                    )
                    LocateButton(locationGranted, onRequestLocation, onRecenter)
                }
                SavedChips(
                    saved = saved,
                    times = shortcutTimes,
                    onOpen = { onDestination(Endpoint.Place(it)) },
                    onAssign = { shortcut ->
                        assigning = shortcut
                        scope.launch { searchBarState.animateToExpanded() }
                    },
                )
                if (disruptions != null) {
                    HomeTitles(
                        selected = HomePage.entries[pager.currentPage],
                        alerts = (disruptions as? LoadState.Ready)?.value?.let { it.saved.size + it.nearby.size } ?: 0,
                        onSelect = { scope.launch { pager.animateScrollToPage(it.ordinal) } },
                    )
                }
            }
            if (disruptions == null) {
                LazyColumn(
                    state = lists.first(),
                    contentPadding = PaddingValues(bottom = 8.dp),
                    modifier = Modifier.background(scheme.surfaceContainer),
                ) {
                    if (locationGranted) {
                        nearbyDepartures(nearby, now, onRetryNearby)
                    } else {
                        item(key = "intro") { Intro(onRequestLocation) }
                    }
                }
            } else {
                // Two pages in place of a navigation bar. A swipe on the list or a tap on a title changes the page.
                // "Back" goes to the first page. During the gesture, the first page comes into view as a
                // preview. The last scroll runs in the scope of the screen: a cancelled gesture stops this handler.
                PredictiveBackHandler(enabled = pager.currentPage != 0) { gesture ->
                    val page = pager.currentPage
                    try {
                        gesture.collect { pager.scrollToPage(page, -BackPreviewFraction * KitEasing.BackGesture.transform(it.progress)) }
                        scope.launch { pager.animateScrollToPage(0) }
                    } catch (cancelled: CancellationException) {
                        scope.launch { pager.animateScrollToPage(page) }
                        throw cancelled
                    }
                }
                HorizontalPager(state = pager, verticalAlignment = Alignment.Top, modifier = Modifier.background(scheme.surfaceContainer)) { page ->
                    LazyColumn(state = lists[page], contentPadding = PaddingValues(bottom = 8.dp), modifier = Modifier.fillMaxSize()) {
                        when (HomePage.entries[page]) {
                            HomePage.DEPARTURES -> if (locationGranted) {
                                nearbyDepartures(nearby, now, onRetryNearby, title = false)
                            } else {
                                item(key = "intro") { Intro(onRequestLocation) }
                            }
                            HomePage.DISRUPTIONS -> disruptions(disruptions, now, onRetryDisruptions, compact = true)
                        }
                    }
                }
            }
        }
    }

    LocationSearchView(
        searchBarState = searchBarState,
        anchor = bar,
        textFieldState = textState,
        placeholder = placeholder,
        offerMyLocation = false,
        onPick = { endpoint ->
            // The bar shows no destination, so a query left in it would read as a stale search.
            textState.clearText()
            val shortcut = assigning
            if (shortcut != null && endpoint is Endpoint.Place) {
                places.setShortcut(shortcut, endpoint.location)
            } else {
                onDestination(endpoint)
            }
        },
        onDepartures = { location ->
            textState.clearText()
            onStop(location)
        },
        places = places,
        nearby = (nearby as? LoadState.Ready)?.value.orEmpty(),
    )
}

/** The pages of the home sheet, in swipe order. */
private enum class HomePage(@StringRes val title: Int) {
    DEPARTURES(R.string.home_departures),
    DISRUPTIONS(R.string.disruptions_title),
}

/**
 * The titles of the two home pages, as tabs. The title of the page on screen has the heavy
 * color. A badge on "Disruptions" gives the number of [alerts]. The row scrolls, so large text
 * does not clip a title.
 */
@Composable
private fun HomeTitles(selected: HomePage, alerts: Int, onSelect: (HomePage) -> Unit) {
    val scroll = rememberScrollState()
    // With large text the row is wider than the sheet; keep the title of the page on screen in view.
    LaunchedEffect(selected) { scroll.animateScrollTo(if (selected == HomePage.entries.first()) 0 else scroll.maxValue) }
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth().horizontalScroll(scroll).padding(horizontal = 16.dp).selectableGroup(),
    ) {
        HomePage.entries.forEach { page ->
            val count = if (page == HomePage.DISRUPTIONS && alerts > 0) alerts else null
            val countLabel = count?.let { pluralStringResource(R.plurals.home_alerts, it, it) }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .clip(MaterialTheme.shapes.medium)
                    .selectable(selected = page == selected, role = Role.Tab, onClick = { onSelect(page) })
                    .heightIn(min = 48.dp)
                    .padding(horizontal = 8.dp),
            ) {
                Text(
                    stringResource(page.title),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (page == selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outline,
                )
                if (count != null) {
                    Badge(Modifier.clearAndSetSemantics { contentDescription = countLabel.orEmpty() }) { Text(count.toString()) }
                }
            }
        }
    }
}

/**
 * One tap to plan a journey to Home, Work, or a favorite. An empty Home or Work chip opens the
 * search to set it. The row keeps its height while storage loads, so the sheet does not jump.
 */
@Composable
private fun SavedChips(saved: SavedPlaces?, times: Map<Shortcut, Duration>, onOpen: (Location) -> Unit, onAssign: (Shortcut) -> Unit) {
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        contentPadding = PaddingValues(horizontal = 16.dp),
        // A minimum, not a fixed height: chips grow with large text.
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp).heightIn(min = 48.dp),
    ) {
        if (saved == null) return@LazyRow
        items(Shortcut.entries, key = { "shortcut:$it" }) { shortcut ->
            val location = saved.shortcut(shortcut)
            SavedChip(
                icon = shortcut.iconRes(),
                label = stringResource(if (location != null) shortcut.labelRes() else shortcut.setLabelRes()),
                detail = times[shortcut]?.takeIf { location != null }?.let { formatDuration(it) },
                onClick = { if (location != null) onOpen(location) else onAssign(shortcut) },
            )
        }
        items(saved.favorites, key = { "favorite:${it.savedKey}" }) { location ->
            SavedChip(icon = R.drawable.ic_star_filled, label = location.name, onClick = { onOpen(location) })
        }
    }
}

/**
 * A saved place as a tonal button: bolder than a chip, because it starts a journey with one tap.
 * With [detail], the time follows the name in a light weight, and the button has one spoken label.
 */
@Composable
private fun SavedChip(@DrawableRes icon: Int, label: String, onClick: () -> Unit, detail: String? = null) {
    FilledTonalButton(
        onClick = onClick,
        contentPadding = ButtonDefaults.ButtonWithIconContentPadding,
        modifier = detail?.let {
            // A screen reader reads the label, not the separator.
            val description = stringResource(R.string.saved_chip_description, label, it)
            Modifier.semantics { contentDescription = description }
        } ?: Modifier,
    ) {
        Icon(painterResource(icon), contentDescription = null, Modifier.size(ButtonDefaults.IconSize))
        Text(
            label,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = ButtonDefaults.IconSpacing).widthIn(max = 160.dp),
        )
        detail?.let {
            Text(stringResource(R.string.saved_chip_time, it), fontWeight = FontWeight.Light, maxLines = 1)
        }
    }
}



/**
 * A button with the height of the search bar. Its shape and its primary container color set it
 * apart from the bar, so the two do not read as one field.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LocateButton(locationGranted: Boolean, onRequestLocation: () -> Unit, onRecenter: () -> Unit) {
    FilledIconButton(
        onClick = if (locationGranted) onRecenter else onRequestLocation,
        shape = MaterialTheme.shapes.largeIncreased,
        colors = IconButtonDefaults.filledIconButtonColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ),
        modifier = Modifier.size(SearchBarDefaults.InputFieldHeight),
    ) {
        Icon(painterResource(R.drawable.ic_my_location), contentDescription = stringResource(R.string.locate_me))
    }
}

/**
 * Without location, one short card asks for access at the top of the sheet, with its button on
 * the same line, so the button shows at the peek height. Large text stacks the button below.
 */
@Composable
private fun Intro(onRequestLocation: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val stacked = LocalDensity.current.fontScale >= 1.5f
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Surface(color = scheme.primaryContainer, contentColor = scheme.onPrimaryContainer, shape = MaterialTheme.shapes.largeIncreased) {
            val text: @Composable () -> Unit = {
                Text(
                    stringResource(R.string.explore_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.semantics { heading() },
                )
                Text(stringResource(R.string.explore_body), style = MaterialTheme.typography.bodySmall)
            }
            val button: @Composable () -> Unit = {
                Button(onClick = onRequestLocation) { Text(stringResource(R.string.allow_location)) }
            }
            if (stacked) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    text()
                    button()
                }
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 12.dp),
                ) {
                    Column(Modifier.weight(1f)) { text() }
                    button()
                }
            }
        }
        Text(
            stringResource(R.string.explore_search_hint),
            style = MaterialTheme.typography.bodySmall,
            color = scheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 8.dp),
        )
    }
}
