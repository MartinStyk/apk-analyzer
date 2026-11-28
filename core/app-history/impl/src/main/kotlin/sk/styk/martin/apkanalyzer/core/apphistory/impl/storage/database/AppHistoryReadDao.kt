package sk.styk.martin.apkanalyzer.core.apphistory.impl.storage.database

import androidx.room.Dao
import androidx.room.Query
import kotlinx.coroutines.flow.Flow
import sk.styk.martin.apkanalyzer.core.apphistory.impl.storage.database.entity.AppHistoryBlobEntity
import sk.styk.martin.apkanalyzer.core.apphistory.impl.storage.database.entity.AppHistoryDeviceEntity
import sk.styk.martin.apkanalyzer.core.apphistory.impl.storage.database.entity.AppHistorySnapshotEntity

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

    @Query("SELECT * FROM app_history_blob WHERE packageName = :packageName")
    suspend fun blobs(packageName: String): List<AppHistoryBlobEntity>

    @Query("SELECT * FROM app_history_blob WHERE packageName = :packageName AND hash IN (:hashes)")
    suspend fun blobs(packageName: String, hashes: List<Long>): List<AppHistoryBlobEntity>

    @Query("SELECT * FROM app_history_snapshot")
    suspend fun allSnapshots(): List<AppHistorySnapshotEntity>

    @Query("SELECT * FROM app_history_blob")
    suspend fun allBlobs(): List<AppHistoryBlobEntity>

    @Query("SELECT * FROM app_history_device")
    suspend fun allDevices(): List<AppHistoryDeviceEntity>

    @Query("SELECT COUNT(DISTINCT packageName) FROM app_history_snapshot")
    fun observeRecordedAppCount(): Flow<Int>
}
