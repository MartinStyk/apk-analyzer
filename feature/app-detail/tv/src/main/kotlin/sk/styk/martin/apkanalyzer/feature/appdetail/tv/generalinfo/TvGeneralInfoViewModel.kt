package sk.styk.martin.apkanalyzer.feature.appdetail.tv.generalinfo

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import sk.styk.martin.apkanalyzer.core.apps.api.model.AppDetail
import sk.styk.martin.apkanalyzer.core.apps.api.packaging.NativeLibraries
import sk.styk.martin.apkanalyzer.core.common.coroutines.DispatcherProvider
import sk.styk.martin.apkanalyzer.feature.appdetail.api.AppDetailInput
import sk.styk.martin.apkanalyzer.feature.appdetail.domain.AppDetailSection
import sk.styk.martin.apkanalyzer.feature.appdetail.domain.AppDetailSectionRepository
import sk.styk.martin.apkanalyzer.feature.appdetail.domain.nativeLibrariesOrFallback
import sk.styk.martin.apkanalyzer.feature.appdetail.domain.nativelibraries.DeviceAbiSupport
import sk.styk.martin.apkanalyzer.feature.appdetail.domain.nativelibraries.isIncompatibleWith
import sk.styk.martin.apkanalyzer.feature.appdetail.domain.relatedapps.RelatedApps
import sk.styk.martin.apkanalyzer.feature.appdetail.domain.relatedapps.RelatedAppsRepository

@HiltViewModel(assistedFactory = TvGeneralInfoViewModel.Factory::class)
internal class TvGeneralInfoViewModel @AssistedInject constructor(
    @Assisted appDetailInput: AppDetailInput,
    sectionRepository: AppDetailSectionRepository,
    dispatcherProvider: DispatcherProvider,
    relatedAppsRepository: RelatedAppsRepository,
    deviceAbiSupport: DeviceAbiSupport,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(appDetailInput: AppDetailInput): TvGeneralInfoViewModel
    }

    val state: StateFlow<TvGeneralInfoState>
        field = MutableStateFlow<TvGeneralInfoState>(TvGeneralInfoState.Loading)

    init {
        viewModelScope.launch(dispatcherProvider.default()) {
            val deviceAbis = deviceAbiSupport.supportedAbis(appDetailInput)
            sectionRepository.detail(appDetailInput)
                .onSuccess { detail ->
                    state.value = detail.toGeneralInfoState(NativeLibraries.Empty, deviceAbis)
                    val section = sectionRepository.nativeLibrariesOrFallback(appDetailInput)
                    val nativeLibraries = (section as? AppDetailSection.Available)?.value ?: NativeLibraries.Empty
                    val loaded = detail.toGeneralInfoState(nativeLibraries, deviceAbis)
                    state.value = loaded
                    if (detail.info.sharedUserId != null) {
                        state.value = loaded.copy(relatedApps = relatedAppsRepository.relatedApps(appDetailInput, detail).getOrDefault(RelatedApps()))
                    }
                }
                .onFailure { state.value = TvGeneralInfoState.Error }
        }
    }
}

private fun AppDetail.toGeneralInfoState(libraries: NativeLibraries, deviceAbis: List<String>) = TvGeneralInfoState.Loaded(
    applicationName = info.applicationName,
    packageName = info.packageName,
    processName = info.processName,
    uid = info.uid,
    sharedUserId = info.sharedUserId,
    description = info.description,
    versionName = info.versionName,
    versionCode = info.versionCode,
    minSdkVersion = info.minSdkVersion,
    minSdkLabel = info.minSdkLabel,
    targetSdkVersion = info.targetSdkVersion,
    targetSdkLabel = info.targetSdkLabel,
    isSystemApp = info.isSystemApp,
    isDebuggable = info.isDebuggable,
    allowsBackup = info.allowsBackup,
    usesCleartextTraffic = info.usesCleartextTraffic,
    source = info.source,
    installSourceChain = info.installSourceChain,
    firstInstallTime = info.firstInstallTime,
    lastUpdateTime = info.lastUpdateTime,
    lastUsedTime = info.lastUsedTime,
    apkDirectory = info.apkDirectory,
    dataDirectory = info.dataDirectory,
    installLocation = info.installLocation.name,
    apkSize = info.apkSize,
    totalSize = info.totalSize,
    nativeLibraryAbis = libraries.abis,
    nativeLibraryCount = libraries.libraryNames.size,
    deviceSupportedAbis = deviceAbis,
    isNativeLibraryDeviceIncompatible = libraries.isIncompatibleWith(deviceAbis),
    installedSplitsCount = info.installedSplits.size,
)
