package sk.styk.martin.apkanalyzer.feature.appdetail.tv.relatedapps

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Devices
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import sk.styk.martin.apkanalyzer.core.common.model.AppReference
import sk.styk.martin.apkanalyzer.core.common.model.PackageName
import sk.styk.martin.apkanalyzer.core.designsystem.foundation.icons.ApkAnalyzerIcons
import sk.styk.martin.apkanalyzer.core.designsystem.tv.theme.ApkAnalyzerTvTheme
import sk.styk.martin.apkanalyzer.feature.appdetail.api.AppDetailInput
import sk.styk.martin.apkanalyzer.feature.appdetail.domain.iconReference
import sk.styk.martin.apkanalyzer.feature.appdetail.domain.relatedapps.RelatedApp
import sk.styk.martin.apkanalyzer.feature.appdetail.domain.relatedapps.RelatedAppsGroup
import sk.styk.martin.apkanalyzer.feature.appdetail.domain.relatedapps.listTitleRes
import sk.styk.martin.apkanalyzer.feature.appdetail.domain.relatedapps.screenTitleRes
import sk.styk.martin.apkanalyzer.feature.appdetail.tv.components.InfoRow
import sk.styk.martin.apkanalyzer.feature.appdetail.tv.components.InfoSection
import sk.styk.martin.apkanalyzer.feature.appdetail.tv.components.InfoSectionList
import sk.styk.martin.apkanalyzer.feature.appdetail.tv.components.SectionEmpty
import sk.styk.martin.apkanalyzer.feature.appdetail.tv.components.SectionError
import sk.styk.martin.apkanalyzer.feature.appdetail.tv.components.SectionLoading
import sk.styk.martin.apkanalyzer.feature.appdetail.domain.R as DomainR

@Composable
internal fun TvRelatedAppsScreen(
    appDetailInput: AppDetailInput,
    appName: String,
    group: RelatedAppsGroup,
    onOpenApp: (PackageName) -> Unit,
    viewModel: TvRelatedAppsViewModel = hiltViewModel { factory: TvRelatedAppsViewModel.Factory ->
        factory.create(appDetailInput, group)
    },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    TvRelatedAppsContent(
        state = state,
        group = group,
        appName = appName,
        appReference = appDetailInput.iconReference,
        onAction = viewModel::onAction,
        onOpenApp = onOpenApp,
    )
}

@Composable
private fun TvRelatedAppsContent(
    state: TvRelatedAppsState,
    group: RelatedAppsGroup,
    appName: String,
    appReference: AppReference,
    onAction: (TvRelatedAppsAction) -> Unit,
    onOpenApp: (PackageName) -> Unit,
) {
    val title = stringResource(group.screenTitleRes)
    when (state) {
        TvRelatedAppsState.Loading -> SectionLoading(
            title = title,
            appName = appName,
            appReference = appReference,
        )

        TvRelatedAppsState.Error -> SectionError(
            title = title,
            appName = appName,
            appReference = appReference,
            message = stringResource(DomainR.string.related_apps_error),
            onRetry = { onAction(TvRelatedAppsAction.Retry) },
        )

        is TvRelatedAppsState.Loaded -> if (state.apps.isEmpty()) {
            SectionEmpty(
                title = title,
                appName = appName,
                appReference = appReference,
                message = stringResource(DomainR.string.related_apps_empty),
            )
        } else {
            InfoSectionList(
                title = title,
                appName = appName,
                appReference = appReference,
                sections = listOf(
                    InfoSection(
                        title = stringResource(group.listTitleRes),
                        rows = relatedAppRows(state.apps),
                    ),
                ),
                onClickRow = { row -> state.apps.firstOrNull { it.packageName.value == row.key }?.let { onOpenApp(it.packageName) } },
                leadsSomewhere = { true },
            )
        }
    }
}

@Composable
private fun relatedAppRows(apps: List<RelatedApp>): List<InfoRow> {
    val explanation = stringResource(DomainR.string.related_apps_description)
    return apps.map { app ->
        InfoRow(
            key = app.packageName.value,
            label = app.applicationName,
            value = app.packageName.value,
            explanation = explanation,
            icon = ApkAnalyzerIcons.Android,
            appIcon = AppReference.InstalledPackage(app.packageName),
        )
    }
}

@Preview(device = Devices.TV_1080p, showBackground = true, backgroundColor = 0xFF000000)
@Composable
private fun TvRelatedAppsContentPreview() {
    ApkAnalyzerTvTheme {
        TvRelatedAppsContent(
            state = TvRelatedAppsState.Loaded(
                apps = listOf(
                    RelatedApp(PackageName("android"), "Android System"),
                    RelatedApp(PackageName("com.android.dynsystem"), "Dynamic System Updates"),
                ),
            ),
            group = RelatedAppsGroup.SharedUserId,
            appName = "Settings",
            appReference = AppReference.InstalledPackage(PackageName("com.android.tv.settings")),
            onAction = {},
            onOpenApp = {},
        )
    }
}
