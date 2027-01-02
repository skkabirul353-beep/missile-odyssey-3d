package com.pdfmaster.docs.work

import android.content.Context
import android.os.SystemClock
import android.util.Log
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.pdfmaster.core.domain.AppJson
import com.pdfmaster.core.domain.DocumentProcessor
import com.pdfmaster.core.domain.ErrorCode
import com.pdfmaster.core.domain.FileNames
import com.pdfmaster.core.domain.JobContext
import com.pdfmaster.core.domain.JobResult
import com.pdfmaster.core.domain.JobSpec
import com.pdfmaster.core.domain.PdfMasterException
import com.pdfmaster.core.domain.Protection
import com.pdfmaster.core.domain.Secrets
import com.pdfmaster.core.engine.EngineProcessor
import com.pdfmaster.docs.data.DocumentRepository
import com.pdfmaster.docs.data.JobDao
import com.pdfmaster.docs.data.JobEntity
import com.pdfmaster.docs.data.JobStatus
import com.pdfmaster.docs.data.ProjectStore
import com.pdfmaster.docs.data.SettingsStore
import com.pdfmaster.docs.data.Storage
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicReference
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.cancellation.CancellationException

class NewJob(val title: String, val spec: JobSpec)

/** What one run of the queue did. [batch] is the last group of jobs that came to an end. */
data class Drained(val batch: String? = null, val ok: Int = 0, val failed: Int = 0)

/**
 * Queue of document jobs. Jobs are stored before they start and run inside WorkManager, so they survive leaving the
 * screen and are continued after the process was killed. They run one after another to keep memory use predictable.
 */
