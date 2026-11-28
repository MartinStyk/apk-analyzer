package sk.styk.martin.apkanalyzer.core.common.review

import java.time.Instant

interface ReviewEligibilityTracker {
    fun recordAppDetailSessionCompleted(
        startTime: Instant,
        endTime: Instant,
        engaged: Boolean,
    )

    fun recordPromptShown()
}
