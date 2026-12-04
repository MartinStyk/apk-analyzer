package sk.styk.martin.apkanalyzer.core.apkfiles.api

import android.net.Uri
import sk.styk.martin.apkanalyzer.core.common.model.AppSize
import java.io.File
import java.io.IOException

interface TemporaryApkManager {
    suspend fun copy(uri: Uri, taskId: Int): Result<File>

    fun release(apkFilePath: String): Result<Unit>
}

class ApkTooLargeException(val actualSize: AppSize, val maxSize: AppSize) :
    IOException("APK exceeds the maximum supported size: ${actualSize.formatted()} (limit ${maxSize.formatted()})")
