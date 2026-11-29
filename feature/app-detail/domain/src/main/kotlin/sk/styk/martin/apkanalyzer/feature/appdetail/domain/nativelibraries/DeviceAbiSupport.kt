package sk.styk.martin.apkanalyzer.feature.appdetail.domain.nativelibraries

import sk.styk.martin.apkanalyzer.core.apps.api.packaging.NativeLibraries
import sk.styk.martin.apkanalyzer.core.common.device.DeviceInfoProvider
import sk.styk.martin.apkanalyzer.feature.appdetail.api.AppDetailInput
import sk.styk.martin.apkanalyzer.feature.appdetail.domain.isOnDevice
import javax.inject.Inject

class DeviceAbiSupport @Inject constructor(private val deviceInfoProvider: DeviceInfoProvider) {
    fun supportedAbis(input: AppDetailInput): List<String> = if (input.isOnDevice) deviceInfoProvider.supportedAbis else emptyList()
}

fun NativeLibraries.isIncompatibleWith(supportedAbis: List<String>): Boolean = supportedAbis.isNotEmpty() && hasNativeCode && abis.none { it in supportedAbis }
