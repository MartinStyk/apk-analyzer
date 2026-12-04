package sk.styk.martin.apkanalyzer.feature.appdetail.phone.manifest

import android.net.Uri

internal sealed interface ManifestEvent {
    data class ShareFile(val uri: Uri) : ManifestEvent
    data object ShareFailed : ManifestEvent
    data object ShareUnavailable : ManifestEvent
}
