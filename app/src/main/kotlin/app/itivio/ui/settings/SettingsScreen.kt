package app.itivio.ui.settings

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import app.itivio.R
import app.itivio.domain.JourneyOptions
import app.itivio.domain.ThemeMode
import app.itivio.domain.WalkingSpeed
import app.itivio.ui.common.screenCard
import app.itivio.ui.results.JourneyOptionsDialog
import app.kit.ui.ConfirmDialog
import app.kit.ui.KitScreen
import app.kit.ui.LanguageRow
import app.kit.ui.SettingsGroup
import app.kit.ui.SettingsRow
import app.kit.ui.ThemePicker
import app.kit.ui.appLanguageAvailable
import app.kit.theme.ThemeMode as KitThemeMode

/**
 * The settings: theme, language, journey options, stored data, and the way to the about screen.
 * [options] is null until the stored options are read; the row is off until then.
 */
@Composable
fun SettingsScreen(
    theme: ThemeMode,
    options: JourneyOptions?,
    onBack: () -> Unit,
    onTheme: (ThemeMode) -> Unit,
    onOptions: (JourneyOptions) -> Unit,
    onClearRecents: () -> Unit,
    onDeleteAll: () -> Unit,
    onAbout: () -> Unit,
    disruptionAlerts: Boolean = false,
    severeAlertsOnly: Boolean = true,
    onDisruptionAlerts: (Boolean) -> Unit = {},
    onSevereAlertsOnly: (Boolean) -> Unit = {},
    shortcutTimes: Boolean = false,
    onShortcutTimes: (Boolean) -> Unit = {},
) {
    // An alert without this permission is checked, but Android shows no notification.
    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    var editingOptions by rememberSaveable { mutableStateOf(false) }
    var confirmingDelete by rememberSaveable { mutableStateOf(false) }
    KitScreen(
        title = stringResource(R.string.settings_title),
        backIcon = painterResource(R.drawable.ic_arrow_back),
        backLabel = stringResource(R.string.back),
        onBack = onBack,
        modifier = Modifier.screenCard(),
    ) {
        item(key = "appearance") {
            SettingsGroup(title = stringResource(R.string.settings_appearance)) {
                val count = if (appLanguageAvailable) 2 else 1
                ThemePicker(
                    themeMode = KitThemeMode.entries[theme.ordinal],
                    onThemeModeChange = { onTheme(ThemeMode.entries[it.ordinal]) },
                    title = stringResource(R.string.settings_theme),
                    label = { stringResource(it.label()) },
                    icon = { painterResource(it.icon()) },
                    index = 0,
                    count = count,
                )
                LanguageRow(
                    title = stringResource(R.string.settings_language),
                    summary = { language, setForApp ->
                        stringResource(if (setForApp) R.string.settings_language_app else R.string.settings_language_system, language)
                    },
                    icon = painterResource(R.drawable.ic_language),
                    index = 1,
                    count = count,
                    openIcon = painterResource(R.drawable.ic_open_in_new),
                )
            }
        }
        item(key = "journeys") {
            SettingsGroup(title = stringResource(R.string.settings_journeys)) {
                SettingsRow(
                    title = stringResource(R.string.options_title),
                    summary = options?.let { optionsSummary(it) } ?: stringResource(R.string.settings_options_body),
                    icon = painterResource(R.drawable.ic_tune),
                    index = 0,
                    count = 2,
                    enabled = options != null,
                    onClick = { editingOptions = true },
                )
                SettingsRow(
                    title = stringResource(R.string.settings_shortcut_times),
                    summary = stringResource(R.string.settings_shortcut_times_body),
                    icon = painterResource(R.drawable.ic_schedule),
                    index = 1,
                    count = 2,
                    checked = shortcutTimes,
                    onCheckedChange = onShortcutTimes,
                )
            }
        }
        item(key = "notifications") {
            SettingsGroup(title = stringResource(R.string.settings_notifications)) {
                val count = if (disruptionAlerts) 2 else 1
                SettingsRow(
                    title = stringResource(R.string.settings_disruption_alerts),
                    summary = stringResource(R.string.settings_disruption_alerts_body),
                    icon = painterResource(R.drawable.ic_warning),
                    index = 0,
                    count = count,
                    checked = disruptionAlerts,
                    onCheckedChange = { on ->
                        onDisruptionAlerts(on)
                        if (on && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    },
                )
                if (disruptionAlerts) {
                    SettingsRow(
                        title = stringResource(R.string.settings_severe_only),
                        summary = stringResource(R.string.settings_severe_only_body),
                        icon = painterResource(R.drawable.ic_info),
                        index = 1,
                        count = count,
                        checked = severeAlertsOnly,
                        onCheckedChange = onSevereAlertsOnly,
                    )
                }
            }
        }
        item(key = "data") {
            SettingsGroup(title = stringResource(R.string.settings_data)) {
                SettingsRow(
                    title = stringResource(R.string.saved_clear_recents),
                    summary = stringResource(R.string.settings_clear_recents_body),
                    icon = painterResource(R.drawable.ic_history),
                    index = 0,
                    count = 2,
                    onClick = onClearRecents,
                )
                SettingsRow(
                    title = stringResource(R.string.settings_delete_all),
                    summary = stringResource(R.string.settings_delete_all_body),
                    icon = painterResource(R.drawable.ic_delete),
                    index = 1,
                    count = 2,
                    onClick = { confirmingDelete = true },
                )
            }
        }
        item(key = "about") {
            SettingsGroup(title = stringResource(R.string.about_title)) {
                val chevron = painterResource(R.drawable.ic_chevron_right)
                SettingsRow(
                    title = stringResource(R.string.settings_about),
                    summary = stringResource(R.string.settings_about_body),
                    icon = painterResource(R.drawable.ic_info),
                    trailing = { Chevron(chevron) },
                    onClick = onAbout,
                )
            }
        }
    }

    if (editingOptions && options != null) {
        JourneyOptionsDialog(
            options = options,
            onDismiss = { editingOptions = false },
            onConfirm = {
                editingOptions = false
                onOptions(it)
            },
        )
    }
    if (confirmingDelete) {
        ConfirmDialog(
            title = stringResource(R.string.settings_delete_all_question),
            text = stringResource(R.string.settings_delete_all_warning),
            confirmLabel = stringResource(R.string.settings_delete),
            cancelLabel = stringResource(R.string.cancel),
            onConfirm = {
                confirmingDelete = false
                onDeleteAll()
            },
            onDismiss = { confirmingDelete = false },
            icon = painterResource(R.drawable.ic_delete),
        )
    }
}

/** The journey options in a few words: only the ones away from their default. */
@Composable
internal fun optionsSummary(options: JourneyOptions): String {
    if (options.isDefault) return stringResource(R.string.settings_options_default)
    val parts = buildList {
        val off = options.excludedModes.size
        if (off > 0) add(pluralStringResource(R.plurals.settings_options_modes_off, off, off))
        when (val limit = options.maxTransfers) {
            null -> Unit
            0 -> add(stringResource(R.string.settings_options_direct))
            else -> add(stringResource(R.string.settings_options_max_transfers, pluralStringResource(R.plurals.transfers, limit, limit)))
        }
        if (options.wheelchair) add(stringResource(R.string.options_wheelchair))
        else if (options.walkingSpeed == WalkingSpeed.SLOW) add(stringResource(R.string.settings_options_slow))
        else if (options.walkingSpeed == WalkingSpeed.FAST) add(stringResource(R.string.settings_options_fast))
    }
    return parts.joinToString(" · ")
}

private fun KitThemeMode.label(): Int = when (this) {
    KitThemeMode.System -> R.string.settings_theme_system
    KitThemeMode.Light -> R.string.settings_theme_light
    KitThemeMode.Dark -> R.string.settings_theme_dark
}

private fun KitThemeMode.icon(): Int = when (this) {
    KitThemeMode.System -> R.drawable.ic_routine
    KitThemeMode.Light -> R.drawable.ic_light_mode
    KitThemeMode.Dark -> R.drawable.ic_dark_mode
}
