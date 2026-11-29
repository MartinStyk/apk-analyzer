package sk.styk.martin.apkanalyzer.feature.appdetail.phone.history.timeline

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import sk.styk.martin.apkanalyzer.core.apphistory.api.timeline.model.AppHistoryDevice
import sk.styk.martin.apkanalyzer.core.apphistory.api.timeline.model.AppHistoryEntry
import sk.styk.martin.apkanalyzer.core.apphistory.api.timeline.model.AppHistorySummaryPart
import sk.styk.martin.apkanalyzer.core.common.model.DeviceId
import sk.styk.martin.apkanalyzer.core.common.model.megabytes
import sk.styk.martin.apkanalyzer.core.designsystem.foundation.icons.ApkAnalyzerIcons
import sk.styk.martin.apkanalyzer.core.designsystem.foundation.theme.AppTheme
import sk.styk.martin.apkanalyzer.core.designsystem.phone.components.Icon
import sk.styk.martin.apkanalyzer.core.designsystem.phone.components.IconPickerButton
import sk.styk.martin.apkanalyzer.core.designsystem.phone.components.InfoCard
import sk.styk.martin.apkanalyzer.core.designsystem.phone.components.ListSectionHeader
import sk.styk.martin.apkanalyzer.core.designsystem.phone.components.Text
import sk.styk.martin.apkanalyzer.core.designsystem.phone.format.historyDate
import sk.styk.martin.apkanalyzer.core.designsystem.phone.format.historyDateRange
import sk.styk.martin.apkanalyzer.core.designsystem.phone.format.historyMonth
import sk.styk.martin.apkanalyzer.core.designsystem.phone.lazylist.itemsPositioned
import sk.styk.martin.apkanalyzer.core.designsystem.phone.theme.ApkAnalyzerTheme
import sk.styk.martin.apkanalyzer.feature.appdetail.api.AppDetailInput
import sk.styk.martin.apkanalyzer.feature.appdetail.api.RecordedOn
import sk.styk.martin.apkanalyzer.feature.appdetail.phone.R
import sk.styk.martin.apkanalyzer.feature.appdetail.phone.components.AppDetailSectionScaffold
import sk.styk.martin.apkanalyzer.feature.appdetail.phone.components.SectionError
import sk.styk.martin.apkanalyzer.feature.appdetail.phone.components.SectionLoading
import sk.styk.martin.apkanalyzer.feature.appdetail.phone.history.HistoryVersionTag
import java.time.Instant
import java.time.YearMonth
import sk.styk.martin.apkanalyzer.core.apphistory.api.R as HistoryR

@Composable
internal fun AppHistoryTimelineScreen(
    packageName: String,
    appName: String,
    recordedOn: RecordedOn,
    onBack: () -> Unit,
    onNavigateToChange: (snapshotId: Long, appName: String) -> Unit,
    onNavigateToFullDetail: (AppDetailInput.Historical) -> Unit,
    onNavigateToOtherDevice: (RecordedOn.OtherDevice) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AppHistoryTimelineViewModel = hiltViewModel { factory: AppHistoryTimelineViewModel.Factory ->
        factory.create(packageName, recordedOn)
    },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                AppHistoryTimelineEvent.NavigateBack -> onBack()
                is AppHistoryTimelineEvent.NavigateToChange -> onNavigateToChange(event.snapshotId, event.appName)
                is AppHistoryTimelineEvent.NavigateToFullDetail -> onNavigateToFullDetail(event.input)
                is AppHistoryTimelineEvent.NavigateToOtherDevice -> onNavigateToOtherDevice(event.recordedOn)
                AppHistoryTimelineEvent.ShowCopiedFeedback -> Toast.makeText(context, R.string.general_info_copied, Toast.LENGTH_SHORT).show()
            }
        }
    }

    AppHistoryTimelineContent(
        state = state,
        fallbackAppName = appName,
        onAction = viewModel::onAction,
        modifier = modifier,
        recordedOn = recordedOn,
    )
}

