package sk.styk.martin.apkanalyzer.ui

import sk.styk.martin.apkanalyzer.core.common.engagement.EngagementPromptId

internal sealed interface ApkAnalyzerAction {
    data class EngagementPromptHandled(val prompt: EngagementPromptId) : ApkAnalyzerAction
}
