package sk.styk.martin.apkanalyzer.core.apps.api.filtering

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update

class AppFilterRepositoryFake(filter: AppFilterState = AppFilterState()) : AppFilterRepository {

    final override val filter: StateFlow<AppFilterState>
        field = MutableStateFlow(filter)

    final override val activeQuickFilters: Flow<Set<QuickFilter>>
        field = MutableStateFlow(emptySet<QuickFilter>())

    final override val activeSourceQuickFilters: Flow<Set<SourceQuickFilter>>
        field = MutableStateFlow(emptySet<SourceQuickFilter>())

    final override val activeActivityQuickFilter: Flow<ActivityQuickFilter?>
        field = MutableStateFlow<ActivityQuickFilter?>(null)

    override fun update(filter: AppFilterState) {
        this.filter.value = filter
    }

    override fun clear() {
        filter.value = AppFilterState()
        activeQuickFilters.value = emptySet()
        activeSourceQuickFilters.value = emptySet()
        activeActivityQuickFilter.value = null
    }

    override fun toggleQuickFilter(filter: QuickFilter) {
        activeQuickFilters.update { it.toggled(filter) }
    }

    override fun toggleSourceQuickFilter(filter: SourceQuickFilter) {
        activeSourceQuickFilters.update { it.toggled(filter) }
    }

    override fun selectActivityQuickFilter(filter: ActivityQuickFilter?) {
        activeActivityQuickFilter.value = filter
    }
}

private fun <T> Set<T>.toggled(value: T): Set<T> = if (value in this) this - value else this + value
