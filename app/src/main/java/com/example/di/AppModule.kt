package com.example.di

import android.content.Context
import androidx.room.Room
import com.example.data.auth.AndroidSecurePreferencesFactory
import com.example.data.auth.CredentialStore
import com.example.data.auth.CredentialVault
import com.example.data.auth.SecurePreferencesFactory
import com.example.data.local.BookmarkDao
import com.example.data.local.CachedPayloadDao
import com.example.data.local.DownloadedPdfDao
import com.example.data.local.RamaDatabase
import com.example.data.local.ReadHistoryDao
import com.example.data.local.SearchHistoryDao
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class AuthModule {
    @Binds
    @Singleton
    abstract fun bindCredentialStore(impl: CredentialVault): CredentialStore

    @Binds
    @Singleton
    abstract fun bindSecurePreferencesFactory(impl: AndroidSecurePreferencesFactory): SecurePreferencesFactory
}

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): RamaDatabase =
        Room.databaseBuilder(context, RamaDatabase::class.java, "rama_unimal.db")
            .fallbackToDestructiveMigration(dropAllTables = false)
            .build()

    @Provides fun provideBookmarkDao(db: RamaDatabase): BookmarkDao = db.bookmarkDao()
    @Provides fun provideDownloadedPdfDao(db: RamaDatabase): DownloadedPdfDao = db.downloadedPdfDao()
    @Provides fun provideReadHistoryDao(db: RamaDatabase): ReadHistoryDao = db.readHistoryDao()
    @Provides fun provideSearchHistoryDao(db: RamaDatabase): SearchHistoryDao = db.searchHistoryDao()
    @Provides fun provideCachedPayloadDao(db: RamaDatabase): CachedPayloadDao = db.cachedPayloadDao()
}
