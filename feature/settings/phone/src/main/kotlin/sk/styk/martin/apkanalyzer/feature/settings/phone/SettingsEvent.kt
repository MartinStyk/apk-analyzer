package sk.styk.martin.apkanalyzer.feature.settings.phone

sealed interface SettingsEvent {
    data object NavigateBack : SettingsEvent
    data object OpenAppHistorySettings : SettingsEvent
    data object OpenAppLanguageSettings : SettingsEvent
    data object OpenFeatureFlags : SettingsEvent
    data object OpenPro : SettingsEvent
}
