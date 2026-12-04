package sk.styk.martin.apkanalyzer.feature.appdetail.phone.trackers

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import sk.styk.martin.apkanalyzer.core.designsystem.foundation.icons.ApkAnalyzerIcons
import sk.styk.martin.apkanalyzer.core.designsystem.foundation.theme.AppTheme
import sk.styk.martin.apkanalyzer.core.designsystem.phone.components.Icon
import sk.styk.martin.apkanalyzer.core.designsystem.phone.components.Tag
import sk.styk.martin.apkanalyzer.core.designsystem.phone.components.Text
import sk.styk.martin.apkanalyzer.core.designsystem.phone.theme.ApkAnalyzerTheme
import sk.styk.martin.apkanalyzer.core.designsystem.phone.theme.Shapes
import sk.styk.martin.apkanalyzer.core.trackers.api.DetectedTracker
import sk.styk.martin.apkanalyzer.core.trackers.api.TrackerCategory
import sk.styk.martin.apkanalyzer.core.trackers.api.labelRes
import sk.styk.martin.apkanalyzer.feature.appdetail.domain.R as DomainR

@Composable
internal fun TrackerRow(
    tracker: DetectedTracker,
    onClick: () -> Unit,
    onCopy: (label: String, value: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val copyLabel = stringResource(DomainR.string.trackers_title)
    Row(
        verticalAlignment = Alignment.Top,
        modifier = modifier
            .fillMaxWidth()
            .clip(Shapes.CardShape)
            .background(AppTheme.colors.surface)
            .combinedClickable(
                onClick = onClick,
                onLongClick = { onCopy(copyLabel, tracker.name) },
            )
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Icon(
            imageVector = ApkAnalyzerIcons.Tracker,
            tint = AppTheme.colors.primary,
            modifier = Modifier.size(24.dp),
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = tracker.name,
                style = AppTheme.typography.titleSmall,
                color = AppTheme.colors.onBackground,
                modifier = Modifier.padding(top = 2.dp),
            )
            if (tracker.categories.isNotEmpty()) {
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    tracker.categories.forEach { category ->
                        Tag(text = stringResource(category.labelRes))
                    }
                }
            }
        }
    }
}

@Preview
@Composable
private fun TrackerRowPreview() {
    ApkAnalyzerTheme {
        TrackerRow(
            tracker = DetectedTracker(
                id = 67,
                name = "AppsFlyer",
                website = "https://www.appsflyer.com/",
                categories = listOf(TrackerCategory.Advertisement, TrackerCategory.Analytics, TrackerCategory.Profiling),
                matchedSignatures = listOf("com.appsflyer."),
            ),
            onClick = {},
            onCopy = { _, _ -> },
            modifier = Modifier.padding(16.dp),
        )
    }
}

@Preview
@Composable
private fun TrackerRowWithoutCategoryPreview() {
    ApkAnalyzerTheme {
        TrackerRow(
            tracker = DetectedTracker(
                id = 70,
                name = "Facebook Login",
                website = "https://developers.facebook.com/docs/facebook-login",
                categories = emptyList(),
                matchedSignatures = listOf("com.facebook.login."),
            ),
            onClick = {},
            onCopy = { _, _ -> },
            modifier = Modifier.padding(16.dp),
        )
    }
}
