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
import sk.styk.martin.apkanalyzer.core.apphistory.impl.storage.database.AppHistoryDatabase
import sk.styk.martin.apkanalyzer.core.apphistory.impl.storage.util.AppHistoryRecordDecoder
import sk.styk.martin.apkanalyzer.core.apphistory.impl.storage.util.AppHistoryRecordEncoder
import sk.styk.martin.apkanalyzer.core.apps.api.model.Detail.WhatsApp
import sk.styk.martin.apkanalyzer.core.apps.api.packaging.NativeLibraries
import sk.styk.martin.apkanalyzer.core.apps.api.sdkversion.SdkVersionResolverFake
import sk.styk.martin.apkanalyzer.core.common.coroutines.TestDispatcherProvider
import sk.styk.martin.apkanalyzer.core.common.digest.DigestManager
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
        repository.save(aRecord(phone = THIS_PHONE, versionCode = 1, capturedAt = 1_000), Pixel)
        repository.save(aRecord(phone = OTHER_PHONE, versionCode = 2, capturedAt = 2_000), Pixel)

        val latest = repository.latestCaptureKey(WhatsApp.info.packageName, THIS_PHONE).getOrThrow()
        val latestByPackage = repository.latestCaptureKeys(THIS_PHONE).getOrThrow()

        latest?.versionCode shouldBe 1L
        latestByPackage.getValue(WhatsApp.info.packageName).versionCode shouldBe 1L
    }

    @Test
    fun `Given records from two phones When reading this phone history Then the other phone is left out`() = runTest {
        repository.save(aRecord(phone = THIS_PHONE, versionCode = 1, capturedAt = 1_000), Pixel)
        repository.save(aRecord(phone = OTHER_PHONE, versionCode = 2, capturedAt = 2_000), Pixel)

        val observed = repository.observe(WhatsApp.info.packageName, THIS_PHONE).first().getOrThrow()
        val read = repository.records(WhatsApp.info.packageName, THIS_PHONE).getOrThrow()
        val headers = repository.observeHeaders(THIS_PHONE).first().getOrThrow()

        observed.map { it.record.captureKey.versionCode } shouldBe listOf(1L)
        read.map { it.record.captureKey.versionCode } shouldBe listOf(1L)
        headers.map { it.versionCode } shouldBe listOf(1L)
    }
}

private const val THIS_PHONE = "this-phone"
private const val OTHER_PHONE = "other-phone"

private val Pixel = AppHistoryDevice(manufacturer = "Google", model = "Pixel 8")

private fun aRecord(
    phone: String,
    versionCode: Long,
    capturedAt: Long,
) = AppHistoryRecord(
    packageName = WhatsApp.info.packageName,
    capturedAt = Instant.ofEpochMilli(capturedAt),
    captureKey = AppHistoryCaptureKey(
        deviceId = phone,
        firstInstallTime = Instant.ofEpochMilli(1_000),
        lastUpdateTime = Instant.ofEpochMilli(capturedAt),
        versionCode = versionCode,
    ),
    detail = WhatsApp.copy(info = WhatsApp.info.copy(versionCode = versionCode, versionName = "$versionCode.0")),
    nativeLibraries = CapturedSection.Captured(NativeLibraries.Empty),
    signingScheme = CapturedSection.Captured(emptyList()),
)
