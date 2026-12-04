package sk.styk.martin.apkanalyzer.core.trackers.api

import sk.styk.martin.apkanalyzer.core.common.model.AppReference

interface TrackersRepository {
    suspend fun trackers(reference: AppReference): Result<List<DetectedTracker>>
}
