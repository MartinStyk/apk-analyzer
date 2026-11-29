package sk.styk.martin.apkanalyzer.core.common.prompt

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import sk.styk.martin.apkanalyzer.core.common.logger.Logger
import javax.inject.Inject

private const val TAG = "Prompts"

internal class PromptCoordinatorImpl @Inject constructor(checks: Set<@JvmSuppressWildcards PromptCheck>) : PromptCoordinator {

    private val firstDueCheck: Flow<PromptCheck?> = combine(
        checks.sortedBy { it.prompt }.map { check ->
            check.isDue
                .onStart { emit(false) }
                .map { isDue -> check.takeIf { isDue } }
        },
    ) { dueChecks -> dueChecks.filterNotNull().firstOrNull() }

    override suspend fun awaitDuePrompt(): Prompt {
        val check = firstDueCheck.filterNotNull().first()
        check.onShown()
        Logger.i(TAG, "Showing ${check.prompt}")
        return check.prompt
    }
}
