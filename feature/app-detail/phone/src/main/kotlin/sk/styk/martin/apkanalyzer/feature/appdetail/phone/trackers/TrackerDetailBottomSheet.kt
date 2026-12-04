package sk.styk.martin.apkanalyzer.feature.appdetail.phone.trackers

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import sk.styk.martin.apkanalyzer.core.designsystem.foundation.icons.ApkAnalyzerIcons
import sk.styk.martin.apkanalyzer.core.designsystem.foundation.theme.AppTheme
import sk.styk.martin.apkanalyzer.core.designsystem.phone.components.BottomSheet
import sk.styk.martin.apkanalyzer.core.designsystem.phone.components.Icon
import sk.styk.martin.apkanalyzer.core.designsystem.phone.components.Text
import sk.styk.martin.apkanalyzer.core.designsystem.phone.theme.ApkAnalyzerTheme
import sk.styk.martin.apkanalyzer.core.designsystem.phone.theme.Shapes
import sk.styk.martin.apkanalyzer.core.trackers.api.DetectedTracker
import sk.styk.martin.apkanalyzer.core.trackers.api.TrackerCategory
import sk.styk.martin.apkanalyzer.core.trackers.api.explanationRes
import sk.styk.martin.apkanalyzer.core.trackers.api.labelRes
import sk.styk.martin.apkanalyzer.feature.appdetail.domain.trackers.exodusReportUrl
import sk.styk.martin.apkanalyzer.feature.appdetail.phone.R
import sk.styk.martin.apkanalyzer.feature.appdetail.phone.components.DetailField
import sk.styk.martin.apkanalyzer.core.trackers.api.R as TrackersR
import sk.styk.martin.apkanalyzer.feature.appdetail.domain.R as DomainR

@Composable
internal fun TrackerDetailBottomSheet(
    tracker: DetectedTracker,
    onOpenLink: (url: String) -> Unit,
    onCopy: (label: String, value: String) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BottomSheet(onDismiss = onDismiss, modifier = modifier) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 32.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = ApkAnalyzerIcons.Tracker,
                    tint = AppTheme.colors.primary,
                    modifier = Modifier.size(24.dp),
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = tracker.name,
                    style = AppTheme.typography.titleMedium,
                    color = AppTheme.colors.onSurface,
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = stringResource(DomainR.string.trackers_detail_categories),
                style = AppTheme.typography.titleSmall,
                color = AppTheme.colors.primary,
            )
            Spacer(modifier = Modifier.height(4.dp))
            if (tracker.categories.isEmpty()) {
                DetailField(
                    label = stringResource(TrackersR.string.trackers_category_none),
                    value = stringResource(TrackersR.string.trackers_category_none_explanation),
                    onCopy = onCopy,
                )
            }
            tracker.categories.forEach { category ->
                DetailField(
                    label = stringResource(category.labelRes),
                    value = stringResource(category.explanationRes),
                    onCopy = onCopy,
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            DetailField(
                label = stringResource(DomainR.string.trackers_detail_code),
                value = tracker.matchedSignatures.joinToString(separator = "\n") { it.trimEnd('.') },
                explanation = stringResource(DomainR.string.trackers_detail_code_explanation),
                onCopy = onCopy,
            )
            Spacer(modifier = Modifier.height(12.dp))
            if (tracker.website.isNotBlank()) {
                LinkRow(
                    text = stringResource(R.string.trackers_detail_open_website, tracker.website.displayHost()),
                    onClick = { onOpenLink(tracker.website) },
                )
            }
            LinkRow(
                text = stringResource(R.string.trackers_detail_exodus),
                onClick = { onOpenLink(tracker.exodusReportUrl) },
            )
        }
    }
}

@Composable
private fun LinkRow(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .clip(Shapes.CardShape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = 12.dp),
    ) {
        Text(
            text = text,
            style = AppTheme.typography.bodyLarge,
            color = AppTheme.colors.primary,
            modifier = Modifier.weight(1f),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Icon(
            imageVector = ApkAnalyzerIcons.OpenInNew,
            tint = AppTheme.colors.primary,
            modifier = Modifier.size(20.dp),
        )
    }
}

private fun String.displayHost(): String = substringAfter("://").substringBefore('/').removePrefix("www.")

@Preview
@Composable
private fun TrackerDetailBottomSheetPreview() {
    ApkAnalyzerTheme {
        TrackerDetailBottomSheet(
            tracker = DetectedTracker(
                id = 312,
                name = "Google AdMob",
                website = "https://admob.google.com",
                categories = listOf(TrackerCategory.Advertisement),
                matchedSignatures = listOf("com.google.android.gms.ads.AdView", "com.google.android.gms.ads.AdActivity", "com.google.ads."),
            ),
            onOpenLink = {},
            onCopy = { _, _ -> },
            onDismiss = {},
        )
    }
}

@Preview
@Composable
private fun TrackerDetailBottomSheetWithoutCategoryPreview() {
    ApkAnalyzerTheme {
        TrackerDetailBottomSheet(
            tracker = DetectedTracker(
                id = 70,
                name = "Facebook Login",
                website = "https://developers.facebook.com/docs/facebook-login",
                categories = emptyList(),
                matchedSignatures = listOf("com.facebook.login."),
            ),
            onOpenLink = {},
            onCopy = { _, _ -> },
            onDismiss = {},
        )
    }
}
