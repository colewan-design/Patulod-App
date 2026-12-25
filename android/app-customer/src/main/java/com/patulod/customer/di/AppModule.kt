package com.patulod.customer.di

import android.content.Context
import com.patulod.core.auth.Session
import com.patulod.core.database.AppPreferences
import com.patulod.core.database.ErrandCache
import com.patulod.core.database.PatulodDatabase
import com.patulod.core.realtime.Live
import com.patulod.feature.photos.ErrandPhotoLoader
import com.patulod.customer.BuildConfig
import com.patulod.customer.update.AppUpdates
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Qualifier
import javax.inject.Singleton

/** Passenger rides, behind the RIDES_ENABLED build flag. */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class RidesEnabled

/** One of each for the whole process. */
@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun session(@ApplicationContext context: Context): Session =
        Session(context, BuildConfig.API_BASE_URL, appLabel = "KomyuterCustomer")

    @Provides
    @Singleton
    fun live(session: Session): Live = Live(session, BuildConfig.API_BASE_URL)

    @Provides
    @Singleton
    fun database(@ApplicationContext context: Context): PatulodDatabase = PatulodDatabase.create(context)

    @Provides
    @Singleton
    fun errandCache(database: PatulodDatabase): ErrandCache = ErrandCache(database.cachedErrands())

    @Provides
    @Singleton
    fun preferences(@ApplicationContext context: Context): AppPreferences = AppPreferences(context)

    @Provides
    @Singleton
    fun photoLoader(session: Session): ErrandPhotoLoader = ErrandPhotoLoader(session)

    @Provides
    @Singleton
    fun updates(@ApplicationContext context: Context): AppUpdates =
        AppUpdates(context, BuildConfig.API_BASE_URL, installed = BuildConfig.VERSION_CODE, enabled = BuildConfig.SELF_UPDATE)

    @Provides
    @RidesEnabled
    fun ridesEnabled(): Boolean = BuildConfig.RIDES_ENABLED
}
