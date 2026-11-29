package app.itivio.data

import android.app.Application
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.itivio.data.options.DataStoreJourneyOptionsRepository
import app.itivio.data.places.PlacesDatabase
import app.itivio.data.places.RoomPlacesRepository
import app.itivio.data.settings.DataStoreSettingsRepository
import app.itivio.data.settings.LocalAppData
import app.itivio.domain.ReminderScheduler
import app.itivio.domain.GeoPoint
import app.itivio.domain.JourneyOptions
import app.itivio.domain.Location
import app.itivio.domain.LocationKind
import app.itivio.domain.SavedPlaces
import app.itivio.domain.Shortcut
import app.itivio.domain.ThemeMode
import java.time.Instant
import app.itivio.domain.Journey
import app.itivio.domain.Reminder
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class SettingsStorageTest {
    @get:Rule val folder = TemporaryFolder()

    private val scope = TestScope()
    private val store by lazy {
        PreferenceDataStoreFactory.create(scope = scope.backgroundScope) { folder.root.resolve("settings.preferences_pb") }
    }
    private val database = Room.inMemoryDatabaseBuilder<PlacesDatabase>(ApplicationProvider.getApplicationContext())
        .allowMainThreadQueries()
        .build()
    private val settings by lazy { DataStoreSettingsRepository(store) }

    @After
    fun close() = database.close()

    @Test
    fun `the theme follows the system until the user sets it`() = scope.runTest {
        assertEquals(ThemeMode.SYSTEM, settings.theme.first())

        settings.setTheme(ThemeMode.DARK)
        assertEquals(ThemeMode.DARK, settings.theme.first())
    }

    @Test
    fun `disruption alerts stay off and notify severe alerts only until the user changes them`() = scope.runTest {
        assertEquals(false, settings.disruptionAlerts.first())
        assertEquals(true, settings.severeAlertsOnly.first())
        assertEquals(emptySet<String>(), settings.notifiedAlerts.first())

        settings.setDisruptionAlerts(true)
        settings.setNotifiedAlerts(setOf("a"))
        assertEquals(true, settings.disruptionAlerts.first())
        assertEquals(setOf("a"), settings.notifiedAlerts.first())
    }

    @Test
    fun `travel times to the shortcuts stay off until the user turns them on`() = scope.runTest {
        assertEquals(false, settings.shortcutTimes.first())

        settings.setShortcutTimes(true)
        assertEquals(true, settings.shortcutTimes.first())
    }

    @Test
    fun `an unknown stored theme falls back to the system`() = scope.runTest {
        store.edit { it[stringPreferencesKey("theme")] = "SEPIA" }

        assertEquals(ThemeMode.SYSTEM, settings.theme.first())
    }

    @Test
    fun `delete all removes the saved places, the journey options, and the settings`() = scope.runTest {
        val places = RoomPlacesRepository(database.places())
        val options = DataStoreJourneyOptionsRepository(store)
        val place = Location("id", "Zoo", LocationKind.STOP, GeoPoint(52.5, 13.4), stopId = "zoo")
        places.setFavorite(place, favorite = true)
        places.setShortcut(Shortcut.HOME, place)
        places.addRecent(place)
        options.save(JourneyOptions(wheelchair = true))
        settings.setTheme(ThemeMode.LIGHT)

        val reminder = MutableStateFlow<Reminder?>(Reminder("journey", 5, Instant.EPOCH))
        val reminders = object : ReminderScheduler {
            override val active = reminder
            override fun schedule(journey: Journey, leadMinutes: Int) = Unit
            override fun update(journey: Journey) = Unit
            override fun cancel() { reminder.value = null }
            override fun canScheduleExact() = true
            override suspend fun restore() = Unit
        }
        LocalAppData(database.places(), store, reminders).deleteAll()

        assertEquals(SavedPlaces(), places.saved.first())
        assertEquals(JourneyOptions(), options.options.first())
        assertEquals(ThemeMode.SYSTEM, settings.theme.first())
        assertNull(reminders.active.value)
    }
}
