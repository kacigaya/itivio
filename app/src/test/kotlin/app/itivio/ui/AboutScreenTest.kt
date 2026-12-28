package app.itivio.ui

import android.app.Application
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import app.itivio.ui.settings.AboutScreen
import app.itivio.ui.settings.License
import app.itivio.ui.settings.OpenSourceLicensesScreen
import app.itivio.ui.theme.ItivioTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class AboutScreenTest {
    @get:Rule val compose = createComposeRule()

    private val opened = mutableListOf<String>()
    private val licenses = mutableListOf<Pair<String, License>>()
    private var licensesOpened = 0

    private fun about() = compose.setContent {
        CompositionLocalProvider(LocalUriHandler provides object : UriHandler {
            override fun openUri(uri: String) { opened += uri }
        }) {
            ItivioTheme(dynamicColor = false) {
                AboutScreen(
                    version = "0.14.2",
                    onBack = {},
                    onLicense = { title, license -> licenses += title to license },
                    onLicenses = { licensesOpened++ },
                )
            }
        }
    }

    @Test
    fun `what's new opens the release of this version`() {
        about()
        compose.onNodeWithText("What’s new").performClick()
        compose.runOnIdle { assertEquals(listOf("https://github.com/kacigaya/itivio/releases/tag/v0.14.2"), opened) }
    }

    @Test
    fun `the developer row opens the GitHub profile`() {
        about()
        compose.onNodeWithText("Gaya KACI").performClick()
        compose.runOnIdle { assertEquals(listOf("https://github.com/kacigaya"), opened) }
    }

    @Test
    fun `the license rows open the in-app license screens`() {
        about()
        compose.onNode(hasScrollAction()).performScrollToNode(hasText("itivio license"))
        compose.onNodeWithText("itivio license").performClick()
        compose.onNode(hasScrollAction()).performScrollToNode(hasText("Open-source licenses"))
        compose.onNodeWithText("Open-source licenses").performClick()
        compose.runOnIdle {
            assertEquals(listOf("itivio license" to License.Gpl3), licenses)
            assertEquals(1, licensesOpened)
            assertEquals(emptyList<String>(), opened)
        }
    }

    @Test
    fun `the data links keep their pages`() {
        about()
        compose.onNode(hasScrollAction()).performScrollToNode(hasText("Boarding positions"))
        compose.onNodeWithText("Boarding positions").performClick()
        compose.runOnIdle {
            assertEquals(listOf("https://prim.iledefrance-mobilites.fr/fr/jeux-de-donnees/positionnement-dans-la-rame"), opened)
        }
    }

    @Test
    fun `a license entry opens the text of its license`() {
        compose.setContent {
            ItivioTheme(dynamicColor = false) {
                OpenSourceLicensesScreen(onBack = {}, onOpen = { title, license -> licenses += title to license })
            }
        }
        compose.onNode(hasSetTextAction()).performTextInput("slf")
        compose.onNodeWithText("SLF4J").performClick()
        compose.onNodeWithText("Read license").performClick()
        compose.runOnIdle { assertEquals(listOf("SLF4J" to License.Mit), licenses) }
    }
}
