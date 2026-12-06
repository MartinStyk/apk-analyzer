@file:Suppress("TooManyFunctions")

package sk.styk.martin.apkanalyzer.feature.appdetail.phone.certificates

import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import sk.styk.martin.apkanalyzer.core.apps.api.signing.CertificatePrincipal
import sk.styk.martin.apkanalyzer.core.apps.api.signing.CertificateTrustLevel
import sk.styk.martin.apkanalyzer.core.apps.api.signing.CertificateValidity
import sk.styk.martin.apkanalyzer.core.apps.api.signing.SignatureAlgorithmAssessment
import sk.styk.martin.apkanalyzer.core.apps.api.signing.SigningSchemeVersion
import sk.styk.martin.apkanalyzer.core.apps.api.signing.SourceStamp
import sk.styk.martin.apkanalyzer.core.apps.api.signing.displayLine
import sk.styk.martin.apkanalyzer.core.apps.api.signing.explanationRes
import sk.styk.martin.apkanalyzer.core.apps.api.signing.labelRes
import sk.styk.martin.apkanalyzer.core.apps.api.signing.onRecordedDateExplanationRes
import sk.styk.martin.apkanalyzer.core.apps.api.signing.onRecordedDateLabelRes
import sk.styk.martin.apkanalyzer.core.designsystem.foundation.format.localizedDate
import sk.styk.martin.apkanalyzer.core.designsystem.foundation.icons.ApkAnalyzerIcons
import sk.styk.martin.apkanalyzer.core.designsystem.foundation.theme.AppTheme
import sk.styk.martin.apkanalyzer.core.designsystem.phone.components.Chip
import sk.styk.martin.apkanalyzer.core.designsystem.phone.components.ChipVariant
import sk.styk.martin.apkanalyzer.core.designsystem.phone.components.Icon
import sk.styk.martin.apkanalyzer.core.designsystem.phone.components.InfoCard
import sk.styk.martin.apkanalyzer.core.designsystem.phone.components.InfoCardTone
import sk.styk.martin.apkanalyzer.core.designsystem.phone.components.LabeledHashBox
import sk.styk.martin.apkanalyzer.core.designsystem.phone.components.Text
import sk.styk.martin.apkanalyzer.core.designsystem.phone.theme.ApkAnalyzerTheme
import sk.styk.martin.apkanalyzer.core.designsystem.phone.theme.Shapes
import sk.styk.martin.apkanalyzer.feature.appdetail.api.AppDetailInput
import sk.styk.martin.apkanalyzer.feature.appdetail.domain.SectionErrorReason
import sk.styk.martin.apkanalyzer.feature.appdetail.domain.SourceStampStatus
import sk.styk.martin.apkanalyzer.feature.appdetail.domain.explanationRes
import sk.styk.martin.apkanalyzer.feature.appdetail.domain.hasHybridSignature
import sk.styk.martin.apkanalyzer.feature.appdetail.domain.historical
import sk.styk.martin.apkanalyzer.feature.appdetail.domain.relatedapps.RelatedAppsGroup
import sk.styk.martin.apkanalyzer.feature.appdetail.domain.status
import sk.styk.martin.apkanalyzer.feature.appdetail.domain.value
import sk.styk.martin.apkanalyzer.feature.appdetail.phone.R
import sk.styk.martin.apkanalyzer.feature.appdetail.phone.components.AppDetailSectionScaffold
import sk.styk.martin.apkanalyzer.feature.appdetail.phone.components.InfoRow
import sk.styk.martin.apkanalyzer.feature.appdetail.phone.components.PreviewHistoricalInput
import sk.styk.martin.apkanalyzer.feature.appdetail.phone.components.RationaleBottomSheet
import sk.styk.martin.apkanalyzer.feature.appdetail.phone.components.RelatedAppsRow
import sk.styk.martin.apkanalyzer.feature.appdetail.phone.components.SectionCard
import sk.styk.martin.apkanalyzer.feature.appdetail.phone.components.SectionError
import sk.styk.martin.apkanalyzer.feature.appdetail.phone.components.SectionLoading
import java.time.Instant
import java.time.format.FormatStyle
import sk.styk.martin.apkanalyzer.core.apps.api.R as AppsR
import sk.styk.martin.apkanalyzer.feature.appdetail.domain.R as DomainR

