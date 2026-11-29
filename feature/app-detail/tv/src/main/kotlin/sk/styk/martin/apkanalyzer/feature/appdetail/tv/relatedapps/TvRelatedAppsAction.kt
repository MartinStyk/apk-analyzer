package sk.styk.martin.apkanalyzer.feature.appdetail.tv.relatedapps

internal sealed interface TvRelatedAppsAction {
    data object Retry : TvRelatedAppsAction
}
