package sk.styk.martin.apkanalyzer.core.common.review

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import sk.styk.martin.apkanalyzer.core.common.prompt.Prompt
import sk.styk.martin.apkanalyzer.core.common.prompt.PromptCheck
import sk.styk.martin.apkanalyzer.core.common.settings.Key
import sk.styk.martin.apkanalyzer.core.common.settings.PersistenceRepository
import javax.inject.Inject

private const val QUALIFIED_SESSION_THRESHOLD = 2

internal class ReviewPromptCheck @Inject constructor(private val persistenceRepository: PersistenceRepository) : PromptCheck {

    override val prompt = Prompt.PlayReview

    override val isDue: Flow<Boolean> = combine(
        persistenceRepository.observe(Key.AppDetailQualifiedSessionCount),
        persistenceRepository.observe(Key.ReviewFlowRequested),
    ) { qualifiedSessions, alreadyRequested ->
        !alreadyRequested && qualifiedSessions >= QUALIFIED_SESSION_THRESHOLD
    }

    override suspend fun onShown() = persistenceRepository.save(Key.ReviewFlowRequested, true)
}
