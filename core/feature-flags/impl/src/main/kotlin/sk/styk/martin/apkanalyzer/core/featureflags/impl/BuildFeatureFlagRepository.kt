package sk.styk.martin.apkanalyzer.core.featureflags.impl

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import sk.styk.martin.apkanalyzer.core.featureflags.api.ApplicationVariant
import sk.styk.martin.apkanalyzer.core.featureflags.api.FeatureFlag
import sk.styk.martin.apkanalyzer.core.featureflags.api.FeatureFlagRepository
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
internal class BuildFeatureFlagRepository @Inject constructor(private val applicationVariant: ApplicationVariant) : FeatureFlagRepository {
    override fun observe(flag: FeatureFlag): Flow<Boolean> = flowOf(defaultValue(flag))

    private fun defaultValue(flag: FeatureFlag): Boolean = when (flag) {
        FeatureFlag.InventoryExport -> BuildConfig.DEBUG
        FeatureFlag.WhatChangedTab -> BuildConfig.DEBUG && applicationVariant == ApplicationVariant.Phone
        FeatureFlag.AppDetailHistory -> BuildConfig.DEBUG && applicationVariant == ApplicationVariant.Phone
        FeatureFlag.AppHistoryRecording -> applicationVariant == ApplicationVariant.Phone
        FeatureFlag.Pro -> BuildConfig.DEBUG && applicationVariant == ApplicationVariant.Phone
    }
}
