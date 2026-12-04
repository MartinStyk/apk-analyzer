package sk.styk.martin.apkanalyzer.feature.appdetail.phone.trackers

import app.cash.turbine.test
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import sk.styk.martin.apkanalyzer.core.common.clipboard.ClipboardManagerFake
import sk.styk.martin.apkanalyzer.core.common.coroutines.TestDispatcherProvider
import sk.styk.martin.apkanalyzer.core.trackers.api.DetectedTracker
import sk.styk.martin.apkanalyzer.core.trackers.api.TrackerCategory
import sk.styk.martin.apkanalyzer.feature.appdetail.api.AppDetailInput
import sk.styk.martin.apkanalyzer.feature.appdetail.domain.AppDetailSectionRepositoryFake
import sk.styk.martin.apkanalyzer.feature.appdetail.domain.trackers.TrackerCategoryFilter

class TrackersViewModelTest {

    @get:Rule
    val dispatcherProvider = TestDispatcherProvider(StandardTestDispatcher())

    private val viewModel = TrackersViewModel(
        appDetailInput = AppDetailInput.InstalledPackage("com.spotify.music"),
        sectionRepository = AppDetailSectionRepositoryFake(
            trackers = listOf(
                aTracker("AppsFlyer", TrackerCategory.Analytics, TrackerCategory.Advertisement),
                aTracker("Facebook Login"),
                aTracker("Google AdMob", TrackerCategory.Advertisement),
                aTracker("Google Firebase Analytics", TrackerCategory.Analytics),
            ),
        ),
        dispatcherProvider = dispatcherProvider,
        clipboardManager = ClipboardManagerFake(),
    )

    @Test
    fun `Given trackers with and without categories When loading Then category options follow category order with no category last`() = runTest {
        viewModel.state.test {
            awaitItem() shouldBe TrackersState.Loading
            (awaitItem() as TrackersState.Loaded).categoryOptions shouldBe listOf(
                TrackerCategoryFilter.Category(TrackerCategory.Advertisement),
                TrackerCategoryFilter.Category(TrackerCategory.Analytics),
                TrackerCategoryFilter.Uncategorized,
            )
        }
    }

    @Test
    fun `Given two selected categories When loading Then trackers in either category show`() = runTest {
        viewModel.onAction(TrackersAction.ToggleCategory(TrackerCategoryFilter.Category(TrackerCategory.Advertisement)))
        viewModel.onAction(TrackersAction.ToggleCategory(TrackerCategoryFilter.Uncategorized))

        viewModel.state.test {
            awaitItem() shouldBe TrackersState.Loading
            (awaitItem() as TrackersState.Loaded).trackers.map { it.name } shouldBe listOf("AppsFlyer", "Facebook Login", "Google AdMob")
        }
    }
}

private fun aTracker(name: String, vararg categories: TrackerCategory) = DetectedTracker(
    id = name.hashCode(),
    name = name,
    website = "https://example.com",
    categories = categories.toList(),
    matchedSignatures = listOf("com.example."),
)
