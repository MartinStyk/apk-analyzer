package sk.styk.martin.apkanalyzer.feature.appdetail.phone.trackers

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import sk.styk.martin.apkanalyzer.core.common.util.openBrowser
import sk.styk.martin.apkanalyzer.core.designsystem.foundation.icons.ApkAnalyzerIcons
import sk.styk.martin.apkanalyzer.core.designsystem.foundation.theme.AppTheme
import sk.styk.martin.apkanalyzer.core.designsystem.phone.components.InfoCard
import sk.styk.martin.apkanalyzer.core.designsystem.phone.components.MultiSelectorChip
import sk.styk.martin.apkanalyzer.core.designsystem.phone.components.Text
import sk.styk.martin.apkanalyzer.core.designsystem.phone.theme.ApkAnalyzerTheme
import sk.styk.martin.apkanalyzer.core.trackers.api.DetectedTracker
import sk.styk.martin.apkanalyzer.core.trackers.api.TrackerCategory
import sk.styk.martin.apkanalyzer.feature.appdetail.api.AppDetailInput
import sk.styk.martin.apkanalyzer.feature.appdetail.domain.SectionErrorReason
import sk.styk.martin.apkanalyzer.feature.appdetail.domain.historical
import sk.styk.martin.apkanalyzer.feature.appdetail.domain.trackers.EXODUS_PRIVACY_URL
import sk.styk.martin.apkanalyzer.feature.appdetail.domain.trackers.TrackerCategoryFilter
import sk.styk.martin.apkanalyzer.feature.appdetail.domain.trackers.labelRes
import sk.styk.martin.apkanalyzer.feature.appdetail.phone.R
import sk.styk.martin.apkanalyzer.feature.appdetail.phone.components.AppDetailSectionScaffold
import sk.styk.martin.apkanalyzer.feature.appdetail.phone.components.PreviewHistoricalInput
import sk.styk.martin.apkanalyzer.feature.appdetail.phone.components.SectionError
import sk.styk.martin.apkanalyzer.feature.appdetail.phone.components.SectionLoading
import sk.styk.martin.apkanalyzer.feature.appdetail.domain.R as DomainR

@Composable
internal fun TrackersScreen(
    appDetailInput: AppDetailInput,
    appName: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: TrackersViewModel = hiltViewModel { factory: TrackersViewModel.Factory ->
        factory.create(appDetailInput)
    },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                TrackersEvent.NavigateBack -> onBack()
                TrackersEvent.ShowCopiedFeedback -> Toast.makeText(context, R.string.general_info_copied, Toast.LENGTH_SHORT).show()
                is TrackersEvent.OpenLink -> context.openBrowser(event.url)
            }
        }
    }

    TrackersContent(
        state = state,
        appName = appName,
        onAction = viewModel::onAction,
        modifier = modifier,
        asSeenOn = appDetailInput.historical,
    )
}

@Composable
private fun TrackersContent(
    state: TrackersState,
    appName: String,
    onAction: (TrackersAction) -> Unit,
    modifier: Modifier = Modifier,
    asSeenOn: AppDetailInput.Historical? = null,
) {
    AppDetailSectionScaffold(
        title = stringResource(DomainR.string.trackers_title),
        appName = appName,
        onBack = { onAction(TrackersAction.Back) },
        asSeenOn = asSeenOn,
        modifier = modifier,
    ) {
        when (state) {
            TrackersState.Loading -> SectionLoading(message = stringResource(DomainR.string.trackers_scanning))

            is TrackersState.Error -> SectionError(
                reason = state.reason,
                loadFailedMessage = stringResource(DomainR.string.trackers_failed),
                onRetry = { onAction(TrackersAction.Retry) },
            )

            TrackersState.NotRecorded -> SectionError(message = stringResource(R.string.app_history_not_recorded))

            is TrackersState.Loaded -> TrackersLoadedContent(state = state, onAction = onAction)
        }
    }
}

@Composable
private fun TrackersLoadedContent(
    state: TrackersState.Loaded,
    onAction: (TrackersAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    var detailId by rememberSaveable { mutableStateOf<Int?>(null) }
    val detailTracker = remember(detailId, state.trackers) {
        state.trackers.firstOrNull { it.id == detailId }
    }
    val onCopy = { label: String, value: String -> onAction(TrackersAction.CopyValue(label, value)) }

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        item(key = "explanation") {
            InfoCard(
                icon = ApkAnalyzerIcons.Info,
                title = null,
                body = stringResource(DomainR.string.trackers_explanation),
                modifier = Modifier.padding(bottom = 6.dp),
            )
        }
        if (state.hasCategoryChoice) {
            item(key = "category_filter") {
                CategoryFilterChip(state = state, onAction = onAction)
            }
        }
        if (state.totalCount > 0) {
            item(key = "heading") {
                Text(
                    text = if (state.isFiltered) {
                        pluralStringResource(DomainR.plurals.trackers_heading_filtered, state.totalCount, state.trackers.size, state.totalCount)
                    } else {
                        pluralStringResource(DomainR.plurals.trackers_heading, state.totalCount, state.totalCount)
                    },
                    style = AppTheme.typography.titleSmall,
                    color = AppTheme.colors.onBackground,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
                )
            }
        } else {
            item(key = "empty") {
                NoTrackersFound()
            }
        }
        items(items = state.trackers, key = { it.id }) { tracker ->
            TrackerRow(
                tracker = tracker,
                onClick = { detailId = tracker.id },
                onCopy = onCopy,
            )
        }
        item(key = "credit") {
            ExodusPrivacyCredit(
                onClick = { onAction(TrackersAction.OpenLink(EXODUS_PRIVACY_URL)) },
                modifier = Modifier.padding(top = 12.dp),
            )
        }
    }

    detailTracker?.let { tracker ->
        TrackerDetailBottomSheet(
            tracker = tracker,
            onOpenLink = { onAction(TrackersAction.OpenLink(it)) },
            onCopy = onCopy,
            onDismiss = { detailId = null },
        )
    }
}

