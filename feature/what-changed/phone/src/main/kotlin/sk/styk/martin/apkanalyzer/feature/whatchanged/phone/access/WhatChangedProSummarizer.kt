package sk.styk.martin.apkanalyzer.feature.whatchanged.phone.access

import sk.styk.martin.apkanalyzer.core.apphistory.api.timeline.model.AppHistoryChangedApp
import sk.styk.martin.apkanalyzer.core.apphistory.api.timeline.model.AppHistoryDeviceTimeline
import sk.styk.martin.apkanalyzer.core.apphistory.api.timeline.model.AppHistoryDiff
import sk.styk.martin.apkanalyzer.core.apphistory.api.timeline.model.AppHistoryEntry
import sk.styk.martin.apkanalyzer.core.apphistory.api.timeline.model.AppHistoryVersion
import sk.styk.martin.apkanalyzer.core.apphistory.api.timeline.model.SetChange
import sk.styk.martin.apkanalyzer.core.apphistory.api.timeline.model.recordingSince
import sk.styk.martin.apkanalyzer.core.apphistory.api.timeline.model.summarySince
import sk.styk.martin.apkanalyzer.feature.pro.api.WhatChangedLockedApp
import sk.styk.martin.apkanalyzer.feature.pro.api.WhatChangedProSummary
import sk.styk.martin.apkanalyzer.feature.pro.api.WhatChangedVersionChange
import javax.inject.Inject

internal class WhatChangedProSummarizer @Inject constructor(private val accessPolicy: WhatChangedAccessPolicy) {

    fun summarize(timeline: AppHistoryDeviceTimeline): WhatChangedProSummary? {
        val available = timeline as? AppHistoryDeviceTimeline.Available ?: return null
        val since = available.recordingSince ?: return null
        val freeAccess = accessPolicy.accessTo(hasPro = false)
        val changedApps = available.summarySince(since).changedApps
        val lockedApps = changedApps.filterIndexed { index, app -> !freeAccess.canReadSectionRow(index, app) }
        val diffs = available.apps.flatMap { app ->
            app.entries.filterIsInstance<AppHistoryEntry.Change>().filter { it.kind != AppHistoryEntry.Change.Kind.NewDevice }.map { it.diff }
        }
        return WhatChangedProSummary(
            recordingSinceEpochMilli = since.toEpochMilli(),
            changeCount = diffs.size,
            freeAppCount = changedApps.size - lockedApps.size,
            lockedAppCount = lockedApps.size,
            addedPermissionCount = diffs.sumOf { it.requestedPermissions.addedCount },
            componentChangeCount = diffs.sumOf { it.componentChangeCount },
            sizeChangeCount = diffs.count { it.apkSize != null },
            latestLockedApp = lockedApps.firstOrNull()?.toLockedApp(),
        )
    }
}

private fun AppHistoryChangedApp.toLockedApp() = WhatChangedLockedApp(
    packageName = packageName.value,
    appName = applicationName,
    versionChange = netChange?.version?.let { WhatChangedVersionChange(it.before.label, it.after.label) },
    addedPermissionCount = netChange?.requestedPermissions?.addedCount ?: 0,
    componentChangeCount = netChange?.componentChangeCount ?: 0,
    isSizeChanged = netChange?.apkSize != null,
)

private val AppHistoryVersion.label: String
    get() = versionName ?: versionCode.toString()

private val AppHistoryDiff.componentChangeCount: Int
    get() = activities.changeCount + services.changeCount + receivers.changeCount + providers.changeCount

private val SetChange<*>.addedCount: Int
    get() = (this as? SetChange.Changed<*>)?.added?.size ?: 0

private val SetChange<*>.changeCount: Int
    get() = (this as? SetChange.Changed<*>)?.let { it.added.size + it.removed.size + it.modified.size } ?: 0
