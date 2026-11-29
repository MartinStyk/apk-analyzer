package sk.styk.martin.apkanalyzer.core.common.prompt

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.Multibinds
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
internal interface PromptModule {

    @Binds
    @Singleton
    fun bindPromptCoordinator(impl: PromptCoordinatorImpl): PromptCoordinator

    @Binds
    @Singleton
    fun bindSessionAccomplishments(impl: SessionAccomplishmentsImpl): SessionAccomplishments

    @Multibinds
    fun promptChecks(): Set<PromptCheck>
}
