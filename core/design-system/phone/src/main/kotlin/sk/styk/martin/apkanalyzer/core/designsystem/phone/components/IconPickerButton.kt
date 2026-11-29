package sk.styk.martin.apkanalyzer.core.designsystem.phone.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import sk.styk.martin.apkanalyzer.core.designsystem.foundation.icons.ApkAnalyzerIcons
import sk.styk.martin.apkanalyzer.core.designsystem.foundation.theme.AppTheme
import sk.styk.martin.apkanalyzer.core.designsystem.phone.theme.ApkAnalyzerTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun <T> IconPickerButton(
    imageVector: ImageVector,
    contentDescription: String,
    sheetTitle: String,
    options: List<T>,
    label: @Composable (T) -> String,
    onSelectOption: (T) -> Unit,
    modifier: Modifier = Modifier,
    supportingText: @Composable (T) -> String? = { null },
) {
    var showSheet by remember { mutableStateOf(false) }

    TooltipBox(
        positionProvider = TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Below),
        tooltip = { PlainTooltip { Text(text = contentDescription, style = AppTheme.typography.bodySmall) } },
        state = rememberTooltipState(),
        modifier = modifier,
    ) {
        IconButton(
            imageVector = imageVector,
            onClick = { if (options.size == 1) onSelectOption(options.single()) else showSheet = true },
            contentDescription = contentDescription,
        )
    }

    if (showSheet) {
        BottomSheet(onDismiss = { showSheet = false }) {
            PickerSheetContent(
                title = sheetTitle,
                options = options,
                label = label,
                supportingText = supportingText,
                onSelectOption = { option ->
                    showSheet = false
                    onSelectOption(option)
                },
            )
        }
    }
}

@Composable
private fun <T> PickerSheetContent(
    title: String,
    options: List<T>,
    label: @Composable (T) -> String,
    supportingText: @Composable (T) -> String?,
    onSelectOption: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.padding(bottom = 24.dp)) {
        Text(
            text = title,
            style = AppTheme.typography.titleMedium,
            color = AppTheme.colors.onSurface,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
        )
        Spacer(modifier = Modifier.height(4.dp))
        options.forEach { option ->
            PickerOptionRow(
                label = label(option),
                supportingText = supportingText(option),
                onClick = { onSelectOption(option) },
            )
        }
    }
}

@Composable
private fun PickerOptionRow(
    label: String,
    supportingText: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 24.dp, vertical = 12.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = label, style = AppTheme.typography.bodyLarge, color = AppTheme.colors.onSurface)
            supportingText?.let {
                Text(text = it, style = AppTheme.typography.bodySmall, color = AppTheme.colors.onSurfaceVariant)
            }
        }
        Icon(
            imageVector = ApkAnalyzerIcons.ChevronRight,
            contentDescription = null,
            tint = AppTheme.colors.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
    }
}

private val PreviewOptions = listOf("Pixel 7" to "9 Oct – 7 Nov 2026", "Galaxy S21" to "Mar 2023 – Jan 2025")

@Preview
@Composable
private fun IconPickerButtonPreview() {
    ApkAnalyzerTheme {
        IconPickerButton(
            imageVector = ApkAnalyzerIcons.OtherDevices,
            contentDescription = "History from other devices",
            sheetTitle = "History from other devices",
            options = PreviewOptions,
            label = { it.first },
            onSelectOption = {},
        )
    }
}

@Preview
@Composable
private fun IconPickerSheetPreview() {
    ApkAnalyzerTheme {
        PickerSheetContent(
            title = "History from other devices",
            options = PreviewOptions,
            label = { it.first },
            supportingText = { it.second },
            onSelectOption = {},
            modifier = Modifier.background(AppTheme.colors.surface),
        )
    }
}

@Preview
@Composable
private fun IconPickerSheetDarkPreview() {
    ApkAnalyzerTheme(isDarkTheme = true) {
        PickerSheetContent(
            title = "History from other devices",
            options = PreviewOptions,
            label = { it.first },
            supportingText = { it.second },
            onSelectOption = {},
            modifier = Modifier.background(AppTheme.colors.surface),
        )
    }
}
