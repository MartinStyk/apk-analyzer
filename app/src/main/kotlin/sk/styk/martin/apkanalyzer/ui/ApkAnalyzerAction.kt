package sk.styk.martin.apkanalyzer.ui

import android.app.Activity

internal sealed interface ApkAnalyzerAction {
    data class MainTabVisibilityChange(val isVisible: Boolean) : ApkAnalyzerAction

    data class LaunchPlayReview(val activity: Activity) : ApkAnalyzerAction
}
