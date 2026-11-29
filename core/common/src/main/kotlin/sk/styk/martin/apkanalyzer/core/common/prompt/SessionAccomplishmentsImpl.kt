package sk.styk.martin.apkanalyzer.core.common.prompt

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject

internal class SessionAccomplishmentsImpl @Inject constructor() : SessionAccomplishments {

    override val hasAccomplishment: StateFlow<Boolean>
        field = MutableStateFlow(false)

    override fun record() {
        hasAccomplishment.value = true
    }
}
