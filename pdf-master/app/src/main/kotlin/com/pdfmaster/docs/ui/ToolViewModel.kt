package com.pdfmaster.docs.ui

import android.app.Activity
import android.net.Uri
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pdfmaster.core.domain.AppJson
import com.pdfmaster.core.domain.CompressionSettings
import com.pdfmaster.core.domain.DocumentInfo
import com.pdfmaster.core.domain.DocumentPermissions
import com.pdfmaster.core.domain.ErrorCode
import com.pdfmaster.core.domain.FormInfo
import com.pdfmaster.core.domain.JobContext
import com.pdfmaster.core.domain.JobSpec
import com.pdfmaster.core.domain.PdfMasterException
import com.pdfmaster.core.domain.PrintScale
import com.pdfmaster.core.domain.Secrets
import com.pdfmaster.core.domain.SizePt
import com.pdfmaster.core.engine.EngineProcessor
import com.pdfmaster.core.engine.OcrLanguages
import com.pdfmaster.docs.data.DocumentEntity
import com.pdfmaster.docs.data.DocumentRepository
import com.pdfmaster.docs.data.ProjectStore
import com.pdfmaster.docs.data.SettingsStore
import com.pdfmaster.docs.data.Storage
import com.pdfmaster.docs.data.WorkingDoc
import com.pdfmaster.docs.work.JobQueue
import com.pdfmaster.docs.work.NewJob
import com.pdfmaster.docs.work.Printing
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.File
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer

/** What is needed before a tool can work with a document. */
sealed interface Gate {
    data object Pick : Gate
    data object Loading : Gate
    data class Password(val docId: String, val name: String, val owner: Boolean, val error: String?) : Gate
    data class Failed(val message: UserMessage) : Gate
    data class Ready(val doc: WorkingDoc, val sizes: List<SizePt>) : Gate
}

/** Settings of a tool: survive rotation and process death, and are remembered for the next use. */
@Stable
class Form<T>(initial: T, private val store: (T) -> Unit) {
    private var state by mutableStateOf(initial)
    var touched = false
        private set
    var value: T
        get() = state
        set(v) {
            touched = true
            state = v
            store(v)
        }

    internal fun recall(v: T) {
        if (!touched) state = v
    }

    fun update(change: (T) -> T) {
        value = change(value)
    }
}

