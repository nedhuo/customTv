package com.nedhuo.customtv.data.local

import android.content.Context
import androidx.room.Room
import com.nedhuo.customtv.data.local.dao.*
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/**
 * Hilt module for database dependencies
 */
@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(
        @ApplicationContext context: Context
    ): CustomTvDatabase {
        return Room.databaseBuilder(
            context.applicationContext,
            CustomTvDatabase::class.java,
            CustomTvDatabase.DATABASE_NAME
        )
            .addMigrations(CustomTvDatabase.MIGRATION_1_2)
            .fallbackToDestructiveMigration()
            .build()
    }

    @Provides
    @Singleton
    fun provideVideoDao(database: CustomTvDatabase): VideoDao {
        return database.videoDao()
    }

    @Provides
    @Singleton
    fun provideCategoryDao(database: CustomTvDatabase): CategoryDao {
        return database.categoryDao()
    }

    @Provides
    @Singleton
    fun provideDownloadDao(database: CustomTvDatabase): DownloadDao {
        return database.downloadDao()
    }

    @Provides
    @Singleton
    fun providePlaybackHistoryDao(database: CustomTvDatabase): PlaybackHistoryDao {
        return database.playbackHistoryDao()
    }

    @Provides
    @Singleton
    fun provideVideoSourceDao(database: CustomTvDatabase): VideoSourceDao {
        return database.videoSourceDao()
    }
}
