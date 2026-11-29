package sk.styk.martin.apkanalyzer.feature.appdetail.tv.components

import androidx.annotation.PluralsRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Devices
import androidx.compose.ui.tooling.preview.Preview
import sk.styk.martin.apkanalyzer.core.common.model.AppReference
import sk.styk.martin.apkanalyzer.core.common.model.PackageName
import sk.styk.martin.apkanalyzer.core.designsystem.tv.theme.ApkAnalyzerTvTheme
import sk.styk.martin.apkanalyzer.feature.appdetail.domain.relatedapps.RelatedApp
import sk.styk.martin.apkanalyzer.feature.appdetail.domain.relatedapps.RelatedApps
import sk.styk.martin.apkanalyzer.feature.appdetail.domain.relatedapps.RelatedAppsGroup
import sk.styk.martin.apkanalyzer.feature.appdetail.domain.relatedapps.appsIn
import sk.styk.martin.apkanalyzer.feature.appdetail.domain.relatedapps.listTitleRes
import sk.styk.martin.apkanalyzer.feature.appdetail.domain.R as DomainR

@Composable
internal fun relatedAppsSummary(
    relatedApps: RelatedApps,
    group: RelatedAppsGroup,
    @PluralsRes countRes: Int,
): String? = relatedApps.appsIn(group).size.takeIf { it > 0 }?.let { count ->
    pluralStringResource(countRes, count, count)
}

@Composable
internal fun relatedAppsSummaryRow(
    key: String,
    relatedApps: RelatedApps,
    group: RelatedAppsGroup,
): InfoRow? {
    val summary = relatedAppsSummary(relatedApps, group, DomainR.plurals.related_apps_count) ?: return null

    return InfoRow(
        key = key,
        label = stringResource(group.listTitleRes),
        value = summary,
        explanation = stringResource(DomainR.string.related_apps_description),
    )
}

@Preview(device = Devices.TV_1080p)
@Composable
private fun RelatedAppsSummaryRowPreview() {
    ApkAnalyzerTvTheme {
        InfoSectionList(
            title = "General information",
            appName = "Settings",
            appReference = AppReference.InstalledPackage(PackageName("com.android.tv.settings")),
            sections = listOf(
                InfoSection(
                    title = "Identification",
                    rows = listOfNotNull(
                        relatedAppsSummaryRow(
                            key = "shared-user-id-apps",
                            relatedApps = RelatedApps(sharedUserIdApps = listOf(RelatedApp(PackageName("android"), "Android System"))),
                            group = RelatedAppsGroup.SharedUserId,
                        ),
                    ),
                ),
            ),
            leadsSomewhere = { true },
        )
    }
}
