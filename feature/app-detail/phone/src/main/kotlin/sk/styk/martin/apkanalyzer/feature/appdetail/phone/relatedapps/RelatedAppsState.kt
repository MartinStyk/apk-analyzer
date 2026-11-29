package sk.styk.martin.apkanalyzer.feature.appdetail.phone.relatedapps

import androidx.compose.runtime.Immutable
import sk.styk.martin.apkanalyzer.feature.appdetail.domain.SectionErrorReason
import sk.styk.martin.apkanalyzer.feature.appdetail.domain.relatedapps.RelatedApp

@Immutable
internal sealed interface RelatedAppsState {
    data object Loading : RelatedAppsState

    data class Error(val reason: SectionErrorReason) : RelatedAppsState

    @Immutable
    data class Loaded(val apps: List<RelatedApp>) : RelatedAppsState
}
