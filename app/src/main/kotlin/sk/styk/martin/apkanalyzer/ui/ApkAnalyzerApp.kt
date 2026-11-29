package sk.styk.martin.apkanalyzer.ui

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
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.ui.NavDisplay
import sk.styk.martin.apkanalyzer.core.common.logger.Logger
import sk.styk.martin.apkanalyzer.core.designsystem.phone.components.NavigationBar
import sk.styk.martin.apkanalyzer.core.designsystem.phone.modifier.LocalSharedTransitionScope
import sk.styk.martin.apkanalyzer.core.designsystem.phone.navigation.BottomSheetSceneStrategy
import sk.styk.martin.apkanalyzer.core.navigation.LocalResultStore
import sk.styk.martin.apkanalyzer.core.navigation.Navigator
import sk.styk.martin.apkanalyzer.core.navigation.rememberNavigationState
import sk.styk.martin.apkanalyzer.core.navigation.rememberResultStore
import sk.styk.martin.apkanalyzer.core.navigation.toEntries
import sk.styk.martin.apkanalyzer.feature.appdetail.phone.navigation.appDetailEntries
import sk.styk.martin.apkanalyzer.feature.appexport.phone.navigation.inventoryExportEntries
import sk.styk.martin.apkanalyzer.feature.apps.api.AppsNavKey
import sk.styk.martin.apkanalyzer.feature.apps.phone.navigation.appEntries
import sk.styk.martin.apkanalyzer.feature.browse.phone.navigation.browseEntries
import sk.styk.martin.apkanalyzer.feature.pro.phone.navigation.proEntries
import sk.styk.martin.apkanalyzer.feature.settings.phone.navigation.settingsEntries
import sk.styk.martin.apkanalyzer.feature.whatchanged.phone.navigation.whatChangedEntries
import sk.styk.martin.apkanalyzer.ui.navigation.TOP_LEVEL_KEYS
import sk.styk.martin.apkanalyzer.ui.navigation.topLevelDestinations

@Composable
internal fun ApkAnalyzerApp(onBackAtRoot: () -> Unit, viewModel: ApkAnalyzerViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val isWhatChangedEnabled = (state as? ApkAnalyzerState.Data)?.isWhatChangedEnabled == true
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
        events = viewModel.events,
        navigationState = navigationState,
        navigator = navigator,
        onAction = viewModel::onAction,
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
