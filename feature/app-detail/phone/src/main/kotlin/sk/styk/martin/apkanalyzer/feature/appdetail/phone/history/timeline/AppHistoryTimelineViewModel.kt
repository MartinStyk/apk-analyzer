package sk.styk.martin.apkanalyzer.feature.appdetail.phone.history.timeline

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import sk.styk.martin.apkanalyzer.core.apphistory.api.timeline.AppHistoryRepository
import sk.styk.martin.apkanalyzer.core.apphistory.api.timeline.model.AppHistoryDevice
import sk.styk.martin.apkanalyzer.core.apphistory.api.timeline.model.AppHistoryEntry
import sk.styk.martin.apkanalyzer.core.apphistory.api.timeline.model.AppHistoryTimeline
import sk.styk.martin.apkanalyzer.core.apphistory.api.timeline.model.changeCount
import sk.styk.martin.apkanalyzer.core.apphistory.api.timeline.model.hasCertificateChange
import sk.styk.martin.apkanalyzer.core.apphistory.api.timeline.model.hasOnlyUncomparableDetails
import sk.styk.martin.apkanalyzer.core.apphistory.api.timeline.model.isQuiet
import sk.styk.martin.apkanalyzer.core.apphistory.api.timeline.model.recordingSince
import sk.styk.martin.apkanalyzer.core.apphistory.api.timeline.model.summaryParts
import sk.styk.martin.apkanalyzer.core.apppermissions.api.PermissionLabelProvider
import sk.styk.martin.apkanalyzer.core.common.clipboard.ClipboardManager
import sk.styk.martin.apkanalyzer.core.common.clipboard.CopyResult
import sk.styk.martin.apkanalyzer.core.common.coroutines.DispatcherProvider
import sk.styk.martin.apkanalyzer.core.common.model.PackageName
import sk.styk.martin.apkanalyzer.feature.appdetail.api.AppDetailInput
import sk.styk.martin.apkanalyzer.feature.appdetail.api.RecordedOn
import sk.styk.martin.apkanalyzer.feature.appdetail.domain.analytics.AppDetailAnalytics
import sk.styk.martin.apkanalyzer.feature.appdetail.domain.analytics.AppDetailAnalyticsEvent
import sk.styk.martin.apkanalyzer.feature.appdetail.phone.history.timeline
import sk.styk.martin.apkanalyzer.feature.appdetail.phone.history.versionTag
import java.time.YearMonth
import java.time.ZoneId

private const val FEW_CHANGES_LIMIT = 5

