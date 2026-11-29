package sk.styk.martin.apkanalyzer.core.apphistory.impl.storage.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "app_history_blob")
internal class AppHistoryBlobEntity(@PrimaryKey val hash: Long, val content: ByteArray)
