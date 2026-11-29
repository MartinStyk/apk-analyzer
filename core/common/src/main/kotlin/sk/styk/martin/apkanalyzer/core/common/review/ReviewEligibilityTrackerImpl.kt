package sk.styk.martin.apkanalyzer.core.common.review

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import sk.styk.martin.apkanalyzer.core.common.coroutines.DispatcherProvider
import sk.styk.martin.apkanalyzer.core.common.prompt.SessionAccomplishments
import sk.styk.martin.apkanalyzer.core.common.settings.Key
import sk.styk.martin.apkanalyzer.core.common.settings.PersistenceRepository
import java.time.Duration
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton

private val MIN_QUALIFYING_DWELL = Duration.ofSeconds(5)

@Singleton
internal class ReviewEligibilityTrackerImpl @Inject constructor(
    private val persistenceRepository: PersistenceRepository,
    private val applicationScope: CoroutineScope,
    private val dispatcherProvider: DispatcherProvider,
    private val sessionAccomplishments: SessionAccomplishments,
) : ReviewEligibilityTracker {

    override fun recordAppDetailSessionCompleted(
        startTime: Instant,
        endTime: Instant,
        engaged: Boolean,
    ) {
        val dwelled = Duration.between(startTime, endTime) >= MIN_QUALIFYING_DWELL
        val qualified = engaged || dwelled
        if (!qualified) return
        sessionAccomplishments.record()
        applicationScope.launch(dispatcherProvider.io()) {
            val current = persistenceRepository[Key.AppDetailQualifiedSessionCount]
            persistenceRepository.save(Key.AppDetailQualifiedSessionCount, current + 1)
        }
    }
}
