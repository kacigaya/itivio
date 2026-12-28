package app.itivio.ui

import androidx.compose.runtime.key
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import app.itivio.ui.planner.PlannerViewModel
import app.itivio.ui.settings.License
import kotlinx.serialization.Serializable

@Serializable data object ExploreRoute : NavKey
@Serializable data class StopRoute(val stopId: String, val name: String, val latitude: Double, val longitude: Double) : NavKey
@Serializable data object ResultsRoute : NavKey
@Serializable data class ItineraryRoute(val journeyId: String) : NavKey
@Serializable data class WalkRoute(val journeyId: String, val legIndex: Int) : NavKey
@Serializable data object DisruptionsRoute : NavKey
@Serializable data object SettingsRoute : NavKey
@Serializable data object AboutRoute : NavKey
@Serializable data object LicensesRoute : NavKey
@Serializable data class LicenseRoute(val title: String, val license: License) : NavKey

/** Routes that show the planning session. After process death they wait for the session to plan again. */
internal val NavKey.needsSession: Boolean get() = this == ResultsRoute || this is ItineraryRoute || this is WalkRoute

internal fun NavBackStack<NavKey>.push(key: NavKey) {
    if (lastOrNull() != key) add(key)
}

internal fun NavBackStack<NavKey>.pop(planner: PlannerViewModel) {
    if (size <= 1) return
    val removed = removeAt(lastIndex)
    if (removed == ResultsRoute) planner.reset()
}
