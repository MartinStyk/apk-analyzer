package sk.styk.martin.apkanalyzer.ui

import androidx.activity.compose.LocalActivity
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.ui.NavDisplay
import kotlinx.coroutines.flow.Flow
import sk.styk.martin.apkanalyzer.core.common.logger.Logger
import sk.styk.martin.apkanalyzer.core.common.prompt.Prompt
import sk.styk.martin.apkanalyzer.core.designsystem.phone.components.NavigationBar
import sk.styk.martin.apkanalyzer.core.designsystem.phone.modifier.LocalSharedTransitionScope
import sk.styk.martin.apkanalyzer.core.designsystem.phone.navigation.BottomSheetSceneStrategy
import sk.styk.martin.apkanalyzer.core.navigation.LocalResultStore
import sk.styk.martin.apkanalyzer.core.navigation.NavigationState
import sk.styk.martin.apkanalyzer.core.navigation.Navigator
import sk.styk.martin.apkanalyzer.core.navigation.rememberNavigationState
import sk.styk.martin.apkanalyzer.core.navigation.rememberResultStore
import sk.styk.martin.apkanalyzer.core.navigation.toEntries
import sk.styk.martin.apkanalyzer.feature.appdetail.phone.navigation.appDetailEntries
import sk.styk.martin.apkanalyzer.feature.appexport.phone.navigation.inventoryExportEntries
import sk.styk.martin.apkanalyzer.feature.apps.api.AppsNavKey
import sk.styk.martin.apkanalyzer.feature.apps.phone.navigation.appEntries
import sk.styk.martin.apkanalyzer.feature.browse.phone.navigation.browseEntries
import sk.styk.martin.apkanalyzer.feature.pro.api.PaywallReason
import sk.styk.martin.apkanalyzer.feature.pro.api.ProNavKey
import sk.styk.martin.apkanalyzer.feature.pro.phone.navigation.proEntries
import sk.styk.martin.apkanalyzer.feature.settings.phone.navigation.settingsEntries
import sk.styk.martin.apkanalyzer.feature.whatchanged.phone.navigation.whatChangedEntries
import sk.styk.martin.apkanalyzer.ui.navigation.TOP_LEVEL_KEYS
import sk.styk.martin.apkanalyzer.ui.navigation.topLevelDestinations

private val SupportPromptKey = ProNavKey(PaywallReason.SupportPrompt)

@Composable
internal fun ApkAnalyzerApp(
    isWhatChangedEnabled: Boolean,
    events: Flow<ApkAnalyzerEvent>,
    onAction: (ApkAnalyzerAction) -> Unit,
    onBackAtRoot: () -> Unit,
) {
    val navigationState = rememberNavigationState(
        startKey = AppsNavKey,
        topLevelKeys = TOP_LEVEL_KEYS,
    )
    val navigator = remember {
        Navigator(navigationState, onBackAtRoot = onBackAtRoot)
    }
    val resultStore = rememberResultStore()

    LaunchedEffect(navigationState.currentKey) {
        Logger.i("Navigation", "Screen opened: ${navigationState.currentKey}")
    }

    PromptEffect(
        events = events,
        navigationState = navigationState,
        navigator = navigator,
        onAction = onAction,
    )

    Scaffold { paddings ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .semantics { testTagsAsResourceId = true },
        ) {
            SharedTransitionLayout {
                CompositionLocalProvider(
                    LocalSharedTransitionScope provides this,
                    LocalResultStore provides resultStore,
                ) {
                    val entryProvider = entryProvider {
                        appEntries(navigator)
                        appDetailEntries(navigator)
                        browseEntries(navigator)
                        inventoryExportEntries(navigator)
                        settingsEntries(navigator)
                        whatChangedEntries(navigator)
                        proEntries(navigator)
                    }
                    NavDisplay(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(paddings),
                        entries = navigationState.toEntries(entryProvider),
                        sceneStrategies = listOf(BottomSheetSceneStrategy()),
                        onBack = navigator::goBack,
                    )
                }
            }
            NavigationBar(
                items = topLevelDestinations(isWhatChangedEnabled),
                selectedKey = navigationState.currentTopLevelKey,
                isVisible = navigationState.currentKey in navigationState.topLevelKeys,
                onSelectKey = navigator::navigate,
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }
}

@Composable
private fun PromptEffect(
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
