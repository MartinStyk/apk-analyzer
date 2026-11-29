package sk.styk.martin.apkanalyzer.core.common.prompt

import kotlinx.coroutines.flow.Flow

interface PromptCheck {
    val prompt: Prompt
    val isDue: Flow<Boolean>

    suspend fun onShown()
}
