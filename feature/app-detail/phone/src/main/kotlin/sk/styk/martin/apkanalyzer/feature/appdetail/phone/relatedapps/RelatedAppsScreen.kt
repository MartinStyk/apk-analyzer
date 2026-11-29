package sk.styk.martin.apkanalyzer.feature.appdetail.phone.relatedapps

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import sk.styk.martin.apkanalyzer.core.common.model.PackageName
import sk.styk.martin.apkanalyzer.core.designsystem.foundation.icons.ApkAnalyzerIcons
import sk.styk.martin.apkanalyzer.core.designsystem.foundation.theme.AppTheme
import sk.styk.martin.apkanalyzer.core.designsystem.phone.components.AppRow
import sk.styk.martin.apkanalyzer.core.designsystem.phone.components.Icon
import sk.styk.martin.apkanalyzer.core.designsystem.phone.components.ListSectionHeader
import sk.styk.martin.apkanalyzer.core.designsystem.phone.components.Text
import sk.styk.martin.apkanalyzer.core.designsystem.phone.lazylist.itemsPositioned
import sk.styk.martin.apkanalyzer.core.designsystem.phone.theme.ApkAnalyzerTheme
import sk.styk.martin.apkanalyzer.feature.appdetail.api.AppDetailInput
import sk.styk.martin.apkanalyzer.feature.appdetail.domain.SectionErrorReason
import sk.styk.martin.apkanalyzer.feature.appdetail.domain.relatedapps.RelatedApp
import sk.styk.martin.apkanalyzer.feature.appdetail.domain.relatedapps.RelatedAppsGroup
import sk.styk.martin.apkanalyzer.feature.appdetail.domain.relatedapps.listTitleRes
import sk.styk.martin.apkanalyzer.feature.appdetail.domain.relatedapps.screenTitleRes
import sk.styk.martin.apkanalyzer.feature.appdetail.phone.R
import sk.styk.martin.apkanalyzer.feature.appdetail.phone.components.AppDetailSectionScaffold
import sk.styk.martin.apkanalyzer.feature.appdetail.phone.components.SectionError
import sk.styk.martin.apkanalyzer.feature.appdetail.phone.components.SectionLoading
import sk.styk.martin.apkanalyzer.feature.appdetail.domain.R as DomainR

@Composable
internal fun RelatedAppsScreen(
    appDetailInput: AppDetailInput,
    appName: String,
    group: RelatedAppsGroup,
    onBack: () -> Unit,
    onOpenApp: (PackageName) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: RelatedAppsViewModel = hiltViewModel { factory: RelatedAppsViewModel.Factory ->
        factory.create(appDetailInput, group)
    },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                RelatedAppsEvent.NavigateBack -> onBack()
                RelatedAppsEvent.ShowCopiedFeedback -> Toast.makeText(context, R.string.general_info_copied, Toast.LENGTH_SHORT).show()
            }
        }
    }

    RelatedAppsContent(
        state = state,
        group = group,
        appName = appName,
        onAction = viewModel::onAction,
        onOpenApp = onOpenApp,
        modifier = modifier,
    )
}

@Composable
private fun RelatedAppsContent(
    state: RelatedAppsState,
    group: RelatedAppsGroup,
    appName: String,
    onAction: (RelatedAppsAction) -> Unit,
    onOpenApp: (PackageName) -> Unit,
    modifier: Modifier = Modifier,
) {
    AppDetailSectionScaffold(
        title = stringResource(group.screenTitleRes),
        appName = appName,
        onBack = { onAction(RelatedAppsAction.Back) },
        modifier = modifier,
    ) {
        when (state) {
            RelatedAppsState.Loading -> SectionLoading()

            is RelatedAppsState.Error -> SectionError(
                reason = state.reason,
                loadFailedMessage = stringResource(DomainR.string.related_apps_error),
                onRetry = { onAction(RelatedAppsAction.Retry) },
            )

            is RelatedAppsState.Loaded -> if (state.apps.isEmpty()) {
                EmptyRelatedApps()
            } else {
                RelatedAppsList(
                    title = stringResource(group.listTitleRes),
                    explanation = if (group is RelatedAppsGroup.SharedUserId) {
                        stringResource(DomainR.string.general_info_rationale_shared_user_id)
                    } else {
                        null
                    },
                    apps = state.apps,
                    onOpenApp = onOpenApp,
                    onCopy = { label, value -> onAction(RelatedAppsAction.CopyValue(label, value)) },
                )
            }
        }
    }
}

@Composable
private fun RelatedAppsList(
    title: String,
    explanation: String?,
    apps: List<RelatedApp>,
    onOpenApp: (PackageName) -> Unit,
    onCopy: (label: String, value: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
        modifier = modifier.fillMaxSize(),
    ) {
        item(key = HEADER_KEY) {
            Column {
                if (explanation != null) {
                    Text(
                        text = explanation,
                        style = AppTheme.typography.bodyMedium,
                        color = AppTheme.colors.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
                    )
                }
                ListSectionHeader(
                    title = title,
                    explanation = stringResource(DomainR.string.related_apps_description),
                    topPadding = if (explanation != null) 16.dp else 4.dp,
                )
            }
        }
        itemsPositioned(items = apps, key = { _, app -> app.packageName.value }) { position, app ->
            AppRow(
                packageName = app.packageName,
                applicationName = app.applicationName,
                onClick = { onOpenApp(app.packageName) },
                onLongClick = { onCopy(app.applicationName, app.packageName.value) },
                position = position,
                trailingContent = {
                    Icon(
                        imageVector = ApkAnalyzerIcons.ChevronRight,
                        contentDescription = null,
                        tint = AppTheme.colors.onSurfaceVariant,
                    )
                },
            )
        }
    }
}

@Composable
private fun EmptyRelatedApps(modifier: Modifier = Modifier) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .fillMaxSize()
            .padding(32.dp),
    ) {
        Text(
            text = stringResource(DomainR.string.related_apps_empty),
            style = AppTheme.typography.bodyLarge,
            color = AppTheme.colors.onBackground,
            textAlign = TextAlign.Center,
        )
    }
}

private const val HEADER_KEY = "header"

@Preview
@Composable
private fun RelatedAppsLoadedPreview() {
    ApkAnalyzerTheme {
        RelatedAppsContent(
            state = RelatedAppsState.Loaded(
                apps = listOf(
                    RelatedApp(PackageName("android"), "Android System"),
                    RelatedApp(PackageName("com.android.dynsystem"), "Dynamic System Updates"),
                    RelatedApp(PackageName("com.android.location.fused"), "Fused Location"),
                ),
            ),
            group = RelatedAppsGroup.SharedUserId,
            appName = "Settings",
            onAction = {},
            onOpenApp = {},
        )
    }
}

@Preview
@Composable
private fun RelatedAppsEmptyPreview() {
    ApkAnalyzerTheme {
        RelatedAppsContent(
            state = RelatedAppsState.Loaded(apps = listOf()),
            group = RelatedAppsGroup.Certificate("30:1A:A3"),
            appName = "Settings",
            onAction = {},
            onOpenApp = {},
        )
    }
}

@Preview
@Composable
private fun RelatedAppsErrorPreview() {
    ApkAnalyzerTheme {
        RelatedAppsContent(
            state = RelatedAppsState.Error(SectionErrorReason.LoadFailed),
            group = RelatedAppsGroup.SharedUserId,
            appName = "Settings",
            onAction = {},
            onOpenApp = {},
        )
    }
}
