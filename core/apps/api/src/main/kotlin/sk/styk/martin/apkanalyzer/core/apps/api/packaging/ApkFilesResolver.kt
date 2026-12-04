package sk.styk.martin.apkanalyzer.core.apps.api.packaging

import sk.styk.martin.apkanalyzer.core.common.model.AppReference

interface ApkFilesResolver {
    suspend fun apkFiles(reference: AppReference): Result<ApkFiles>
}

data class ApkFiles(val base: String, val splits: List<String>) {
    val all: List<String> get() = listOf(base) + splits
}
