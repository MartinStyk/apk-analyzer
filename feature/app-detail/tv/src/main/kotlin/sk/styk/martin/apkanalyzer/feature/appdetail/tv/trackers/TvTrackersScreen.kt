package sk.styk.martin.apkanalyzer.feature.appdetail.tv.trackers

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Devices
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import sk.styk.martin.apkanalyzer.core.common.model.AppReference
import sk.styk.martin.apkanalyzer.core.common.model.PackageName
import sk.styk.martin.apkanalyzer.core.designsystem.foundation.icons.ApkAnalyzerIcons
import sk.styk.martin.apkanalyzer.core.designsystem.foundation.theme.AppTheme
import sk.styk.martin.apkanalyzer.core.designsystem.tv.components.CodeBox
import sk.styk.martin.apkanalyzer.core.designsystem.tv.components.InfoListItem
import sk.styk.martin.apkanalyzer.core.designsystem.tv.components.Text
import sk.styk.martin.apkanalyzer.core.designsystem.tv.focus.rememberRestorableFocus
import sk.styk.martin.apkanalyzer.core.designsystem.tv.focus.restorableFocus
import sk.styk.martin.apkanalyzer.core.designsystem.tv.theme.ApkAnalyzerTvTheme
import sk.styk.martin.apkanalyzer.core.trackers.api.DetectedTracker
import sk.styk.martin.apkanalyzer.core.trackers.api.TrackerCategory
import sk.styk.martin.apkanalyzer.core.trackers.api.explanationRes
import sk.styk.martin.apkanalyzer.feature.appdetail.api.AppDetailInput
import sk.styk.martin.apkanalyzer.feature.appdetail.domain.iconReference
import sk.styk.martin.apkanalyzer.feature.appdetail.domain.trackers.EXODUS_PRIVACY_URL
import sk.styk.martin.apkanalyzer.feature.appdetail.domain.trackers.TrackerCategoryFilter
import sk.styk.martin.apkanalyzer.feature.appdetail.domain.trackers.categoryFilters
import sk.styk.martin.apkanalyzer.feature.appdetail.domain.trackers.exodusReportUrl
import sk.styk.martin.apkanalyzer.feature.appdetail.domain.trackers.labelRes
import sk.styk.martin.apkanalyzer.feature.appdetail.tv.R
import sk.styk.martin.apkanalyzer.feature.appdetail.tv.components.DetailPane
import sk.styk.martin.apkanalyzer.feature.appdetail.tv.components.FilterChipRow
import sk.styk.martin.apkanalyzer.feature.appdetail.tv.components.ListDetailScaffold
import sk.styk.martin.apkanalyzer.feature.appdetail.tv.components.ListSectionHeader
import sk.styk.martin.apkanalyzer.feature.appdetail.tv.components.PaneField
import sk.styk.martin.apkanalyzer.feature.appdetail.tv.components.PaneSection
import sk.styk.martin.apkanalyzer.feature.appdetail.tv.components.SectionEmpty
import sk.styk.martin.apkanalyzer.feature.appdetail.tv.components.SectionError
import sk.styk.martin.apkanalyzer.feature.appdetail.tv.components.SectionLoading
import sk.styk.martin.apkanalyzer.core.trackers.api.R as TrackersR
import sk.styk.martin.apkanalyzer.feature.appdetail.domain.R as DomainR

@Composable
internal fun TvTrackersScreen(
    appDetailInput: AppDetailInput,
    appName: String,
    viewModel: TvTrackersViewModel = hiltViewModel { factory: TvTrackersViewModel.Factory ->
        factory.create(appDetailInput)
    },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    TvTrackersContent(
        state = state,
        appName = appName,
        appReference = appDetailInput.iconReference,
        onAction = viewModel::onAction,
    )
}

@Composable
private fun TvTrackersContent(
    state: TvTrackersState,
    appName: String,
    appReference: AppReference,
    onAction: (TvTrackersAction) -> Unit,
) {
    val title = stringResource(DomainR.string.trackers_title)
    when (state) {
        TvTrackersState.Loading -> SectionLoading(
            title = title,
            appName = appName,
            appReference = appReference,
            message = stringResource(DomainR.string.trackers_scanning),
        )

        TvTrackersState.Error -> SectionError(
            title = title,
            appName = appName,
            appReference = appReference,
            message = stringResource(DomainR.string.trackers_failed),
            onRetry = { onAction(TvTrackersAction.Retry) },
        )

        is TvTrackersState.Loaded -> if (state.totalCount == 0) {
            SectionEmpty(
                title = title,
                appName = appName,
                appReference = appReference,
                message = stringResource(DomainR.string.trackers_none_found),
                explanation = stringResource(DomainR.string.trackers_empty_explanation),
                footer = { ExodusPrivacyCredit() },
            )
        } else {
            LoadedContent(
                title = title,
                state = state,
                appName = appName,
                appReference = appReference,
                onAction = onAction,
            )
        }
    }
}

