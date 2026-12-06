package sk.styk.martin.apkanalyzer.core.apphistory.impl.storage

import androidx.room.Room
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import sk.styk.martin.apkanalyzer.core.apphistory.api.timeline.model.AppHistoryDevice
import sk.styk.martin.apkanalyzer.core.apphistory.impl.storage.database.AppHistoryDatabase
import sk.styk.martin.apkanalyzer.core.apphistory.impl.storage.util.AppHistoryRecordDecoder
import sk.styk.martin.apkanalyzer.core.apphistory.impl.storage.util.AppHistoryRecordEncoder
import sk.styk.martin.apkanalyzer.core.apps.api.model.Detail.WhatsApp
import sk.styk.martin.apkanalyzer.core.apps.api.packaging.NativeLibraries
import sk.styk.martin.apkanalyzer.core.apps.api.sdkversion.SdkVersionResolverFake
import sk.styk.martin.apkanalyzer.core.common.coroutines.TestDispatcherProvider
import sk.styk.martin.apkanalyzer.core.common.digest.DigestManager
import sk.styk.martin.apkanalyzer.core.common.model.DeviceId
import sk.styk.martin.apkanalyzer.core.common.model.PackageName
import java.time.Instant

@RunWith(RobolectricTestRunner::class)
class AppHistoryPersistenceRepositoryImplTest {

    @get:Rule
    val dispatcherProvider = TestDispatcherProvider()

    private val database = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), AppHistoryDatabase::class.java).build()
    private val repository = AppHistoryPersistenceRepositoryImpl(
        appHistoryGateDao = database.appHistoryGateDao(),
        appHistoryWriteDao = database.appHistoryWriteDao(),
        appHistoryReadDao = database.appHistoryReadDao(),
        encoder = AppHistoryRecordEncoder(DigestManager()),
        decoder = AppHistoryRecordDecoder(SdkVersionResolverFake()),
        dispatcherProvider = dispatcherProvider,
    )

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `Given a newer record from another phone When reading the latest capture keys Then only this phone counts`() = runTest {
        repository.save(aRecord(phone = THIS_PHONE, versionCode = 1, capturedAt = 1_000), Pixel8)
        repository.save(aRecord(phone = OTHER_PHONE, versionCode = 2, capturedAt = 2_000), Pixel8)

        val latest = repository.latestCaptureKey(WhatsApp.info.packageName, THIS_PHONE).getOrThrow()
        val latestByPackage = repository.latestCaptureKeys(THIS_PHONE).getOrThrow()

        latest?.versionCode shouldBe 1L
        latestByPackage.getValue(WhatsApp.info.packageName).versionCode shouldBe 1L
    }

    @Test
    fun `Given records from two phones When reading this phone history Then the other phone is left out`() = runTest {
        repository.save(aRecord(phone = THIS_PHONE, versionCode = 1, capturedAt = 1_000), Pixel8)
        repository.save(aRecord(phone = OTHER_PHONE, versionCode = 2, capturedAt = 2_000), Pixel8)

        val observed = repository.observe(WhatsApp.info.packageName, THIS_PHONE).first().getOrThrow()
        val read = repository.records(WhatsApp.info.packageName, THIS_PHONE).getOrThrow()
        val headers = repository.observeHeaders(THIS_PHONE).first().getOrThrow()

        observed.map { it.record.captureKey.versionCode } shouldBe listOf(1L)
        read.map { it.record.captureKey.versionCode } shouldBe listOf(1L)
        headers.map { it.versionCode } shouldBe listOf(1L)
    }

    @Test
    fun `Given history from two phones When listing other phones Then the other phone comes with its recorded range`() = runTest {
        repository.save(aRecord(phone = THIS_PHONE, versionCode = 1, capturedAt = 1_000), Pixel8)
        repository.save(aRecord(phone = OTHER_PHONE, versionCode = 1, capturedAt = 2_000), Pixel6)
        repository.save(aRecord(phone = OTHER_PHONE, versionCode = 1, capturedAt = 5_000, packageName = Signal), Pixel6)

        val otherPhones = repository.observeOtherDevices(THIS_PHONE).first().getOrThrow()
        val otherPhonesWithWhatsApp = repository.observeOtherDevices(WhatsApp.info.packageName, THIS_PHONE).first().getOrThrow()

        otherPhones shouldBe listOf(anOtherPhone(firstRecordedAt = 2_000, lastRecordedAt = 5_000))
        otherPhonesWithWhatsApp shouldBe listOf(anOtherPhone(firstRecordedAt = 2_000, lastRecordedAt = 2_000))
    }

    @Test
    fun `Given a phone renamed between captures When listing other phones Then its latest name is shown`() = runTest {
        repository.save(aRecord(phone = OTHER_PHONE, versionCode = 1, capturedAt = 1_000), Pixel6.copy(name = "Old phone"))
        repository.save(aRecord(phone = OTHER_PHONE, versionCode = 2, capturedAt = 2_000), Pixel6.copy(name = "Martin's Pixel"))

        val otherPhone = repository.observeOtherDevices(THIS_PHONE).first().getOrThrow().single()

        otherPhone.name shouldBe "Martin's Pixel"
    }

    @Test
    fun `Given phones without a recorded name When listing other phones Then manufacturer and model name them`() = runTest {
        repository.save(
            aRecord(phone = DeviceId("galaxy"), versionCode = 1, capturedAt = 1_000),
            AppHistoryDeviceInfo(manufacturer = "samsung", model = "SM-S918B", name = null),
        )
        repository.save(
            aRecord(phone = DeviceId("oneplus"), versionCode = 1, capturedAt = 2_000),
            AppHistoryDeviceInfo(manufacturer = "OnePlus", model = "OnePlus 9", name = null),
        )

        val names = repository.observeOtherDevices(THIS_PHONE).first().getOrThrow().map { it.name }

        names shouldBe listOf("OnePlus 9", "Samsung SM-S918B")
    }

    @Test
    fun `Given a record with hybrid signers When reading it back Then the hybrid signers are kept`() = runTest {
        repository.save(aRecord(phone = THIS_PHONE, versionCode = 1, capturedAt = 1_000, hybridSignerCertificateHashesSha256 = HybridSigners), Pixel8)

        val read = repository.records(WhatsApp.info.packageName, THIS_PHONE).getOrThrow().single()

        read.record.hybridSignerCertificateHashesSha256 shouldBe HybridSigners
    }
}

