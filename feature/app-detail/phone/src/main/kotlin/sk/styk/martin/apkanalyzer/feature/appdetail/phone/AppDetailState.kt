package sk.styk.martin.apkanalyzer.feature.appdetail.phone

import androidx.compose.runtime.Immutable
import sk.styk.martin.apkanalyzer.core.apphistory.api.timeline.model.AppHistoryOverview
import sk.styk.martin.apkanalyzer.core.apps.api.model.AppDetail
import sk.styk.martin.apkanalyzer.core.apps.api.signing.CertificatePrincipal
import sk.styk.martin.apkanalyzer.core.apps.api.signing.CertificateTrustLevel
import sk.styk.martin.apkanalyzer.core.common.model.AppSize
import sk.styk.martin.apkanalyzer.core.common.model.AppSource
import sk.styk.martin.apkanalyzer.core.common.model.PackageName
import sk.styk.martin.apkanalyzer.feature.appdetail.domain.SectionErrorReason
import sk.styk.martin.apkanalyzer.feature.appdetail.domain.insight.AppDetailBadge
import sk.styk.martin.apkanalyzer.feature.appdetail.domain.insight.AppDetailInsight
import java.time.Instant

internal enum class AppDetailExport {
    Apk,
    Icon,
}

@Immutable
internal sealed interface AppDetailErrorReason {
    data object UnsupportedApk : AppDetailErrorReason
    data class Failed(val reason: SectionErrorReason) : AppDetailErrorReason
}

@Immutable
internal sealed interface AppDetailHistoryStatus {
    data object Hidden : AppDetailHistoryStatus

    data object Reading : AppDetailHistoryStatus

    data object Unavailable : AppDetailHistoryStatus

    @Immutable
    data class Available(val overview: AppHistoryOverview) : AppDetailHistoryStatus
}

@Immutable
internal sealed interface AppDetailTrackersStatus {
    data object Hidden : AppDetailTrackersStatus

    data object Scanning : AppDetailTrackersStatus

    data object NoneFound : AppDetailTrackersStatus

    data object Failed : AppDetailTrackersStatus

    @Immutable
    data class Found(val previewNames: List<String>, val remainingCount: Int) : AppDetailTrackersStatus
}

internal enum class OverviewHighlight {
    None,
    InstallDate,
    InstallHistory,
    NetworkSecurity,
    SplitApks,
}

@Immutable
internal sealed interface AppDetailState {
    data object Loading : AppDetailState

    @Immutable
    data class Loaded(
        val analysisMode: AppDetail.AnalysisMode,
        val appName: String,
        val packageName: PackageName,
        val processName: String?,
        val versionName: String?,
        val versionCode: Long,
        val uid: Int?,
        val description: String?,
        val isSystemApp: Boolean,
        val source: AppSource,
        val apkDirectory: String?,
        val dataDirectory: String?,
        val apkSize: AppSize,
        val totalSize: AppSize? = null,
        val targetSdkVersion: Int?,
        val targetSdkLabel: String?,
        val minSdkVersion: Int?,
        val minSdkLabel: String?,
        val installLocation: String,
        val appInstaller: PackageName?,
        val firstInstallTime: Instant?,
        val lastUpdateTime: Instant?,
        val lastUsedTime: Instant? = null,
        val installedSplitsCount: Int = 0,
        val usesCleartextTraffic: Boolean = false,
        val totalPermissionsCount: Int,
        val dangerousPermissionsCount: Int,
        val grantedDangerousPermissionsCount: Int?,
        val dangerousPermissionPreviews: List<PermissionPreview>,
        val definedPermissionsCount: Int,
        val activitiesCount: Int,
        val servicesCount: Int,
        val contentProvidersCount: Int,
        val broadcastReceiversCount: Int,
        val certificatesCount: Int,
        val requirementsCount: Int,
        val requiredFeaturesCount: Int,
        val optionalFeaturesCount: Int,
        val unmetRequirementsCount: Int,
        val requirementPreviews: List<RequirementPreview>,
        val certificate: CertificateState? = null,
        val badges: List<AppDetailBadge> = listOf(),
        val insights: List<AppDetailInsight> = listOf(),
        val exportInProgress: AppDetailExport? = null,
        val isInventoryExportEnabled: Boolean = false,
        val history: AppDetailHistoryStatus = AppDetailHistoryStatus.Hidden,
        val trackers: AppDetailTrackersStatus = AppDetailTrackersStatus.Hidden,
        val isNativeLibrariesRecorded: Boolean = true,
    ) : AppDetailState {
        val isHistorical: Boolean
            get() = analysisMode == AppDetail.AnalysisMode.Historical

        val canExportInventory: Boolean
            get() = isInventoryExportEnabled && analysisMode == AppDetail.AnalysisMode.InstalledPackage

        val isTargetSdkOutdated: Boolean
            get() = insights.any { it is AppDetailInsight.OutdatedTargetSdk }

        val additionalGeneralInfoCount: Int
            get() {
                val optionalDetailsCount = listOfNotNull(
                    processName,
                    uid,
                    description,
                    appInstaller,
                    firstInstallTime,
                    lastUsedTime,
                    apkDirectory,
                    dataDirectory,
                    minSdkVersion,
                ).size
                val installLocationRow = 1
                val securitySectionRows = 2
                val nativeLibrarySectionRows = if (isNativeLibrariesRecorded) 2 else 1
                val splitApksRow = if (installedSplitsCount > 0) 1 else 0
                return optionalDetailsCount + installLocationRow + securitySectionRows + nativeLibrarySectionRows + splitApksRow
            }

        val overviewHighlight: OverviewHighlight
            get() = when {
                installedSplitsCount > 0 -> OverviewHighlight.SplitApks
                usesCleartextTraffic -> OverviewHighlight.NetworkSecurity
                firstInstallTime != null && lastUsedTime != null -> OverviewHighlight.InstallHistory
                firstInstallTime != null || lastUsedTime != null -> OverviewHighlight.InstallDate
                else -> OverviewHighlight.None
            }

        @Immutable
        data class CertificateState(
            val signAlgorithm: String,
            val sha256Fingerprint: String,
            val issuer: CertificatePrincipal,
            val trustLevel: CertificateTrustLevel,
        ) {
            val signerDisplayName: String?
                get() = issuer.displayName
        }

        @Immutable
        data class PermissionPreview(
            val name: String,
            val groupName: String?,
            val label: String,
        )

        @Immutable
        data class RequirementPreview(val name: String?, val isUnmetRequirement: Boolean)
    }

    @Immutable
    data class Error(val reason: AppDetailErrorReason) : AppDetailState
}
