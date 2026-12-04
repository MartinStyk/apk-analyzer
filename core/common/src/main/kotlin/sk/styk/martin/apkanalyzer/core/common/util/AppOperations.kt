package sk.styk.martin.apkanalyzer.core.common.util

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.net.toUri
import sk.styk.martin.apkanalyzer.core.common.logger.Logger
import sk.styk.martin.apkanalyzer.core.common.model.PackageName

private const val TAG = "AppOperations"

fun Context.shareFile(uri: Uri, mimeType: String): Result<Unit> = try {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = mimeType
        putExtra(Intent.EXTRA_STREAM, uri)
        clipData = ClipData.newRawUri(null, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    startActivity(Intent.createChooser(intent, null))
    Result.success(Unit)
} catch (e: ActivityNotFoundException) {
    Logger.w(TAG, "No app available to share $mimeType")
    Result.failure(e)
}

fun Context.openAppSystemPage(packageName: PackageName): Result<Unit> = try {
    startActivity(
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = "package:$packageName".toUri()
        },
    )
    Result.success(Unit)
} catch (e: ActivityNotFoundException) {
    Logger.w(TAG, "This device has no system page for $packageName")
    Result.failure(e)
} catch (e: SecurityException) {
    Logger.e(TAG, e, "Could not open system page for $packageName")
    Result.failure(e)
}

fun Context.openAppLanguageSettings() {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
        Logger.w(TAG, "App language settings are not available on this Android version")
        return
    }
    try {
        startActivity(
            Intent(Settings.ACTION_APP_LOCALE_SETTINGS).apply {
                data = "package:$packageName".toUri()
            },
        )
    } catch (e: ActivityNotFoundException) {
        Logger.w(TAG, e, "Could not open app language settings")
    }
}

fun Context.openGooglePlay(packageName: PackageName) {
    try {
        startActivity(Intent(Intent.ACTION_VIEW, "market://details?id=$packageName".toUri()))
    } catch (_: ActivityNotFoundException) {
        Logger.w(TAG, "Play Store not installed, falling back to browser")
        openBrowser("https://play.google.com/store/apps/details?id=$packageName")
    }
}

fun Context.startForeignActivity(packageName: PackageName, activityName: String): Result<Unit> = runCatching {
    startActivity(
        Intent().apply {
            component = ComponentName(packageName.value, activityName)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        },
    )
}.onFailure { Logger.w(TAG, "Could not start activity $activityName in $packageName: $it") }

fun Context.sendForeignBroadcast(packageName: PackageName, receiverName: String): Result<Unit> = runCatching {
    sendBroadcast(Intent().apply { component = ComponentName(packageName.value, receiverName) })
}.onFailure { Logger.w(TAG, "Could not send broadcast to $receiverName in $packageName: $it") }

fun Context.openBrowser(url: String) {
    try {
        startActivity(Intent(Intent.ACTION_VIEW, url.toUri()))
    } catch (e: ActivityNotFoundException) {
        Logger.w(TAG, e, "No browser available to open $url")
    }
}
