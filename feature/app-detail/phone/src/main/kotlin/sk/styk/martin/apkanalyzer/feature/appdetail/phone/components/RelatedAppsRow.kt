package sk.styk.martin.apkanalyzer.feature.appdetail.phone.components

import androidx.annotation.PluralsRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import sk.styk.martin.apkanalyzer.core.common.model.PackageName
import sk.styk.martin.apkanalyzer.core.designsystem.phone.theme.ApkAnalyzerTheme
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
internal fun RelatedAppsRow(
    relatedApps: RelatedApps,
    group: RelatedAppsGroup,
    onClick: () -> Unit,
    onCopy: (label: String, value: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val summary = relatedAppsSummary(relatedApps, group, DomainR.plurals.related_apps_count) ?: return

    NavigableInfoRowItem(
        label = stringResource(group.listTitleRes),
        value = summary,
        onClick = onClick,
        onCopy = onCopy,
        modifier = modifier,
    )
}

@Preview
@Composable
private fun RelatedAppsRowPreview() {
    ApkAnalyzerTheme {
        RelatedAppsRow(
            relatedApps = RelatedApps(
                sharedUserIdApps = listOf(
                    RelatedApp(PackageName("android"), "Android System"),
                    RelatedApp(PackageName("com.android.dynsystem"), "Dynamic System Updates"),
                ),
            ),
            group = RelatedAppsGroup.SharedUserId,
            onClick = {},
            onCopy = { _, _ -> },
        )
    }
}
