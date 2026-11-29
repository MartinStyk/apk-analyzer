package sk.styk.martin.apkanalyzer.feature.appdetail.domain.relatedapps

import sk.styk.martin.apkanalyzer.core.apps.api.model.AppDetail
import sk.styk.martin.apkanalyzer.feature.appdetail.api.AppDetailInput

interface RelatedAppsRepository {
    suspend fun relatedApps(input: AppDetailInput, detail: AppDetail): Result<RelatedApps>
}