@Composable
private fun CategoryFilterChip(
    state: TrackersState.Loaded,
    onAction: (TrackersAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val categoryLabel = stringResource(R.string.trackers_filter_category)
    MultiSelectorChip(
        sheetTitle = categoryLabel,
        defaultLabel = categoryLabel,
        options = state.categoryOptions,
        selected = state.selectedCategories,
        optionLabel = { stringResource(it.labelRes) },
        selectionLabel = { selectedOptions ->
            val firstLabel = stringResource(selectedOptions.first().labelRes)
            if (selectedOptions.size == 1) {
                firstLabel
            } else {
                stringResource(R.string.permissions_filter_multiple_selection, firstLabel, selectedOptions.size - 1)
            }
        },
        onToggleOption = { onAction(TrackersAction.ToggleCategory(it)) },
        modifier = modifier,
    )
}

@Composable
private fun NoTrackersFound(modifier: Modifier = Modifier) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 32.dp),
    ) {
        Text(
            text = stringResource(DomainR.string.trackers_none_found),
            style = AppTheme.typography.bodyLarge,
            color = AppTheme.colors.onBackground,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = stringResource(DomainR.string.trackers_empty_explanation),
            style = AppTheme.typography.bodyMedium,
            color = AppTheme.colors.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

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
        matchedSignatures = listOf("com.google.android.gms.ads.AdView"),
    ),
    DetectedTracker(
        id = 27,
        name = "Google CrashLytics",
        website = "https://firebase.google.com/products/crashlytics",
        categories = listOf(TrackerCategory.CrashReporting),
        matchedSignatures = listOf("com.crashlytics."),
    ),
    DetectedTracker(
        id = 49,
        name = "Google Firebase Analytics",
        website = "https://firebase.google.com/",
        categories = listOf(TrackerCategory.Analytics),
        matchedSignatures = listOf("com.google.firebase.analytics.FirebaseAnalytics"),
    ),
)

private val previewCategoryOptions = listOf(
    TrackerCategoryFilter.Category(TrackerCategory.Advertisement),
    TrackerCategoryFilter.Category(TrackerCategory.Analytics),
    TrackerCategoryFilter.Category(TrackerCategory.CrashReporting),
    TrackerCategoryFilter.Uncategorized,
)

@Preview(heightDp = 900)
@Composable
private fun TrackersLoadedPreview() {
    ApkAnalyzerTheme {
        TrackersContent(
            state = TrackersState.Loaded(
                totalCount = previewTrackers.size,
                trackers = previewTrackers,
                categoryOptions = previewCategoryOptions,
                selectedCategories = emptySet(),
            ),
            appName = "Spotify",
            onAction = {},
        )
    }
}

@Preview
@Composable
private fun TrackersFilteredPreview() {
    ApkAnalyzerTheme {
        TrackersContent(
            state = TrackersState.Loaded(
                totalCount = previewTrackers.size,
                trackers = previewTrackers.filter { TrackerCategory.Advertisement in it.categories },
                categoryOptions = previewCategoryOptions,
                selectedCategories = setOf(TrackerCategoryFilter.Category(TrackerCategory.Advertisement)),
            ),
            appName = "Spotify",
            onAction = {},
        )
    }
}

@Preview
@Composable
private fun TrackersNoneFoundPreview() {
    ApkAnalyzerTheme {
        TrackersContent(
            state = TrackersState.Loaded(
                totalCount = 0,
                trackers = emptyList(),
                categoryOptions = emptyList(),
                selectedCategories = emptySet(),
            ),
            appName = "Signal",
            onAction = {},
        )
    }
}

@Preview
@Composable
private fun TrackersLoadingPreview() {
    ApkAnalyzerTheme {
        TrackersContent(state = TrackersState.Loading, appName = "Spotify", onAction = {})
    }
}

@Preview
@Composable
private fun TrackersErrorPreview() {
    ApkAnalyzerTheme {
        TrackersContent(state = TrackersState.Error(SectionErrorReason.LoadFailed), appName = "Spotify", onAction = {})
    }
}

@Preview
@Composable
private fun TrackersNotRecordedPreview() {
    ApkAnalyzerTheme {
        TrackersContent(
            state = TrackersState.NotRecorded,
            appName = "Spotify",
            onAction = {},
            asSeenOn = PreviewHistoricalInput,
        )
    }
}
