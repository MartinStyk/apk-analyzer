package sk.styk.martin.apkanalyzer.feature.whatchanged.phone

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import sk.styk.martin.apkanalyzer.core.designsystem.foundation.icons.ApkAnalyzerIcons
import sk.styk.martin.apkanalyzer.core.designsystem.foundation.theme.AppTheme
import sk.styk.martin.apkanalyzer.core.designsystem.phone.components.BottomSheet
import sk.styk.martin.apkanalyzer.core.designsystem.phone.components.Icon
import sk.styk.martin.apkanalyzer.core.designsystem.phone.components.Text
import sk.styk.martin.apkanalyzer.core.designsystem.phone.theme.ApkAnalyzerTheme

@Composable
internal fun WhatChangedHowItWorksSheet(onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    BottomSheet(onDismiss = onDismiss, modifier = modifier) {
        HowItWorksContent()
    }
}

@Composable
private fun HowItWorksContent(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp)
            .padding(bottom = 32.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = ApkAnalyzerIcons.History,
                tint = AppTheme.colors.primary,
                modifier = Modifier.size(24.dp),
            )
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = stringResource(R.string.what_changed_how_it_works_title),
                style = AppTheme.typography.titleMedium,
                color = AppTheme.colors.onSurface,
                modifier = Modifier.semantics { heading() },
            )
        }
        Spacer(modifier = Modifier.height(20.dp))
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Topic(title = R.string.what_changed_how_recorded_title, body = R.string.what_changed_how_recorded_body)
            Topic(title = R.string.what_changed_how_checks_title, body = R.string.what_changed_how_checks_body)
            Topic(title = R.string.what_changed_section_attention, body = R.string.what_changed_attention_explanation)
            Topic(title = R.string.what_changed_section_changed_apps, body = R.string.what_changed_how_changed_apps_body)
        }
    }
}

@Composable
private fun Topic(
    @StringRes title: Int,
    @StringRes body: Int,
    modifier: Modifier = Modifier,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = modifier) {
        Text(
            text = stringResource(title),
            style = AppTheme.typography.titleSmall,
            color = AppTheme.colors.onSurface,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            text = stringResource(body),
            style = AppTheme.typography.bodyMedium,
            color = AppTheme.colors.onSurfaceVariant,
        )
    }
}

@Preview
@Composable
private fun HowItWorksContentPreview() {
    ApkAnalyzerTheme {
        HowItWorksContent(modifier = Modifier.background(AppTheme.colors.surface).padding(top = 24.dp))
    }
}

@Preview
@Composable
private fun HowItWorksContentDarkPreview() {
    ApkAnalyzerTheme(isDarkTheme = true) {
        HowItWorksContent(modifier = Modifier.background(AppTheme.colors.surface).padding(top = 24.dp))
    }
}
