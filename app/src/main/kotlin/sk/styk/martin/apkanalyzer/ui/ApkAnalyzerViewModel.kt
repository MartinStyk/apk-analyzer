package sk.styk.martin.apkanalyzer.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import sk.styk.martin.apkanalyzer.core.common.engagement.EngagementPromptCoordinator
import sk.styk.martin.apkanalyzer.core.common.engagement.EngagementPromptId
import sk.styk.martin.apkanalyzer.core.common.settings.Key
import sk.styk.martin.apkanalyzer.core.common.settings.PersistenceRepository
import sk.styk.martin.apkanalyzer.core.featureflags.api.FeatureFlag
import sk.styk.martin.apkanalyzer.core.featureflags.api.FeatureFlagRepository
import javax.inject.Inject

@HiltViewModel
internal class ApkAnalyzerViewModel @Inject constructor(
    persistenceRepository: PersistenceRepository,
    featureFlagRepository: FeatureFlagRepository,
    private val engagementPromptCoordinator: EngagementPromptCoordinator,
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

    init {
        viewModelScope.launch {
            engagementPromptCoordinator.prompts.collect { prompt ->
                eventChannel.send(
                    when (prompt) {
                        EngagementPromptId.Review -> ApkAnalyzerEvent.RequestReview
                        EngagementPromptId.Support -> ApkAnalyzerEvent.ShowSupportPrompt
                    },
                )
            }
        }
    }

    fun onAction(action: ApkAnalyzerAction) {
        when (action) {
            is ApkAnalyzerAction.EngagementPromptHandled -> engagementPromptCoordinator.onHandled(action.prompt)
        }
    }
}
