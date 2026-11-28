package sk.styk.martin.apkanalyzer.feature.settings.phone

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import sk.styk.martin.apkanalyzer.core.apphistory.api.capture.AppHistoryRecording
import sk.styk.martin.apkanalyzer.core.common.applanguage.AppLanguageSetting
import sk.styk.martin.apkanalyzer.core.common.settings.ColorAppScheme
import sk.styk.martin.apkanalyzer.core.common.settings.FingerprintFormat
import sk.styk.martin.apkanalyzer.core.common.util.openAppLanguageSettings
import sk.styk.martin.apkanalyzer.core.designsystem.foundation.icons.ApkAnalyzerIcons
import sk.styk.martin.apkanalyzer.core.designsystem.foundation.theme.AppTheme
import sk.styk.martin.apkanalyzer.core.designsystem.phone.components.Chip
import sk.styk.martin.apkanalyzer.core.designsystem.phone.components.Icon
import sk.styk.martin.apkanalyzer.core.designsystem.phone.components.ProMark
import sk.styk.martin.apkanalyzer.core.designsystem.phone.components.Switch
import sk.styk.martin.apkanalyzer.core.designsystem.phone.components.Text
import sk.styk.martin.apkanalyzer.core.designsystem.phone.components.Toolbar
import sk.styk.martin.apkanalyzer.core.designsystem.phone.modifier.card
import sk.styk.martin.apkanalyzer.core.designsystem.phone.modifier.sharedBounds
import sk.styk.martin.apkanalyzer.core.designsystem.phone.theme.ApkAnalyzerTheme

private val SettingsRowMinHeight = 48.dp

@Composable
internal fun SettingsScreen(
    onBack: () -> Unit,
    onAppHistorySettings: () -> Unit,
    onOpenPro: () -> Unit,
    modifier: Modifier = Modifier,
    onFeatureFlags: (() -> Unit)? = null,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current

    LaunchedEffect(onBack, onAppHistorySettings, onFeatureFlags, onOpenPro) {
        viewModel.events.collect { event ->
            when (event) {
                is SettingsEvent.NavigateBack -> onBack()
                SettingsEvent.OpenAppHistorySettings -> onAppHistorySettings()
                is SettingsEvent.OpenAppLanguageSettings -> context.openAppLanguageSettings()
                SettingsEvent.OpenFeatureFlags -> if (BuildConfig.DEBUG) onFeatureFlags?.invoke()
                SettingsEvent.OpenPro -> onOpenPro()
            }
        }
    }

    SettingsContent(
        state = state,
        onAction = viewModel::onAction,
        modifier = modifier,
        developerOptions = if (BuildConfig.DEBUG) {
            SettingsDeveloperOptions(
                stringResource(R.string.feature_flags_debug),
                stringResource(R.string.feature_flags_title),
            )
        } else {
            null
        },
    )
}

