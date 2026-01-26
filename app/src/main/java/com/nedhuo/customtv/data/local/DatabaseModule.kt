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
            .addMigrations(
                CustomTvDatabase.MIGRATION_1_2,
                CustomTvDatabase.MIGRATION_2_3,
                CustomTvDatabase.MIGRATION_3_4,
                CustomTvDatabase.MIGRATION_4_5
            )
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
    fun provideTvBoxSourceDao(database: CustomTvDatabase): TvBoxSourceDao {
        return database.tvBoxSourceDao()
    }

    @Provides
    @Singleton
    fun provideSiteDao(database: CustomTvDatabase): SiteDao {
        return database.siteDao()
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
}
