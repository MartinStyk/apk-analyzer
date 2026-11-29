package sk.styk.martin.apkanalyzer.feature.whatchanged.phone.log

import sk.styk.martin.apkanalyzer.feature.appdetail.api.AppDetailInput
import sk.styk.martin.apkanalyzer.feature.appdetail.api.RecordedOn
import sk.styk.martin.apkanalyzer.feature.pro.api.WhatChangedProSummary

internal sealed interface WhatChangedLogEvent {
    data object NavigateBack : WhatChangedLogEvent

    data class NavigateToChange(
        val packageName: String,
        val snapshotId: Long,
        val appName: String,
    ) : WhatChangedLogEvent

    data class NavigateToFullDetail(val input: AppDetailInput.Historical) : WhatChangedLogEvent

    data class NavigateToPaywall(val summary: WhatChangedProSummary?) : WhatChangedLogEvent

    data class NavigateToOtherDevice(val recordedOn: RecordedOn.OtherDevice) : WhatChangedLogEvent

    data object ShowCopiedFeedback : WhatChangedLogEvent
}