@Composable
private fun SettingsContent(
    state: SettingsState,
    onAction: (SettingsAction) -> Unit,
    modifier: Modifier = Modifier,
    developerOptions: SettingsDeveloperOptions? = null,
) {
    Column(
        modifier = modifier
            .sharedBounds("settings")
            .fillMaxSize()
            .background(AppTheme.colors.background),
    ) {
        Toolbar(
            title = stringResource(R.string.settings_title),
            onBack = { onAction(SettingsAction.NavigateBack) },
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            when (state.pro) {
                SettingsPro.Hidden -> Unit

                SettingsPro.NotOwned -> ProRow(
                    title = stringResource(R.string.settings_pro_title),
                    body = stringResource(R.string.settings_pro_body),
                    onClick = { onAction(SettingsAction.OpenPro) },
                )

                SettingsPro.Owned -> ProRow(
                    title = stringResource(R.string.settings_pro_active),
                    body = stringResource(R.string.settings_pro_active_body),
                    onClick = null,
                )
            }

            AppearanceSection(
                colorScheme = state.colorScheme,
                fingerprintFormat = state.fingerprintFormat,
                onColorSchemeSelect = { onAction(SettingsAction.ColorSchemeSelected(it)) },
                onFingerprintFormatSelect = { onAction(SettingsAction.FingerprintFormatSelected(it)) },
            )

            AppsSection(
                recentlyViewedAppsEnabled = state.recentlyViewedAppsEnabled,
                appHistoryRecording = state.appHistoryRecording,
                onRecentlyViewedAppsToggle = { onAction(SettingsAction.RecentlyViewedAppsToggled(it)) },
                onOpenAppHistorySettings = { onAction(SettingsAction.OpenAppHistorySettings) },
            )

            if (state.appLanguageSetting is AppLanguageSetting.Available) {
                LanguageSection(
                    appLanguageSetting = state.appLanguageSetting,
                    onOpenLanguageSettings = { onAction(SettingsAction.OpenLanguageSettings) },
                )
            }

            if (developerOptions != null) {
                Column {
                    Text(
                        text = developerOptions.title,
                        style = AppTheme.typography.titleMedium,
                        color = AppTheme.colors.onBackground,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .card()
                            .clickable { onAction(SettingsAction.OpenFeatureFlags) }
                            .padding(16.dp)
                            .heightIn(min = SettingsRowMinHeight),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = developerOptions.featureFlagsTitle,
                            style = AppTheme.typography.bodyMedium,
                            color = AppTheme.colors.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                        Icon(imageVector = ApkAnalyzerIcons.ChevronRight, contentDescription = null)
                    }
                }
            }
        }
    }
}

@Composable
private fun AppearanceSection(
    colorScheme: ColorAppScheme,
    fingerprintFormat: FingerprintFormat,
    onColorSchemeSelect: (ColorAppScheme) -> Unit,
    onFingerprintFormatSelect: (FingerprintFormat) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        Text(
            text = stringResource(R.string.settings_appearance),
            style = AppTheme.typography.titleMedium,
            color = AppTheme.colors.onBackground,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .card()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = stringResource(R.string.settings_color_scheme),
                style = AppTheme.typography.bodyMedium,
                color = AppTheme.colors.onSurface,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ColorAppScheme.entries.forEach { scheme ->
                    Chip(
                        label = scheme.displayName(),
                        selected = colorScheme == scheme,
                        onClick = { onColorSchemeSelect(scheme) },
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = stringResource(R.string.settings_fingerprint_format),
                style = AppTheme.typography.bodyMedium,
                color = AppTheme.colors.onSurface,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FingerprintFormat.entries.forEach { format ->
                    Chip(
                        label = format.displayName(),
                        selected = fingerprintFormat == format,
                        onClick = { onFingerprintFormatSelect(format) },
                    )
                }
            }
        }
    }
}

@Composable
private fun AppsSection(
    recentlyViewedAppsEnabled: Boolean,
    appHistoryRecording: AppHistoryRecording,
    onRecentlyViewedAppsToggle: (Boolean) -> Unit,
    onOpenAppHistorySettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        Text(
            text = stringResource(R.string.settings_apps_section),
            style = AppTheme.typography.titleMedium,
            color = AppTheme.colors.onBackground,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .card(),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .heightIn(min = SettingsRowMinHeight),
            ) {
                val recentlyViewedLabel = stringResource(R.string.settings_recently_viewed_toggle)
                Text(
                    text = recentlyViewedLabel,
                    style = AppTheme.typography.bodyMedium,
                    color = AppTheme.colors.onSurface,
                )
                Switch(
                    checked = recentlyViewedAppsEnabled,
                    onCheckedChange = onRecentlyViewedAppsToggle,
                    modifier = Modifier.semantics { contentDescription = recentlyViewedLabel },
                )
            }
            if (appHistoryRecording != AppHistoryRecording.Unavailable) {
                NavigationRow(
                    label = stringResource(R.string.settings_app_history),
                    value = stringResource(
                        if (appHistoryRecording == AppHistoryRecording.On) R.string.settings_app_history_on else R.string.settings_app_history_off,
                    ),
                    onClick = onOpenAppHistorySettings,
                )
            }
        }
    }
}

