package sk.styk.martin.apkanalyzer.core.common.engagement

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import sk.styk.martin.apkanalyzer.core.common.logger.Logger
import javax.inject.Inject

private const val TAG = "EngagementPrompts"

internal class EngagementPromptCoordinatorImpl @Inject constructor(
    private val engagementPrompts: Map<EngagementPromptId, @JvmSuppressWildcards EngagementPrompt>,
) : EngagementPromptCoordinator {

    private val waiting = MutableStateFlow(emptySet<EngagementPromptId>())
    private val showing = MutableStateFlow<EngagementPromptId?>(null)

    override val prompts: Flow<EngagementPromptId> = channelFlow {
        engagementPrompts.forEach { (id, prompt) ->
            launch { prompt.requests.collect { waiting.update { it + id } } }
        }
        while (isActive) {
            val next = combine(waiting, showing) { waitingPrompts, shown -> waitingPrompts.minOrNull().takeIf { shown == null } }
                .filterNotNull()
                .first()
            waiting.update { it - next }
            showing.value = next
            Logger.i(TAG, "Showing $next")
            send(next)
        }
    }

    override fun onHandled(prompt: EngagementPromptId) {
        if (showing.compareAndSet(prompt, null)) Logger.i(TAG, "Handled $prompt")
    }
}
