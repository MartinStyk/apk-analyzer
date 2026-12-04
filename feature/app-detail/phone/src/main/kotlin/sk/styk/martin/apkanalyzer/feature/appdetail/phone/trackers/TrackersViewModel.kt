package sk.styk.martin.apkanalyzer.feature.appdetail.phone.trackers

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import sk.styk.martin.apkanalyzer.core.common.clipboard.ClipboardManager
import sk.styk.martin.apkanalyzer.core.common.clipboard.CopyResult
import sk.styk.martin.apkanalyzer.core.common.coroutines.DispatcherProvider
import sk.styk.martin.apkanalyzer.core.trackers.api.DetectedTracker
import sk.styk.martin.apkanalyzer.feature.appdetail.api.AppDetailInput
import sk.styk.martin.apkanalyzer.feature.appdetail.domain.AppDetailSection
import sk.styk.martin.apkanalyzer.feature.appdetail.domain.AppDetailSectionRepository
import sk.styk.martin.apkanalyzer.feature.appdetail.domain.SectionErrorReason
import sk.styk.martin.apkanalyzer.feature.appdetail.domain.toSectionErrorReason
import sk.styk.martin.apkanalyzer.feature.appdetail.domain.trackers.TrackerCategoryFilter
import sk.styk.martin.apkanalyzer.feature.appdetail.domain.trackers.categoryFilterOptions
import sk.styk.martin.apkanalyzer.feature.appdetail.domain.trackers.categoryFilters

@HiltViewModel(assistedFactory = TrackersViewModel.Factory::class)
internal class TrackersViewModel @AssistedInject constructor(
    @Assisted private val appDetailInput: AppDetailInput,
    private val sectionRepository: AppDetailSectionRepository,
    dispatcherProvider: DispatcherProvider,
    private val clipboardManager: ClipboardManager,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(appDetailInput: AppDetailInput): TrackersViewModel
    }

    private val source = MutableStateFlow<TrackersSource>(TrackersSource.Loading)
    private val selectedCategories = MutableStateFlow<Set<TrackerCategoryFilter>>(emptySet())

    val state: StateFlow<TrackersState> = combine(source, selectedCategories) { source, selectedCategories ->
        when (source) {
            TrackersSource.Loading -> TrackersState.Loading
            is TrackersSource.Error -> TrackersState.Error(source.reason)
            TrackersSource.NotRecorded -> TrackersState.NotRecorded
            is TrackersSource.Ready -> source.filteredBy(selectedCategories)
        }
    }
        .flowOn(dispatcherProvider.default())
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), TrackersState.Loading)

    private val eventChannel = Channel<TrackersEvent>(Channel.BUFFERED)
    val events = eventChannel.receiveAsFlow()

    init {
        loadTrackers()
    }

    fun onAction(action: TrackersAction) {
        when (action) {
            TrackersAction.Back -> eventChannel.trySend(TrackersEvent.NavigateBack)

            TrackersAction.Retry -> loadTrackers()

            is TrackersAction.ToggleCategory -> selectedCategories.update { selected ->
                if (action.filter in selected) selected - action.filter else selected + action.filter
            }

            is TrackersAction.CopyValue -> {
                if (clipboardManager.copy(action.label, action.value) == CopyResult.FeedbackNotShown) {
                    eventChannel.trySend(TrackersEvent.ShowCopiedFeedback)
                }
            }

            is TrackersAction.OpenLink -> eventChannel.trySend(TrackersEvent.OpenLink(action.url))
        }
    }

    private fun loadTrackers() {
        source.value = TrackersSource.Loading
        viewModelScope.launch {
            source.value = sectionRepository.trackers(appDetailInput).fold(
                onSuccess = { section ->
                    when (section) {
                        AppDetailSection.NotRecorded -> TrackersSource.NotRecorded
                        is AppDetailSection.Available -> TrackersSource.Ready(section.value)
                    }
                },
                onFailure = { TrackersSource.Error(it.toSectionErrorReason()) },
            )
        }
    }
}

private sealed interface TrackersSource {
    data object Loading : TrackersSource
    data class Error(val reason: SectionErrorReason) : TrackersSource
    data object NotRecorded : TrackersSource
    data class Ready(val trackers: List<DetectedTracker>) : TrackersSource
}

private fun TrackersSource.Ready.filteredBy(selectedCategories: Set<TrackerCategoryFilter>): TrackersState.Loaded {
    val options = trackers.categoryFilterOptions()
    val activeSelection = selectedCategories.intersect(options.toSet())
    return TrackersState.Loaded(
        totalCount = trackers.size,
        trackers = if (activeSelection.isEmpty()) {
            trackers
        } else {
            trackers.filter { tracker -> tracker.categoryFilters.any { it in activeSelection } }
        },
        categoryOptions = options,
        selectedCategories = activeSelection,
    )
}
