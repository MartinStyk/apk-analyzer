package sk.styk.martin.apkanalyzer.core.common.clipboard

class ClipboardManagerFake : ClipboardManager {

    override fun copy(label: String, value: String): CopyResult = CopyResult.FeedbackShown
}
