package sk.styk.martin.apkanalyzer.feature.appdetail.phone.appcomponents

import app.cash.turbine.test
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import sk.styk.martin.apkanalyzer.core.apps.api.components.Activity
import sk.styk.martin.apkanalyzer.core.apps.api.model.Detail.WhatsApp
import sk.styk.martin.apkanalyzer.core.apps.api.model.packageName
import sk.styk.martin.apkanalyzer.core.common.analytics.AnalyticsTrackerFake
import sk.styk.martin.apkanalyzer.core.common.clipboard.ClipboardManagerFake
import sk.styk.martin.apkanalyzer.core.common.coroutines.TestDispatcherProvider
import sk.styk.martin.apkanalyzer.feature.appdetail.api.AppDetailInput
import sk.styk.martin.apkanalyzer.feature.appdetail.domain.AppDetailSectionRepositoryFake
import sk.styk.martin.apkanalyzer.feature.appdetail.domain.analytics.AppDetailAnalytics

class ComponentsViewModelTest {

    @get:Rule
    val dispatcherProvider = TestDispatcherProvider(StandardTestDispatcher())

    private val viewModel = ComponentsViewModel(
        appDetailInput = AppDetailInput.InstalledPackage(WhatsApp.packageName),
        initialScope = ComponentScope.All,
        initialFilters = emptySet(),
        sectionRepository = AppDetailSectionRepositoryFake(
            WhatsApp.copy(
                activities = listOf(
                    anActivity("com.whatsapp.Conversation", isExported = false),
                    anActivity("com.whatsapp.Conversation", isExported = true),
                ),
                services = emptyList(),
            ),
        ),
        dispatcherProvider = dispatcherProvider,
        clipboardManager = ClipboardManagerFake(),
        analytics = AppDetailAnalytics(AnalyticsTrackerFake()),
    )

    @Test
    fun `Given an activity declared twice When loading Then it shows once as the exported declaration`() = runTest {
        viewModel.state.test {
            awaitItem() shouldBe ComponentsState.Loading
            val loaded = awaitItem() as ComponentsState.Loaded
            val activities = loaded.sections.single { it.type == ComponentType.Activity }.components
            activities.map { it.name to it.isExported } shouldBe listOf("com.whatsapp.Conversation" to true)
        }
    }

    @Test
    fun `Given an app without services When selecting the services scope Then every component shows`() = runTest {
        viewModel.onAction(ComponentsAction.SelectScope(ComponentScope.Services))

        viewModel.state.test {
            awaitItem() shouldBe ComponentsState.Loading
            (awaitItem() as ComponentsState.Loaded).scope shouldBe ComponentScope.All
        }
    }

    @Test
    fun `Given an installed app When launching an activity Then the activity of that app launches`() = runTest {
        viewModel.events.test {
            viewModel.onAction(ComponentsAction.LaunchComponent("com.whatsapp.Main", ComponentType.Activity))

            awaitItem() shouldBe ComponentsEvent.LaunchComponent(WhatsApp.info.packageName, "com.whatsapp.Main", ComponentType.Activity)
        }
    }
}

private fun anActivity(name: String, isExported: Boolean) = Activity(
    name = name,
    packageName = WhatsApp.info.packageName,
    isExported = isExported,
)
