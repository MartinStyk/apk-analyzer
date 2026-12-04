package sk.styk.martin.apkanalyzer.feature.appdetail.phone.trackers

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import sk.styk.martin.apkanalyzer.core.trackers.api.DetectedTracker
import sk.styk.martin.apkanalyzer.core.trackers.api.TrackerCategory
import sk.styk.martin.apkanalyzer.core.trackers.api.labelRes
import sk.styk.martin.apkanalyzer.core.trackers.api.R as TrackersR

internal sealed interface TrackerCategoryFilter {
    data class Category(val category: TrackerCategory) : TrackerCategoryFilter

    data object Uncategorized : TrackerCategoryFilter
}

internal val DetectedTracker.categoryFilters: List<TrackerCategoryFilter>
    get() = if (categories.isEmpty()) listOf(TrackerCategoryFilter.Uncategorized) else categories.map { TrackerCategoryFilter.Category(it) }

internal val TrackerCategoryFilter.sortOrder: Int
    get() = when (this) {
        is TrackerCategoryFilter.Category -> category.ordinal
        TrackerCategoryFilter.Uncategorized -> TrackerCategory.entries.size
    }

@Composable
internal fun TrackerCategoryFilter.label(): String = when (this) {
    is TrackerCategoryFilter.Category -> stringResource(category.labelRes)
    TrackerCategoryFilter.Uncategorized -> stringResource(TrackersR.string.trackers_category_none)
}