private val HybridSigners = setOf(
    "e5f2cbcfd921c68a65c78f9ac0fbfa54ac1af1d3102b1c0c6df15d4b82f15777",
    "9db49c1beca214230b76dc23f767dcca9bb6fe550e7b2f3c0fa627654487a44d",
)

private val THIS_PHONE = DeviceId("this-phone")
private val OTHER_PHONE = DeviceId("other-phone")

private val Signal = PackageName("org.thoughtcrime.securesms")
private val Pixel8 = AppHistoryDeviceInfo(manufacturer = "Google", model = "Pixel 8", name = "Pixel 8")
private val Pixel6 = AppHistoryDeviceInfo(manufacturer = "Google", model = "Pixel 6", name = "Pixel 6")

private fun anOtherPhone(firstRecordedAt: Long, lastRecordedAt: Long) = AppHistoryDevice(
    id = OTHER_PHONE,
    name = "Pixel 6",
    firstRecordedAt = Instant.ofEpochMilli(firstRecordedAt),
    lastRecordedAt = Instant.ofEpochMilli(lastRecordedAt),
)

private fun aRecord(
    phone: DeviceId,
    versionCode: Long,
    capturedAt: Long,
    packageName: PackageName = WhatsApp.info.packageName,
    hybridSignerCertificateHashesSha256: Set<String> = emptySet(),
) = AppHistoryRecord(
    packageName = packageName,
    capturedAt = Instant.ofEpochMilli(capturedAt),
    captureKey = AppHistoryCaptureKey(
        deviceId = phone,
        firstInstallTime = Instant.ofEpochMilli(1_000),
        lastUpdateTime = Instant.ofEpochMilli(capturedAt),
        versionCode = versionCode,
    ),
    detail = WhatsApp.copy(info = WhatsApp.info.copy(packageName = packageName, versionCode = versionCode, versionName = "$versionCode.0")),
    nativeLibraries = CapturedSection.Captured(NativeLibraries.Empty),
    signingScheme = CapturedSection.Captured(emptyList()),
    hybridSignerCertificateHashesSha256 = hybridSignerCertificateHashesSha256,
)
