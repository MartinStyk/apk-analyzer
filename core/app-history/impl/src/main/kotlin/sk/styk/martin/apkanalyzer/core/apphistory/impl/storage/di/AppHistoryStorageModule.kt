package sk.styk.martin.apkanalyzer.core.apphistory.impl.storage.di

import android.content.Context
import androidx.room.Room
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import sk.styk.martin.apkanalyzer.core.apphistory.impl.storage.database.APP_HISTORY_DATABASE_NAME
import sk.styk.martin.apkanalyzer.core.apphistory.impl.storage.database.AppHistoryDatabase
import sk.styk.martin.apkanalyzer.core.apphistory.impl.storage.database.AppHistoryGateDao
import sk.styk.martin.apkanalyzer.core.apphistory.impl.storage.database.AppHistoryReadDao
import sk.styk.martin.apkanalyzer.core.apphistory.impl.storage.database.AppHistoryWriteDao
import sk.styk.martin.apkanalyzer.core.apphistory.impl.storage.database.withAppHistoryMigrations
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
internal class AppHistoryStorageModule {
    @Provides
    @Singleton
    fun provideAppHistoryDatabase(@ApplicationContext context: Context): AppHistoryDatabase =
        Room.databaseBuilder(context, AppHistoryDatabase::class.java, APP_HISTORY_DATABASE_NAME).withAppHistoryMigrations().build()

    @Provides
    fun provideAppHistoryGateDao(database: AppHistoryDatabase): AppHistoryGateDao = database.appHistoryGateDao()

    @Provides
    fun provideAppHistoryWriteDao(database: AppHistoryDatabase): AppHistoryWriteDao = database.appHistoryWriteDao()

    @Provides
    fun provideAppHistoryReadDao(database: AppHistoryDatabase): AppHistoryReadDao = database.appHistoryReadDao()
}
