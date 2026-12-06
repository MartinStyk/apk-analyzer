package sk.styk.martin.apkanalyzer.feature.appdetail.phone.certificates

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
import sk.styk.martin.apkanalyzer.core.apps.api.model.AppDetail
import sk.styk.martin.apkanalyzer.core.apps.api.signing.Certificate
import sk.styk.martin.apkanalyzer.core.apps.api.signing.SigningSchemes
import sk.styk.martin.apkanalyzer.core.apps.api.signing.SourceStamp
import sk.styk.martin.apkanalyzer.core.apps.api.signing.validityAt
import sk.styk.martin.apkanalyzer.core.common.clipboard.ClipboardManager
import sk.styk.martin.apkanalyzer.core.common.clipboard.CopyResult
import sk.styk.martin.apkanalyzer.core.common.coroutines.DispatcherProvider
import sk.styk.martin.apkanalyzer.feature.appdetail.api.AppDetailInput
import sk.styk.martin.apkanalyzer.feature.appdetail.domain.AppDetailSectionRepository
import sk.styk.martin.apkanalyzer.feature.appdetail.domain.isHistorical
import sk.styk.martin.apkanalyzer.feature.appdetail.domain.pastSigningKeys
import sk.styk.martin.apkanalyzer.feature.appdetail.domain.recordedAt
import sk.styk.martin.apkanalyzer.feature.appdetail.domain.relatedapps.RelatedApps
import sk.styk.martin.apkanalyzer.feature.appdetail.domain.relatedapps.RelatedAppsRepository
import sk.styk.martin.apkanalyzer.feature.appdetail.domain.toSectionErrorReason
import java.time.Instant

@HiltViewModel(assistedFactory = CertificatesViewModel.Factory::class)
internal class CertificatesViewModel @AssistedInject constructor(
    @Assisted private val appDetailInput: AppDetailInput,
    private val sectionRepository: AppDetailSectionRepository,
    private val dispatcherProvider: DispatcherProvider,
    private val clipboardManager: ClipboardManager,
    private val relatedAppsRepository: RelatedAppsRepository,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(target: AppDetailInput): CertificatesViewModel
    }

    val state: StateFlow<CertificatesState>
        field = MutableStateFlow<CertificatesState>(CertificatesState.Loading)

    private val eventChannel = Channel<CertificatesEvent>(Channel.BUFFERED)
    val events = eventChannel.receiveAsFlow()

    init {
        loadCertificates()
    }

    fun onAction(action: CertificatesAction) {
        when (action) {
            CertificatesAction.Retry -> loadCertificates()

            is CertificatesAction.CopyValue -> {
                if (clipboardManager.copy(action.label, action.value) == CopyResult.FeedbackNotShown) {
                    viewModelScope.launch { eventChannel.send(CertificatesEvent.ShowCopiedFeedback) }
                }
            }
        }
    }

    private fun loadCertificates() {
        state.value = CertificatesState.Loading
        viewModelScope.launch(dispatcherProvider.default()) {
            val asOf = appDetailInput.recordedAt ?: Instant.now()
            val isHistorical = appDetailInput.isHistorical
            sectionRepository.detail(appDetailInput)
                .onSuccess { detail ->
                    state.value = detail.toCertificatesState(signingSchemes = null, asOf = asOf, isHistorical = isHistorical)
                    val signingSchemes = sectionRepository.signingSchemes(appDetailInput).getOrNull()
                    val loaded = detail.toCertificatesState(signingSchemes = signingSchemes, asOf = asOf, isHistorical = isHistorical)
                    state.value = loaded
                    if (detail.signing.currentCertificates.isNotEmpty()) {
                        state.value = loaded.copy(relatedApps = relatedAppsRepository.relatedApps(appDetailInput, detail).getOrDefault(RelatedApps()))
                    }
                }
                .onFailure { failure ->
                    state.value = CertificatesState.Error(failure.toSectionErrorReason())
                }
        }
    }
}

private fun AppDetail.toCertificatesState(
    signingSchemes: SigningSchemes?,
    asOf: Instant,
    isHistorical: Boolean,
): CertificatesState.Loaded {
    val now = asOf
    val pastSigningKeys = signing.pastSigningKeys(signingSchemes)
    return CertificatesState.Loaded(
        currentCertificates = signing.currentCertificates.map { it.toCertificateItem(now) },
        pastCertificates = pastSigningKeys.history.map { it.toCertificateItem(now) },
        hasMultipleSigners = signing.hasMultipleSigners,
        signingSchemeVersions = signingSchemes?.versions,
        sourceStamp = signingSchemes?.sourceStamp ?: SourceStamp.Absent,
        hybridClassicalCertificates = pastSigningKeys.hybridClassicalCertificates.map { it.toCertificateItem(now) },
        isHistorical = isHistorical,
    )
}

private fun Certificate.toCertificateItem(now: Instant) = CertificateItem(
    signAlgorithm = signAlgorithm,
    signatureAlgorithmAssessment = signatureAlgorithmAssessment,
    certificateHashMd5 = certificateHashMd5,
    certificateHashSha1 = certificateHashSha1,
    certificateHashSha256 = certificateHashSha256,
    publicKeyMd5 = publicKeyMd5,
    publicKeySha1 = publicKeySha1,
    publicKeySha256 = publicKeySha256,
    validFrom = validFrom,
    validUntil = validUntil,
    serialNumber = serialNumber,
    issuer = issuer,
    subject = subject,
    trustLevel = trustLevel,
    isSelfSigned = isSelfSigned,
    validity = validityAt(now),
)
