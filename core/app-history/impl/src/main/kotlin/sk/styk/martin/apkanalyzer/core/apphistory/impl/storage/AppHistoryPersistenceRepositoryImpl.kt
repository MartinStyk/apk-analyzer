package sk.styk.martin.apkanalyzer.core.apphistory.impl.storage

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.withContext
import sk.styk.martin.apkanalyzer.core.apphistory.api.timeline.model.AppHistoryDevice
import sk.styk.martin.apkanalyzer.core.apphistory.impl.storage.database.AppHistoryGateDao
import sk.styk.martin.apkanalyzer.core.apphistory.impl.storage.database.AppHistoryGateState
import sk.styk.martin.apkanalyzer.core.apphistory.impl.storage.database.AppHistoryReadDao
import sk.styk.martin.apkanalyzer.core.apphistory.impl.storage.database.AppHistoryRecordedDevice
import sk.styk.martin.apkanalyzer.core.apphistory.impl.storage.database.AppHistoryWriteDao
import sk.styk.martin.apkanalyzer.core.apphistory.impl.storage.database.blobsOf
import sk.styk.martin.apkanalyzer.core.apphistory.impl.storage.database.entity.AppHistoryDeviceEntity
import sk.styk.martin.apkanalyzer.core.apphistory.impl.storage.database.entity.AppHistorySnapshotEntity
import sk.styk.martin.apkanalyzer.core.apphistory.impl.storage.util.AppHistoryRecordDecoder
import sk.styk.martin.apkanalyzer.core.apphistory.impl.storage.util.AppHistoryRecordEncoder
import sk.styk.martin.apkanalyzer.core.common.coroutines.DispatcherProvider
import sk.styk.martin.apkanalyzer.core.common.coroutines.runCatchingCancellable
import sk.styk.martin.apkanalyzer.core.common.model.DeviceId
import sk.styk.martin.apkanalyzer.core.common.model.PackageName
import java.time.Instant
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
internal class AppHistoryPersistenceRepositoryImpl @Inject constructor(
    private val appHistoryGateDao: AppHistoryGateDao,
    private val appHistoryWriteDao: AppHistoryWriteDao,
    private val appHistoryReadDao: AppHistoryReadDao,
    private val encoder: AppHistoryRecordEncoder,
    private val decoder: AppHistoryRecordDecoder,
    private val dispatcherProvider: DispatcherProvider,
) : AppHistoryPersistenceRepository {

    override suspend fun latestCaptureKey(packageName: PackageName, deviceId: DeviceId): Result<AppHistoryCaptureKey?> = runCatchingCancellable {
        appHistoryGateDao.latestGateState(packageName.value, deviceId.value)?.toCaptureKey()
    }

    override suspend fun latestCaptureKeys(deviceId: DeviceId): Result<Map<PackageName, AppHistoryCaptureKey>> = runCatchingCancellable {
        appHistoryGateDao.latestGateStatesForAllPackages(deviceId.value).associate { PackageName(it.packageName) to it.toCaptureKey() }
    }

    override suspend fun save(record: AppHistoryRecord, device: AppHistoryDeviceInfo): Result<Unit> = runCatchingCancellable {
        val encoded = encoder.encode(record)
        appHistoryWriteDao.insertSnapshotWithBlobs(device.toEntity(record), encoded.snapshot, encoded.blobs)
    }

    override fun observe(packageName: PackageName, deviceId: DeviceId): Flow<Result<List<StoredAppHistoryRecord>>> =
        appHistoryReadDao.observeSnapshots(packageName.value, deviceId.value)
            .distinctUntilChanged()
            .mapLatest { rows -> runCatchingCancellable { decoder.decode(rows, appHistoryReadDao.blobsOf(rows)) } }
            .catch { emit(Result.failure(it)) }
            .flowOn(dispatcherProvider.default())

    override fun observeHeaders(deviceId: DeviceId): Flow<Result<List<AppHistorySnapshotHeader>>> = appHistoryReadDao.observeAllSnapshots(deviceId.value)
        .map { rows -> Result.success(rows.map { it.toHeader() }) }
        .distinctUntilChanged()
        .catch { emit(Result.failure(it)) }
        .flowOn(dispatcherProvider.default())

    override fun observeOtherDevices(deviceId: DeviceId): Flow<Result<List<AppHistoryDevice>>> =
        appHistoryReadDao.observeOtherDevices(deviceId.value).toDevices()

    override fun observeOtherDevices(packageName: PackageName, deviceId: DeviceId): Flow<Result<List<AppHistoryDevice>>> =
        appHistoryReadDao.observeOtherDevicesOfPackage(packageName.value, deviceId.value).toDevices()

    override suspend fun records(packageName: PackageName, deviceId: DeviceId): Result<List<StoredAppHistoryRecord>> =
        withContext(dispatcherProvider.default()) {
            runCatchingCancellable {
                val rows = appHistoryReadDao.snapshots(packageName.value, deviceId.value)
                decoder.decode(rows, appHistoryReadDao.blobsOf(rows))
            }
        }

    override suspend fun read(id: Long): Result<StoredAppHistoryRecord?> = withContext(dispatcherProvider.default()) {
        runCatchingCancellable {
            appHistoryReadDao.snapshot(id)?.let { row -> decoder.decodeOne(row, appHistoryReadDao.blobsOf(listOf(row))) }
        }
    }

    private fun Flow<List<AppHistoryRecordedDevice>>.toDevices(): Flow<Result<List<AppHistoryDevice>>> =
        map { rows -> Result.success(rows.map { it.toDevice() }) }
            .distinctUntilChanged()
            .catch { emit(Result.failure(it)) }
            .flowOn(dispatcherProvider.default())
}

private fun AppHistoryRecordedDevice.toDevice() = AppHistoryDevice(
    id = DeviceId(deviceId),
    name = name ?: modelName,
    firstRecordedAt = Instant.ofEpochMilli(firstCapturedAt),
    lastRecordedAt = Instant.ofEpochMilli(lastCapturedAt),
)

private val AppHistoryRecordedDevice.modelName: String
    get() = if (model.startsWith(manufacturer, ignoreCase = true)) model else "${manufacturer.replaceFirstChar { it.titlecase(Locale.ROOT) }} $model"

private fun AppHistorySnapshotEntity.toHeader() = AppHistorySnapshotHeader(
    id = id,
    packageName = PackageName(packageName),
    applicationName = applicationName,
    versionCode = versionCode,
    versionName = versionName,
    capturedAt = Instant.ofEpochMilli(capturedAt),
    captureKey = AppHistoryCaptureKey(
        deviceId = DeviceId(deviceId),
        firstInstallTime = Instant.ofEpochMilli(firstInstallTime),
        lastUpdateTime = Instant.ofEpochMilli(lastUpdateTime),
        versionCode = versionCode,
    ),
)

private fun AppHistoryGateState.toCaptureKey() = AppHistoryCaptureKey(
    deviceId = DeviceId(deviceId),
    firstInstallTime = Instant.ofEpochMilli(firstInstallTime),
    lastUpdateTime = Instant.ofEpochMilli(lastUpdateTime),
    versionCode = versionCode,
)

private fun AppHistoryDeviceInfo.toEntity(record: AppHistoryRecord) = AppHistoryDeviceEntity(
    deviceId = record.captureKey.deviceId.value,
    firstSeenAt = record.capturedAt.toEpochMilli(),
    manufacturer = manufacturer,
    model = model,
    name = name,
)
