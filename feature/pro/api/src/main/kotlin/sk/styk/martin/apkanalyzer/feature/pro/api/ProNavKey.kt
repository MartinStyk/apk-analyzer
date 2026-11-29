package sk.styk.martin.apkanalyzer.feature.pro.api

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

@Serializable
data class ProNavKey(val reason: PaywallReason) : NavKey

@Serializable
sealed interface PaywallReason {
    @Serializable
    data class Export(
        val appCount: Int,
        val sampleApps: List<ExportSampleApp>,
        val freeDetailCount: Int,
        val proDetailCount: Int,
    ) : PaywallReason

    @Serializable
    data class WhatChanged(val placement: WhatChangedPlacement, val summary: WhatChangedProSummary?) : PaywallReason

    @Serializable
    data object Settings : PaywallReason

    @Serializable
    data object SupportPrompt : PaywallReason
}

@Serializable
data class ExportSampleApp(
    val name: String,
    val permissions: List<String>,
    val certificateSha256: String?,
)

@Serializable
data class WhatChangedProSummary(
    val recordingSinceEpochMilli: Long,
    val changeCount: Int,
    val freeAppCount: Int,
    val lockedAppCount: Int,
    val addedPermissionCount: Int,
    val componentChangeCount: Int,
    val sizeChangeCount: Int,
    val latestLockedApp: WhatChangedLockedApp?,
)

@Serializable
data class WhatChangedLockedApp(
    val packageName: String,
    val appName: String,
    val versionChange: WhatChangedVersionChange?,
    val addedPermissionCount: Int,
    val componentChangeCount: Int,
    val isSizeChanged: Boolean,
)

@Serializable
data class WhatChangedVersionChange(val before: String, val after: String)

@Serializable
enum class WhatChangedPlacement {
    LockedRow,
    Card,
    Bar,
    LogRow,
}

@Serializable
sealed interface ProSheetResult {
    @Serializable
    data object ExportBasicsOnly : ProSheetResult
}