@Composable
private fun LoadedContent(
    title: String,
    state: TvTrackersState.Loaded,
    appName: String,
    appReference: AppReference,
    onAction: (TvTrackersAction) -> Unit,
) {
    var selectedId by rememberSaveable { mutableStateOf<Int?>(null) }
    val selected = state.trackers.firstOrNull { it.id == selectedId } ?: state.trackers.firstOrNull()
    val focus = rememberRestorableFocus(
        availableKeys = buildSet {
            if (state.hasScopeChoice) state.scopeOptions.forEach { add(scopeKey(it.scope)) }
            state.trackers.forEach { add(trackerKey(it)) }
        },
        defaultKey = state.trackers.firstOrNull()?.let(::trackerKey) ?: scopeKey(state.scope),
    )

    ListDetailScaffold(
        title = title,
        appName = appName,
        appReference = appReference,
        selected = selected,
        controls = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = stringResource(DomainR.string.trackers_explanation),
                    style = AppTheme.typography.bodyMedium,
                    color = AppTheme.colors.onSurfaceVariant,
                )
                if (state.hasScopeChoice) {
                    FilterChipRow(
                        options = state.scopeOptions,
                        isSelected = { it.scope == state.scope },
                        key = { scopeKey(it.scope) },
                        label = { stringResource(R.string.tv_label_count, it.scope.label(), it.count) },
                        onSelect = { onAction(TvTrackersAction.SelectScope(it.scope)) },
                        focus = focus,
                    )
                }
            }
        },
        footer = { ExodusPrivacyCredit(modifier = Modifier.padding(top = 4.dp)) },
        detail = { tracker, paneModifier -> TrackerPane(tracker = tracker, modifier = paneModifier) },
    ) {
        item(key = "heading") {
            ListSectionHeader(
                text = if (state.scope == TvTrackerScope.All) {
                    pluralStringResource(DomainR.plurals.trackers_heading, state.totalCount, state.totalCount)
                } else {
                    pluralStringResource(DomainR.plurals.trackers_heading_filtered, state.totalCount, state.trackers.size, state.totalCount)
                },
            )
        }
        items(state.trackers, key = ::trackerKey) { tracker ->
            InfoListItem(
                label = tracker.name,
                value = tracker.categoryFilters.map { stringResource(it.labelRes) }.joinToString(),
                onClick = {},
                leadingIcon = ApkAnalyzerIcons.Tracker,
                modifier = Modifier.restorableFocus(focus, trackerKey(tracker)).onFocusChanged {
                    if (it.isFocused) selectedId = tracker.id
                },
            )
        }
    }
}

@Composable
private fun TrackerPane(tracker: DetectedTracker, modifier: Modifier = Modifier) {
    DetailPane(title = tracker.name, icon = ApkAnalyzerIcons.Tracker, modifier = modifier) {
        PaneSection(title = stringResource(DomainR.string.trackers_detail_categories)) {
            tracker.categoryFilters.forEach { filter ->
                CategoryFact(label = stringResource(filter.labelRes), explanation = stringResource(filter.explanationRes))
            }
        }
        PaneSection(
            title = stringResource(DomainR.string.trackers_detail_code),
            explanation = stringResource(DomainR.string.trackers_detail_code_explanation),
        ) {
            CodeBox(text = tracker.matchedSignatures.joinToString(separator = "\n") { it.trimEnd('.') })
        }
        if (tracker.website.isNotBlank()) {
            PaneField(label = stringResource(R.string.tv_trackers_website), value = tracker.website.withoutScheme())
        }
        PaneField(label = stringResource(R.string.tv_trackers_exodus_page), value = tracker.exodusReportUrl.withoutScheme())
    }
}

@Composable
private fun CategoryFact(label: String, explanation: String) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(text = label, style = AppTheme.typography.titleMedium)
        Text(text = explanation, style = AppTheme.typography.bodyMedium, color = AppTheme.colors.onSurfaceVariant)
    }
}

@Composable
private fun ExodusPrivacyCredit(modifier: Modifier = Modifier) {
    Text(
        text = stringResource(R.string.tv_value_pair, stringResource(DomainR.string.trackers_credit), EXODUS_PRIVACY_URL.withoutScheme()),
        style = AppTheme.typography.bodySmall,
        color = AppTheme.colors.onSurfaceVariant,
        modifier = modifier,
    )
}

@Composable
private fun TvTrackerScope.label(): String = when (this) {
    TvTrackerScope.All -> stringResource(R.string.tv_scope_all)
    is TvTrackerScope.Only -> stringResource(filter.labelRes)
}

