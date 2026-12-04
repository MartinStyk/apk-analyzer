package sk.styk.martin.apkanalyzer.feature.appdetail.tv.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Devices
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import sk.styk.martin.apkanalyzer.core.designsystem.tv.components.FilterChip
import sk.styk.martin.apkanalyzer.core.designsystem.tv.focus.RestorableFocus
import sk.styk.martin.apkanalyzer.core.designsystem.tv.focus.rememberRestorableFocus
import sk.styk.martin.apkanalyzer.core.designsystem.tv.focus.restorableFocus
import sk.styk.martin.apkanalyzer.core.designsystem.tv.modifier.bleedHorizontally
import sk.styk.martin.apkanalyzer.core.designsystem.tv.theme.ApkAnalyzerTvTheme

@Composable
internal fun <T> FilterChipRow(
    options: List<T>,
    isSelected: (T) -> Boolean,
    key: (T) -> String,
    label: @Composable (T) -> String,
    onSelect: (T) -> Unit,
    focus: RestorableFocus,
    modifier: Modifier = Modifier,
) {
    LazyRow(
        modifier = modifier.bleedHorizontally(ChipBleed),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(horizontal = ChipBleed, vertical = 4.dp),
    ) {
        items(options, key = key) { option ->
            FilterChip(
                selected = isSelected(option),
                onClick = { onSelect(option) },
                label = label(option),
                modifier = Modifier.restorableFocus(focus, key(option)),
            )
        }
    }
}

private val ChipBleed = 16.dp

@Preview(device = Devices.TV_1080p, showBackground = true, backgroundColor = 0xFF000000)
@Composable
private fun FilterChipRowPreview() {
    val options = listOf("All · 7", "Advertising · 3", "Analytics · 4", "No category · 1")
    ApkAnalyzerTvTheme {
        FilterChipRow(
            options = options,
            isSelected = { it == options.first() },
            key = { it },
            label = { it },
            onSelect = {},
            focus = rememberRestorableFocus(availableKeys = options.toSet(), defaultKey = options.first()),
            modifier = Modifier.padding(48.dp),
        )
    }
}
