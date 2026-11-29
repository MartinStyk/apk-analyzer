package sk.styk.martin.apkanalyzer.feature.appdetail.phone.relatedapps

internal sealed interface RelatedAppsEvent {
    data object NavigateBack : RelatedAppsEvent

    data object ShowCopiedFeedback : RelatedAppsEvent
}
