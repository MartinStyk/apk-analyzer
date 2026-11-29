package sk.styk.martin.apkanalyzer.core.apphistory.api.timeline.model

import sk.styk.martin.apkanalyzer.core.common.model.DeviceId
import java.time.Instant

data class AppHistoryDevice(
    val id: DeviceId,
    val name: String,
    val firstRecordedAt: Instant,
    val lastRecordedAt: Instant,
)
