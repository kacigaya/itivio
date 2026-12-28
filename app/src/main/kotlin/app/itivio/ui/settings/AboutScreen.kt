package app.itivio.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.itivio.R
import app.itivio.ui.common.screenCard
import app.kit.theme.Space
import app.kit.ui.AboutDeveloperRow
import app.kit.ui.AboutLinkRow
import app.kit.ui.LicenseEntry
import app.kit.ui.LicenseGroup
import app.kit.ui.LicenseTextScreen
import app.kit.ui.LicensesScreen
import app.kit.ui.SettingsGroup
import app.kit.ui.SettingsRow
import app.kit.ui.AboutScreen as KitAboutScreen
import app.kit.ui.AboutWhatsNewButton
import app.kit.ui.LicenseDetails
import app.kit.ui.LicenseSearch

@Composable
fun AboutScreen(
    version: String,
    onBack: () -> Unit,
    onLicense: (title: String, license: License) -> Unit,
    onLicenses: () -> Unit,
) {
    val uriHandler = LocalUriHandler.current
    val open = painterResource(R.drawable.ic_open_in_new)
    val chevron = painterResource(R.drawable.ic_chevron_right)
    val releaseUrl = stringResource(R.string.about_release_url, version)
    KitAboutScreen(
        title = stringResource(R.string.about_title),
        appName = stringResource(R.string.app_name),
        version = stringResource(R.string.about_version, version),
        backIcon = painterResource(R.drawable.ic_arrow_back),
        backLabel = stringResource(R.string.back),
        onBack = onBack,
        modifier = Modifier.screenCard(),
        action = { AboutWhatsNewButton(stringResource(R.string.about_whats_new), open, { uriHandler.openUri(releaseUrl) }) },
        appIcon = painterResource(R.drawable.ic_itivio),
    ) {
        item(key = "developer") {
            SettingsGroup(title = stringResource(R.string.about_developer)) {
                val url = stringResource(R.string.about_developer_url)
                AboutDeveloperRow(
                    name = stringResource(R.string.about_developer_name),
                    summary = stringResource(R.string.about_developer_summary),
                    avatar = painterResource(R.drawable.developer_avatar),
                    openIcon = open,
                    onClick = { uriHandler.openUri(url) },
                )
            }
        }
        item(key = "credits") {
            SettingsGroup(title = stringResource(R.string.about_credits)) {
                val sourceUrl = stringResource(R.string.about_source_url)
                AboutLinkRow(
                    title = stringResource(R.string.about_source),
                    summary = stringResource(R.string.about_source_summary),
                    openIcon = open,
                    onClick = { uriHandler.openUri(sourceUrl) },
                    icon = painterResource(R.drawable.ic_code),
                    index = 0,
                    count = 3,
                )
                val appLicense = stringResource(R.string.about_app_license)
                SettingsRow(
                    title = appLicense,
                    summary = stringResource(R.string.about_app_license_summary),
                    icon = painterResource(R.drawable.ic_license),
                    index = 1,
                    count = 3,
                    trailing = { Chevron(chevron) },
                    onClick = { onLicense(appLicense, License.Gpl3) },
                )
                val count = openSourceComponents.size
                SettingsRow(
                    title = stringResource(R.string.about_licenses),
                    summary = pluralStringResource(
                        R.plurals.about_licenses_summary,
                        count,
                        count,
                        openSourceLicenses.keys.map { stringResource(it.short) }.joinToString(", "),
                    ),
                    icon = painterResource(R.drawable.ic_description),
                    index = 2,
                    count = 3,
                    trailing = { Chevron(chevron) },
                    onClick = onLicenses,
                )
            }
        }
        item(key = "data") {
            SettingsGroup(title = stringResource(R.string.about_data)) {
                val links = listOf(
                    DataLink(R.drawable.ic_commute, R.string.about_transitous, R.string.about_transitous_body, R.string.attribution_url),
                    DataLink(R.drawable.ic_map, R.string.about_map, R.string.about_map_body, R.string.about_map_url),
                    DataLink(R.drawable.ic_info, R.string.about_maplibre, R.string.about_maplibre_body, R.string.about_maplibre_url),
                    DataLink(R.drawable.ic_location_on, R.string.about_ign, R.string.about_ign_body, R.string.attribution_ign_url),
                    DataLink(R.drawable.ic_train, R.string.about_boarding, R.string.about_boarding_body, R.string.about_boarding_url),
                )
                links.forEachIndexed { index, link ->
                    val url = stringResource(link.url)
                    AboutLinkRow(
                        title = stringResource(link.title),
                        summary = stringResource(link.body),
                        openIcon = open,
                        onClick = { uriHandler.openUri(url) },
                        icon = painterResource(link.icon),
                        index = index,
                        count = links.size,
                    )
                }
            }
        }
        item(key = "privacy") {
            SettingsGroup(title = stringResource(R.string.about_privacy)) {
                Surface(color = MaterialTheme.colorScheme.surfaceContainer, shape = MaterialTheme.shapes.large) {
                    Column(Modifier.padding(Space.CardPadding), verticalArrangement = Arrangement.spacedBy(Space.S8)) {
                        listOf(
                            R.string.about_privacy_none,
                            R.string.about_privacy_requests,
                            R.string.privacy_ign,
                            R.string.about_privacy_device,
                        ).forEach { Text(stringResource(it), style = MaterialTheme.typography.bodyMedium) }
                    }
                }
            }
        }
    }
}

