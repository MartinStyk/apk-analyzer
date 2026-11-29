package sk.styk.martin.apkanalyzer.core.common.device

class DeviceInfoProviderFake(
    override val deviceId: String = "device",
    override val manufacturer: String = "Google",
    override val model: String = "Pixel",
    override val supportedAbis: List<String> = listOf("arm64-v8a", "armeabi-v7a"),
    override var isLowRamDevice: Boolean = false,
) : DeviceInfoProvider