@Composable
private fun AppHistoryTimelineContent(
    state: AppHistoryTimelineState,
    fallbackAppName: String,
    onAction: (AppHistoryTimelineAction) -> Unit,
    modifier: Modifier = Modifier,
    recordedOn: RecordedOn = RecordedOn.ThisDevice,
) {
    AppDetailSectionScaffold(
        title = when (recordedOn) {
            RecordedOn.ThisDevice -> stringResource(R.string.app_history_toolbar_subtitle)
            is RecordedOn.OtherDevice -> stringResource(HistoryR.string.app_history_from_device, recordedOn.deviceName)
        },
        appName = (state as? AppHistoryTimelineState.Loaded)?.appName ?: fallbackAppName,
        onBack = { onAction(AppHistoryTimelineAction.Back) },
        modifier = modifier,
        actions = {
            OtherDevicesButton(
                devices = when (state) {
                    is AppHistoryTimelineState.Loaded -> state.otherDevices
                    is AppHistoryTimelineState.Empty -> state.otherDevices
                    AppHistoryTimelineState.Loading, AppHistoryTimelineState.Error -> emptyList()
                },
                onSelectDevice = { onAction(AppHistoryTimelineAction.OpenOtherDevice(it)) },
            )
        },
    ) {
        when (state) {
            AppHistoryTimelineState.Loading -> SectionLoading()

            AppHistoryTimelineState.Error -> SectionError(
                message = stringResource(R.string.app_history_error),
                onRetry = { onAction(AppHistoryTimelineAction.Retry) },
            )

            is AppHistoryTimelineState.Empty -> EmptyContent(otherDevices = state.otherDevices, onAction = onAction)

            is AppHistoryTimelineState.Loaded -> LoadedContent(state = state, onAction = onAction)
        }
    }
}

@Composable
private fun LoadedContent(
    state: AppHistoryTimelineState.Loaded,
    onAction: (AppHistoryTimelineAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val locale = LocalConfiguration.current.locales[0]
    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
        modifier = modifier.fillMaxSize(),
    ) {
        item(key = "context") {
            Text(
                text = if (state.changeCount == 0) {
                    stringResource(R.string.app_history_context_first_only, state.recordingSince.historyDate())
                } else {
                    pluralStringResource(R.plurals.app_history_context, state.changeCount, state.recordingSince.historyDate(), state.changeCount)
                },
                style = AppTheme.typography.bodySmall,
                color = AppTheme.colors.onSurfaceVariant,
                modifier = Modifier.padding(start = 4.dp, top = 4.dp, bottom = 12.dp),
            )
        }
        state.months.forEachIndexed { index, month ->
            stickyHeader(key = "month-${month.month}") {
                ListSectionHeader(
                    title = month.month.historyMonth(locale).uppercase(locale),
                    topPadding = if (index == 0) 0.dp else 12.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(AppTheme.colors.background),
                )
            }
            itemsPositioned(
                items = month.rows,
                key = { _, row -> row.snapshotId },
            ) { position, row ->
                HistoryEntryRow(
                    row = row,
                    position = position,
                    onClick = { onAction(AppHistoryTimelineAction.OpenRow(row)) },
                    onLongClick = { onAction(AppHistoryTimelineAction.CopyRow(state.appName, it)) },
                )
            }
        }
        if (state.changeCount == 0) {
            item(key = "hint") {
                Text(
                    text = stringResource(R.string.app_history_first_only_hint),
                    style = AppTheme.typography.bodyMedium,
                    color = AppTheme.colors.onSurfaceVariant,
                    modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 16.dp),
                )
            }
        }
        items(items = state.otherDevices, key = { "device-${it.id.value}" }) { device ->
            OtherDeviceHistoryCard(
                device = device,
                onClick = { onAction(AppHistoryTimelineAction.OpenOtherDevice(device)) },
                modifier = Modifier.padding(top = 16.dp),
            )
        }
        item(key = "footer") {
            Text(
                text = stringResource(R.string.app_history_footer),
                style = AppTheme.typography.bodySmall,
                color = AppTheme.colors.onSurfaceVariant,
                modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 20.dp),
            )
        }
    }
}

