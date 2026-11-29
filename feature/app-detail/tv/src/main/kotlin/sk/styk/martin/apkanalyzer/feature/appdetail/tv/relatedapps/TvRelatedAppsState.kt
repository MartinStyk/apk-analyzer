package sk.styk.martin.apkanalyzer.feature.appdetail.tv.relatedapps

import androidx.compose.runtime.Immutable
import sk.styk.martin.apkanalyzer.feature.appdetail.domain.relatedapps.RelatedApp

@Immutable
internal sealed interface TvRelatedAppsState {
    data object Loading : TvRelatedAppsState

    data object Error : TvRelatedAppsState

    @Immutable
    data class Loaded(val apps: List<RelatedApp>) : TvRelatedAppsState
}
