package sk.styk.martin.apkanalyzer.core.common.device

import sk.styk.martin.apkanalyzer.core.common.model.DeviceId

class DeviceInfoProviderFake(
    override val deviceId: DeviceId = DeviceId("device"),
    override var deviceName: String? = null,
    override val manufacturer: String = "Google",
    override val model: String = "Pixel",
    override val supportedAbis: List<String> = listOf("arm64-v8a", "armeabi-v7a"),
    override var isLowRamDevice: Boolean = false,
) : DeviceInfoProvider
