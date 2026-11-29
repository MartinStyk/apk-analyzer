package sk.styk.martin.apkanalyzer.feature.whatchanged.phone.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable
import sk.styk.martin.apkanalyzer.feature.appdetail.api.RecordedOn

@Serializable
internal data class WhatChangedLogNavKey(val recordedOn: RecordedOn = RecordedOn.ThisDevice) : NavKey
