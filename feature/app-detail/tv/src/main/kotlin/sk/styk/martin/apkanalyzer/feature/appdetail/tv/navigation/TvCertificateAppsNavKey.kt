package sk.styk.martin.apkanalyzer.feature.appdetail.tv.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable
import sk.styk.martin.apkanalyzer.feature.appdetail.api.AppDetailInput

@Serializable
internal data class TvCertificateAppsNavKey(
    val detailInput: AppDetailInput,
    val appName: String,
    val certificateSha256: String,
) : NavKey
