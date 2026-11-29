package sk.styk.martin.apkanalyzer.core.common.prompt

import io.kotest.matchers.shouldBe
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Test

class PromptCoordinatorImplTest {

    private val supportCheck = PromptCheckFake(Prompt.ProSupportSheet)
    private val reviewCheck = PromptCheckFake(Prompt.PlayReview)
    private val coordinator = PromptCoordinatorImpl(setOf(reviewCheck, supportCheck))

    @Test
    fun `Given two due checks When awaiting a prompt Then the higher priority prompt is returned`() = runTest {
        reviewCheck.report(true)
        supportCheck.report(true)

        val prompt = coordinator.awaitDuePrompt()

        prompt shouldBe Prompt.ProSupportSheet
    }

    @Test
    fun `Given two due checks When awaiting a prompt Then only the returned check is recorded as shown`() = runTest {
        reviewCheck.report(true)
        supportCheck.report(true)

        coordinator.awaitDuePrompt()

        supportCheck.timesShown shouldBe 1
        reviewCheck.timesShown shouldBe 0
    }

    @Test
    fun `Given a check that has not reported When another check is due Then that prompt is returned`() = runTest {
        reviewCheck.report(true)

        val prompt = coordinator.awaitDuePrompt()

        prompt shouldBe Prompt.PlayReview
    }

    @Test
    fun `Given no due check When a check becomes due Then its prompt is returned`() = runTest {
        reviewCheck.report(false)
        val prompt = async { coordinator.awaitDuePrompt() }
        runCurrent()

        reviewCheck.report(true)

        prompt.await() shouldBe Prompt.PlayReview
    }
}
