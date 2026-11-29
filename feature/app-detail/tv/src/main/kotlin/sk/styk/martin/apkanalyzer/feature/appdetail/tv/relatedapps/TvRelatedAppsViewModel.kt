package sk.styk.martin.apkanalyzer.feature.appdetail.tv.relatedapps

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import sk.styk.martin.apkanalyzer.core.common.coroutines.DispatcherProvider
import sk.styk.martin.apkanalyzer.feature.appdetail.api.AppDetailInput
import sk.styk.martin.apkanalyzer.feature.appdetail.domain.AppDetailSectionRepository
import sk.styk.martin.apkanalyzer.feature.appdetail.domain.relatedapps.RelatedApps
import sk.styk.martin.apkanalyzer.feature.appdetail.domain.relatedapps.RelatedAppsGroup
import sk.styk.martin.apkanalyzer.feature.appdetail.domain.relatedapps.RelatedAppsRepository
import sk.styk.martin.apkanalyzer.feature.appdetail.domain.relatedapps.appsIn

@HiltViewModel(assistedFactory = TvRelatedAppsViewModel.Factory::class)
internal class TvRelatedAppsViewModel @AssistedInject constructor(
    @Assisted private val appDetailInput: AppDetailInput,
    @Assisted private val group: RelatedAppsGroup,
    private val sectionRepository: AppDetailSectionRepository,
    private val relatedAppsRepository: RelatedAppsRepository,
    private val dispatcherProvider: DispatcherProvider,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(appDetailInput: AppDetailInput, group: RelatedAppsGroup): TvRelatedAppsViewModel
    }

    val state: StateFlow<TvRelatedAppsState>
        field = MutableStateFlow<TvRelatedAppsState>(TvRelatedAppsState.Loading)

    init {
        loadApps()
    }

    fun onAction(action: TvRelatedAppsAction) {
        when (action) {
            TvRelatedAppsAction.Retry -> loadApps()
        }
    }

    private fun loadApps() {
        state.value = TvRelatedAppsState.Loading
        viewModelScope.launch(dispatcherProvider.default()) {
            state.value = sectionRepository.detail(appDetailInput).fold(
                onSuccess = { detail -> relatedAppsRepository.relatedApps(appDetailInput, detail).toState(group) },
                onFailure = { TvRelatedAppsState.Error },
            )
        }
    }
}

private fun Result<RelatedApps>.toState(group: RelatedAppsGroup): TvRelatedAppsState = fold(
    onSuccess = { TvRelatedAppsState.Loaded(it.appsIn(group)) },
    onFailure = { TvRelatedAppsState.Error },
)
