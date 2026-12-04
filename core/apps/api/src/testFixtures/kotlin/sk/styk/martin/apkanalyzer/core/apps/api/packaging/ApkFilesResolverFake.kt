package sk.styk.martin.apkanalyzer.core.apps.api.packaging

import kotlinx.coroutines.yield
import sk.styk.martin.apkanalyzer.core.common.model.AppReference

class ApkFilesResolverFake(var files: ApkFiles = ApkFiles(base = "base.apk", splits = emptyList())) : ApkFilesResolver {
    var resolveCount = 0
        private set

    override suspend fun apkFiles(reference: AppReference): Result<ApkFiles> {
        resolveCount++
        yield()
        return Result.success(files)
    }
}
