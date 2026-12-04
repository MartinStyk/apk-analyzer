package sk.styk.martin.apkanalyzer.core.designsystem.foundation.format

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

fun Instant.localizedDate(style: FormatStyle, locale: Locale = Locale.getDefault()): String = DateTimeFormatter
    .ofLocalizedDate(style)
    .withLocale(locale)
    .withZone(ZoneId.systemDefault())
    .format(this)

fun Instant.localizedDateTime(
    dateStyle: FormatStyle,
    timeStyle: FormatStyle,
    locale: Locale = Locale.getDefault(),
): String = DateTimeFormatter
    .ofLocalizedDateTime(dateStyle, timeStyle)
    .withLocale(locale)
    .withZone(ZoneId.systemDefault())
    .format(this)
