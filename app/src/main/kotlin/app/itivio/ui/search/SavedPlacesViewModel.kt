package app.itivio.ui.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.itivio.domain.Location
import app.itivio.domain.PlacesRepository
import app.itivio.domain.SavedPlaces
import app.itivio.domain.Shortcut
import app.itivio.domain.savedKey
import app.itivio.ui.common.attempt
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Favorites, Home and Work, and recent searches for the search view and the home sheet. Saved
 * places are optional: a storage failure, such as a full disk, must not stop search or routing.
 * A failed read shows no saved places, and a failed write changes nothing.
 */
class SavedPlacesViewModel(private val places: PlacesRepository) : ViewModel() {
    private val pendingFavorites = mutableMapOf<String, Boolean>()
    private val pendingShortcuts = mutableMapOf<Shortcut, String?>()

    /** Null until the first read from storage, so the UI does not show empty shortcuts first. */
    val saved: StateFlow<SavedPlaces?> = places.saved
        .catch { emit(SavedPlaces()) }
        .onEach { value ->
            pendingFavorites.entries.removeAll { (key, favorite) ->
                value.favorites.any { it.savedKey == key } == favorite
            }
            pendingShortcuts.entries.removeAll { (shortcut, target) ->
                value.shortcut(shortcut)?.savedKey == target
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun toggleFavorite(location: Location) {
        val key = location.savedKey
        val favorite = pendingFavorites[key] ?: saved.value?.isFavorite(location) ?: false
        pendingFavorites[key] = !favorite
        write { places.setFavorite(location, !favorite) }
    }

    /** Sets [shortcut] to [location], or removes it when it already holds [location]. */
    fun toggleShortcut(shortcut: Shortcut, location: Location) {
        val current =
            if (shortcut in pendingShortcuts) pendingShortcuts[shortcut] == location.savedKey
            else saved.value?.isShortcut(shortcut, location) ?: false
        val target = location.takeUnless { current }
        pendingShortcuts[shortcut] = target?.savedKey
        write { places.setShortcut(shortcut, target) }
    }

    fun setShortcut(shortcut: Shortcut, location: Location) {
        pendingShortcuts[shortcut] = location.savedKey
        write { places.setShortcut(shortcut, location) }
    }

    fun addRecent(location: Location) {
        write { places.addRecent(location) }
    }

    fun clearRecents() {
        write { places.clearRecents() }
    }

    private fun write(block: suspend () -> Unit) {
        viewModelScope.launch {
            attempt { block() }
        }
    }
}
