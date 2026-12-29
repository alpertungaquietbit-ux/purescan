package com.quietbit.purescan.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.room.Room
import com.quietbit.purescan.data.billing.PlayBillingRepositoryImpl
import com.quietbit.purescan.data.local.MediaStorePublicStorageExporter
import com.quietbit.purescan.data.local.PureScanDao
import com.quietbit.purescan.data.local.PureScanDatabase
import com.quietbit.purescan.data.ocr.MlKitOcrService
import com.quietbit.purescan.data.pdf.PdfEngineImpl
import com.quietbit.purescan.data.repository.DocumentRepositoryImpl
import com.quietbit.purescan.data.repository.SettingsRepositoryImpl
import com.quietbit.purescan.domain.repository.BillingRepository
import com.quietbit.purescan.domain.repository.DocumentRepository
import com.quietbit.purescan.domain.repository.OcrService
import com.quietbit.purescan.domain.repository.PdfEngine
import com.quietbit.purescan.domain.repository.PublicStorageExporter
import com.quietbit.purescan.domain.repository.SettingsRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.io.File
import javax.inject.Named
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object StorageModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): PureScanDatabase =
        Room.databaseBuilder(
            context,
            PureScanDatabase::class.java,
            "purescan.db"
        )
            .addMigrations(PureScanDatabase.MIGRATION_1_2)
            .fallbackToDestructiveMigration()
            .build()

    @Provides
    fun providePureScanDao(database: PureScanDatabase): PureScanDao = database.pureScanDao()

    @Provides
    @Singleton
    fun providePreferencesDataStore(@ApplicationContext context: Context): DataStore<Preferences> =
        PreferenceDataStoreFactory.create(
            produceFile = { context.preferencesDataStoreFile("purescan_settings") }
        )

    @Provides
    @Named("pdfsDir")
    fun providePdfsDir(@ApplicationContext context: Context): File =
        File(context.filesDir, "pdfs").apply { mkdirs() }

    @Provides
    @Named("thumbnailsDir")
    fun provideThumbnailsDir(@ApplicationContext context: Context): File =
        File(context.filesDir, "thumbnails").apply { mkdirs() }

    @Provides
    @Named("pagesDir")
    fun providePagesDir(@ApplicationContext context: Context): File =
        File(context.filesDir, "pages").apply { mkdirs() }

    @Provides
    @Named("signaturesDir")
    fun provideSignaturesDir(@ApplicationContext context: Context): File =
        File(context.filesDir, "signatures").apply { mkdirs() }
}

@Module
@InstallIn(SingletonComponent::class)
abstract class BindingsModule {

    @Binds
    @Singleton
    abstract fun bindDocumentRepository(impl: DocumentRepositoryImpl): DocumentRepository

    @Binds
    @Singleton
    abstract fun bindSettingsRepository(impl: SettingsRepositoryImpl): SettingsRepository

    @Binds
    @Singleton
    abstract fun bindPdfEngine(impl: PdfEngineImpl): PdfEngine

    @Binds
    @Singleton
    abstract fun bindOcrService(impl: MlKitOcrService): OcrService

    @Binds
    @Singleton
    abstract fun bindBillingRepository(impl: PlayBillingRepositoryImpl): BillingRepository

    @Binds
    @Singleton
    abstract fun bindPublicStorageExporter(impl: MediaStorePublicStorageExporter): PublicStorageExporter
}
