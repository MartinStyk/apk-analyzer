package sk.styk.martin.apkanalyzer.feature.appdetail.phone.relatedapps

internal sealed interface RelatedAppsAction {
    data object Retry : RelatedAppsAction

    data object Back : RelatedAppsAction

    data class CopyValue(val label: String, val value: String) : RelatedAppsAction
}
