package sk.styk.martin.apkanalyzer.feature.appdetail.domain.trackers

import sk.styk.martin.apkanalyzer.core.trackers.api.DetectedTracker

const val EXODUS_PRIVACY_URL = "https://exodus-privacy.eu.org"

val DetectedTracker.exodusReportUrl: String
    get() = "https://reports.exodus-privacy.eu.org/en/trackers/$id/"
