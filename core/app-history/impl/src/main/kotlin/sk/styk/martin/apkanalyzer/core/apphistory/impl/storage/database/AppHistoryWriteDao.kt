package sk.styk.martin.apkanalyzer.core.apphistory.impl.storage.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import sk.styk.martin.apkanalyzer.core.apphistory.impl.storage.database.entity.AppHistoryBlobEntity
import sk.styk.martin.apkanalyzer.core.apphistory.impl.storage.database.entity.AppHistoryDeviceEntity
import sk.styk.martin.apkanalyzer.core.apphistory.impl.storage.database.entity.AppHistorySnapshotEntity

@Dao
internal interface AppHistoryWriteDao {

    @Transaction
    suspend fun insertSnapshotWithBlobs(
        device: AppHistoryDeviceEntity,
        snapshot: AppHistorySnapshotEntity,
        blobs: List<AppHistoryBlobEntity>,
    ) {
        insertDevices(listOf(device))
        device.name?.let { updateDeviceName(device.deviceId, it) }
        insertBlobs(blobs)
        insertSnapshot(snapshot)
    }

    @Query("UPDATE app_history_device SET name = :name WHERE deviceId = :deviceId")
    suspend fun updateDeviceName(deviceId: String, name: String)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertBlobs(blobs: List<AppHistoryBlobEntity>)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertSnapshot(snapshot: AppHistorySnapshotEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertDevices(devices: List<AppHistoryDeviceEntity>)

    @Transaction
    suspend fun mergeRestoredData(
        snapshots: List<AppHistorySnapshotEntity>,
        blobs: List<AppHistoryBlobEntity>,
        devices: List<AppHistoryDeviceEntity>,
    ): List<Long> {
        insertDevices(devices)
        insertBlobs(blobs)
        return insertSnapshotsIgnoringConflicts(snapshots)
    }

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertSnapshotsIgnoringConflicts(snapshots: List<AppHistorySnapshotEntity>): List<Long>
}