@Composable
private fun EmptyContent(
    otherDevices: List<AppHistoryDevice>,
    onAction: (AppHistoryTimelineAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(32.dp),
    ) {
        Icon(
            imageVector = ApkAnalyzerIcons.History,
            contentDescription = null,
            tint = AppTheme.colors.onSurfaceVariant,
            modifier = Modifier.size(40.dp),
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = stringResource(R.string.app_history_empty_title),
            style = AppTheme.typography.bodyLarge,
            color = AppTheme.colors.onBackground,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.app_history_empty_body),
            style = AppTheme.typography.bodyMedium,
            color = AppTheme.colors.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        otherDevices.forEach { device ->
            OtherDeviceHistoryCard(
                device = device,
                onClick = { onAction(AppHistoryTimelineAction.OpenOtherDevice(device)) },
                modifier = Modifier.padding(top = 16.dp),
            )
        }
    }
}

@Composable
private fun OtherDevicesButton(
    devices: List<AppHistoryDevice>,
    onSelectDevice: (AppHistoryDevice) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (devices.isEmpty()) return
    val context = LocalContext.current
    IconPickerButton(
        imageVector = ApkAnalyzerIcons.OtherDevices,
        contentDescription = stringResource(HistoryR.string.app_history_other_devices),
        sheetTitle = stringResource(HistoryR.string.app_history_other_devices),
        options = devices,
        label = { it.name },
        supportingText = { historyDateRange(context, it.firstRecordedAt, it.lastRecordedAt) },
        onSelectOption = onSelectDevice,
        modifier = modifier,
    )
}

@Composable
private fun OtherDeviceHistoryCard(
    device: AppHistoryDevice,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    InfoCard(
        icon = ApkAnalyzerIcons.OtherDevices,
        title = stringResource(HistoryR.string.app_history_from_device, device.name),
        body = historyDateRange(LocalContext.current, device.firstRecordedAt, device.lastRecordedAt),
        onClick = onClick,
        modifier = modifier,
    )
}

private val sampleSince = Instant.ofEpochMilli(1_760_227_200_000)

private val samplePixel6 = AppHistoryDevice(
    id = DeviceId("pixel-6"),
    name = "Pixel 6",
    firstRecordedAt = Instant.ofEpochMilli(1_678_000_000_000),
    lastRecordedAt = Instant.ofEpochMilli(1_730_000_000_000),
)

private fun firstRecordedRow() = sampleHistoryRow(
    kind = AppHistoryRowKind.FirstRecorded,
    snapshotId = 1,
    versionChange = null,
    summary = emptyList(),
)

private fun loadedState(vararg months: List<AppHistoryRow>, otherDevices: List<AppHistoryDevice> = emptyList()) = AppHistoryTimelineState.Loaded(
    appName = "Spotify",
    recordingSince = sampleSince,
    changeCount = months.sumOf { it.size } - 1,
    months = months.mapIndexed { index, rows -> AppHistoryMonth(YearMonth.of(2026, 3).minusMonths(index.toLong()), rows) },
    otherDevices = otherDevices,
)

@Preview
@Composable
private fun AppHistoryTimelineLoadingPreview() {
    ApkAnalyzerTheme {
        AppHistoryTimelineContent(state = AppHistoryTimelineState.Loading, fallbackAppName = "Spotify", onAction = {})
    }
}

@Preview
@Composable
private fun AppHistoryTimelineErrorPreview() {
    ApkAnalyzerTheme {
        AppHistoryTimelineContent(state = AppHistoryTimelineState.Error, fallbackAppName = "Spotify", onAction = {})
    }
}

@Preview
@Composable
private fun AppHistoryTimelineEmptyPreview() {
    ApkAnalyzerTheme {
        AppHistoryTimelineContent(state = AppHistoryTimelineState.Empty(otherDevices = emptyList()), fallbackAppName = "Spotify", onAction = {})
    }
}