@Singleton
class JobQueue @Inject constructor(
    @ApplicationContext private val context: Context,
    private val dao: JobDao,
    private val storage: Storage,
    private val processor: DocumentProcessor,
    private val documents: DocumentRepository,
    private val projects: ProjectStore,
    private val settings: SettingsStore,
) {
    private val secrets = ConcurrentHashMap<String, Secrets>()
    private val running = ConcurrentHashMap<String, Job>()
    private val loop = Mutex()

    fun observe(batchId: String): Flow<List<JobEntity>> = dao.observeBatch(batchId)
    val active: Flow<List<JobEntity>> = dao.observeActive()

    /** Keeps passwords in memory only and returns the reference that goes into the job. */
    fun holdSecret(s: Secrets): String = UUID.randomUUID().toString().also { secrets[it] = s }

    suspend fun submit(tool: String, jobs: List<NewJob>, projectId: String? = null): String = withContext(Dispatchers.IO) {
        require(jobs.isNotEmpty())
        val batch = UUID.randomUUID().toString()
        val now = System.currentTimeMillis()
        val entities = jobs.mapIndexed { i, j ->
            val id = UUID.randomUUID().toString()
            val dir = storage.job(id).apply { mkdirs() }
            File(dir, SPEC).writeText(AppJson.encodeToString(JobSpec.serializer(), j.spec))
            JobEntity(id, batch, i, tool, j.title, JobStatus.QUEUED, projectId = projectId, createdAt = now)
        }
        dao.insert(entities)
        kick()
        batch
    }

    fun kick() {
        // Appending guarantees a run after the current one, even if that one has just found the queue empty.
        WorkManager.getInstance(context)
            .enqueueUniqueWork(WORK, ExistingWorkPolicy.APPEND_OR_REPLACE, OneTimeWorkRequestBuilder<JobWorker>().build())
    }

    suspend fun cancel(id: String) {
        dao.cancel(id)
        running[id]?.cancelAndJoin()
        storage.job(id).takeIf { dao.get(id)?.status == JobStatus.CANCELLED }?.let { File(it, CHECKPOINT).deleteRecursively() }
    }

    suspend fun cancelBatch(batchId: String) = dao.batch(batchId).asReversed().forEach { cancel(it.id) }

    suspend fun retry(id: String) {
        if (dao.retry(id) > 0) kick()
    }

    /** Called once per process start, before any worker of this process runs. */
    suspend fun recover() {
        loop.withLock { dao.requeueRunning() }
        if (dao.active().isNotEmpty()) kick()
        val old = dao.finishedBefore(System.currentTimeMillis() - 7L * 24 * 3600 * 1000)
        old.chunked(500).forEach { ids ->
            ids.forEach { storage.job(it).deleteRecursively() }
            dao.delete(ids)
        }
    }

    /** Works off the queue. Cancelling the caller (system stop) puts the current job back into the queue. */
    suspend fun drain(): Drained = loop.withLock {
        var sum = Drained()
        while (true) {
            val job = dao.next() ?: break
            if (dao.start(job.id) == 0) continue
            runOne(job.copy(attempts = job.attempts + 1))
            when (dao.get(job.id)?.status) {
                JobStatus.SUCCEEDED -> sum = sum.copy(batch = job.batchId, ok = sum.ok + 1)
                JobStatus.FAILED -> sum = sum.copy(batch = job.batchId, failed = sum.failed + 1)
                else -> {}
            }
        }
        sum
    }

    private suspend fun runOne(job: JobEntity) = coroutineScope {
        val dir = storage.job(job.id)
        val latest = AtomicReference<Pair<Int, Int>?>(null)
        val began = SystemClock.elapsedRealtime()
        val work = launch(Dispatchers.IO) {
            val me = coroutineContext[Job]!!
            var folder: File? = null
            var protection: Protection? = null
            val outcome: Result<JobResult> = try {
                // A document that crashes the app must not do so again on every start.
                if (job.attempts > MAX_ATTEMPTS) throw PdfMasterException(ErrorCode.INTERRUPTED)
                val spec = AppJson.decodeFromString(JobSpec.serializer(), File(dir, SPEC).readText())
                val secret = (spec as? JobSpec.Protect)?.let { secrets[it.secretId] ?: throw PdfMasterException(ErrorCode.SECRET_EXPIRED) }
                protection = when (spec) {
                    is JobSpec.Protect, is JobSpec.Unlock -> null
                    is JobSpec.Repair -> documents.protectionOf(File(spec.source.path))
                    else -> documents.protectionFor(EngineProcessor.sourcesOf(spec))
                }
                val out = if (spec is JobSpec.PdfToImages && !spec.zip) {
                    File(storage.library, FileNames.unique(FileNames.sanitize(spec.outputName)) { File(storage.library, it).exists() }).also { folder = it }
                } else {
                    storage.library
                }
                val ctx = JobContext(
                    outputDir = out,
                    tempDir = File(storage.temp, job.id),
                    checkpointDir = File(dir, CHECKPOINT),
                    secrets = secret,
                    checkCancelled = { me.ensureActive() },
                    progress = { d, t -> latest.set(d to t) },
                    protection = protection,
                )
                val result = runInterruptible { processor.run(spec, ctx) }
                (spec as? JobSpec.Protect)?.let { secrets.remove(it.secretId) }
                Result.success(result)
            } catch (e: CancellationException) {
                folder?.delete()
                throw e
            } catch (e: PdfMasterException) {
                // Only the category and exception types are logged, never messages that could quote a document.
                Log.w(TAG, "Job ${job.tool} failed: ${e.code} ${generateSequence(e.cause) { it.cause }.take(4).joinToString { it.javaClass.simpleName }}")
                Result.failure(e)
            } catch (e: Throwable) {
                Log.w(TAG, "Job ${job.tool} failed: ${e.javaClass.simpleName}")
                Result.failure(PdfMasterException(if (e is OutOfMemoryError) ErrorCode.OUT_OF_MEMORY else ErrorCode.PROCESSING_FAILED, cause = e))
            }
            withContext(NonCancellable) { finish(job, outcome, protection) }
            // Removes only an empty folder, left by a job that failed or was canceled.
            folder?.delete()
        }
        running[job.id] = work
        val ticker = launch {
            while (isActive) {
                delay(200)
                latest.getAndSet(null)?.let { (d, t) -> dao.progress(job.id, d, t) }
            }
        }
        try {
            work.join()
        } finally {
            ticker.cancel()
            running.remove(job.id)
            if (!coroutineContext[Job]!!.isActive) withContext(NonCancellable) {
                work.cancelAndJoin()
                // Stopped by the system, not by the user: WorkManager will start the worker again.
                // Work that ran long and starts over each time must not do so for ever, so that stop counts as an attempt.
                val resumes = File(dir, CHECKPOINT).list()?.isNotEmpty() == true
                if (!resumes && SystemClock.elapsedRealtime() - began > LONG_RUN) dao.requeueRunning() else dao.requeueStopped(job.id)
            }
        }
    }

    private suspend fun finish(job: JobEntity, outcome: Result<JobResult>, protection: Protection?) {
        val dir = storage.job(job.id)
        outcome.onSuccess { r ->
            val n = dao.finish(job.id, JobStatus.SUCCEEDED, null, null, AppJson.encodeToString(JobResult.serializer(), r))
            if (n == 0) {
                // The user cancelled in the last moment.
                r.outputs.forEach { File(it.path).delete() }
                return
            }
            documents.registerOutputs(r.outputs, job.tool, protection)
            job.projectId?.let { projects.markExported(it) }
            if (r.outputs.isNotEmpty()) settings.countFinished()
            dir.deleteRecursively()
        }.onFailure { e ->
            val p = e as PdfMasterException
            dao.finish(job.id, JobStatus.FAILED, p.code.name, p.detail, null)
        }
    }

    companion object {
        const val WORK = "document-jobs"
        const val TAG = "PdfMasterJobs"
        private const val SPEC = "spec.json"
        private const val CHECKPOINT = "checkpoint"
        private const val MAX_ATTEMPTS = 3
        private const val LONG_RUN = 3 * 60_000L
    }
}

@HiltWorker
class JobWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val queue: JobQueue,
    private val notices: JobNotices,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = coroutineScope {
        var long = false
        val announcer = launch {
            // Most jobs are done before this and never show a notification.
            delay(QUIET)
            long = true
            try {
                setForeground(notices.foreground(queue.active.first().firstOrNull { it.status == JobStatus.RUNNING }))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Android doesn't allow this while the app is in the background. The work goes on without it.
                Log.w(JobQueue.TAG, "No foreground work: ${e.javaClass.simpleName}")
                return@launch
            }
            queue.active.conflate().collect { list ->
                list.firstOrNull { it.status == JobStatus.RUNNING }?.let(notices::update)
                delay(1_000)
            }
        }
        val done = try {
            queue.drain()
        } finally {
            announcer.cancelAndJoin()
        }
        if (long) notices.finished(done)
        Result.success()
    }

    private companion object { const val QUIET = 5_000L }
}
