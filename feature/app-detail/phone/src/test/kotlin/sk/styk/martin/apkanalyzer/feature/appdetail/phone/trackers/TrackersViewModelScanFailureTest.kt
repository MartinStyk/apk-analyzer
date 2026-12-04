package sk.styk.martin.apkanalyzer.feature.appdetail.phone.trackers

import app.cash.turbine.test
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import sk.styk.martin.apkanalyzer.core.common.clipboard.ClipboardManagerFake
import sk.styk.martin.apkanalyzer.core.common.coroutines.TestDispatcherProvider
import sk.styk.martin.apkanalyzer.feature.appdetail.api.AppDetailInput
import sk.styk.martin.apkanalyzer.feature.appdetail.domain.AppDetailSectionRepositoryFake
import sk.styk.martin.apkanalyzer.feature.appdetail.domain.SectionErrorReason
import java.io.IOException

class TrackersViewModelScanFailureTest {

    @get:Rule
    val dispatcherProvider = TestDispatcherProvider(StandardTestDispatcher())

    private val sectionRepository = AppDetailSectionRepositoryFake(trackersFailure = IOException("Malformed DEX file"))
    private val viewModel = TrackersViewModel(
        appDetailInput = AppDetailInput.InstalledPackage("com.spotify.music"),
        sectionRepository = sectionRepository,
        dispatcherProvider = dispatcherProvider,
        clipboardManager = ClipboardManagerFake(),
    )

    @Test
    fun `Given a failed scan When retrying after the scan works Then the error turns into the scan result`() = runTest {
        viewModel.state.test {
            awaitItem() shouldBe TrackersState.Loading
            awaitItem() shouldBe TrackersState.Error(SectionErrorReason.LoadFailed)

            sectionRepository.trackersFailure = null
            viewModel.onAction(TrackersAction.Retry)

            awaitItem() shouldBe TrackersState.Loading
            awaitItem() shouldBe TrackersState.Loaded(
                totalCount = 0,
                trackers = emptyList(),
                categoryOptions = emptyList(),
                selectedCategories = emptySet(),
            )
        }
    }
}
