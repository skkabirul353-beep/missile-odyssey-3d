package com.pdfmaster.docs

import android.app.Application
import android.content.ComponentCallbacks2
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import com.pdfmaster.core.domain.Region
import com.pdfmaster.docs.data.DocumentRepository
import com.pdfmaster.docs.data.JobDao
import com.pdfmaster.docs.data.ProjectStore
import com.pdfmaster.docs.data.SettingsStore
import com.pdfmaster.docs.data.Storage
import com.pdfmaster.docs.ui.PdfSessions
import com.pdfmaster.docs.work.JobQueue
import dagger.hilt.android.HiltAndroidApp
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

@HiltAndroidApp
class PdfMasterApp : Application(), Configuration.Provider {
    @Inject lateinit var workers: HiltWorkerFactory
    @Inject lateinit var queue: JobQueue
    @Inject lateinit var jobs: JobDao
    @Inject lateinit var storage: Storage
    @Inject lateinit var documents: DocumentRepository
    @Inject lateinit var projects: ProjectStore
    @Inject lateinit var sessions: PdfSessions
    @Inject lateinit var scope: CoroutineScope
    @Inject lateinit var settings: SettingsStore

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder().setWorkerFactory(workers).setMinimumLoggingLevel(android.util.Log.WARN).build()

    override fun onCreate() {
        super.onCreate()
        scope.launch { combine(settings.defaultPaper, settings.defaultUnit) { p, u -> p to u }.collect { (p, u) -> Region.prefer(p, u) } }
        scope.launch(Dispatchers.IO) {
            queue.recover()
            val busy = jobs.active().isNotEmpty()
            storage.cleanUp(busy)
            if (!busy) projects.removeOrphans()
            documents.purgeTrash(System.currentTimeMillis() - TimeUnit.DAYS.toMillis(TRASH_DAYS))
        }
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN) sessions.trim()
    }

    companion object {
        const val TRASH_DAYS = 30L
    }
}
