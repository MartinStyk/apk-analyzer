package sk.styk.martin.apkanalyzer.core.apps.impl.packaging

import android.content.pm.PackageManager
import kotlinx.coroutines.withContext
import sk.styk.martin.apkanalyzer.core.apps.api.packaging.ApkFiles
import sk.styk.martin.apkanalyzer.core.apps.api.packaging.ApkFilesResolver
import sk.styk.martin.apkanalyzer.core.common.coroutines.DispatcherProvider
import sk.styk.martin.apkanalyzer.core.common.coroutines.runCatchingCancellable
import sk.styk.martin.apkanalyzer.core.common.model.AppReference
import javax.inject.Inject

internal class ApkFilesResolverImpl @Inject constructor(private val packageManager: PackageManager, private val dispatcherProvider: DispatcherProvider) :
    ApkFilesResolver {

    override suspend fun apkFiles(reference: AppReference): Result<ApkFiles> = runCatchingCancellable {
        withContext(dispatcherProvider.io()) {
            when (reference) {
                is AppReference.InstalledPackage -> installedApkFiles(reference)
                is AppReference.ApkFile -> apkFileApkFiles(reference)
            }
        }
    }

    private fun installedApkFiles(reference: AppReference.InstalledPackage): ApkFiles {
        val applicationInfo = packageManager.getApplicationInfo(reference.packageName.value, 0)
        return ApkFiles(
            base = checkNotNull(applicationInfo.sourceDir) { "${reference.packageName} has no base APK" },
            splits = applicationInfo.splitSourceDirs.orEmpty().toList(),
        )
    }

    private fun apkFileApkFiles(reference: AppReference.ApkFile): ApkFiles {
        checkNotNull(packageManager.getPackageArchiveInfo(reference.path, 0)?.applicationInfo) { "Cannot parse APK file: ${reference.path}" }
        return ApkFiles(base = reference.path, splits = emptyList())
    }
}
