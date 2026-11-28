package sk.styk.martin.apkanalyzer.feature.appdetail.api

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

@Serializable
@Immutable
sealed interface RecordedOn {

    @Serializable
    data object ThisDevice : RecordedOn

    @Serializable
    data class OtherDevice(val deviceId: String, val deviceName: String) : RecordedOn
}
