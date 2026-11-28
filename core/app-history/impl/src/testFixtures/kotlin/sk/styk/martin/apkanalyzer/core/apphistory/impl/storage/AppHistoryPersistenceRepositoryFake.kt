package sk.styk.martin.apkanalyzer.core.apphistory.impl.storage

import kotlinx.coroutines.Deferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.update
import sk.styk.martin.apkanalyzer.core.apphistory.api.timeline.model.AppHistoryDevice
import sk.styk.martin.apkanalyzer.core.common.model.DeviceId
import sk.styk.martin.apkanalyzer.core.common.model.PackageName

internal class AppHistoryPersistenceRepositoryFake(vararg records: StoredAppHistoryRecord) : AppHistoryPersistenceRepository {
    private val records = MutableStateFlow(records.toList())

    var readFailure: Throwable? = null
    var headersFailure: Throwable? = null
    var saveFailure: Throwable? = null
    var saveBarrier: Deferred<Unit>? = null
    val recordReads = mutableListOf<PackageName>()
    var headerObservers: Int = 0
        private set
    var headerObservationCount: Int = 0
        private set

    operator fun plusAssign(record: StoredAppHistoryRecord) {
        records.update { existing -> existing.filterNot { it.id == record.id } + record }
    }

    override suspend fun latestCaptureKey(packageName: PackageName, deviceId: DeviceId): Result<AppHistoryCaptureKey?> =
        Result.success(records.value.lastOrNull { it.record.packageName == packageName && it.isOn(deviceId) }?.record?.captureKey)

    override suspend fun latestCaptureKeys(deviceId: DeviceId): Result<Map<PackageName, AppHistoryCaptureKey>> =
        Result.success(records.value.filter { it.isOn(deviceId) }.associate { it.record.packageName to it.record.captureKey })

    override suspend fun save(record: AppHistoryRecord, device: AppHistoryDeviceInfo): Result<Unit> {
        saveBarrier?.await()
        saveFailure?.let { return Result.failure(it) }
        this += StoredAppHistoryRecord(id = records.value.size + 1L, record = record)
        return Result.success(Unit)
    }

    override fun observe(packageName: PackageName, deviceId: DeviceId): Flow<Result<List<StoredAppHistoryRecord>>> =
        records.map { all -> Result.success(all.filter { it.record.packageName == packageName && it.isOn(deviceId) }) }.distinctUntilChanged()

    override fun observeHeaders(deviceId: DeviceId): Flow<Result<List<AppHistorySnapshotHeader>>> = records.map { all ->
        headersFailure?.let { Result.failure(it) } ?: Result.success(
            all.filter { it.isOn(deviceId) }
                .sortedWith(compareBy({ it.record.packageName.value }, { it.record.capturedAt }, { it.id }))
                .map { it.toHeader() },
        )
    }.onStart {
        headerObservers++
        headerObservationCount++
    }.onCompletion {
        headerObservers--
    }

    override fun observeOtherDevices(deviceId: DeviceId): Flow<Result<List<AppHistoryDevice>>> =
        records.map { all -> Result.success(all.otherDevicesThan(deviceId)) }.distinctUntilChanged()

    override fun observeOtherDevices(packageName: PackageName, deviceId: DeviceId): Flow<Result<List<AppHistoryDevice>>> =
        records.map { all -> Result.success(all.filter { it.record.packageName == packageName }.otherDevicesThan(deviceId)) }.distinctUntilChanged()

    override suspend fun records(packageName: PackageName, deviceId: DeviceId): Result<List<StoredAppHistoryRecord>> {
        recordReads += packageName
        return readFailure?.let { Result.failure(it) }
            ?: Result.success(
                records.value.filter { it.record.packageName == packageName && it.isOn(deviceId) }.sortedWith(compareBy({ it.record.capturedAt }, { it.id })),
            )
    }

    override suspend fun read(id: Long): Result<StoredAppHistoryRecord?> =
        readFailure?.let { Result.failure(it) } ?: Result.success(records.value.firstOrNull { it.id == id })
}

private fun StoredAppHistoryRecord.isOn(deviceId: DeviceId): Boolean = record.captureKey.deviceId == deviceId

private fun List<StoredAppHistoryRecord>.otherDevicesThan(deviceId: DeviceId): List<AppHistoryDevice> = filterNot { it.isOn(deviceId) }
    .groupBy { it.record.captureKey.deviceId }
    .map { (otherDeviceId, deviceRecords) ->
        AppHistoryDevice(
            id = otherDeviceId,
            name = otherDeviceId.value,
            firstRecordedAt = deviceRecords.minOf { it.record.capturedAt },
            lastRecordedAt = deviceRecords.maxOf { it.record.capturedAt },
        )
    }
    .sortedByDescending { it.lastRecordedAt }

private fun StoredAppHistoryRecord.toHeader() = AppHistorySnapshotHeader(
    id = id,
    packageName = record.packageName,
    applicationName = record.detail.info.applicationName,
    versionCode = record.detail.info.versionCode,
    versionName = record.detail.info.versionName,
    capturedAt = record.capturedAt,
    captureKey = record.captureKey,
)
