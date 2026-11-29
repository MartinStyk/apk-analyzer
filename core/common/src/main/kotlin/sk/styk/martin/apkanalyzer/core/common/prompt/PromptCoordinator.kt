package sk.styk.martin.apkanalyzer.core.common.prompt

interface PromptCoordinator {
    suspend fun awaitDuePrompt(): Prompt
}
