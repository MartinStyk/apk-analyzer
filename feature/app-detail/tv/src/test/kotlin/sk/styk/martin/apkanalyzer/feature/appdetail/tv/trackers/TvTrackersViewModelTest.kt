package sk.styk.martin.apkanalyzer.feature.appdetail.tv.trackers

import app.cash.turbine.test
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import sk.styk.martin.apkanalyzer.core.common.coroutines.TestDispatcherProvider
import sk.styk.martin.apkanalyzer.core.trackers.api.DetectedTracker
import sk.styk.martin.apkanalyzer.core.trackers.api.TrackerCategory
import sk.styk.martin.apkanalyzer.feature.appdetail.api.AppDetailInput
import sk.styk.martin.apkanalyzer.feature.appdetail.domain.AppDetailSectionRepositoryFake
import sk.styk.martin.apkanalyzer.feature.appdetail.domain.trackers.TrackerCategoryFilter

class TvTrackersViewModelTest {

    @get:Rule
    val dispatcherProvider = TestDispatcherProvider(StandardTestDispatcher())

    private val viewModel = TvTrackersViewModel(
        appDetailInput = AppDetailInput.InstalledPackage("com.spotify.tv.android"),
        sectionRepository = AppDetailSectionRepositoryFake(
            trackers = listOf(
                aTracker("AppsFlyer", TrackerCategory.Analytics, TrackerCategory.Advertisement),
                aTracker("Facebook Login"),
                aTracker("Google AdMob", TrackerCategory.Advertisement),
                aTracker("Google Firebase Analytics", TrackerCategory.Analytics),
            ),
        ),
        dispatcherProvider = dispatcherProvider,
    )

    @Test
    fun `Given a tracker in two categories When loading Then All counts it once and each category counts it`() = runTest {
        viewModel.state.test {
            awaitItem() shouldBe TvTrackersState.Loading
            (awaitItem() as TvTrackersState.Loaded).scopeOptions shouldBe listOf(
                TvTrackerScopeOption(TvTrackerScope.All, 4),
                TvTrackerScopeOption(TvTrackerScope.Only(TrackerCategoryFilter.Category(TrackerCategory.Advertisement)), 2),
                TvTrackerScopeOption(TvTrackerScope.Only(TrackerCategoryFilter.Category(TrackerCategory.Analytics)), 2),
                TvTrackerScopeOption(TvTrackerScope.Only(TrackerCategoryFilter.Uncategorized), 1),
            )
        }
    }

    @Test
    fun `Given a selected category When loading Then only trackers in that category show`() = runTest {
        viewModel.onAction(TvTrackersAction.SelectScope(TvTrackerScope.Only(TrackerCategoryFilter.Category(TrackerCategory.Advertisement))))

        viewModel.state.test {
            awaitItem() shouldBe TvTrackersState.Loading
            (awaitItem() as TvTrackersState.Loaded).trackers.map { it.name } shouldBe listOf("AppsFlyer", "Google AdMob")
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
