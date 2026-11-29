package sk.styk.martin.apkanalyzer.feature.pro.phone.support

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
internal class SupportPromptSession @Inject constructor() {

    val isPaywallShown: StateFlow<Boolean>
        field = MutableStateFlow(false)

    fun recordPaywallShown() {
        isPaywallShown.value = true
    }
}
