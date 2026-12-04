package sk.styk.martin.apkanalyzer.feature.appdetail.domain.trackers

import io.kotest.matchers.shouldBe
import kotlinx.coroutines.test.runTest
import org.junit.Test
import sk.styk.martin.apkanalyzer.core.trackers.api.DetectedTracker
import sk.styk.martin.apkanalyzer.feature.appdetail.api.AppDetailInput
import sk.styk.martin.apkanalyzer.feature.appdetail.domain.AppDetailSectionRepositoryFake
import java.io.IOException

class AppDetailTrackersStatusTest {

    private val input = AppDetailInput.InstalledPackage("com.spotify.music")
    private val sectionRepository = AppDetailSectionRepositoryFake(
        trackers = listOf("AppsFlyer", "Facebook Login", "Google AdMob", "Google CrashLytics", "Google Firebase Analytics").map(::aTracker),
    )

    @Test
    fun `Given a failed scan When reading the status Then it reports the failure instead of no trackers`() = runTest {
        sectionRepository.trackersFailure = IOException("Malformed DEX file")

        val status = sectionRepository.trackersStatus(input)

        status shouldBe AppDetailTrackersStatus.Failed
    }

    @Test
    fun `Given five trackers When reading the status Then it previews the first three and counts the rest`() = runTest {
        val status = sectionRepository.trackersStatus(input)

        status shouldBe AppDetailTrackersStatus.Found(previewNames = listOf("AppsFlyer", "Facebook Login", "Google AdMob"), remainingCount = 2)
    }
}

private fun aTracker(name: String) = DetectedTracker(
    id = name.hashCode(),
    name = name,
    website = "https://example.com",
    categories = emptyList(),
    matchedSignatures = listOf("com.example."),
)
