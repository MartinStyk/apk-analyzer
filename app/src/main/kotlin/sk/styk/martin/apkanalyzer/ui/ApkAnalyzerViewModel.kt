package sk.styk.martin.apkanalyzer.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import sk.styk.martin.apkanalyzer.core.common.prompt.PromptCoordinator
import sk.styk.martin.apkanalyzer.core.common.review.InAppReviewLauncher
import sk.styk.martin.apkanalyzer.core.common.settings.Key
import sk.styk.martin.apkanalyzer.core.common.settings.PersistenceRepository
import sk.styk.martin.apkanalyzer.core.featureflags.api.FeatureFlag
import sk.styk.martin.apkanalyzer.core.featureflags.api.FeatureFlagRepository
import javax.inject.Inject

@HiltViewModel
internal class ApkAnalyzerViewModel @Inject constructor(
    persistenceRepository: PersistenceRepository,
    featureFlagRepository: FeatureFlagRepository,
    private val promptCoordinator: PromptCoordinator,
    private val inAppReviewLauncher: InAppReviewLauncher,
) : ViewModel() {
    val state: StateFlow<ApkAnalyzerState> =
        combine(
            persistenceRepository.observe(Key.ColorScheme),
            persistenceRepository.observe(Key.HexFingerprintFormat),
            featureFlagRepository.observe(FeatureFlag.WhatChangedTab),
        ) { scheme, fingerprintFormat, isWhatChangedEnabled ->
            ApkAnalyzerState.Data(
                colorAppScheme = scheme,
                fingerprintFormat = fingerprintFormat,
                isWhatChangedEnabled = isWhatChangedEnabled,
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = ApkAnalyzerState.Loading,
        )

    private val eventChannel = Channel<ApkAnalyzerEvent>(Channel.BUFFERED)
    internal val events = eventChannel.receiveAsFlow()

    private val isMainTabVisible = MutableStateFlow(false)

    init {
        viewModelScope.launch {
            isMainTabVisible.collectLatest { isVisible ->
                if (isVisible) eventChannel.send(ApkAnalyzerEvent.ShowPrompt(promptCoordinator.awaitDuePrompt()))
            }
        }
    }

    fun onAction(action: ApkAnalyzerAction) {
        when (action) {
            is ApkAnalyzerAction.MainTabVisibilityChange -> isMainTabVisible.value = action.isVisible
            is ApkAnalyzerAction.LaunchPlayReview -> viewModelScope.launch { inAppReviewLauncher.launchReviewFlow(action.activity) }
        }
    }
}
