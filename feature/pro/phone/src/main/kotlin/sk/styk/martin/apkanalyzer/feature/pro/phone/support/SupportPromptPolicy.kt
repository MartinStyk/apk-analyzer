package sk.styk.martin.apkanalyzer.feature.pro.phone.support

import java.time.Duration
import java.time.Instant
import javax.inject.Inject

private const val MAX_TIMES_SHOWN = 2
private val MIN_INSTALL_AGE = Duration.ofDays(7)

internal data class SupportPromptInput(
    val now: Instant,
    val install: InstallDetails,
    val lastShownVersionCode: Long,
    val timesShown: Int,
    val hasPro: Boolean,
    val isPriceAvailable: Boolean,
    val isPaywallShownThisSession: Boolean,
)

internal class SupportPromptPolicy @Inject constructor() {

    fun shouldShow(input: SupportPromptInput): Boolean = with(input) {
        !hasPro &&
            isPriceAvailable &&
            !isPaywallShownThisSession &&
            timesShown < MAX_TIMES_SHOWN &&
            install.versionCode > lastShownVersionCode &&
            !install.installedAt.plus(MIN_INSTALL_AGE).isAfter(now)
    }
}
