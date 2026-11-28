package sk.styk.martin.apkanalyzer.core.common.engagement

import dagger.MapKey
import kotlinx.coroutines.flow.Flow

enum class EngagementPromptId {
    Review,
    Support,
}

interface EngagementPrompt {
    val requests: Flow<Unit>
}

@MapKey
annotation class EngagementPromptKey(val value: EngagementPromptId)
