package sk.styk.martin.apkanalyzer.feature.whatchanged.phone.log

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import sk.styk.martin.apkanalyzer.core.apphistory.api.timeline.AppHistoryRepository
import sk.styk.martin.apkanalyzer.core.apphistory.api.timeline.model.AppHistoryChangeCategory
import sk.styk.martin.apkanalyzer.core.apphistory.api.timeline.model.AppHistoryDevice
import sk.styk.martin.apkanalyzer.core.apphistory.api.timeline.model.AppHistoryDeviceTimeline
import sk.styk.martin.apkanalyzer.core.apphistory.api.timeline.model.allEntries
import sk.styk.martin.apkanalyzer.core.common.clipboard.ClipboardManager
import sk.styk.martin.apkanalyzer.core.common.clipboard.CopyResult
import sk.styk.martin.apkanalyzer.core.common.coroutines.DispatcherProvider
import sk.styk.martin.apkanalyzer.core.common.model.DeviceId
import sk.styk.martin.apkanalyzer.feature.appdetail.api.RecordedOn
import sk.styk.martin.apkanalyzer.feature.whatchanged.phone.access.WhatChangedAccessPolicy
import sk.styk.martin.apkanalyzer.feature.whatchanged.phone.access.WhatChangedProSummarizer
import sk.styk.martin.apkanalyzer.feature.whatchanged.phone.access.toLockableRow
import sk.styk.martin.apkanalyzer.feature.whatchanged.phone.components.AppChangeItem
import sk.styk.martin.apkanalyzer.feature.whatchanged.phone.components.AppChangeItemMapper
import sk.styk.martin.apkanalyzer.feature.whatchanged.phone.components.AppChangeKind
import java.time.YearMonth
import java.time.ZoneId

