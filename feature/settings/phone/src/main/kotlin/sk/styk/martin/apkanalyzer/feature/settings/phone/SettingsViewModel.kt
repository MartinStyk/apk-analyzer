package sk.styk.martin.apkanalyzer.feature.settings.phone

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import sk.styk.martin.apkanalyzer.core.apphistory.api.capture.AppHistoryRecordingRepository
import sk.styk.martin.apkanalyzer.core.common.applanguage.AppLanguageRepository
import sk.styk.martin.apkanalyzer.core.common.settings.Key
import sk.styk.martin.apkanalyzer.core.common.settings.PersistenceRepository
import sk.styk.martin.apkanalyzer.core.entitlements.api.Entitlement
import sk.styk.martin.apkanalyzer.core.entitlements.api.EntitlementsRepository
import sk.styk.martin.apkanalyzer.core.featureflags.api.FeatureFlag
import sk.styk.martin.apkanalyzer.core.featureflags.api.FeatureFlagRepository
import javax.inject.Inject

@HiltViewModel
internal class SettingsViewModel @Inject constructor(
    private val persistenceRepository: PersistenceRepository,
    private val appLanguageRepository: AppLanguageRepository,
    appHistoryRecordingRepository: AppHistoryRecordingRepository,
    entitlementsRepository: EntitlementsRepository,
    featureFlagRepository: FeatureFlagRepository,
) : ViewModel() {

    private val eventChannel = Channel<SettingsEvent>(Channel.BUFFERED)
    val events = eventChannel.receiveAsFlow()

    private val pro = combine(
        featureFlagRepository.observe(FeatureFlag.Pro),
        entitlementsRepository.entitlements(),
        entitlementsRepository.offers(),
    ) { isProEnabled, entitlements, offers ->
        when {
            !isProEnabled || offers.none { it.entitlement == Entitlement.Pro } -> SettingsPro.Hidden
            Entitlement.Pro in entitlements -> SettingsPro.Owned
            else -> SettingsPro.NotOwned
        }
    }

    val state = combine(
        persistenceRepository.observe(Key.ColorScheme),
        persistenceRepository.observe(Key.HexFingerprintFormat),
        persistenceRepository.observe(Key.RecentlyViewedAppsEnabled),
        appHistoryRecordingRepository.recording(),
        pro,
    ) { colorScheme, fingerprintFormat, recentlyViewedEnabled, appHistoryRecording, pro ->
        SettingsState(
            colorScheme = colorScheme,
            fingerprintFormat = fingerprintFormat,
            recentlyViewedAppsEnabled = recentlyViewedEnabled,
            appHistoryRecording = appHistoryRecording,
            appLanguageSetting = this.appLanguageRepository.getAppLanguageSetting(),
            pro = pro,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SettingsState())

    fun onAction(action: SettingsAction) {
        when (action) {
            is SettingsAction.ColorSchemeSelected -> {
                viewModelScope.launch { persistenceRepository.save(Key.ColorScheme, action.colorScheme) }
            }

            is SettingsAction.FingerprintFormatSelected -> {
                viewModelScope.launch { persistenceRepository.save(Key.HexFingerprintFormat, action.fingerprintFormat) }
            }

            is SettingsAction.RecentlyViewedAppsToggled -> {
                viewModelScope.launch { persistenceRepository.save(Key.RecentlyViewedAppsEnabled, action.enabled) }
            }

            SettingsAction.OpenAppHistorySettings -> {
                eventChannel.trySend(SettingsEvent.OpenAppHistorySettings)
            }

            is SettingsAction.OpenLanguageSettings -> {
                eventChannel.trySend(SettingsEvent.OpenAppLanguageSettings)
            }

            SettingsAction.OpenPro -> {
                eventChannel.trySend(SettingsEvent.OpenPro)
            }

            SettingsAction.OpenFeatureFlags -> {
                if (BuildConfig.DEBUG) eventChannel.trySend(SettingsEvent.OpenFeatureFlags)
            }

            is SettingsAction.NavigateBack -> {
                eventChannel.trySend(SettingsEvent.NavigateBack)
            }
        }
    }
}
