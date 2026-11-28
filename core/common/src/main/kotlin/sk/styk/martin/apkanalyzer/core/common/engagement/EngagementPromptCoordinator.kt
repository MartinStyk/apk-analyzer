package sk.styk.martin.apkanalyzer.core.common.engagement

import kotlinx.coroutines.flow.Flow

interface EngagementPromptCoordinator {
    val prompts: Flow<EngagementPromptId>

    fun onHandled(prompt: EngagementPromptId)
}
