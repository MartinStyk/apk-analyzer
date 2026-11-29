package sk.styk.martin.apkanalyzer.feature.pro.phone.support

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import sk.styk.martin.apkanalyzer.core.common.prompt.PromptCheck

@Module
@InstallIn(SingletonComponent::class)
internal interface SupportPromptModule {

    @Binds
    @IntoSet
    fun bindSupportPromptCheck(impl: SupportPromptCheck): PromptCheck
}
