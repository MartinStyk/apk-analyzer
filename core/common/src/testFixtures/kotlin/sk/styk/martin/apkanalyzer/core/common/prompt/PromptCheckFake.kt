package sk.styk.martin.apkanalyzer.core.common.prompt

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow

class PromptCheckFake(override val prompt: Prompt) : PromptCheck {

    private val reports = MutableSharedFlow<Boolean>(replay = 1)
    override val isDue: Flow<Boolean> = reports

    var timesShown = 0
        private set

    fun report(isDue: Boolean) {
        reports.tryEmit(isDue)
    }

    override suspend fun onShown() {
        timesShown++
    }
}
