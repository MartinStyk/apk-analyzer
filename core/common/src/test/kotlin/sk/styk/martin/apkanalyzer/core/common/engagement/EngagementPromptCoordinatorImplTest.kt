package sk.styk.martin.apkanalyzer.core.common.engagement

import io.kotest.matchers.shouldBe
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Test

class EngagementPromptCoordinatorImplTest {
    private val review = EngagementPromptFake()
    private val support = EngagementPromptFake()
    private val coordinator: EngagementPromptCoordinator = EngagementPromptCoordinatorImpl(
        mapOf(EngagementPromptId.Support to support, EngagementPromptId.Review to review),
    )

    @Test
    fun `Given both prompts due When collecting Then only the higher priority prompt is shown`() = runTest {
        support.request()
        review.request()

        val shown = collectPrompts()

        shown shouldBe listOf(EngagementPromptId.Review)
    }

    @Test
    fun `Given a shown prompt When it is handled Then the waiting prompt is shown next`() = runTest {
        support.request()
        review.request()
        val shown = collectPrompts()

        coordinator.onHandled(EngagementPromptId.Review)
        runCurrent()

        shown shouldBe listOf(EngagementPromptId.Review, EngagementPromptId.Support)
    }

    @Test
    fun `Given a lower priority prompt is showing When a higher one becomes due Then it waits until the first is handled`() = runTest {
        support.request()
        val shown = collectPrompts()

        review.request()
        runCurrent()
        val whileShowing = shown.toList()
        coordinator.onHandled(EngagementPromptId.Support)
        runCurrent()

        whileShowing shouldBe listOf(EngagementPromptId.Support)
        shown shouldBe listOf(EngagementPromptId.Support, EngagementPromptId.Review)
    }

    @Test
    fun `Given a shown prompt When a different prompt is marked handled Then nothing else is shown`() = runTest {
        support.request()
        review.request()
        val shown = collectPrompts()

        coordinator.onHandled(EngagementPromptId.Support)
        runCurrent()

        shown shouldBe listOf(EngagementPromptId.Review)
    }

    private fun TestScope.collectPrompts(): List<EngagementPromptId> {
        val shown = mutableListOf<EngagementPromptId>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { coordinator.prompts.toList(shown) }
        runCurrent()
        return shown
    }
}

private class EngagementPromptFake : EngagementPrompt {
    override val requests = MutableSharedFlow<Unit>(replay = 1)

    fun request() {
        requests.tryEmit(Unit)
    }
}
