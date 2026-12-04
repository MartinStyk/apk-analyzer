package sk.styk.martin.apkanalyzer.core.common.model

import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager

fun PackageManager.resolveApplicationInfo(reference: AppReference): ApplicationInfo = when (reference) {
    is AppReference.InstalledPackage -> getApplicationInfo(reference.packageName.value, 0)

    is AppReference.ApkFile -> getPackageArchiveInfo(reference.path, 0)
        ?.applicationInfo
        ?.apply {
            sourceDir = reference.path
            publicSourceDir = reference.path
        }
        ?: error("Cannot parse APK file: ${reference.path}")
}