@HiltViewModel(assistedFactory = WhatChangedLogViewModel.Factory::class)
internal class WhatChangedLogViewModel @AssistedInject constructor(
    @Assisted private val recordedOn: RecordedOn,
    private val appHistoryRepository: AppHistoryRepository,
    private val accessPolicy: WhatChangedAccessPolicy,
    private val proSummarizer: WhatChangedProSummarizer,
    private val itemMapper: AppChangeItemMapper,
    private val clipboardManager: ClipboardManager,
    private val dispatcherProvider: DispatcherProvider,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(recordedOn: RecordedOn): WhatChangedLogViewModel
    }

    val state: StateFlow<WhatChangedLogState>
        field = MutableStateFlow<WhatChangedLogState>(WhatChangedLogState.Loading)

    private val eventChannel = Channel<WhatChangedLogEvent>(Channel.BUFFERED)
    val events = eventChannel.receiveAsFlow()

    private val selectedFilters = MutableStateFlow<Set<LogFilter>>(emptySet())
    private var loadJob: Job? = null

    init {
        load()
    }

    fun onAction(action: WhatChangedLogAction) {
        when (action) {
            WhatChangedLogAction.Back -> sendEvent(WhatChangedLogEvent.NavigateBack)

            WhatChangedLogAction.Retry -> load()

            is WhatChangedLogAction.ToggleFilter -> selectedFilters.value = selectedFilters.value.let { selected ->
                if (action.filter in selected) selected - action.filter else selected + action.filter
            }

            is WhatChangedLogAction.OpenItem -> sendEvent(
                when (action.item.kind) {
                    AppChangeKind.FirstRecorded -> WhatChangedLogEvent.NavigateToFullDetail(action.item.historicalInput.copy(recordedOn = recordedOn))
                    is AppChangeKind.Change -> WhatChangedLogEvent.NavigateToChange(action.item.packageName, action.item.snapshotId, action.item.appName)
                },
            )

            WhatChangedLogAction.OpenLocked -> viewModelScope.launch(dispatcherProvider.default()) {
                val summary = proSummarizer.summarize(viewedTimeline().first())
                eventChannel.send(WhatChangedLogEvent.NavigateToPaywall(summary))
            }

            is WhatChangedLogAction.CopyItem -> {
                if (clipboardManager.copy(action.label, action.value) == CopyResult.FeedbackNotShown) {
                    sendEvent(WhatChangedLogEvent.ShowCopiedFeedback)
                }
            }

            is WhatChangedLogAction.OpenOtherDevice -> sendEvent(
                WhatChangedLogEvent.NavigateToOtherDevice(RecordedOn.OtherDevice(deviceId = action.device.id.value, deviceName = action.device.name)),
            )
        }
    }

    private fun load() {
        loadJob?.cancel()
        state.value = WhatChangedLogState.Loading
        loadJob = viewModelScope.launch(dispatcherProvider.default()) {
            val otherDevices = when (recordedOn) {
                RecordedOn.ThisDevice -> appHistoryRepository.otherDevices()
                is RecordedOn.OtherDevice -> flowOf(emptyList())
            }
            combine(
                viewedTimeline(),
                accessPolicy.hasPro(),
                selectedFilters,
                otherDevices,
            ) { timeline, hasPro, filters, devices ->
                when (timeline) {
                    AppHistoryDeviceTimeline.Unavailable -> WhatChangedLogState.Error
                    is AppHistoryDeviceTimeline.Available -> timeline.toEntries(hasPro).toState(filters, devices)
                }
            }.collect { state.value = it }
        }
    }

    private fun viewedTimeline(): Flow<AppHistoryDeviceTimeline> = when (recordedOn) {
        RecordedOn.ThisDevice -> appHistoryRepository.deviceTimeline()
        is RecordedOn.OtherDevice -> appHistoryRepository.deviceTimeline(DeviceId(recordedOn.deviceId))
    }

    private fun sendEvent(event: WhatChangedLogEvent) {
        viewModelScope.launch { eventChannel.send(event) }
    }

    private fun AppHistoryDeviceTimeline.Available.toEntries(hasPro: Boolean): List<LogEntry> {
        val access = accessPolicy.accessTo(hasPro)
        return allEntries.mapIndexed { index, entry ->
            LogEntry(
                item = itemMapper.map(entry.packageName, entry.applicationName, entry.entry),
                isReadable = access.canReadLogRow(index, entry.entry),
            )
        }
    }
}

private data class LogEntry(val item: AppChangeItem, val isReadable: Boolean)

private fun List<LogEntry>.toState(selectedFilters: Set<LogFilter>, otherDevices: List<AppHistoryDevice>): WhatChangedLogState {
    if (isEmpty()) return WhatChangedLogState.Empty(otherDevices)
    val available = availableFilters()
    val activeFilters = selectedFilters.intersect(available.toSet())
    val zone = ZoneId.systemDefault()
    return WhatChangedLogState.Loaded(
        months = filter { it.item.matches(activeFilters) }
            .groupBy { YearMonth.from(it.item.date.atZone(zone)) }
            .map { (month, entries) ->
                AppChangeMonth(month, entries.map { it.item.toLockableRow(it.item.key, it.isReadable, it.item.packageName, it.item.appName) })
            },
        filters = available,
        selectedFilters = activeFilters,
        otherDevices = otherDevices,
    )
}

private fun List<LogEntry>.availableFilters(): List<LogFilter> {
    val categories = flatMapTo(mutableSetOf()) { it.item.categories }
    val hasAttention = any { it.item.needsAttention }
    return buildList {
        if (hasAttention) add(LogFilter.NeedsAttention)
        AppHistoryChangeCategory.entries
            .filter { it != AppHistoryChangeCategory.Version && it in categories }
            .forEach { add(LogFilter.Category(it)) }
    }
}

private fun AppChangeItem.matches(filters: Set<LogFilter>): Boolean = filters.isEmpty() || filters.any { filter ->
    when (filter) {
        LogFilter.NeedsAttention -> needsAttention
        is LogFilter.Category -> filter.category in categories
    }
}
