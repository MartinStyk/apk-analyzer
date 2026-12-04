package sk.styk.martin.apkanalyzer.feature.apps.phone.filter

import app.cash.turbine.test
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import sk.styk.martin.apkanalyzer.core.apps.api.InstalledAppsRepositoryFake
import sk.styk.martin.apkanalyzer.core.apps.api.filtering.AppFilterRepositoriesFake
import sk.styk.martin.apkanalyzer.core.apps.api.filtering.AppFilterScope
import sk.styk.martin.apkanalyzer.core.apps.api.filtering.AppFilterState
import sk.styk.martin.apkanalyzer.core.apps.api.model.anApp
import sk.styk.martin.apkanalyzer.core.apps.api.sdkversion.SdkVersionResolverFake
import sk.styk.martin.apkanalyzer.core.apps.api.storagestats.StorageStatsRepositoryFake
import sk.styk.martin.apkanalyzer.core.apps.api.usagestats.UsageStatsRepositoryFake
import sk.styk.martin.apkanalyzer.core.common.coroutines.TestDispatcherProvider
import sk.styk.martin.apkanalyzer.core.common.model.AppSource
import sk.styk.martin.apkanalyzer.feature.apps.phone.filter.domain.PermissionFilterCoordinator
import sk.styk.martin.apkanalyzer.feature.apps.phone.filter.domain.PermissionFilterDraft
import sk.styk.martin.apkanalyzer.feature.apps.phone.filter.domain.SdkVersionFilterCoordinator
import sk.styk.martin.apkanalyzer.feature.apps.phone.filter.domain.SourceFilterCoordinator

class FilterViewModelTest {

    @get:Rule
    val dispatcherProvider = TestDispatcherProvider(StandardTestDispatcher())

    private val appFilterRepositories = AppFilterRepositoriesFake()
    private val permissionFilterCoordinator = PermissionFilterCoordinator()
    private val viewModel = FilterViewModel(
        scopeId = ExportScope.id,
        appFilterRepositories = appFilterRepositories,
        permissionFilterCoordinator = permissionFilterCoordinator,
        sourceFilterCoordinator = SourceFilterCoordinator(),
        sdkVersionFilterCoordinator = SdkVersionFilterCoordinator(),
        sdkVersionResolver = SdkVersionResolverFake(),
        installedAppsRepository = InstalledAppsRepositoryFake(anApp("Notes"), anApp("Maps")),
        usageStatsRepository = UsageStatsRepositoryFake(),
        storageStatsRepository = StorageStatsRepositoryFake(),
    )

    @Test
    fun `Given an unsaved change When navigating back Then the screen asks about the change`() = runTest {
        viewModel.onAction(FilterAction.SourceToggled(AppSource.GooglePlay, selected = true))

        viewModel.onAction(FilterAction.NavigateBack)

        viewModel.state.test {
            awaitItem() shouldBe FilterState()
            awaitItem().showUnsavedChangesSheet shouldBe true
        }
    }

    @Test
    fun `Given a changed filter When applying Then only its own scope is filtered`() = runTest {
        viewModel.onAction(FilterAction.SourceToggled(AppSource.GooglePlay, selected = true))

        viewModel.onAction(FilterAction.Apply)

        appFilterRepositories.forScope(ExportScope).filter.value shouldBe AppFilterState(selectedSources = setOf(AppSource.GooglePlay))
        appFilterRepositories.forScope(AppFilterScope.List).filter.value shouldBe AppFilterState()
    }

    @Test
    fun `Given an edited filter When the permission filter returns Then the other edits are kept`() = runTest {
        viewModel.onAction(FilterAction.SourceToggled(AppSource.GooglePlay, selected = true))

        permissionFilterCoordinator.submitResult(PermissionFilterDraft(selectedPermissions = setOf("android.permission.CAMERA"), matchAll = true))

        viewModel.state.test {
            awaitItem() shouldBe FilterState()
            awaitItem().filter shouldBe AppFilterState(
                selectedSources = setOf(AppSource.GooglePlay),
                selectedPermissions = setOf("android.permission.CAMERA"),
                permissionMatchAll = true,
            )
        }
    }

    @Test
    fun `Given a saved filter When resetting Then the saved filter is cleared`() = runTest {
        appFilterRepositories.forScope(ExportScope).update(AppFilterState(selectedSources = setOf(AppSource.GooglePlay)))

        viewModel.onAction(FilterAction.Reset)

        appFilterRepositories.forScope(ExportScope).filter.value shouldBe AppFilterState()
    }
}

private val ExportScope = AppFilterScope("inventory-export")
