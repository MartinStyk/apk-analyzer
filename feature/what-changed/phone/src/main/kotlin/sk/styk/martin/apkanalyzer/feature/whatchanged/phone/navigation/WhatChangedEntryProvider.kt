package sk.styk.martin.apkanalyzer.feature.whatchanged.phone.navigation

import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import sk.styk.martin.apkanalyzer.core.designsystem.foundation.animation.slideFromEndEntryMetadata
import sk.styk.martin.apkanalyzer.core.navigation.Navigator
import sk.styk.martin.apkanalyzer.feature.appdetail.api.AppDetailNavKey
import sk.styk.martin.apkanalyzer.feature.appdetail.api.AppHistoryChangeNavKey
import sk.styk.martin.apkanalyzer.feature.appdetail.api.AppHistoryTimelineNavKey
import sk.styk.martin.apkanalyzer.feature.pro.api.PaywallReason
import sk.styk.martin.apkanalyzer.feature.pro.api.ProNavKey
import sk.styk.martin.apkanalyzer.feature.pro.api.WhatChangedPlacement
import sk.styk.martin.apkanalyzer.feature.settings.api.AppHistorySettingsNavKey
import sk.styk.martin.apkanalyzer.feature.whatchanged.api.WhatChangedNavKey
import sk.styk.martin.apkanalyzer.feature.whatchanged.phone.WhatChangedScreen
import sk.styk.martin.apkanalyzer.feature.whatchanged.phone.log.WhatChangedLogScreen

fun EntryProviderScope<NavKey>.whatChangedEntries(navigator: Navigator) {
    entry<WhatChangedNavKey> {
        WhatChangedScreen(
            onNavigateToFullHistory = { navigator.navigate(WhatChangedLogNavKey()) },
            onNavigateToSettings = { navigator.navigate(AppHistorySettingsNavKey) },
            onNavigateToChange = { packageName, snapshotId, appName -> navigator.navigate(AppHistoryChangeNavKey(packageName, snapshotId, appName)) },
            onNavigateToFullDetail = { input -> navigator.navigate(AppDetailNavKey(input)) },
            onNavigateToAppHistory = { packageName, appName -> navigator.navigate(AppHistoryTimelineNavKey(packageName, appName)) },
            onNavigateToOtherDevice = { recordedOn -> navigator.navigate(WhatChangedLogNavKey(recordedOn)) },
            onNavigateToPaywall = { placement, summary -> navigator.navigate(ProNavKey(PaywallReason.WhatChanged(placement, summary))) },
        )
    }

    entry<WhatChangedLogNavKey>(
        metadata = slideFromEndEntryMetadata(),
    ) { key ->
        WhatChangedLogScreen(
            recordedOn = key.recordedOn,
            onBack = { navigator.goBack() },
            onNavigateToChange = { packageName, snapshotId, appName ->
                navigator.navigate(AppHistoryChangeNavKey(packageName, snapshotId, appName, key.recordedOn))
            },
            onNavigateToFullDetail = { input -> navigator.navigate(AppDetailNavKey(input)) },
            onNavigateToPaywall = { summary -> navigator.navigate(ProNavKey(PaywallReason.WhatChanged(WhatChangedPlacement.LogRow, summary))) },
            onNavigateToOtherDevice = { recordedOn -> navigator.navigate(WhatChangedLogNavKey(recordedOn)) },
        )
    }
}
