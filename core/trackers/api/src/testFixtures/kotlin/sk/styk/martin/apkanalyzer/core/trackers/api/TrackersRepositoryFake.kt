package sk.styk.martin.apkanalyzer.core.trackers.api

import sk.styk.martin.apkanalyzer.core.common.model.AppReference

class TrackersRepositoryFake(vararg trackers: DetectedTracker) : TrackersRepository {
    private val trackers = trackers.toList()

    override suspend fun trackers(reference: AppReference): Result<List<DetectedTracker>> = Result.success(trackers)
}
