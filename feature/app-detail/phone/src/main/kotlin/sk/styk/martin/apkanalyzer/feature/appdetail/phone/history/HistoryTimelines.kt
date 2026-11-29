package sk.styk.martin.apkanalyzer.feature.appdetail.phone.history

import kotlinx.coroutines.flow.Flow
import sk.styk.martin.apkanalyzer.core.apphistory.api.timeline.AppHistoryRepository
import sk.styk.martin.apkanalyzer.core.apphistory.api.timeline.model.AppHistoryTimeline
import sk.styk.martin.apkanalyzer.core.common.model.DeviceId
import sk.styk.martin.apkanalyzer.core.common.model.PackageName
import sk.styk.martin.apkanalyzer.feature.appdetail.api.RecordedOn

internal fun AppHistoryRepository.timeline(packageName: String, recordedOn: RecordedOn): Flow<AppHistoryTimeline> = when (recordedOn) {
    RecordedOn.ThisDevice -> timeline(PackageName(packageName))
    is RecordedOn.OtherDevice -> timeline(PackageName(packageName), DeviceId(recordedOn.deviceId))
}