@Composable
internal fun CertificatesScreen(
    appDetailInput: AppDetailInput,
    appName: String,
    onBack: () -> Unit,
    onNavigateToCertificateApps: (certificateSha256: String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: CertificatesViewModel = hiltViewModel { factory: CertificatesViewModel.Factory ->
        factory.create(appDetailInput)
    },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                CertificatesEvent.ShowCopiedFeedback -> Toast.makeText(context, R.string.certificates_copied, Toast.LENGTH_SHORT).show()
            }
        }
    }

    CertificatesContent(
        state = state,
        appName = appName,
        onAction = viewModel::onAction,
        onBack = onBack,
        modifier = modifier,
        asSeenOn = appDetailInput.historical,
        onNavigateToCertificateApps = onNavigateToCertificateApps,
    )
}

@Composable
private fun CertificatesContent(
    state: CertificatesState,
    appName: String,
    onAction: (CertificatesAction) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    asSeenOn: AppDetailInput.Historical? = null,
    onNavigateToCertificateApps: (certificateSha256: String) -> Unit = {},
) {
    AppDetailSectionScaffold(
        title = stringResource(AppsR.string.certificates_title),
        appName = appName,
        onBack = onBack,
        asSeenOn = asSeenOn,
        modifier = modifier,
    ) {
        when (state) {
            CertificatesState.Loading -> SectionLoading()

            is CertificatesState.Error -> SectionError(
                reason = state.reason,
                loadFailedMessage = stringResource(DomainR.string.certificates_error),
                onRetry = { onAction(CertificatesAction.Retry) },
            )

            is CertificatesState.Loaded -> LoadedContent(
                state = state,
                onAction = onAction,
                onNavigateToCertificateApps = onNavigateToCertificateApps,
            )
        }
    }
}

