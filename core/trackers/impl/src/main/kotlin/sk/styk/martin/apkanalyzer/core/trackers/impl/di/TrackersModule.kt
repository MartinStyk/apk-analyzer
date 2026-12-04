package sk.styk.martin.apkanalyzer.core.trackers.impl.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import sk.styk.martin.apkanalyzer.core.trackers.api.TrackersRepository
import sk.styk.martin.apkanalyzer.core.trackers.impl.TrackersRepositoryImpl
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
internal interface TrackersModule {

    @Binds
    @Singleton
    fun bindTrackersRepository(impl: TrackersRepositoryImpl): TrackersRepository
}