@Preview
@Composable
private fun AppHistoryTimelineEmptyWithOtherDevicePreview() {
    ApkAnalyzerTheme {
        AppHistoryTimelineContent(state = AppHistoryTimelineState.Empty(otherDevices = listOf(samplePixel6)), fallbackAppName = "Spotify", onAction = {})
    }
}

@Preview
@Composable
private fun AppHistoryTimelineFirstOnlyPreview() {
    ApkAnalyzerTheme {
        AppHistoryTimelineContent(state = loadedState(listOf(firstRecordedRow())), fallbackAppName = "Spotify", onAction = {})
    }
}

@Preview
@Composable
private fun AppHistoryTimelineWithOtherDevicePreview() {
    ApkAnalyzerTheme {
        AppHistoryTimelineContent(
            state = loadedState(listOf(sampleHistoryRow(snapshotId = 2), firstRecordedRow()), otherDevices = listOf(samplePixel6)),
            fallbackAppName = "Spotify",
            onAction = {},
        )
    }
}

@Preview
@Composable
private fun AppHistoryTimelineOnOtherDevicePreview() {
    ApkAnalyzerTheme {
        AppHistoryTimelineContent(
            state = loadedState(listOf(sampleHistoryRow(snapshotId = 2), firstRecordedRow())),
            fallbackAppName = "Spotify",
            onAction = {},
            recordedOn = RecordedOn.OtherDevice(deviceId = "pixel-6", deviceName = "Pixel 6"),
        )
    }
}

@Preview(heightDp = 900)
@Composable
private fun AppHistoryTimelineNormalPreview() {
    ApkAnalyzerTheme {
        AppHistoryTimelineContent(
            state = loadedState(
                listOf(
                    sampleHistoryRow(snapshotId = 4),
                    sampleHistoryRow(
                        snapshotId = 3,
                        summary = listOf(AppHistorySummaryPart.SizeChanged(before = 150.megabytes, after = 152.megabytes)),
                        isQuiet = true,
                    ),
                    sampleHistoryRow(
                        snapshotId = 2,
                        versionChange = null,
                        summary = listOf(AppHistorySummaryPart.DebuggingChanged(isEnabled = false)),
                        versionTag = HistoryVersionTag.SameVersionBuild,
                    ),
                    firstRecordedRow(),
                ),
            ),
            fallbackAppName = "Spotify",
            onAction = {},
        )
    }
}

@Preview(heightDp = 900)
@Composable
private fun AppHistoryTimelineCertificatePreview() {
    ApkAnalyzerTheme {
        AppHistoryTimelineContent(
            state = loadedState(
                listOf(
                    sampleHistoryRow(
                        snapshotId = 4,
                        summary = listOf(AppHistorySummaryPart.PermissionsAdded(firstLabel = "Camera", otherCount = 0)),
                        hasCertificateChange = true,
                    ),
                    sampleHistoryRow(
                        snapshotId = 3,
                        summary = listOf(AppHistorySummaryPart.SizeChanged(before = 160.megabytes, after = 156.megabytes)),
                        isQuiet = true,
                        versionTag = HistoryVersionTag.OlderVersion,
                    ),
                    firstRecordedRow(),
                ),
            ),
            fallbackAppName = "Spotify",
            onAction = {},
        )
    }
}

@Preview(heightDp = 900)
@Composable
private fun AppHistoryTimelineBreaksPreview() {
    ApkAnalyzerTheme {
        AppHistoryTimelineContent(
            state = loadedState(
                listOf(
                    sampleHistoryRow(
                        snapshotId = 5,
                        summary = listOf(AppHistorySummaryPart.SizeChanged(before = 152.megabytes, after = 160.megabytes)),
                        isQuiet = true,
                    ),
                    sampleHistoryRow(
                        kind = AppHistoryRowKind.Change(AppHistoryEntry.Change.Kind.Reinstalled),
                        snapshotId = 4,
                        summary = listOf(AppHistorySummaryPart.PermissionsRemoved(count = 2)),
                    ),
                ),
                listOf(firstRecordedRow()),
            ),
            fallbackAppName = "Spotify",
            onAction = {},
        )
    }
}
