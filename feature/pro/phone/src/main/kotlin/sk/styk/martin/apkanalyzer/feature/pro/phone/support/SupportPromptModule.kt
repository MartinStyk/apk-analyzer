package sk.styk.martin.apkanalyzer.feature.pro.phone.support

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoMap
import sk.styk.martin.apkanalyzer.core.common.engagement.EngagementPrompt
import sk.styk.martin.apkanalyzer.core.common.engagement.EngagementPromptId
import sk.styk.martin.apkanalyzer.core.common.engagement.EngagementPromptKey

@Module
@InstallIn(SingletonComponent::class)
internal interface SupportPromptModule {

    @Binds
    @IntoMap
    @EngagementPromptKey(EngagementPromptId.Support)
    fun bindSupportEngagementPrompt(impl: SupportEngagementPrompt): EngagementPrompt
}
