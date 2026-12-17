package app.itivio.ui

import android.app.Application
import app.itivio.ui.settings.License
import app.itivio.ui.settings.licenseParagraphs
import app.itivio.ui.settings.openSourceComponents
import app.itivio.ui.settings.openSourceLicenses
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class OpenSourceLicensesTest {
    @Test
    fun `every license entry has a raw text`() {
        val resources = RuntimeEnvironment.getApplication().resources
        (openSourceComponents.map { it.license } + License.Gpl3).distinct().forEach { license ->
            val text = resources.openRawResource(license.text).bufferedReader().use { it.readText() }
            assertTrue("$license has no text", text.isNotBlank())
        }
    }

    @Test
    fun `no license group is empty`() {
        assertTrue(openSourceLicenses.isNotEmpty())
        openSourceLicenses.forEach { (license, components) -> assertTrue("$license is empty", components.isNotEmpty()) }
        assertEquals(openSourceComponents.size, openSourceLicenses.values.sumOf { it.size })
    }

    @Test
    fun `each component has a version or a kind`() {
        openSourceComponents.forEach { assertTrue(it.name, it.version.isNotEmpty() != (it.kind != null)) }
    }

    @Test
    fun `paragraphs join wrapped lines and keep list items`() {
        val text = "  TITLE\n=====\n\nOne line\n  wrapped here.\n\n- first\n- second\n\n\n1. item\n2. next\n"
        assertEquals(listOf("TITLE", "One line wrapped here.", "- first\n- second", "1. item\n2. next"), licenseParagraphs(text))
    }
}
