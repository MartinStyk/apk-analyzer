package sk.styk.martin.apkanalyzer.core.common.engagement

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.Multibinds
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
internal interface EngagementModule {

    @Binds
    @Singleton
    fun bindSessionAccomplishments(impl: SessionAccomplishmentsImpl): SessionAccomplishments

    @Binds
    @Singleton
    fun bindEngagementPromptCoordinator(impl: EngagementPromptCoordinatorImpl): EngagementPromptCoordinator

    @Multibinds
    fun engagementPrompts(): Map<EngagementPromptId, EngagementPrompt>
}
