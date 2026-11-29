package sk.styk.martin.apkanalyzer.feature.appdetail.domain.relatedapps

import sk.styk.martin.apkanalyzer.core.common.model.PackageName
import sk.styk.martin.apkanalyzer.feature.appdetail.domain.R
import sk.styk.martin.apkanalyzer.core.apps.api.R as AppsR

data class RelatedApp(val packageName: PackageName, val applicationName: String)

data class RelatedApps(val sharedUserIdApps: List<RelatedApp> = emptyList(), val certificateApps: Map<String, List<RelatedApp>> = emptyMap())

sealed interface RelatedAppsGroup {
    data object SharedUserId : RelatedAppsGroup

    data class Certificate(val sha256: String) : RelatedAppsGroup
}

fun RelatedApps.appsIn(group: RelatedAppsGroup): List<RelatedApp> = when (group) {
    RelatedAppsGroup.SharedUserId -> sharedUserIdApps
    is RelatedAppsGroup.Certificate -> certificateApps[group.sha256].orEmpty()
}

val RelatedAppsGroup.screenTitleRes: Int
    get() = when (this) {
        RelatedAppsGroup.SharedUserId -> AppsR.string.general_info_shared_user_id
        is RelatedAppsGroup.Certificate -> AppsR.string.certificates_title
    }

val RelatedAppsGroup.listTitleRes: Int
    get() = when (this) {
        RelatedAppsGroup.SharedUserId -> R.string.related_apps_shared_user_id_title
        is RelatedAppsGroup.Certificate -> R.string.related_apps_certificate_title
    }
