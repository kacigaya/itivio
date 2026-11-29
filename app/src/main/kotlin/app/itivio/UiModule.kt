package app.itivio

import app.itivio.ui.common.UserLocation
import app.itivio.ui.disruptions.DisruptionsViewModel
import app.itivio.ui.itinerary.LineTimesViewModel
import app.itivio.ui.itinerary.TripTrackerViewModel
import app.itivio.ui.map.MapStopsViewModel
import app.itivio.ui.nearby.NearbyViewModel
import app.itivio.ui.planner.PlannerViewModel
import app.itivio.ui.search.SavedPlacesViewModel
import app.itivio.ui.search.SearchViewModel
import app.itivio.ui.settings.SettingsViewModel
import app.itivio.ui.stop.StopDeparturesViewModel
import app.itivio.ui.walk.WalkNavigationViewModel
import org.koin.core.module.dsl.viewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module
import org.koin.android.ext.koin.androidContext
import app.itivio.ui.widget.GlanceStopWidgets
import app.itivio.domain.StopWidgets
import app.itivio.ui.explore.ShortcutTimesViewModel

val uiModule = module {
    single { UserLocation() }
    single<StopWidgets> { GlanceStopWidgets(androidContext()) }
    // The SavedStateHandle keeps the planning request across process death.
    viewModel { PlannerViewModel(get(), get(), get(), get()) }
    viewModelOf(::SearchViewModel)
    viewModelOf(::SavedPlacesViewModel)
    viewModelOf(::NearbyViewModel)
    viewModel { LineTimesViewModel(get()) }
    viewModel { TripTrackerViewModel(get()) }
    viewModelOf(::StopDeparturesViewModel)
    viewModelOf(::MapStopsViewModel)
    viewModelOf(::DisruptionsViewModel)
    viewModelOf(::SettingsViewModel)
    viewModel { ShortcutTimesViewModel(get(), get(), get(), get(), get()) }
    viewModel { WalkNavigationViewModel(get()) }
}
