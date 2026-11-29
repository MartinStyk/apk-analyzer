package sk.styk.martin.apkanalyzer.ui

import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import kotlinx.coroutines.flow.Flow
import sk.styk.martin.apkanalyzer.core.common.prompt.Prompt
import sk.styk.martin.apkanalyzer.core.navigation.NavigationState
import sk.styk.martin.apkanalyzer.core.navigation.Navigator
import sk.styk.martin.apkanalyzer.feature.pro.api.PaywallReason
import sk.styk.martin.apkanalyzer.feature.pro.api.ProNavKey

private val SupportPromptKey = ProNavKey(PaywallReason.SupportPrompt)

@Composable
internal fun PromptEffect(
    events: Flow<ApkAnalyzerEvent>,
    navigationState: NavigationState,
    navigator: Navigator,
    onAction: (ApkAnalyzerAction) -> Unit,
) {
    val activity = LocalActivity.current
    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val currentKey = navigationState.currentKey
    val isMainTabVisible = currentKey == SupportPromptKey ||
        (lifecycleState.isAtLeast(Lifecycle.State.STARTED) && currentKey in navigationState.topLevelKeys)

    LaunchedEffect(isMainTabVisible) {
        onAction(ApkAnalyzerAction.MainTabVisibilityChange(isMainTabVisible))
    }

    LaunchedEffect(Unit) {
        events.collect { event ->
            when (event) {
                is ApkAnalyzerEvent.ShowPrompt -> when (event.prompt) {
                    Prompt.ProSupportSheet -> navigator.navigate(SupportPromptKey)
                    Prompt.PlayReview -> activity?.let { onAction(ApkAnalyzerAction.LaunchPlayReview(it)) }
                }
            }
        }
    }
}
