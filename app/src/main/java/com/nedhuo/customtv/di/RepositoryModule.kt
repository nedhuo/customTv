package com.nedhuo.customtv.di

import com.nedhuo.customtv.data.repository.VideoRepositoryImpl
import com.nedhuo.customtv.data.repository.VideoSourceRepositoryImpl
import com.nedhuo.customtv.domain.repository.VideoRepository
import com.nedhuo.customtv.domain.repository.VideoSourceRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/**
 * Hilt module for repository bindings
 */
@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    @Singleton
    abstract fun bindVideoRepository(
        impl: VideoRepositoryImpl
    ): VideoRepository

    @Binds
    @Singleton
    abstract fun bindVideoSourceRepository(
        impl: VideoSourceRepositoryImpl
    ): VideoSourceRepository
}
