package sk.styk.martin.apkanalyzer.feature.appdetail.phone.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import sk.styk.martin.apkanalyzer.core.designsystem.foundation.icons.ApkAnalyzerIcons
import sk.styk.martin.apkanalyzer.core.designsystem.foundation.theme.AppTheme
import sk.styk.martin.apkanalyzer.core.designsystem.phone.components.Icon
import sk.styk.martin.apkanalyzer.core.designsystem.phone.components.Text
import sk.styk.martin.apkanalyzer.core.designsystem.phone.format.historyFullDate
import sk.styk.martin.apkanalyzer.core.designsystem.phone.theme.ApkAnalyzerTheme
import sk.styk.martin.apkanalyzer.feature.appdetail.api.AppDetailInput
import sk.styk.martin.apkanalyzer.feature.appdetail.api.RecordedOn
import sk.styk.martin.apkanalyzer.feature.appdetail.phone.R
import java.time.Instant
import sk.styk.martin.apkanalyzer.core.apphistory.api.R as HistoryR

@Composable
internal fun AppDetailModeFrame(
    asSeenOn: AppDetailInput.Historical?,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Column(modifier = modifier.fillMaxSize()) {
        asSeenOn?.let { AsSeenOnBar(input = it) }
        Box(modifier = Modifier.weight(1f)) {
            content()
        }
    }
}

@Composable
internal fun AsSeenOnBar(input: AppDetailInput.Historical, modifier: Modifier = Modifier) {
    var showExplanation by rememberSaveable { mutableStateOf(false) }
    val date = input.capturedAt.historyFullDate()
    val recording = when (val recordedOn = input.recordedOn) {
        RecordedOn.ThisDevice -> date
        is RecordedOn.OtherDevice -> stringResource(HistoryR.string.app_history_summary_join, date, recordedOn.deviceName)
    }
    val text = stringResource(R.string.app_history_as_seen_on, recording)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .background(AppTheme.colors.secondaryContainer)
            .semantics(mergeDescendants = true) { paneTitle = text }
            .clickable(
                onClickLabel = stringResource(R.string.app_history_as_seen_click_label),
                role = Role.Button,
                onClick = { showExplanation = true },
            )
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Icon(
            imageVector = ApkAnalyzerIcons.History,
            contentDescription = null,
            tint = AppTheme.colors.onSecondaryContainer,
            modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = text,
            style = AppTheme.typography.labelLarge,
            color = AppTheme.colors.onSecondaryContainer,
            maxLines = 2,
            modifier = Modifier.weight(1f),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Icon(
            imageVector = ApkAnalyzerIcons.Info,
            contentDescription = null,
            tint = AppTheme.colors.onSecondaryContainer,
            modifier = Modifier.size(18.dp),
        )
    }
    if (showExplanation) {
        RationaleBottomSheet(
            row = InfoRow(
                label = stringResource(R.string.app_history_as_seen_on_label),
                value = recording,
                rationale = stringResource(R.string.app_history_as_seen_on_explanation),
            ),
            onDismiss = { showExplanation = false },
        )
    }
}

internal val PreviewHistoricalInput = AppDetailInput.Historical(
    packageName = "com.spotify.music",
    snapshotId = 1,
    capturedAt = Instant.ofEpochMilli(1_773_014_400_000),
)

@Preview
@Composable
private fun AsSeenOnBarPreview() {
    ApkAnalyzerTheme {
        AsSeenOnBar(input = PreviewHistoricalInput)
    }
}

@Preview
@Composable
private fun AsSeenOnBarOtherDevicePreview() {
    ApkAnalyzerTheme {
        AsSeenOnBar(input = PreviewHistoricalInput.copy(recordedOn = RecordedOn.OtherDevice(deviceId = "pixel-6", deviceName = "Pixel 6")))
    }
}

@Preview
@Composable
private fun AsSeenOnBarDarkPreview() {
    ApkAnalyzerTheme(isDarkTheme = true) {
        AsSeenOnBar(input = PreviewHistoricalInput)
    }
}
