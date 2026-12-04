package sk.styk.martin.apkanalyzer.core.trackers.api

import androidx.annotation.StringRes

@get:StringRes
val TrackerCategory.labelRes: Int
    get() = when (this) {
        TrackerCategory.Advertisement -> R.string.trackers_category_advertisement
        TrackerCategory.Analytics -> R.string.trackers_category_analytics
        TrackerCategory.CrashReporting -> R.string.trackers_category_crash_reporting
        TrackerCategory.Identification -> R.string.trackers_category_identification
        TrackerCategory.Location -> R.string.trackers_category_location
        TrackerCategory.Profiling -> R.string.trackers_category_profiling
    }

@get:StringRes
val TrackerCategory.explanationRes: Int
    get() = when (this) {
        TrackerCategory.Advertisement -> R.string.trackers_category_advertisement_explanation
        TrackerCategory.Analytics -> R.string.trackers_category_analytics_explanation
        TrackerCategory.CrashReporting -> R.string.trackers_category_crash_reporting_explanation
        TrackerCategory.Identification -> R.string.trackers_category_identification_explanation
        TrackerCategory.Location -> R.string.trackers_category_location_explanation
        TrackerCategory.Profiling -> R.string.trackers_category_profiling_explanation
    }
