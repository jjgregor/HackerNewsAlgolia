package com.algolia.api.di

import com.algolia.api.AlgoliaService
import com.algolia.api.SearchApiClient
import com.algolia.api.SearchApiClientImpl
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import retrofit2.Retrofit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class SearchApiModule {

    @Binds
    @Singleton
    abstract fun bindSearchApiClient(
        impl: SearchApiClientImpl,
    ): SearchApiClient

    companion object {
        @Provides
        @Singleton
        fun provideAlgoliaService(retrofit: Retrofit): AlgoliaService {
            return retrofit.create(AlgoliaService::class.java)
        }
    }
}
