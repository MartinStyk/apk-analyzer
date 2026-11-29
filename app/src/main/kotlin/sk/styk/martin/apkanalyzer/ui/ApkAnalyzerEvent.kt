package sk.styk.martin.apkanalyzer.ui

import sk.styk.martin.apkanalyzer.core.common.prompt.Prompt

internal sealed interface ApkAnalyzerEvent {
    data class ShowPrompt(val prompt: Prompt) : ApkAnalyzerEvent
}
