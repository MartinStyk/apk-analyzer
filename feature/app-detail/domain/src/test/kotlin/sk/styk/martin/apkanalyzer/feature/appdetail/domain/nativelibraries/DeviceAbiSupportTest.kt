package sk.styk.martin.apkanalyzer.feature.appdetail.domain.nativelibraries

import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import org.junit.Test
import sk.styk.martin.apkanalyzer.core.apps.api.packaging.NativeLibraries
import sk.styk.martin.apkanalyzer.core.apps.api.packaging.NativeLibraryFile
import sk.styk.martin.apkanalyzer.core.common.device.DeviceInfoProviderFake
import sk.styk.martin.apkanalyzer.core.common.model.megabytes
import sk.styk.martin.apkanalyzer.feature.appdetail.api.AppDetailInput
import java.time.Instant

class DeviceAbiSupportTest {

    private val deviceAbiSupport = DeviceAbiSupport(DeviceInfoProviderFake(supportedAbis = listOf("arm64-v8a")))

    @Test
    fun `Given a historical snapshot When reading supported ABIs Then no device ABIs are used`() {
        val input = AppDetailInput.Historical(packageName = "com.whatsapp", snapshotId = 1, capturedAt = Instant.EPOCH)

        val supportedAbis = deviceAbiSupport.supportedAbis(input)

        supportedAbis.shouldBeEmpty()
    }

    @Test
    fun `Given libraries for one supported ABI among others When checking Then the app is compatible`() {
        val libraries = aNativeLibraries("arm64-v8a", "x86_64")

        val isIncompatible = libraries.isIncompatibleWith(listOf("arm64-v8a"))

        isIncompatible shouldBe false
    }

    @Test
    fun `Given libraries only for other ABIs When checking Then the app is incompatible`() {
        val libraries = aNativeLibraries("armeabi-v7a", "x86")

        val isIncompatible = libraries.isIncompatibleWith(listOf("arm64-v8a"))

        isIncompatible shouldBe true
    }

    @Test
    fun `Given an app without native code When checking Then the app is compatible`() {
        val isIncompatible = NativeLibraries.Empty.isIncompatibleWith(listOf("arm64-v8a"))

        isIncompatible shouldBe false
    }

    @Test
    fun `Given unknown device ABIs When checking native code Then the app is not flagged`() {
        val libraries = aNativeLibraries("armeabi-v7a")

        val isIncompatible = libraries.isIncompatibleWith(emptyList())

        isIncompatible shouldBe false
    }
}

private fun aNativeLibraries(vararg abis: String) = NativeLibraries(
    files = abis.map { abi -> NativeLibraryFile(name = "libapp.so", abi = abi, size = 1.megabytes, containingApkFileName = "base.apk") },
)