@Composable
private fun LoadedContent(
    state: CertificatesState.Loaded,
    onAction: (CertificatesAction) -> Unit,
    onNavigateToCertificateApps: (certificateSha256: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var rationaleRow by remember { mutableStateOf<InfoRow?>(null) }

    if (state.currentCertificates.isEmpty() && state.hybridClassicalCertificates.isEmpty() && state.pastCertificates.isEmpty()) {
        EmptyContent(modifier = modifier)
    } else {
        LazyColumn(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = modifier.fillMaxSize(),
        ) {
            if (state.currentCertificates.isNotEmpty()) {
                item(key = "current-certificates-header") {
                    CertificateGroupHeader(
                        title = if (state.currentCertificates.size == 1) {
                            stringResource(DomainR.string.certificates_current_certificate)
                        } else {
                            stringResource(AppsR.string.certificates_current_certificates)
                        },
                    )
                }
            }
            itemsIndexed(
                items = state.currentCertificates,
                key = { _, certificate -> certificate.certificateHashSha256 },
            ) { index, certificate ->
                CertificateCard(
                    certificate = certificate,
                    showSigningFacts = index == 0,
                    hasMultipleSigners = state.hasMultipleSigners,
                    signingSchemeVersions = state.signingSchemeVersions,
                    sourceStamp = state.sourceStamp,
                    isHistorical = state.isHistorical,
                    label = if (state.currentCertificates.size > 1) {
                        stringResource(DomainR.string.certificates_signer_position, index + 1, state.currentCertificates.size)
                    } else {
                        null
                    },
                    onCopy = { label, value -> onAction(CertificatesAction.CopyValue(label, value)) },
                    onShowRationale = { rationaleRow = it },
                    relatedApps = {
                        RelatedAppsRow(
                            relatedApps = state.relatedApps,
                            group = RelatedAppsGroup.Certificate(certificate.certificateHashSha256),
                            onClick = { onNavigateToCertificateApps(certificate.certificateHashSha256) },
                            onCopy = { label, value -> onAction(CertificatesAction.CopyValue(label, value)) },
                        )
                    },
                )
            }
            if (state.hybridClassicalCertificates.isNotEmpty()) {
                item(key = "hybrid-classical-header") {
                    CertificateGroupHeader(
                        title = stringResource(DomainR.string.certificates_hybrid_classical_key),
                        description = stringResource(DomainR.string.certificates_hybrid_classical_key_description),
                        modifier = Modifier.padding(top = 12.dp),
                    )
                }
            }
            itemsIndexed(
                items = state.hybridClassicalCertificates,
                key = { _, certificate -> certificate.certificateHashSha256 },
            ) { _, certificate ->
                CertificateCard(
                    certificate = certificate,
                    showSigningFacts = false,
                    label = null,
                    onCopy = { label, value -> onAction(CertificatesAction.CopyValue(label, value)) },
                    onShowRationale = { rationaleRow = it },
                )
            }
            if (state.pastCertificates.isNotEmpty()) {
                item(key = "signing-history-header") {
                    CertificateGroupHeader(
                        title = stringResource(AppsR.string.certificates_history),
                        description = pluralStringResource(
                            R.plurals.certificates_history_description,
                            state.pastCertificates.size,
                            state.pastCertificates.size,
                        ),
                        modifier = Modifier.padding(top = 12.dp),
                    )
                }
            }
            itemsIndexed(
                items = state.pastCertificates,
                key = { _, certificate -> certificate.certificateHashSha256 },
            ) { index, certificate ->
                val role = if (index == state.pastCertificates.lastIndex) {
                    stringResource(DomainR.string.certificates_original_signing_key)
                } else {
                    stringResource(DomainR.string.certificates_previous_signing_key)
                }
                CertificateCard(
                    certificate = certificate,
                    showSigningFacts = false,
                    label = if (state.pastCertificates.size == 1) {
                        role
                    } else {
                        stringResource(DomainR.string.certificates_card_position, role, index + 1, state.pastCertificates.size)
                    },
                    onCopy = { label, value -> onAction(CertificatesAction.CopyValue(label, value)) },
                    onShowRationale = { rationaleRow = it },
                )
            }
        }
    }

    rationaleRow?.let { row ->
        RationaleBottomSheet(
            row = row,
            onDismiss = { rationaleRow = null },
        )
    }
}

@Composable
private fun CertificateCard(
    certificate: CertificateItem,
    showSigningFacts: Boolean,
    label: String?,
    onCopy: (label: String, value: String) -> Unit,
    onShowRationale: (InfoRow) -> Unit,
    modifier: Modifier = Modifier,
    hasMultipleSigners: Boolean = false,
    signingSchemeVersions: List<SigningSchemeVersion>? = null,
    sourceStamp: SourceStamp = SourceStamp.Absent,
    isHistorical: Boolean = false,
    relatedApps: @Composable () -> Unit = {},
) {
    val serialLabel = stringResource(DomainR.string.certificates_serial)
    val selfSignedLabel = stringResource(DomainR.string.certificates_self_signed)
    val selfSignedInfo = InfoRow(
        label = selfSignedLabel,
        value = stringResource(DomainR.string.certificates_self_signed_value),
        rationale = stringResource(DomainR.string.certificates_self_signed_explanation),
    )

    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        if (label != null) {
            Text(
                text = label,
                style = AppTheme.typography.titleMedium,
                color = AppTheme.colors.onSurface,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
        if (certificate.trustLevel == CertificateTrustLevel.Debug) {
            InfoCard(
                icon = ApkAnalyzerIcons.Warning,
                title = stringResource(DomainR.string.certificates_debug_title),
                body = stringResource(DomainR.string.certificates_debug_description),
                tone = InfoCardTone.Warning,
            )
        }
        SectionCard(
            title = stringResource(DomainR.string.certificates_signer),
            status = selfSignedLabel.takeIf { certificate.isSelfSigned },
            onClickStatus = { onShowRationale(selfSignedInfo) }.takeIf { certificate.isSelfSigned },
            onLongClickStatus = { onCopy(selfSignedLabel, selfSignedLabel) }.takeIf { certificate.isSelfSigned },
        ) {
            SignerSection(
                certificate = certificate,
                onCopy = onCopy,
            )
        }
        SectionCard(title = stringResource(R.string.certificates_details)) {
            ValiditySection(
                certificate = certificate,
                isHistorical = isHistorical,
                onShowRationale = onShowRationale,
                onCopy = onCopy,
            )
            if (showSigningFacts) {
                SigningSection(
                    hasMultipleSigners = hasMultipleSigners,
                    signingSchemeVersions = signingSchemeVersions,
                    sourceStamp = sourceStamp,
                    algorithm = certificate.signAlgorithm,
                    algorithmAssessment = certificate.signatureAlgorithmAssessment,
                    onShowRationale = onShowRationale,
                    onCopy = onCopy,
                )
            } else {
                AlgorithmFact(
                    algorithm = certificate.signAlgorithm,
                    assessment = certificate.signatureAlgorithmAssessment,
                    onShowRationale = onShowRationale,
                    onCopy = onCopy,
                )
            }
            InfoFact(
                label = serialLabel,
                value = certificate.serialNumber,
                onCopy = onCopy,
                rationale = stringResource(DomainR.string.certificates_serial_explanation),
                onShowRationale = onShowRationale,
            )
        }
        SectionCard(title = stringResource(DomainR.string.certificates_certificate_fingerprints)) {
            FingerprintSection(
                certificate = certificate,
                onCopy = onCopy,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
            relatedApps()
        }
    }
}

@Composable
private fun CertificateGroupHeader(
    title: String,
    modifier: Modifier = Modifier,
    description: String? = null,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp),
    ) {
        Text(
            text = title,
            style = AppTheme.typography.titleLarge,
            color = AppTheme.colors.onBackground,
        )
        if (description != null) {
            Text(
                text = description,
                style = AppTheme.typography.bodyMedium,
                color = AppTheme.colors.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun SignerSection(
    certificate: CertificateItem,
    onCopy: (label: String, value: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val subjectFields = listOfNotNull(
        certificate.subject.organization?.takeIf { it.isNotBlank() }?.let {
            stringResource(AppsR.string.certificates_organization) to it
        },
        certificate.subject.name?.takeIf { it.isNotBlank() }?.let {
            stringResource(AppsR.string.certificates_name) to it
        },
        certificate.subject.country?.takeIf { it.isNotBlank() }?.let {
            stringResource(AppsR.string.certificates_country) to it
        },
    )

    Column(modifier = modifier.fillMaxWidth()) {
        if (subjectFields.isEmpty()) {
            InfoFact(
                label = stringResource(AppsR.string.certificates_name),
                value = stringResource(DomainR.string.certificates_unknown_signer),
                onCopy = onCopy,
            )
        } else {
            subjectFields.forEach { (label, value) ->
                InfoFact(label = label, value = value, onCopy = onCopy)
            }
        }
        if (!certificate.isSelfSigned) {
            InfoFact(
                label = stringResource(AppsR.string.certificates_issuer),
                value = certificate.issuer.displayLine ?: stringResource(DomainR.string.certificates_unknown_signer),
                onCopy = onCopy,
            )
        }
    }
}

@Composable
private fun ValiditySection(
    certificate: CertificateItem,
    onShowRationale: (InfoRow) -> Unit,
    onCopy: (label: String, value: String) -> Unit,
    modifier: Modifier = Modifier,
    isHistorical: Boolean = false,
) {
    val status = stringResource(if (isHistorical) certificate.validity.onRecordedDateLabelRes else certificate.validity.labelRes)
    val validityLabel = stringResource(AppsR.string.certificates_validity)
    val validityRationale = stringResource(if (isHistorical) certificate.validity.onRecordedDateExplanationRes else certificate.validity.explanationRes)
    val dateRange = stringResource(
        AppsR.string.certificates_date_range,
        certificate.validFrom.localizedDate(FormatStyle.MEDIUM),
        certificate.validUntil.localizedDate(FormatStyle.MEDIUM),
    )
    val validityInfo = InfoRow(validityLabel, status, validityRationale)

    if (isHistorical) {
        Column(
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp)
                .clip(Shapes.CardShape)
                .combinedClickable(
                    onClick = { onShowRationale(validityInfo) },
                    onLongClick = { onCopy(validityLabel, dateRange) },
                )
                .padding(horizontal = 14.dp, vertical = 10.dp),
        ) {
            Text(
                text = validityLabel.uppercase(),
                style = AppTheme.typography.labelMedium,
                color = AppTheme.colors.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = dateRange,
                style = AppTheme.typography.titleSmall,
                color = AppTheme.colors.onSurface,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Chip(
                label = status,
                variant = certificate.validity.chipVariant(),
                onClick = { onShowRationale(validityInfo) },
                onLongClick = { onCopy(validityLabel, status) },
            )
        }
        return
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 2.dp)
            .clip(Shapes.CardShape)
            .combinedClickable(
                onClick = { onShowRationale(validityInfo) },
                onLongClick = { onCopy(validityLabel, dateRange) },
            )
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = validityLabel.uppercase(),
                style = AppTheme.typography.labelMedium,
                color = AppTheme.colors.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = dateRange,
                style = AppTheme.typography.titleSmall,
                color = AppTheme.colors.onSurface,
            )
        }
        Chip(
            label = status,
            variant = certificate.validity.chipVariant(),
            onClick = { onShowRationale(validityInfo) },
            onLongClick = { onCopy(validityLabel, status) },
        )
    }
}

@Composable
private fun SigningSection(
    hasMultipleSigners: Boolean,
    algorithm: String,
    algorithmAssessment: SignatureAlgorithmAssessment,
    signingSchemeVersions: List<SigningSchemeVersion>?,
    sourceStamp: SourceStamp,
    onShowRationale: (InfoRow) -> Unit,
    onCopy: (label: String, value: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val signerState = if (hasMultipleSigners) {
        stringResource(AppsR.string.certificates_multiple_signers)
    } else {
        stringResource(DomainR.string.certificates_single_signer)
    }
    val signerRationale = if (hasMultipleSigners) {
        stringResource(DomainR.string.certificates_multiple_signers_explanation)
    } else {
        stringResource(DomainR.string.certificates_single_signer_explanation)
    }

    Column(modifier = modifier.fillMaxWidth()) {
        InfoFact(
            label = stringResource(DomainR.string.certificates_current_signers),
            value = signerState,
            rationale = signerRationale,
            onShowRationale = onShowRationale,
            onCopy = onCopy,
        )
        if (!signingSchemeVersions.isNullOrEmpty()) {
            SchemeFact(
                versions = signingSchemeVersions,
                onShowRationale = onShowRationale,
                onCopy = onCopy,
            )
        }
        if (signingSchemeVersions.hasHybridSignature) {
            InfoFact(
                label = stringResource(DomainR.string.certificates_hybrid_signature),
                value = stringResource(DomainR.string.certificates_present),
                rationale = stringResource(DomainR.string.certificates_hybrid_signature_explanation),
                onShowRationale = onShowRationale,
                onCopy = onCopy,
            )
        }
        val sourceStampValue = sourceStamp.value(LocalResources.current)
        val sourceStampExplanation = sourceStamp.explanationRes
        if (sourceStampValue != null && sourceStampExplanation != null) {
            InfoFact(
                label = stringResource(DomainR.string.certificates_source_stamp),
                value = sourceStampValue,
                rationale = stringResource(sourceStampExplanation),
                onShowRationale = onShowRationale,
                onCopy = onCopy,
                status = sourceStamp.status?.let { stringResource(it.labelRes) },
                statusVariant = sourceStamp.status?.chipVariant() ?: ChipVariant.Default,
            )
        }
        AlgorithmFact(
            algorithm = algorithm,
            assessment = algorithmAssessment,
            onShowRationale = onShowRationale,
            onCopy = onCopy,
        )
    }
}

@Composable
private fun SchemeFact(
    versions: List<SigningSchemeVersion>,
    onShowRationale: (InfoRow) -> Unit,
    onCopy: (label: String, value: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val label = stringResource(AppsR.string.certificates_scheme)
    val value = versions.map { stringResource(it.labelRes) }.joinToString(", ")

    InfoFact(
        label = label,
        value = value,
        onCopy = onCopy,
        rationale = stringResource(DomainR.string.certificates_scheme_explanation),
        onShowRationale = onShowRationale,
        modifier = modifier,
    )
}

@Composable
private fun InfoFact(
    label: String,
    value: String,
    onCopy: (label: String, value: String) -> Unit,
    modifier: Modifier = Modifier,
    rationale: String? = null,
    onShowRationale: ((InfoRow) -> Unit)? = null,
    status: String? = null,
    statusVariant: ChipVariant = ChipVariant.Default,
) {
    val onClick = {
        if (rationale != null && onShowRationale != null) {
            onShowRationale(InfoRow(label, value, rationale))
        } else {
            onCopy(label, value)
        }
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 2.dp)
            .clip(Shapes.CardShape)
            .combinedClickable(
                onClick = onClick,
                onLongClick = { onCopy(label, value) },
            )
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label.uppercase(),
                style = AppTheme.typography.labelMedium,
                color = AppTheme.colors.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = value,
                style = AppTheme.typography.titleSmall,
                color = AppTheme.colors.onSurface,
            )
        }
        if (status != null) {
            Chip(
                label = status,
                variant = statusVariant,
                onClick = onClick,
                onLongClick = { onCopy(label, status) },
            )
        }
    }
}

@Composable
private fun AlgorithmFact(
    algorithm: String,
    assessment: SignatureAlgorithmAssessment,
    onShowRationale: (InfoRow) -> Unit,
    onCopy: (label: String, value: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val label = stringResource(DomainR.string.certificates_algorithm)
    val assessmentLabel = stringResource(assessment.labelRes)
    val rationale = stringResource(assessment.explanationRes, algorithm)
    val algorithmInfo = InfoRow(label, algorithm, rationale)

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 2.dp)
            .clip(Shapes.CardShape)
            .combinedClickable(
                onClick = { onShowRationale(algorithmInfo) },
                onLongClick = { onCopy(label, algorithm) },
            )
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label.uppercase(),
                style = AppTheme.typography.labelMedium,
                color = AppTheme.colors.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = algorithm,
                style = AppTheme.typography.titleSmall,
                color = AppTheme.colors.onSurface,
            )
        }
        Chip(
            label = assessmentLabel,
            variant = assessment.chipVariant(),
            onClick = { onShowRationale(algorithmInfo) },
            onLongClick = { onCopy(label, assessmentLabel) },
        )
    }
}