@HiltViewModel(assistedFactory = AppHistoryTimelineViewModel.Factory::class)
internal class AppHistoryTimelineViewModel @AssistedInject constructor(
    @Assisted private val packageName: String,
    @Assisted private val recordedOn: RecordedOn,
    private val appHistoryRepository: AppHistoryRepository,
    private val permissionLabelProvider: PermissionLabelProvider,
    private val clipboardManager: ClipboardManager,
    private val analytics: AppDetailAnalytics,
    private val dispatcherProvider: DispatcherProvider,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(packageName: String, recordedOn: RecordedOn): AppHistoryTimelineViewModel
    }

    private var isOpenTracked = false
    private var loadJob: Job? = null

    val state: StateFlow<AppHistoryTimelineState>
        field = MutableStateFlow<AppHistoryTimelineState>(AppHistoryTimelineState.Loading)

    private val eventChannel = Channel<AppHistoryTimelineEvent>(Channel.BUFFERED)
    val events = eventChannel.receiveAsFlow()

    init {
        load()
    }

    fun onAction(action: AppHistoryTimelineAction) {
        when (action) {
            AppHistoryTimelineAction.Back -> sendEvent(AppHistoryTimelineEvent.NavigateBack)

            AppHistoryTimelineAction.Retry -> load()

            is AppHistoryTimelineAction.OpenRow -> openRow(action.row)

            is AppHistoryTimelineAction.OpenOtherDevice -> sendEvent(
                AppHistoryTimelineEvent.NavigateToOtherDevice(RecordedOn.OtherDevice(deviceId = action.device.id.value, deviceName = action.device.name)),
            )

            is AppHistoryTimelineAction.CopyRow -> {
                if (clipboardManager.copy(action.label, action.value) == CopyResult.FeedbackNotShown) {
                    sendEvent(AppHistoryTimelineEvent.ShowCopiedFeedback)
                }
            }
        }
    }

    private fun openRow(row: AppHistoryRow) {
        val appName = (state.value as? AppHistoryTimelineState.Loaded)?.appName ?: return
        if (row.kind == AppHistoryRowKind.FirstRecorded) {
            sendEvent(
                AppHistoryTimelineEvent.NavigateToFullDetail(
                    AppDetailInput.Historical(
                        packageName = packageName,
                        snapshotId = row.snapshotId,
                        capturedAt = row.capturedAt,
                        recordedOn = recordedOn,
                    ),
                ),
            )
        } else {
            sendEvent(AppHistoryTimelineEvent.NavigateToChange(row.snapshotId, appName))
        }
    }

    private fun load() {
        loadJob?.cancel()
        state.value = AppHistoryTimelineState.Loading
        loadJob = viewModelScope.launch(dispatcherProvider.default()) {
            val otherDevices = when (recordedOn) {
                RecordedOn.ThisDevice -> appHistoryRepository.otherDevices(PackageName(packageName))
                is RecordedOn.OtherDevice -> flowOf(emptyList())
            }
            combine(appHistoryRepository.timeline(packageName, recordedOn), otherDevices) { timeline, devices -> timeline to devices }
                .collect { (timeline, devices) ->
                    trackOpened(timeline)
                    state.value = timeline.toState(devices)
                }
        }
    }

    private fun sendEvent(event: AppHistoryTimelineEvent) {
        viewModelScope.launch { eventChannel.send(event) }
    }

    private fun trackOpened(timeline: AppHistoryTimeline) {
        if (isOpenTracked || timeline !is AppHistoryTimeline.Available) return
        isOpenTracked = true
        val changeCount = timeline.entries.changeCount
        analytics.track(
            AppDetailAnalyticsEvent.HistoryTimelineOpened(
                bucket = when {
                    timeline.entries.isEmpty() -> AppDetailAnalyticsEvent.HistoryBucket.Empty
                    changeCount == 0 -> AppDetailAnalyticsEvent.HistoryBucket.FirstOnly
                    changeCount <= FEW_CHANGES_LIMIT -> AppDetailAnalyticsEvent.HistoryBucket.OneToFive
                    else -> AppDetailAnalyticsEvent.HistoryBucket.SixOrMore
                },
                categories = timeline.entries.filterIsInstance<AppHistoryEntry.Change>().flatMapTo(mutableSetOf()) { it.diff.changedCategories },
            ),
        )
    }

    private fun AppHistoryTimeline.toState(otherDevices: List<AppHistoryDevice>): AppHistoryTimelineState = when (this) {
        AppHistoryTimeline.Unavailable -> AppHistoryTimelineState.Error
        is AppHistoryTimeline.Available -> entries.toLoadedState(otherDevices) ?: AppHistoryTimelineState.Empty(otherDevices)
    }

    private fun List<AppHistoryEntry>.toLoadedState(otherDevices: List<AppHistoryDevice>): AppHistoryTimelineState.Loaded? {
        val since = recordingSince ?: return null
        return AppHistoryTimelineState.Loaded(
            appName = first().snapshot.applicationName,
            recordingSince = since,
            changeCount = changeCount,
            months = map { it.toRow() }.withTimeOnSharedDays().groupedByMonth(),
            otherDevices = otherDevices,
        )
    }

    private fun AppHistoryEntry.toRow(): AppHistoryRow = when (this) {
        is AppHistoryEntry.FirstSeen -> AppHistoryRow(
            snapshotId = snapshot.id.value,
            capturedAt = snapshot.capturedAt,
            date = snapshot.capturedAt,
            kind = AppHistoryRowKind.FirstRecorded,
            version = snapshot.version,
        )

        is AppHistoryEntry.Change -> AppHistoryRow(
            snapshotId = snapshot.id.value,
            capturedAt = snapshot.capturedAt,
            date = timestamp,
            kind = AppHistoryRowKind.Change(kind),
            version = snapshot.version,
            versionChange = diff.version,
            summary = summaryParts(permissionLabelProvider::getLabel),
            hasCertificateChange = diff.hasCertificateChange,
            isQuiet = isQuiet,
            versionTag = versionTag,
            hasOnlyUncomparableDetails = hasOnlyUncomparableDetails,
        )
    }
}

private fun List<AppHistoryRow>.withTimeOnSharedDays(): List<AppHistoryRow> {
    val zone = ZoneId.systemDefault()
    val rowsPerDay = groupingBy { it.date.atZone(zone).toLocalDate() }.eachCount()
    return map { it.copy(showsTime = rowsPerDay.getValue(it.date.atZone(zone).toLocalDate()) > 1) }
}

private fun List<AppHistoryRow>.groupedByMonth(): List<AppHistoryMonth> {
    val zone = ZoneId.systemDefault()
    return groupBy { YearMonth.from(it.date.atZone(zone)) }.map { (month, rows) -> AppHistoryMonth(month, rows) }
}