@HiltViewModel
class ToolViewModel @Inject constructor(
    private val saved: SavedStateHandle,
    val documents: DocumentRepository,
    private val queue: JobQueue,
    private val settings: SettingsStore,
    private val sessions: PdfSessions,
    private val engine: EngineProcessor,
    private val languages: OcrLanguages,
    private val projects: ProjectStore,
    private val storage: Storage,
) : ViewModel() {
    val tool: Tool = Tool.of(saved["tool"]) ?: Tool.ORGANIZE
    var gate by mutableStateOf<Gate>(Gate.Loading)
        private set
    var busy by mutableStateOf(false)
        private set
    var message by mutableStateOf<UserMessage?>(null)
    val recent: StateFlow<List<DocumentEntity>> = documents.recent(30).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    private var need: (DocumentPermissions) -> Boolean = { true }
    private var opening: Job? = null
    private val forms = HashMap<String, Form<*>>()

    /** Document this tool was started with, if any. */
    val startDocument: String? get() = saved["doc"]

    init {
        val doc: String? = saved["doc"]
        // A damaged file must not be opened the normal way first.
        if (doc != null && tool != Tool.REPAIR) open(doc) else gate = Gate.Pick
    }

    /** Permission the document's author must have granted for this tool. */
    fun require(check: (DocumentPermissions) -> Boolean) {
        need = check
        (gate as? Gate.Ready)?.let { g -> if (!check(g.doc.permissions)) gate = Gate.Password(g.doc.docId, g.doc.name, true, null) }
    }

    fun pick(uri: Uri) {
        opening?.cancel()
        gate = Gate.Loading
        opening = viewModelScope.launch {
            attempt(onError = { gate = Gate.Failed(Errors.describe(it)) }) { load(documents.importPdf(uri).id, null) }
        }
    }

    fun open(docId: String, password: String? = null) {
        opening?.cancel()
        gate = Gate.Loading
        opening = viewModelScope.launch { load(docId, password) }
    }

    fun changeDocument() {
        opening?.cancel()
        saved["doc"] = null
        gate = Gate.Pick
    }

    private suspend fun load(docId: String, password: String?) {
        val name = documents.get(docId)?.name.orEmpty()
        try {
            val doc = documents.prepare(docId, password)
            saved["doc"] = docId
            gate = if (!need(doc.permissions)) {
                Gate.Password(docId, name, true, if (password != null) "This password doesn’t give full access." else null)
            } else {
                Gate.Ready(doc, sessions.sizes(doc.file))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: PdfMasterException) {
            gate = when (e.code) {
                ErrorCode.PASSWORD_REQUIRED -> Gate.Password(docId, name, false, null)
                ErrorCode.WRONG_PASSWORD -> Gate.Password(docId, name, false, if (password != null) "Wrong password. Try again." else null)
                else -> Gate.Failed(Errors.describe(e))
            }
        } catch (e: Exception) {
            gate = Gate.Failed(Errors.describe(e))
        }
    }

    @Suppress("UNCHECKED_CAST")
    fun <T> form(key: String, serializer: KSerializer<T>, default: T, remember: Boolean = true): Form<T> = forms.getOrPut(key) {
        val restored = saved.get<String>("form_$key")?.let { runCatching { AppJson.decodeFromString(serializer, it) }.getOrNull() }
        Form(restored ?: default) { saved["form_$key"] = AppJson.encodeToString(serializer, it) }.also { f ->
            if (restored == null && remember) viewModelScope.launch { settings.recall(key, serializer)?.let { f.recall(it) } }
        }
    } as Form<T>

    fun <T> remember(key: String, serializer: KSerializer<T>, value: T) {
        viewModelScope.launch { settings.remember(key, serializer, value) }
    }

    fun holdSecret(s: Secrets): String = queue.holdSecret(s)
    val installedLanguages: List<String> get() = languages.installed()

    suspend fun fields(doc: WorkingDoc): Result<FormInfo> = try { Result.success(documents.form(doc.file)) } catch (e: PdfMasterException) { Result.failure(e) }

    /** The document exactly as it would be saved, in a private folder the caller removes. Null when that fails. */
    suspend fun tryFill(doc: WorkingDoc, values: Map<String, List<String>>): File? = withContext(Dispatchers.IO) {
        val me = coroutineContext
        val dir = storage.tempDir()
        try {
            runInterruptible { File(engine.run(JobSpec.FillForm(doc.source, values, false, "preview"), JobContext(dir, File(dir, "work"), dir, checkCancelled = { me.ensureActive() })).outputs.single().path) }
        } catch (e: CancellationException) {
            dir.deleteRecursively()
            throw e
        } catch (_: Exception) {
            dir.deleteRecursively()
            null
        }
    }

    /** Opens Android's print window. */
    fun print(activity: Activity, doc: WorkingDoc, sizes: List<SizePt>, scale: PrintScale) {
        runCatching { Printing.start(activity, engine, storage.tempDir(), doc.file, doc.baseName, sizes, scale) { message = Errors.describe(it) } }
            .onFailure { message = UserMessage("Printing isn’t available", "This device can’t open the print window.") }
    }

    suspend fun info(doc: WorkingDoc): DocumentInfo? = runCatching { documents.info(doc) }.getOrNull()

    suspend fun estimate(doc: WorkingDoc, s: CompressionSettings): Long? = withContext(Dispatchers.IO) {
        val me = coroutineContext
        val temp = storage.tempDir()
        try {
            runInterruptible { engine.estimateCompressed(doc.file, s, JobContext(temp, temp, temp, checkCancelled = { me.ensureActive() })) }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        } finally {
            temp.deleteRecursively()
        }
    }

    fun submit(jobs: List<NewJob>, started: (String) -> Unit) = run(started) { queue.submit(tool.name, jobs) }
    fun submit(job: NewJob, started: (String) -> Unit) = submit(listOf(job), started)

    /** Runs a short action with a busy flag and shows failures as a dialog. */
    fun <T> run(done: (T) -> Unit, block: suspend () -> T) {
        if (busy) return
        busy = true
        viewModelScope.launch {
            try {
                attempt(onError = { message = Errors.describe(it) }) { done(block()) }
            } finally {
                busy = false
            }
        }
    }

    private suspend fun attempt(onError: (Throwable) -> Unit, block: suspend () -> Unit) = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        onError(e)
    }

    /** Private copy of a picture used as watermark. Kept until no job needs it any more. */
    suspend fun adoptPicture(uri: Uri) = projects.addImage("stamps", uri)
    val projectList: Flow<List<com.pdfmaster.docs.data.ProjectEntity>> = projects.projects
}
