package sk.styk.martin.apkanalyzer.core.trackers.api

import sk.styk.martin.apkanalyzer.core.common.model.AppReference

class TrackersRepositoryFake(vararg trackers: DetectedTracker, var failure: Throwable? = null) : TrackersRepository {
    private val trackers = trackers.toList()

    override suspend fun trackers(reference: AppReference): Result<List<DetectedTracker>> = failure?.let { Result.failure(it) } ?: Result.success(trackers)
}
