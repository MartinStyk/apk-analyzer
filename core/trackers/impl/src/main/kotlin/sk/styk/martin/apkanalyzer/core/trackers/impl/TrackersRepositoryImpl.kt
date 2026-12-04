package sk.styk.martin.apkanalyzer.core.trackers.impl

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import sk.styk.martin.apkanalyzer.core.apps.api.PackageChangesObserver
import sk.styk.martin.apkanalyzer.core.apps.api.packaging.ApkFilesResolver
import sk.styk.martin.apkanalyzer.core.common.coroutines.DispatcherProvider
import sk.styk.martin.apkanalyzer.core.common.coroutines.runCatchingCancellable
import sk.styk.martin.apkanalyzer.core.common.logger.Logger
import sk.styk.martin.apkanalyzer.core.common.model.AppReference
import sk.styk.martin.apkanalyzer.core.common.model.AppReferenceCacheKey
import sk.styk.martin.apkanalyzer.core.common.model.toCacheKey
import sk.styk.martin.apkanalyzer.core.common.performance.PerformanceTracker
import sk.styk.martin.apkanalyzer.core.common.performance.TraceOutcome
import sk.styk.martin.apkanalyzer.core.common.performance.analysisMode
import sk.styk.martin.apkanalyzer.core.common.performance.analysisModeAttribute
import sk.styk.martin.apkanalyzer.core.common.performance.outcome
import sk.styk.martin.apkanalyzer.core.common.performance.startCancellableTrace
import sk.styk.martin.apkanalyzer.core.trackers.api.DetectedTracker
import sk.styk.martin.apkanalyzer.core.trackers.api.TrackersRepository
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

private const val TAG = "TrackersRepositoryImpl"
private const val CACHE_HIT_ATTRIBUTE = "cache_hit"

@Singleton
internal class TrackersRepositoryImpl @Inject constructor(
    private val apkFilesResolver: ApkFilesResolver,
    private val trackerCatalog: TrackerCatalog,
    private val apkClassNameReader: ApkClassNameReader,
    packageChangesObserver: PackageChangesObserver,
    private val dispatcherProvider: DispatcherProvider,
    private val performanceTracker: PerformanceTracker,
) : TrackersRepository {

    private val cache = ConcurrentHashMap<AppReferenceCacheKey, List<DetectedTracker>>()
    private val scanLocks = ConcurrentHashMap<AppReferenceCacheKey, Mutex>()

    init {
        packageChangesObserver.runBeforeNotifying {
            Logger.d(TAG, "Package change detected, clearing cache")
            cache.clear()
        }
    }

    override suspend fun trackers(reference: AppReference): Result<List<DetectedTracker>> {
        val cacheKey = reference.toCacheKey()
        return scanLocks.computeIfAbsent(cacheKey) { Mutex() }.withLock { cachedOrDetected(reference, cacheKey) }
    }

    private suspend fun cachedOrDetected(reference: AppReference, cacheKey: AppReferenceCacheKey): Result<List<DetectedTracker>> =
        performanceTracker.startCancellableTrace("trackers_load") {
            analysisMode = reference.analysisModeAttribute
            cache[cacheKey]?.let {
                this[CACHE_HIT_ATTRIBUTE] = true.toString()
                outcome = TraceOutcome.Success
                return@startCancellableTrace Result.success(it)
            }
            runCatchingCancellable {
                withContext(dispatcherProvider.io()) { detectTrackers(reference) }
            }.onSuccess {
                cache[cacheKey] = it
                outcome = TraceOutcome.Success
                Logger.i(TAG, "Trackers loading finished: ${it.size} trackers in $reference")
            }.onFailure {
                outcome = TraceOutcome.Error
                Logger.e(TAG, it, "Trackers loading failed: $reference")
            }
        }

    private suspend fun detectTrackers(reference: AppReference): List<DetectedTracker> {
        val apkPaths = apkFilesResolver.apkFiles(reference).getOrThrow().all
        val matcher = trackerCatalog.matcher
        val matchedSignatures = HashSet<String>()
        apkPaths.forEach { apkPath ->
            apkClassNameReader.forEachClassName(apkPath) { className -> matcher.collectMatches(className, matchedSignatures) }
        }
        return trackerCatalog.trackers
            .mapNotNull { it.toDetectedTracker(matchedSignatures) }
            .sortedBy { it.name.lowercase() }
    }
}

private fun TrackerDefinition.toDetectedTracker(matchedSignatures: Set<String>): DetectedTracker? {
    val evidence = codeSignatures.filter { it in matchedSignatures }
    if (evidence.isEmpty()) return null
    return DetectedTracker(
        id = id,
        name = name,
        website = website,
        categories = categories,
        matchedSignatures = evidence,
    )
}
