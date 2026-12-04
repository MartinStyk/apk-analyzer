package sk.styk.martin.apkanalyzer.feature.appdetail.tv.trackers

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import sk.styk.martin.apkanalyzer.core.common.coroutines.DispatcherProvider
import sk.styk.martin.apkanalyzer.core.trackers.api.DetectedTracker
import sk.styk.martin.apkanalyzer.feature.appdetail.api.AppDetailInput
import sk.styk.martin.apkanalyzer.feature.appdetail.domain.AppDetailSection
import sk.styk.martin.apkanalyzer.feature.appdetail.domain.AppDetailSectionRepository
import sk.styk.martin.apkanalyzer.feature.appdetail.domain.trackers.categoryFilterOptions
import sk.styk.martin.apkanalyzer.feature.appdetail.domain.trackers.categoryFilters

@HiltViewModel(assistedFactory = TvTrackersViewModel.Factory::class)
internal class TvTrackersViewModel @AssistedInject constructor(
    @Assisted private val appDetailInput: AppDetailInput,
    private val sectionRepository: AppDetailSectionRepository,
    dispatcherProvider: DispatcherProvider,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(appDetailInput: AppDetailInput): TvTrackersViewModel
    }

    private val source = MutableStateFlow<TrackersSource>(TrackersSource.Loading)
    private val scope = MutableStateFlow<TvTrackerScope>(TvTrackerScope.All)

    val state: StateFlow<TvTrackersState> = combine(source, scope) { source, scope ->
        when (source) {
            TrackersSource.Loading -> TvTrackersState.Loading
            TrackersSource.Error -> TvTrackersState.Error
            is TrackersSource.Ready -> source.toState(scope)
        }
    }
        .flowOn(dispatcherProvider.default())
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), TvTrackersState.Loading)

    init {
        loadTrackers()
    }

    fun onAction(action: TvTrackersAction) {
        when (action) {
            TvTrackersAction.Retry -> loadTrackers()
            is TvTrackersAction.SelectScope -> scope.value = action.scope
        }
    }

    private fun loadTrackers() {
        source.value = TrackersSource.Loading
        viewModelScope.launch {
            source.value = sectionRepository.trackers(appDetailInput).fold(
                onSuccess = { section ->
                    when (section) {
                        is AppDetailSection.Available -> TrackersSource.Ready(section.value)
                        AppDetailSection.NotRecorded -> TrackersSource.Error
                    }
                },
                onFailure = { TrackersSource.Error },
            )
        }
    }
}

private sealed interface TrackersSource {
    data object Loading : TrackersSource
    data object Error : TrackersSource
    data class Ready(val trackers: List<DetectedTracker>) : TrackersSource
}

private fun TrackersSource.Ready.toState(selectedScope: TvTrackerScope): TvTrackersState.Loaded {
    val scopeOptions = listOf(TvTrackerScopeOption(TvTrackerScope.All, trackers.size)) +
        trackers.categoryFilterOptions().map { filter ->
            TvTrackerScopeOption(TvTrackerScope.Only(filter), trackers.count { filter in it.categoryFilters })
        }
    val scope = selectedScope.takeIf { selected -> scopeOptions.any { it.scope == selected } } ?: TvTrackerScope.All
    return TvTrackersState.Loaded(
        totalCount = trackers.size,
        scope = scope,
        scopeOptions = scopeOptions,
        trackers = when (scope) {
            TvTrackerScope.All -> trackers
            is TvTrackerScope.Only -> trackers.filter { scope.filter in it.categoryFilters }
        },
    )
}
