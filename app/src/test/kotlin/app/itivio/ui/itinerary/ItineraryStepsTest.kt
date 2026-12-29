package app.itivio.ui.itinerary

import android.app.Application
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasStateDescription
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import app.itivio.domain.GeoPoint
import app.itivio.domain.Journey
import app.itivio.domain.Leg
import app.itivio.domain.Line
import app.itivio.domain.Stop
import app.itivio.domain.StopTime
import app.itivio.domain.TransitMode
import app.itivio.ui.theme.ItivioTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "en-rUS-w411dp-h891dp", application = Application::class)
class ItineraryStepsTest {
    @get:Rule val compose = createComposeRule()

    private val start = Instant.parse("2026-11-09T08:00:00Z")
    private fun at(minutes: Long) = StopTime(start.plusSeconds(minutes * 60))
    private fun stop(name: String) = Stop(name, GeoPoint(48.85, 2.35))
    private fun walk(from: String, to: String, begin: Long, end: Long) =
        Leg.Street(TransitMode.WALK, stop(from), stop(to), at(begin), at(end), emptyList(), 320.0)
    private fun metro(line: String, from: String, to: String, begin: Long, end: Long, cancelled: Boolean = false) =
        Leg.Transit(TransitMode.SUBWAY, stop(from), stop(to), at(begin), at(end), emptyList(), Line(line), "End of $line", null, emptyList(), cancelled)

    private fun show(minute: Long, cancelled: Boolean = false) {
        val legs = listOf(
            walk("Home", "Bastille", 0, 4),
            metro("1", "Bastille", "Concorde", 5, 19),
            metro("12", "Concorde", "Assemblée nationale", 22, 24, cancelled),
            walk("Assemblée nationale", "Musée d’Orsay", 24, 29),
        )
        compose.setContent {
            ItivioTheme(dynamicColor = false) {
                ItineraryScreen(
                    wide = true, journey = Journey("trip", legs, at(0), at(29), 1), now = at(minute).scheduled,
                    lineTimes = emptyMap(), onBack = {}, onWalk = {},
                )
            }
        }
    }

    @Test
    fun `the state of a step follows the step in progress`() {
        assertEquals(List(3) { StepState.PLANNED }, (0..2).map { stepState(it, null) })
        assertEquals(
            listOf(StepState.DONE, StepState.CURRENT, StepState.NEXT, StepState.LATER),
            (0..3).map { stepState(it, 1) },
        )
    }

    @Test
    fun `before the departure every step shows in full`() {
        show(minute = -10)
        compose.onAllNodesWithText("Change at", substring = true).assertCountEquals(0)
        compose.onNodeWithText("2 min").performScrollTo().assertExists()
    }

    @Test
    fun `the next change waits as a strip that opens in place`() {
        show(minute = 10)
        compose.onNode(hasStateDescription("Current step")).assertExists()
        compose.onNodeWithText("Walk to Bastille").assertExists()
        compose.onNodeWithText("Get off at Assemblée nationale").assertExists()
        compose.onAllNodesWithText("2 min").assertCountEquals(0)
        compose.onNodeWithText("Change at Concorde · 3\u00A0min").performScrollTo().performClick()
        compose.onNodeWithText("2 min").assertExists()
    }

    @Test
    fun `finished steps fold into one row that opens`() {
        show(minute = 23)
        compose.onNodeWithText("Metro 1 to Concorde").assertDoesNotExist()
        compose.onNodeWithText("2 finished steps").performClick()
        compose.onNodeWithText("Metro 1 to Concorde").assertExists()
        compose.onNodeWithText("Walk to Bastille").assertExists()
    }

    @Test
    fun `a cancelled line ahead does not hide in a strip`() {
        show(minute = 10, cancelled = true)
        compose.onNodeWithText("Change at Concorde · 3\u00A0min").assertDoesNotExist()
        compose.onNodeWithText("Cancelled").assertExists()
    }
}
