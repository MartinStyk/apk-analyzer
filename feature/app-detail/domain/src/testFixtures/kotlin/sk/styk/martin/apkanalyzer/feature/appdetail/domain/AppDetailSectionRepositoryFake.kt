package sk.styk.martin.apkanalyzer.feature.appdetail.domain

import sk.styk.martin.apkanalyzer.core.apps.api.components.ComponentIntentFilter
import sk.styk.martin.apkanalyzer.core.apps.api.components.ComponentIntentFilterKey
import sk.styk.martin.apkanalyzer.core.apps.api.components.DisabledComponents
import sk.styk.martin.apkanalyzer.core.apps.api.model.AppDetail
import sk.styk.martin.apkanalyzer.core.apps.api.packaging.NativeLibraries
import sk.styk.martin.apkanalyzer.core.apps.api.signing.SigningSchemeVersion
import sk.styk.martin.apkanalyzer.core.trackers.api.DetectedTracker
import sk.styk.martin.apkanalyzer.feature.appdetail.api.AppDetailInput

class AppDetailSectionRepositoryFake(
    vararg details: AppDetail,
    private val trackers: List<DetectedTracker> = emptyList(),
    var trackersFailure: Throwable? = null,
) : AppDetailSectionRepository {

    private val details: List<AppDetail> = details.toList()

    override suspend fun detail(input: AppDetailInput): Result<AppDetail> = details.firstOrNull { input.matches(it) }
        ?.let { Result.success(it) }
        ?: Result.failure(NoSuchElementException("No app detail for $input"))

    override suspend fun nativeLibraries(input: AppDetailInput): Result<AppDetailSection<NativeLibraries>> =
        Result.success(AppDetailSection.Available(NativeLibraries.Empty))

    override suspend fun signingSchemes(input: AppDetailInput): Result<List<SigningSchemeVersion>?> = Result.success(null)

    override suspend fun intentFilters(input: AppDetailInput): Result<AppDetailSection<Map<ComponentIntentFilterKey, List<ComponentIntentFilter>>>> =
        Result.success(AppDetailSection.Available(emptyMap()))

    override suspend fun disabledComponents(input: AppDetailInput): DisabledComponents = DisabledComponents.None

    override suspend fun trackers(input: AppDetailInput): Result<AppDetailSection<List<DetectedTracker>>> =
        trackersFailure?.let { Result.failure(it) } ?: Result.success(AppDetailSection.Available(trackers))
}

private fun AppDetailInput.matches(detail: AppDetail): Boolean = when (this) {
    is AppDetailInput.InstalledPackage -> packageName == detail.info.packageName.value
    is AppDetailInput.Historical -> packageName == detail.info.packageName.value
    is AppDetailInput.ApkFile -> apkFilePath == detail.info.apkDirectory
}