@Composable
private fun NavigationRow(
    label: String,
    value: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .heightIn(min = SettingsRowMinHeight),
    ) {
        Text(
            text = label,
            style = AppTheme.typography.bodyMedium,
            color = AppTheme.colors.onSurface,
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = value,
                style = AppTheme.typography.bodyMedium,
                color = AppTheme.colors.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.width(4.dp))
            Icon(
                imageVector = ApkAnalyzerIcons.ChevronRight,
                contentDescription = null,
                tint = AppTheme.colors.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun LanguageSection(
    appLanguageSetting: AppLanguageSetting.Available,
    onOpenLanguageSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        Text(
            text = stringResource(R.string.settings_language_section),
            style = AppTheme.typography.titleMedium,
            color = AppTheme.colors.onBackground,
        )
        Spacer(modifier = Modifier.height(8.dp))
        NavigationRow(
            label = stringResource(R.string.settings_language_app_language),
            value = appLanguageSetting.displayText(),
            onClick = onOpenLanguageSettings,
            modifier = Modifier.card(),
        )
    }
}

@Composable
private fun AppLanguageSetting.Available.displayText(): String = when (this) {
    AppLanguageSetting.Available.SystemDefault -> stringResource(R.string.settings_language_system_default)
    is AppLanguageSetting.Available.Specific -> displayName
}

@Composable
private fun ColorAppScheme.displayName(): String = when (this) {
    ColorAppScheme.Day -> stringResource(R.string.settings_color_scheme_day)
    ColorAppScheme.Night -> stringResource(R.string.settings_color_scheme_night)
    ColorAppScheme.FollowSystem -> stringResource(R.string.settings_color_scheme_follow_system)
}

@Composable
private fun FingerprintFormat.displayName(): String = when (this) {
    FingerprintFormat.ColonSeparated -> stringResource(R.string.settings_fingerprint_format_colon_separated)
    FingerprintFormat.Continuous -> stringResource(R.string.settings_fingerprint_format_continuous)
}

@Composable
private fun ProRow(
    title: String,
    body: String,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        modifier = modifier
            .fillMaxWidth()
            .card()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(16.dp)
            .heightIn(min = SettingsRowMinHeight),
    ) {
        ProMark(size = 24.dp)
        Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.weight(1f)) {
            Text(text = title, style = AppTheme.typography.titleMedium, color = AppTheme.colors.onSurface)
            Text(text = body, style = AppTheme.typography.bodyMedium, color = AppTheme.colors.onSurfaceVariant)
        }
        if (onClick != null) {
            Icon(imageVector = ApkAnalyzerIcons.ChevronRight, contentDescription = null)
        }
    }
}

@Preview
@Composable
private fun SettingsContentPreview() {
    ApkAnalyzerTheme {
        SettingsContent(
            state = SettingsState(
                colorScheme = ColorAppScheme.FollowSystem,
                recentlyViewedAppsEnabled = true,
                appHistoryRecording = AppHistoryRecording.On,
                appLanguageSetting = AppLanguageSetting.Available.SystemDefault,
                pro = SettingsPro.NotOwned,
            ),
            onAction = {},
            developerOptions = SettingsDeveloperOptions("Debug", "Feature flags"),
        )
    }
}

@Preview
@Composable
private fun SettingsContentDayRecentlyDisabledPreview() {
    ApkAnalyzerTheme {
        SettingsContent(
            state = SettingsState(
                colorScheme = ColorAppScheme.Day,
                recentlyViewedAppsEnabled = false,
                appLanguageSetting = AppLanguageSetting.Available.Specific("English"),
                pro = SettingsPro.Owned,
            ),
            onAction = {},
        )
    }
}
