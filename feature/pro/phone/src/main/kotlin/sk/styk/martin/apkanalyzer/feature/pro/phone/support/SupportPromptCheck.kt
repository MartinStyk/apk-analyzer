package sk.styk.martin.apkanalyzer.feature.pro.phone.support

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import sk.styk.martin.apkanalyzer.core.common.coroutines.DispatcherProvider
import sk.styk.martin.apkanalyzer.core.common.coroutines.combine
import sk.styk.martin.apkanalyzer.core.common.prompt.Prompt
import sk.styk.martin.apkanalyzer.core.common.prompt.PromptCheck
import sk.styk.martin.apkanalyzer.core.common.prompt.SessionAccomplishments
import sk.styk.martin.apkanalyzer.core.common.settings.Key
import sk.styk.martin.apkanalyzer.core.common.settings.PersistenceRepository
import sk.styk.martin.apkanalyzer.core.entitlements.api.Entitlement
import sk.styk.martin.apkanalyzer.core.entitlements.api.EntitlementsRepository
import sk.styk.martin.apkanalyzer.core.featureflags.api.FeatureFlag
import sk.styk.martin.apkanalyzer.core.featureflags.api.FeatureFlagRepository
import java.time.Instant
import javax.inject.Inject

@OptIn(ExperimentalCoroutinesApi::class)
internal class SupportPromptCheck @Inject constructor(
    featureFlagRepository: FeatureFlagRepository,
    sessionAccomplishments: SessionAccomplishments,
    private val entitlementsRepository: EntitlementsRepository,
    private val persistenceRepository: PersistenceRepository,
    private val supportPromptSession: SupportPromptSession,
    private val appInstallInfo: AppInstallInfo,
    private val policy: SupportPromptPolicy,
    private val dispatcherProvider: DispatcherProvider,
) : PromptCheck {

    override val prompt = Prompt.ProSupportSheet

    override val isDue: Flow<Boolean> = combine(
        featureFlagRepository.observe(FeatureFlag.Pro),
        sessionAccomplishments.hasAccomplishment,
    ) { isProEnabled, hasAccomplishment -> isProEnabled && hasAccomplishment }
        .distinctUntilChanged()
        .flatMapLatest { isReady -> if (isReady) isDueByPolicy() else flowOf(false) }

    override suspend fun onShown() {
        val install = withContext(dispatcherProvider.io()) { appInstallInfo.read() }
        persistenceRepository.save(Key.SupportPromptShownCount, persistenceRepository[Key.SupportPromptShownCount] + 1)
        persistenceRepository.save(Key.SupportPromptLastVersion, install.versionCode)
    }

    private fun isDueByPolicy(): Flow<Boolean> = combine(
        flow { emit(appInstallInfo.read()) }.flowOn(dispatcherProvider.io()),
        entitlementsRepository.entitlements(),
        entitlementsRepository.offers(),
        persistenceRepository.observe(Key.SupportPromptShownCount),
        persistenceRepository.observe(Key.SupportPromptLastVersion),
        supportPromptSession.isPaywallShown,
    ) { install, entitlements, offers, timesShown, lastShownVersion, isPaywallShown ->
        policy.shouldShow(
            SupportPromptInput(
                now = Instant.now(),
                install = install,
                lastShownVersionCode = lastShownVersion,
                timesShown = timesShown,
                hasPro = Entitlement.Pro in entitlements,
                isPriceAvailable = offers.any { it.entitlement == Entitlement.Pro },
                isPaywallShownThisSession = isPaywallShown,
            ),
        )
    }
}
