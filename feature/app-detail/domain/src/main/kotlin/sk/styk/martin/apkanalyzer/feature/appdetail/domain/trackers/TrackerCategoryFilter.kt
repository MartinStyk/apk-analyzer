package sk.styk.martin.apkanalyzer.feature.appdetail.domain.trackers

import androidx.annotation.StringRes
import sk.styk.martin.apkanalyzer.core.trackers.api.DetectedTracker
import sk.styk.martin.apkanalyzer.core.trackers.api.TrackerCategory
import sk.styk.martin.apkanalyzer.core.trackers.api.labelRes
import sk.styk.martin.apkanalyzer.core.trackers.api.R as TrackersR

sealed interface TrackerCategoryFilter {
    data class Category(val category: TrackerCategory) : TrackerCategoryFilter

    data object Uncategorized : TrackerCategoryFilter
}

val DetectedTracker.categoryFilters: List<TrackerCategoryFilter>
    get() = if (categories.isEmpty()) listOf(TrackerCategoryFilter.Uncategorized) else categories.map { TrackerCategoryFilter.Category(it) }

fun List<DetectedTracker>.categoryFilterOptions(): List<TrackerCategoryFilter> = flatMap { it.categoryFilters }.distinct().sortedBy { it.sortOrder }

@get:StringRes
val TrackerCategoryFilter.labelRes: Int
    get() = when (this) {
        is TrackerCategoryFilter.Category -> category.labelRes
        TrackerCategoryFilter.Uncategorized -> TrackersR.string.trackers_category_none
    }

private val TrackerCategoryFilter.sortOrder: Int
    get() = when (this) {
        is TrackerCategoryFilter.Category -> category.ordinal
        TrackerCategoryFilter.Uncategorized -> TrackerCategory.entries.size
    }