private class DataLink(val icon: Int, val title: Int, val body: Int, val url: Int)

@Composable
internal fun Chevron(icon: Painter) = Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))

@Composable
fun OpenSourceLicensesScreen(onBack: () -> Unit, onOpen: (title: String, license: License) -> Unit) {
    val groups = openSourceLicenses.map { (license, components) ->
        license to LicenseGroup(
            stringResource(license.title),
            entries = components.map { LicenseEntry(it.name, it.kind?.let { kind -> stringResource(kind) } ?: it.version) },
            summary = stringResource(license.summary),
        )
    }
    val count = openSourceComponents.size
    val resources = LocalResources.current
    LicensesScreen(
        title = stringResource(R.string.about_licenses),
        groups = groups.map { it.second },
        onOpen = { group, entry -> onOpen(entry.name, groups.first { it.second == group }.first) },
        openIcon = painterResource(R.drawable.ic_chevron_right),
        backIcon = painterResource(R.drawable.ic_arrow_back),
        backLabel = stringResource(R.string.back),
        onBack = onBack,
        modifier = Modifier.screenCard(),
        subtitle = pluralStringResource(R.plurals.licenses_subtitle, count, count),
        search = LicenseSearch(
            label = stringResource(R.string.licenses_search),
            icon = painterResource(R.drawable.ic_search),
            clearLabel = stringResource(R.string.licenses_search_clear),
            clearIcon = painterResource(R.drawable.ic_close),
            results = { resources.getQuantityString(R.plurals.licenses_found, it, it, count) },
            emptyTitle = stringResource(R.string.licenses_none),
            emptyText = stringResource(R.string.licenses_none_hint),
        ),
        details = LicenseDetails(painterResource(R.drawable.ic_expand_more), stringResource(R.string.licenses_read)),
    )
}

@Composable
fun LicenseScreen(title: String, license: License, onBack: () -> Unit) {
    val resources = LocalResources.current
    val paragraphs = remember(license) {
        licenseParagraphs(resources.openRawResource(license.text).bufferedReader().use { it.readText() })
    }
    LicenseTextScreen(
        title = title,
        paragraphs = paragraphs,
        backIcon = painterResource(R.drawable.ic_arrow_back),
        backLabel = stringResource(R.string.back),
        onBack = onBack,
        modifier = Modifier.screenCard(),
        subtitle = stringResource(license.title),
    )
}
