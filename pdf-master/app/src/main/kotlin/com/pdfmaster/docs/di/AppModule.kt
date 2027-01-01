package com.pdfmaster.docs.di

import android.content.Context
import androidx.room.Room
import com.pdfmaster.core.domain.DocumentProcessor
import com.pdfmaster.core.engine.DocumentInspector
import com.pdfmaster.core.engine.EngineProcessor
import com.pdfmaster.core.engine.OcrLanguages
import com.pdfmaster.docs.data.AppDatabase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {
    @Provides @Singleton
    fun database(@ApplicationContext c: Context): AppDatabase = Room.databaseBuilder(c, AppDatabase::class.java, "pdfmaster.db").build()

    @Provides fun documents(db: AppDatabase) = db.documents()
    @Provides fun projects(db: AppDatabase) = db.projects()
    @Provides fun jobs(db: AppDatabase) = db.jobs()

    @Provides @Singleton fun languages(@ApplicationContext c: Context) = OcrLanguages(c)
    @Provides @Singleton fun inspector(@ApplicationContext c: Context) = DocumentInspector(c)
    @Provides @Singleton fun engine(@ApplicationContext c: Context, l: OcrLanguages) = EngineProcessor(c, l)
    @Provides fun processor(e: EngineProcessor): DocumentProcessor = e

    /** Work that must outlive a screen, such as saving a project while it closes. */
    @Provides @Singleton fun appScope(): CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
}
