package sk.styk.martin.apkanalyzer.feature.appdetail.tv.certificates

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import sk.styk.martin.apkanalyzer.core.apps.api.model.AppDetail
import sk.styk.martin.apkanalyzer.core.apps.api.signing.SigningSchemeVersion
import sk.styk.martin.apkanalyzer.core.apps.api.signing.validityAt
import sk.styk.martin.apkanalyzer.core.common.coroutines.DispatcherProvider
import sk.styk.martin.apkanalyzer.feature.appdetail.api.AppDetailInput
import sk.styk.martin.apkanalyzer.feature.appdetail.domain.AppDetailSectionRepository
import sk.styk.martin.apkanalyzer.feature.appdetail.domain.relatedapps.RelatedApps
import sk.styk.martin.apkanalyzer.feature.appdetail.domain.relatedapps.RelatedAppsRepository
import java.time.Instant

@HiltViewModel(assistedFactory = TvCertificatesViewModel.Factory::class)
internal class TvCertificatesViewModel @AssistedInject constructor(
    @Assisted private val appDetailInput: AppDetailInput,
    private val sectionRepository: AppDetailSectionRepository,
    private val dispatcherProvider: DispatcherProvider,
    private val relatedAppsRepository: RelatedAppsRepository,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(appDetailInput: AppDetailInput): TvCertificatesViewModel
    }

    val state: StateFlow<TvCertificatesState>
        field = MutableStateFlow<TvCertificatesState>(TvCertificatesState.Loading)

    init {
        loadCertificates()
    }

    fun onAction(action: TvCertificatesAction) {
        when (action) {
            TvCertificatesAction.Retry -> loadCertificates()
        }
    }

    private fun loadCertificates() {
        state.value = TvCertificatesState.Loading
        viewModelScope.launch(dispatcherProvider.default()) {
            val asOf = Instant.now()
            sectionRepository.detail(appDetailInput)
                .onSuccess { detail ->
                    state.value = detail.toState(signingSchemeVersions = null, asOf = asOf)
                    val signingSchemeVersions = sectionRepository.signingSchemes(appDetailInput).getOrNull()
                    val loaded = detail.toState(signingSchemeVersions = signingSchemeVersions, asOf = asOf)
                    state.value = loaded
                    if (detail.signing.currentCertificates.isNotEmpty()) {
                        state.value = loaded.copy(relatedApps = relatedAppsRepository.relatedApps(appDetailInput, detail).getOrDefault(RelatedApps()))
                    }
                }
                .onFailure { state.value = TvCertificatesState.Error }
        }
    }
}

private fun AppDetail.toState(signingSchemeVersions: List<SigningSchemeVersion>?, asOf: Instant): TvCertificatesState.Loaded = TvCertificatesState.Loaded(
    currentCertificates = signing.currentCertificates.map { TvCertificate(it, it.validityAt(asOf)) },
    pastCertificates = signing.pastCertificates.reversed().map { TvCertificate(it, it.validityAt(asOf)) },
    hasMultipleSigners = signing.hasMultipleSigners,
    signingSchemeVersions = signingSchemeVersions,
)
