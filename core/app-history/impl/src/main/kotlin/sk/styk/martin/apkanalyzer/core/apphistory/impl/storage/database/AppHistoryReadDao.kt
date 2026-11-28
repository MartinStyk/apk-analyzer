package sk.styk.martin.apkanalyzer.core.apphistory.impl.storage.database

import androidx.room.Dao
import androidx.room.Query
import kotlinx.coroutines.flow.Flow
import sk.styk.martin.apkanalyzer.core.apphistory.impl.storage.database.entity.AppHistoryBlobEntity
import sk.styk.martin.apkanalyzer.core.apphistory.impl.storage.database.entity.AppHistoryDeviceEntity
import sk.styk.martin.apkanalyzer.core.apphistory.impl.storage.database.entity.AppHistorySnapshotEntity

private const val BLOB_HASHES_PER_QUERY = 500

@Dao
internal interface AppHistoryReadDao {

    @Query("SELECT * FROM app_history_snapshot WHERE packageName = :packageName AND deviceId = :deviceId ORDER BY capturedAt ASC, id ASC")
    fun observeSnapshots(packageName: String, deviceId: String): Flow<List<AppHistorySnapshotEntity>>

    @Query("SELECT * FROM app_history_snapshot WHERE packageName = :packageName AND deviceId = :deviceId ORDER BY capturedAt ASC, id ASC")
    suspend fun snapshots(packageName: String, deviceId: String): List<AppHistorySnapshotEntity>

    @Query("SELECT * FROM app_history_snapshot WHERE deviceId = :deviceId ORDER BY packageName ASC, capturedAt ASC, id ASC")
    fun observeAllSnapshots(deviceId: String): Flow<List<AppHistorySnapshotEntity>>

    @Query("SELECT * FROM app_history_snapshot WHERE id = :id")
    suspend fun snapshot(id: Long): AppHistorySnapshotEntity?

    @Query("SELECT * FROM app_history_blob WHERE hash IN (:hashes)")
    suspend fun blobs(hashes: List<Long>): List<AppHistoryBlobEntity>

    @Query("SELECT * FROM app_history_snapshot")
    suspend fun allSnapshots(): List<AppHistorySnapshotEntity>

    @Query("SELECT * FROM app_history_blob")
    suspend fun allBlobs(): List<AppHistoryBlobEntity>

    @Query("SELECT * FROM app_history_device")
    suspend fun allDevices(): List<AppHistoryDeviceEntity>

    @Query("SELECT COUNT(DISTINCT packageName) FROM app_history_snapshot")
    fun observeRecordedAppCount(): Flow<Int>

    @Query(
        """
        SELECT d.deviceId, d.manufacturer, d.model, d.name,
            MIN(s.capturedAt) AS firstCapturedAt, MAX(s.capturedAt) AS lastCapturedAt
        FROM app_history_device d CROSS JOIN app_history_snapshot s ON s.deviceId = d.deviceId
        WHERE d.deviceId != :deviceId
        GROUP BY d.deviceId
        ORDER BY lastCapturedAt DESC
        """,
    )
    fun observeOtherDevices(deviceId: String): Flow<List<AppHistoryRecordedDevice>>

    @Query(
        """
        SELECT d.deviceId, d.manufacturer, d.model, d.name,
            MIN(s.capturedAt) AS firstCapturedAt, MAX(s.capturedAt) AS lastCapturedAt
        FROM app_history_device d CROSS JOIN app_history_snapshot s ON s.deviceId = d.deviceId
        WHERE d.deviceId != :deviceId AND s.packageName = :packageName
        GROUP BY d.deviceId
        ORDER BY lastCapturedAt DESC
        """,
    )
    fun observeOtherDevicesOfPackage(packageName: String, deviceId: String): Flow<List<AppHistoryRecordedDevice>>
}

internal suspend fun AppHistoryReadDao.blobsOf(snapshots: List<AppHistorySnapshotEntity>): List<AppHistoryBlobEntity> = snapshots.flatMap { it.blobHashes }
    .distinct()
    .chunked(BLOB_HASHES_PER_QUERY)
    .flatMap { hashes -> blobs(hashes) }

private val AppHistorySnapshotEntity.blobHashes: List<Long>
    get() = listOfNotNull(
        permissionsHash,
        activitiesHash,
        servicesHash,
        receiversHash,
        providersHash,
        featuresHash,
        signingHash,
        nativeLibrariesHash,
        signingSchemeHash,
        installedSplitsHash,
    )

internal data class AppHistoryRecordedDevice(
    val deviceId: String,
    val manufacturer: String,
    val model: String,
    val name: String?,
    val firstCapturedAt: Long,
    val lastCapturedAt: Long,
)