private fun SignatureAlgorithmAssessment.chipVariant() = when (this) {
    SignatureAlgorithmAssessment.ModernDigest -> ChipVariant.Positive

    SignatureAlgorithmAssessment.WeakSha1Digest,
    SignatureAlgorithmAssessment.WeakMd5Digest,
    SignatureAlgorithmAssessment.WeakMd2Digest,
    -> ChipVariant.Warning

    SignatureAlgorithmAssessment.Unknown -> ChipVariant.Default
}

private fun CertificateValidity.chipVariant() = when (this) {
    CertificateValidity.Valid -> ChipVariant.Positive
    CertificateValidity.Expired -> ChipVariant.Default
    CertificateValidity.NotYetValid -> ChipVariant.Negative
}

private fun SourceStampStatus.chipVariant() = when (this) {
    SourceStampStatus.Verified -> ChipVariant.Positive
    SourceStampStatus.Unverified -> ChipVariant.Default
    SourceStampStatus.Invalid -> ChipVariant.Warning
}

@Composable
private fun FingerprintSection(
    certificate: CertificateItem,
    onCopy: (label: String, value: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var publicKeyExpanded by rememberSaveable(certificate.certificateHashSha256) { mutableStateOf(false) }
    val copyDescription = stringResource(R.string.certificates_copy, stringResource(R.string.certificates_fingerprint))

    Column(modifier = modifier.fillMaxWidth()) {
        FingerprintBoxes(
            sha256 = certificate.certificateHashSha256,
            sha1 = certificate.certificateHashSha1,
            md5 = certificate.certificateHashMd5,
            copyDescription = copyDescription,
            onCopy = onCopy,
        )
        Spacer(modifier = Modifier.height(12.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clip(Shapes.CardShape)
                .clickable { publicKeyExpanded = !publicKeyExpanded }
                .heightIn(min = 48.dp),
        ) {
            Text(
                text = stringResource(DomainR.string.certificates_public_key_fingerprints),
                style = AppTheme.typography.titleSmall,
                color = AppTheme.colors.onSurface,
                modifier = Modifier.weight(1f),
            )
            Icon(
                imageVector = ApkAnalyzerIcons.ChevronRight,
                contentDescription = if (publicKeyExpanded) {
                    stringResource(R.string.certificates_collapse_public_key)
                } else {
                    stringResource(R.string.certificates_expand_public_key)
                },
                tint = AppTheme.colors.onSurfaceVariant,
                modifier = Modifier
                    .size(20.dp)
                    .rotate(if (publicKeyExpanded) 90f else 0f),
            )
        }
        if (publicKeyExpanded) {
            FingerprintBoxes(
                sha256 = certificate.publicKeySha256,
                sha1 = certificate.publicKeySha1,
                md5 = certificate.publicKeyMd5,
                copyDescription = copyDescription,
                onCopy = onCopy,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}

@Composable
private fun FingerprintBoxes(
    sha256: String,
    sha1: String,
    md5: String,
    copyDescription: String,
    onCopy: (label: String, value: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val sha256Label = stringResource(DomainR.string.certificates_sha256)
    val sha1Label = stringResource(DomainR.string.certificates_sha1)
    val md5Label = stringResource(DomainR.string.certificates_md5)

    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        LabeledHashBox(
            label = sha256Label,
            value = sha256,
            copyContentDescription = copyDescription,
            onCopy = { onCopy(sha256Label, it) },
        )
        LabeledHashBox(
            label = sha1Label,
            value = sha1,
            copyContentDescription = copyDescription,
            onCopy = { onCopy(sha1Label, it) },
        )
        LabeledHashBox(
            label = md5Label,
            value = md5,
            copyContentDescription = copyDescription,
            onCopy = { onCopy(md5Label, it) },
        )
    }
}

@Composable
private fun EmptyContent(modifier: Modifier = Modifier) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .fillMaxSize()
            .padding(32.dp),
    ) {
        Icon(
            imageVector = ApkAnalyzerIcons.Lock,
            contentDescription = null,
            tint = AppTheme.colors.onSurfaceVariant,
            modifier = Modifier.size(40.dp),
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = stringResource(DomainR.string.certificates_empty),
            style = AppTheme.typography.bodyLarge,
            color = AppTheme.colors.onBackground,
        )
    }
}

@Preview
@Composable
private fun CertificatesLoadedPreview() {
    ApkAnalyzerTheme {
        CertificatesContent(
            state = sampleLoadedState(),
            appName = "Spotify",
            onAction = {},
            onBack = {},
        )
    }
}

@Preview
@Composable
private fun CertificatesDebugPreview() {
    ApkAnalyzerTheme {
        CertificatesContent(
            state = sampleLoadedState(
                certificate = sampleCertificate().copy(
                    trustLevel = CertificateTrustLevel.Debug,
                    validity = CertificateValidity.Expired,
                ),
            ),
            appName = "Spotify",
            onAction = {},
            onBack = {},
        )
    }
}

@Preview(heightDp = 1400)
@Composable
private fun CertificatesHistoricalPreview() {
    ApkAnalyzerTheme {
        CertificatesContent(
            state = sampleLoadedState().copy(isHistorical = true),
            appName = "Spotify",
            onAction = {},
            onBack = {},
            asSeenOn = PreviewHistoricalInput,
        )
    }
}

@Preview
@Composable
private fun CertificatesRotationHistoryPreview() {
    ApkAnalyzerTheme {
        CertificatesContent(
            state = CertificatesState.Loaded(
                currentCertificates = listOf(
                    sampleCertificate().copy(
                        certificateHashSha256 = "B2:C3:D4:E5:F6:A7:B8:C9:D0:E1:F2:A3:B4:C5:D6:E7:F8:A9:B0:C1:D2:E3:F4:A5:B6:C7:D8:E9:F0:A1:B2:C3",
                    ),
                ),
                pastCertificates = listOf(sampleCertificate()),
                hasMultipleSigners = false,
                signingSchemeVersions = listOf(SigningSchemeVersion.V2, SigningSchemeVersion.V3),
            ),
            appName = "Spotify",
            onAction = {},
            onBack = {},
        )
    }
}

@Preview(heightDp = 2600)
@Composable
private fun CertificatesHybridSignaturePreview() {
    ApkAnalyzerTheme {
        CertificatesContent(
            state = CertificatesState.Loaded(
                currentCertificates = listOf(
                    sampleCertificate().copy(
                        signAlgorithm = "ML-DSA-65",
                        signatureAlgorithmAssessment = SignatureAlgorithmAssessment.Unknown,
                        certificateHashSha256 = "9D:B4:9C:1B:EC:A2:14:23:0B:76:DC:23:F7:67:DC:CA:9B:B6:FE:55:0E:7B:2F:3C:0F:A6:27:65:44:87:A4:4D",
                    ),
                ),
                hybridClassicalCertificates = listOf(
                    sampleCertificate().copy(
                        certificateHashSha256 = "E5:F2:CB:CF:D9:21:C6:8A:65:C7:8F:9A:C0:FB:FA:54:AC:1A:F1:D3:10:2B:1C:0C:6D:F1:5D:4B:82:F1:57:77",
                    ),
                ),
                pastCertificates = listOf(sampleCertificate()),
                hasMultipleSigners = false,
                signingSchemeVersions = listOf(SigningSchemeVersion.V2, SigningSchemeVersion.V3, SigningSchemeVersion.V3_2),
                sourceStamp = SourceStamp.GooglePlay,
            ),
            appName = "Spotify",
            onAction = {},
            onBack = {},
        )
    }
}

@Preview
@Composable
private fun CertificatesLoadingPreview() {
    ApkAnalyzerTheme {
        CertificatesContent(
            state = CertificatesState.Loading,
            appName = "Spotify",
            onAction = {},
            onBack = {},
        )
    }
}

@Preview
@Composable
private fun CertificatesErrorPreview() {
    ApkAnalyzerTheme {
        CertificatesContent(
            state = CertificatesState.Error(SectionErrorReason.LoadFailed),
            appName = "Spotify",
            onAction = {},
            onBack = {},
        )
    }
}

@Preview
@Composable
private fun CertificatesEmptyPreview() {
    ApkAnalyzerTheme {
        CertificatesContent(
            state = CertificatesState.Loaded(
                currentCertificates = listOf(),
                pastCertificates = listOf(),
                hasMultipleSigners = false,
                signingSchemeVersions = null,
            ),
            appName = "Spotify",
            onAction = {},
            onBack = {},
        )
    }
}

private fun sampleLoadedState(certificate: CertificateItem = sampleCertificate()) = CertificatesState.Loaded(
    currentCertificates = listOf(certificate),
    pastCertificates = listOf(),
    hasMultipleSigners = false,
    signingSchemeVersions = listOf(SigningSchemeVersion.V2, SigningSchemeVersion.V3),
)

private fun sampleCertificate() = CertificateItem(
    signAlgorithm = "SHA256withRSA",
    signatureAlgorithmAssessment = SignatureAlgorithmAssessment.ModernDigest,
    certificateHashMd5 = "25:D6:8E:11:9F:4C:2A:70:B3:5E:C8:D1:21:42:8A:0F",
    certificateHashSha1 = "38:91:8A:45:3D:07:19:93:54:F8:B1:9A:7A:6D:2B:EC:96:5A:21:22",
    certificateHashSha256 = "A1:B2:C3:D4:E5:F6:A7:B8:C9:D0:E1:F2:A3:B4:C5:D6:E7:F8:A9:B0:C1:D2:E3:F4:A5:B6:C7:D8:E9:F0:A1:B2",
    publicKeyMd5 = "AA:BB:CC:DD:EE:FF:00:11:22:33:44:55:66:77:88:99",
    publicKeySha1 = "11:22:33:44:55:66:77:88:99:AA:BB:CC:DD:EE:FF:00:11:22:33:44",
    publicKeySha256 = "01:23:45:67:89:AB:CD:EF:01:23:45:67:89:AB:CD:EF:01:23:45:67:89:AB:CD:EF:01:23:45:67:89:AB:CD:EF",
    validFrom = Instant.parse("2008-08-21T12:00:00Z"),
    validUntil = Instant.parse("2045-09-12T12:00:00Z"),
    serialNumber = "0A:1B:2C:3D:4E:5F:60:71",
    issuer = CertificatePrincipal(name = "Android", organization = "Google Inc.", country = "US"),
    subject = CertificatePrincipal(name = "Android", organization = "Google Inc.", country = "US"),
    trustLevel = CertificateTrustLevel.Valid,
    isSelfSigned = true,
    validity = CertificateValidity.Valid,
)
