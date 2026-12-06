package sk.styk.martin.apkanalyzer.feature.appdetail.domain

import android.content.res.Resources
import androidx.annotation.StringRes
import sk.styk.martin.apkanalyzer.core.apps.api.signing.SourceStamp

enum class SourceStampStatus(@field:StringRes val labelRes: Int) {
    Verified(R.string.certificates_source_stamp_verified),
    Unverified(R.string.certificates_source_stamp_unverified),
    Invalid(R.string.certificates_source_stamp_invalid),
}

val SourceStamp.status: SourceStampStatus?
    get() = when (this) {
        SourceStamp.Absent -> null
        SourceStamp.GooglePlay -> SourceStampStatus.Verified
        is SourceStamp.Unrecognized -> SourceStampStatus.Unverified
        SourceStamp.Mismatch -> SourceStampStatus.Invalid
    }

fun SourceStamp.value(resources: Resources): String? = when (this) {
    SourceStamp.Absent -> null

    SourceStamp.GooglePlay -> resources.getString(R.string.certificates_source_stamp_google_play)

    is SourceStamp.Unrecognized -> listOf(signer.organization, signer.name).firstOrNull { !it.isNullOrBlank() }
        ?: resources.getString(R.string.certificates_unknown_signer)

    SourceStamp.Mismatch -> resources.getString(R.string.certificates_source_stamp_mismatch)
}

@get:StringRes
val SourceStamp.explanationRes: Int?
    get() = when (this) {
        SourceStamp.Absent -> null
        SourceStamp.GooglePlay -> R.string.certificates_source_stamp_google_play_explanation
        is SourceStamp.Unrecognized -> R.string.certificates_source_stamp_unrecognized_explanation
        SourceStamp.Mismatch -> R.string.certificates_source_stamp_mismatch_explanation
    }
