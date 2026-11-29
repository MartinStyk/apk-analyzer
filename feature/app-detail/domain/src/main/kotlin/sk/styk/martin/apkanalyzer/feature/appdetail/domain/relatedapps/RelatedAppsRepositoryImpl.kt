package sk.styk.martin.apkanalyzer.feature.appdetail.domain.relatedapps

import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import sk.styk.martin.apkanalyzer.core.appindex.api.AppIndexRepository
import sk.styk.martin.apkanalyzer.core.appindex.api.model.AppIndexStatus
import sk.styk.martin.apkanalyzer.core.apps.api.InstalledAppsRepository
import sk.styk.martin.apkanalyzer.core.apps.api.model.AppDetail
import sk.styk.martin.apkanalyzer.core.apps.api.model.InstalledApp
import sk.styk.martin.apkanalyzer.core.common.coroutines.DispatcherProvider
import sk.styk.martin.apkanalyzer.core.common.coroutines.runCatchingCancellable
import sk.styk.martin.apkanalyzer.core.common.logger.Logger
import sk.styk.martin.apkanalyzer.core.common.model.PackageName
import sk.styk.martin.apkanalyzer.feature.appdetail.api.AppDetailInput
import sk.styk.martin.apkanalyzer.feature.appdetail.domain.isHistorical
import javax.inject.Inject
import javax.inject.Singleton

private const val TAG = "RelatedAppsRepository"

@Singleton
internal class RelatedAppsRepositoryImpl @Inject constructor(
    private val appIndexRepository: AppIndexRepository,
    private val installedAppsRepository: InstalledAppsRepository,
    private val dispatcherProvider: DispatcherProvider,
) : RelatedAppsRepository {

    override suspend fun relatedApps(input: AppDetailInput, detail: AppDetail): Result<RelatedApps> {
        if (input.isHistorical) return Result.success(RelatedApps())

        return withContext(dispatcherProvider.default()) {
            runCatchingCancellable {
                val index = appIndexRepository.index().filterIsInstance<AppIndexStatus.Data>().first().index
                val installed = installedAppsRepository.apps().first().associateBy { it.packageName }
                RelatedApps(
                    sharedUserIdApps = index.sharedUserId[detail.info.sharedUserId]
                        .orEmpty().relatedApps(installed, detail.info.packageName),
                    certificateApps = detail.signing.currentCertificates.associate { certificate ->
                        certificate.certificateHashSha256 to index.certificateSha256[certificate.certificateHashSha256]
                            .orEmpty().relatedApps(installed, detail.info.packageName)
                    },
                )
            }.onFailure { Logger.e(TAG, it, "Could not load related installed apps") }
        }
    }

    private fun List<PackageName>.relatedApps(installed: Map<PackageName, InstalledApp>, excluded: PackageName): List<RelatedApp> =
        distinct().filter { it != excluded }
            .mapNotNull { installed[it] }
            .sortedWith(compareBy<InstalledApp> { it.applicationName.lowercase() }.thenBy { it.packageName.value })
            .map { RelatedApp(it.packageName, it.applicationName) }
}