private val TrackerCategoryFilter.explanationRes: Int
    get() = when (this) {
        is TrackerCategoryFilter.Category -> category.explanationRes
        TrackerCategoryFilter.Uncategorized -> TrackersR.string.trackers_category_none_explanation
    }

private fun String.withoutScheme(): String = substringAfter("://").trimEnd('/')

private fun scopeKey(scope: TvTrackerScope) = when (scope) {
    TvTrackerScope.All -> "scope:all"

    is TvTrackerScope.Only -> when (val filter = scope.filter) {
        is TrackerCategoryFilter.Category -> "scope:${filter.category.name}"
        TrackerCategoryFilter.Uncategorized -> "scope:uncategorized"
    }
}

private fun trackerKey(tracker: DetectedTracker) = "tracker:${tracker.id}"

private val previewAppReference = AppReference.InstalledPackage(PackageName("com.spotify.tv.android"))

private val previewTrackers = listOf(
    DetectedTracker(
        id = 67,
        name = "AppsFlyer",
        website = "https://www.appsflyer.com/",
        categories = listOf(TrackerCategory.Advertisement, TrackerCategory.Analytics),
        matchedSignatures = listOf("com.appsflyer."),
    ),
    DetectedTracker(
        id = 70,
        name = "Facebook Login",
        website = "https://developers.facebook.com/docs/facebook-login",
        categories = emptyList(),
        matchedSignatures = listOf("com.facebook.login."),
    ),
    DetectedTracker(
        id = 312,
        name = "Google AdMob",
        website = "https://admob.google.com",
        categories = listOf(TrackerCategory.Advertisement),
        matchedSignatures = listOf("com.google.android.gms.ads.AdView", "com.google.android.gms.ads.AdActivity", "com.google.ads."),
    ),
    DetectedTracker(
        id = 27,
        name = "Google CrashLytics",
        website = "https://firebase.google.com/products/crashlytics",
        categories = listOf(TrackerCategory.CrashReporting),
        matchedSignatures = listOf("com.crashlytics."),
    ),
)

private val previewScopeOptions = listOf(
    TvTrackerScopeOption(TvTrackerScope.All, 4),
    TvTrackerScopeOption(TvTrackerScope.Only(TrackerCategoryFilter.Category(TrackerCategory.Advertisement)), 2),
    TvTrackerScopeOption(TvTrackerScope.Only(TrackerCategoryFilter.Category(TrackerCategory.Analytics)), 1),
    TvTrackerScopeOption(TvTrackerScope.Only(TrackerCategoryFilter.Category(TrackerCategory.CrashReporting)), 1),
    TvTrackerScopeOption(TvTrackerScope.Only(TrackerCategoryFilter.Uncategorized), 1),
)

@Preview(device = Devices.TV_1080p, showBackground = true, backgroundColor = 0xFF000000)
@Composable
private fun TvTrackersLoadedPreview() {
    ApkAnalyzerTvTheme {
        TvTrackersContent(
            state = TvTrackersState.Loaded(
                totalCount = previewTrackers.size,
                scope = TvTrackerScope.All,
                scopeOptions = previewScopeOptions,
                trackers = previewTrackers,
            ),
            appName = "Spotify",
            appReference = previewAppReference,
            onAction = {},
        )
    }
}

@Preview(device = Devices.TV_1080p, showBackground = true, backgroundColor = 0xFF000000)
@Composable
private fun TvTrackersFilteredPreview() {
    val advertising = TvTrackerScope.Only(TrackerCategoryFilter.Category(TrackerCategory.Advertisement))
    ApkAnalyzerTvTheme {
        TvTrackersContent(
            state = TvTrackersState.Loaded(
                totalCount = previewTrackers.size,
                scope = advertising,
                scopeOptions = previewScopeOptions,
                trackers = previewTrackers.filter { TrackerCategory.Advertisement in it.categories },
            ),
            appName = "Spotify",
            appReference = previewAppReference,
            onAction = {},
        )
    }
}

@Preview(device = Devices.TV_1080p, showBackground = true, backgroundColor = 0xFF000000)
@Composable
private fun TvTrackersNoneFoundPreview() {
    ApkAnalyzerTvTheme {
        TvTrackersContent(
            state = TvTrackersState.Loaded(totalCount = 0, scope = TvTrackerScope.All, scopeOptions = emptyList(), trackers = emptyList()),
            appName = "Kodi",
            appReference = previewAppReference,
            onAction = {},
        )
    }
}

@Preview(device = Devices.TV_1080p, showBackground = true, backgroundColor = 0xFF000000)
@Composable
private fun TvTrackersErrorPreview() {
    ApkAnalyzerTvTheme {
        TvTrackersContent(state = TvTrackersState.Error, appName = "Spotify", appReference = previewAppReference, onAction = {})
    }
}
