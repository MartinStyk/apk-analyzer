package sk.styk.martin.apkanalyzer.feature.appdetail.phone.relatedapps

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import sk.styk.martin.apkanalyzer.core.common.clipboard.ClipboardManager
import sk.styk.martin.apkanalyzer.core.common.clipboard.CopyResult
import sk.styk.martin.apkanalyzer.core.common.coroutines.DispatcherProvider
import sk.styk.martin.apkanalyzer.feature.appdetail.api.AppDetailInput
import sk.styk.martin.apkanalyzer.feature.appdetail.domain.AppDetailSectionRepository
import sk.styk.martin.apkanalyzer.feature.appdetail.domain.SectionErrorReason
import sk.styk.martin.apkanalyzer.feature.appdetail.domain.relatedapps.RelatedApps
import sk.styk.martin.apkanalyzer.feature.appdetail.domain.relatedapps.RelatedAppsGroup
import sk.styk.martin.apkanalyzer.feature.appdetail.domain.relatedapps.RelatedAppsRepository
import sk.styk.martin.apkanalyzer.feature.appdetail.domain.relatedapps.appsIn
import sk.styk.martin.apkanalyzer.feature.appdetail.domain.toSectionErrorReason

@HiltViewModel(assistedFactory = RelatedAppsViewModel.Factory::class)
internal class RelatedAppsViewModel @AssistedInject constructor(
    @Assisted private val appDetailInput: AppDetailInput,
    @Assisted private val group: RelatedAppsGroup,
    private val sectionRepository: AppDetailSectionRepository,
    private val relatedAppsRepository: RelatedAppsRepository,
    private val dispatcherProvider: DispatcherProvider,
    private val clipboardManager: ClipboardManager,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(appDetailInput: AppDetailInput, group: RelatedAppsGroup): RelatedAppsViewModel
    }

    val state: StateFlow<RelatedAppsState>
        field = MutableStateFlow<RelatedAppsState>(RelatedAppsState.Loading)

    private val eventChannel = Channel<RelatedAppsEvent>(Channel.BUFFERED)
    val events = eventChannel.receiveAsFlow()

    init {
        loadApps()
    }

    fun onAction(action: RelatedAppsAction) {
        when (action) {
            RelatedAppsAction.Retry -> loadApps()

            RelatedAppsAction.Back -> eventChannel.trySend(RelatedAppsEvent.NavigateBack)

            is RelatedAppsAction.CopyValue -> {
                if (clipboardManager.copy(action.label, action.value) == CopyResult.FeedbackNotShown) {
                    viewModelScope.launch { eventChannel.send(RelatedAppsEvent.ShowCopiedFeedback) }
                }
            }
        }
    }

    private fun loadApps() {
        state.value = RelatedAppsState.Loading
        viewModelScope.launch(dispatcherProvider.default()) {
            state.value = sectionRepository.detail(appDetailInput).fold(
                onSuccess = { detail -> relatedAppsRepository.relatedApps(appDetailInput, detail).toState(group) },
                onFailure = { failure -> RelatedAppsState.Error(failure.toSectionErrorReason()) },
            )
        }
    }
}

private fun Result<RelatedApps>.toState(group: RelatedAppsGroup): RelatedAppsState = fold(
    onSuccess = { RelatedAppsState.Loaded(it.appsIn(group)) },
    onFailure = { RelatedAppsState.Error(SectionErrorReason.LoadFailed) },
)
