package sk.styk.martin.apkanalyzer.core.trackers.impl

import io.kotest.matchers.shouldBe
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import sk.styk.martin.apkanalyzer.core.apps.api.PackageChangesObserverFake
import sk.styk.martin.apkanalyzer.core.apps.api.packaging.ApkFiles
import sk.styk.martin.apkanalyzer.core.apps.api.packaging.ApkFilesResolverFake
import sk.styk.martin.apkanalyzer.core.common.coroutines.TestDispatcherProvider
import sk.styk.martin.apkanalyzer.core.common.model.AppReference
import sk.styk.martin.apkanalyzer.core.common.model.PackageName
import sk.styk.martin.apkanalyzer.core.common.performance.PerformanceTrackerFake
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

private val Spotify = AppReference.InstalledPackage(PackageName("com.spotify.music"))

@RunWith(RobolectricTestRunner::class)
class TrackersRepositoryImplTest {

    @get:Rule
    val dispatcherProvider = TestDispatcherProvider(StandardTestDispatcher())

    @get:Rule
    val temporaryFolder = TemporaryFolder()

    private val apkFilesResolver = ApkFilesResolverFake()
    private val repository = TrackersRepositoryImpl(
        apkFilesResolver = apkFilesResolver,
        trackerCatalog = TrackerCatalog(RuntimeEnvironment.getApplication()),
        apkClassNameReader = ApkClassNameReader(),
        packageChangesObserver = PackageChangesObserverFake(),
        dispatcherProvider = dispatcherProvider,
        performanceTracker = PerformanceTrackerFake(),
    )

    @Test
    fun `Given a scan in progress When the same app is requested again Then the second request waits for that scan`() = runTest {
        apkFilesResolver.files = ApkFiles(base = temporaryFolder.anApkWithoutCode().path, splits = emptyList())

        listOf(async { repository.trackers(Spotify) }, async { repository.trackers(Spotify) }).awaitAll()

        apkFilesResolver.resolveCount shouldBe 1
    }
}

private fun TemporaryFolder.anApkWithoutCode(): File = newFile("app.apk").apply {
    ZipOutputStream(outputStream()).use { zip ->
        zip.putNextEntry(ZipEntry("AndroidManifest.xml"))
        zip.closeEntry()
    }
}
