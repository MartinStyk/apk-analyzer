package sk.styk.martin.apkanalyzer.core.common.device

import sk.styk.martin.apkanalyzer.core.common.model.DeviceId

interface DeviceInfoProvider {
    val deviceId: DeviceId
    val deviceName: String?
    val manufacturer: String
    val model: String
    val supportedAbis: List<String>
    val isLowRamDevice: Boolean
}
