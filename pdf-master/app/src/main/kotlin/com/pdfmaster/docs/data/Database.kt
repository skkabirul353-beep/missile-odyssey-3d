package com.pdfmaster.docs.data

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

enum class Origin { CREATED, IMPORTED }

/** A file the user can see. Exactly one of [path] (app-private copy) and [uri] (document elsewhere) is the main source. */
@Entity(tableName = "documents")
data class DocumentEntity(
    @PrimaryKey val id: String,
    val name: String,
    val mime: String,
    val path: String?,
    val uri: String?,
    val origin: Origin,
    val bytes: Long,
    val pages: Int,
    val tool: String?,
    val createdAt: Long,
    val openedAt: Long?,
    val favourite: Boolean = false,
    val trashedAt: Long? = null,
) {
    val isPdf: Boolean get() = mime == "application/pdf"
}

@Dao
interface DocumentDao {
    @Query("SELECT * FROM documents ORDER BY COALESCE(openedAt, createdAt) DESC")
    fun observeAll(): Flow<List<DocumentEntity>>

    @Query("SELECT * FROM documents WHERE trashedAt IS NULL AND mime = 'application/pdf' ORDER BY COALESCE(openedAt, createdAt) DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<DocumentEntity>>

    @Query("SELECT * FROM documents WHERE id = :id")
    suspend fun get(id: String): DocumentEntity?

    @Query("SELECT * FROM documents WHERE uri = :uri LIMIT 1")
    suspend fun byUri(uri: String): DocumentEntity?

    @Query("SELECT * FROM documents WHERE path = :path LIMIT 1")
    suspend fun byPath(path: String): DocumentEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun put(items: List<DocumentEntity>)

    @Update
    suspend fun update(item: DocumentEntity)

    @Query("UPDATE documents SET openedAt = :time WHERE id = :id")
    suspend fun touch(id: String, time: Long)

    @Query("UPDATE documents SET pages = :pages WHERE id = :id")
    suspend fun setPages(id: String, pages: Int)

    @Query("DELETE FROM documents WHERE id = :id")
    suspend fun delete(id: String)

    @Query("SELECT * FROM documents WHERE trashedAt IS NOT NULL AND trashedAt < :before")
    suspend fun trashedBefore(before: Long): List<DocumentEntity>
}

/** Index entry of an unfinished editing session. The state itself lives in a JSON file next to its pictures. */
@Entity(tableName = "projects")
data class ProjectEntity(
    @PrimaryKey val id: String,
    val kind: String,
    val title: String,
    val pageCount: Int,
    val createdAt: Long,
    val updatedAt: Long,
    val exportedAt: Long? = null,
)

@Dao
interface ProjectDao {
    @Query("SELECT * FROM projects ORDER BY updatedAt DESC")
    fun observe(): Flow<List<ProjectEntity>>

    @Query("SELECT * FROM projects WHERE id = :id")
    suspend fun get(id: String): ProjectEntity?

    @Query("SELECT id FROM projects")
    suspend fun ids(): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun put(p: ProjectEntity)

    @Query("UPDATE projects SET exportedAt = :time WHERE id = :id")
    suspend fun setExported(id: String, time: Long)

    @Query("DELETE FROM projects WHERE id = :id")
    suspend fun delete(id: String)
}

enum class JobStatus { QUEUED, RUNNING, SUCCEEDED, FAILED, CANCELLED }

@Entity(tableName = "jobs")
data class JobEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(index = true) val batchId: String,
    val position: Int,
    val tool: String,
    val title: String,
    val status: JobStatus,
    val done: Int = 0,
    val total: Int = 0,
    val error: String? = null,
    val errorDetail: String? = null,
    /** JobResult as JSON, set when the job succeeded. */
    val result: String? = null,
    val projectId: String? = null,
    val attempts: Int = 0,
    val createdAt: Long,
)

@Dao
interface JobDao {
    @Query("SELECT * FROM jobs WHERE batchId = :batchId ORDER BY position")
    fun observeBatch(batchId: String): Flow<List<JobEntity>>

    @Query("SELECT * FROM jobs WHERE status IN ('QUEUED','RUNNING') ORDER BY createdAt, position")
    fun observeActive(): Flow<List<JobEntity>>

    @Query("SELECT * FROM jobs WHERE status IN ('QUEUED','RUNNING') ORDER BY createdAt, position")
    suspend fun active(): List<JobEntity>

    @Query("SELECT * FROM jobs WHERE status = 'QUEUED' ORDER BY createdAt, position LIMIT 1")
    suspend fun next(): JobEntity?

    @Query("SELECT * FROM jobs WHERE id = :id")
    suspend fun get(id: String): JobEntity?

    @Query("SELECT * FROM jobs WHERE batchId = :batchId ORDER BY position")
    suspend fun batch(batchId: String): List<JobEntity>

    @Insert
    suspend fun insert(jobs: List<JobEntity>)

    @Query("UPDATE jobs SET status = 'RUNNING', attempts = attempts + 1, done = 0, total = 0 WHERE id = :id AND status = 'QUEUED'")
    suspend fun start(id: String): Int

    @Query("UPDATE jobs SET done = :done, total = :total WHERE id = :id AND status = 'RUNNING'")
    suspend fun progress(id: String, done: Int, total: Int)

    /** Only a running job can finish; a cancelled one stays cancelled. */
    @Query("UPDATE jobs SET status = :status, error = :error, errorDetail = :detail, result = :result WHERE id = :id AND status = 'RUNNING'")
    suspend fun finish(id: String, status: JobStatus, error: String?, detail: String?, result: String?): Int

    @Query("UPDATE jobs SET status = 'QUEUED' WHERE status = 'RUNNING'")
    suspend fun requeueRunning()

    /** A stop by the system is not the document's fault, so it does not count as an attempt. */
    @Query("UPDATE jobs SET status = 'QUEUED', attempts = MAX(0, attempts - 1) WHERE id = :id AND status = 'RUNNING'")
    suspend fun requeueStopped(id: String)

    @Query("UPDATE jobs SET status = 'CANCELLED' WHERE id = :id AND status IN ('QUEUED','RUNNING')")
    suspend fun cancel(id: String): Int

    @Query("UPDATE jobs SET status = 'QUEUED', error = NULL, errorDetail = NULL, attempts = 0 WHERE id = :id AND status IN ('FAILED','CANCELLED')")
    suspend fun retry(id: String): Int

    @Query("SELECT id FROM jobs WHERE status NOT IN ('QUEUED','RUNNING') AND createdAt < :before")
    suspend fun finishedBefore(before: Long): List<String>

    @Query("DELETE FROM jobs WHERE id IN (:ids)")
    suspend fun delete(ids: List<String>)
}

@Database(entities = [DocumentEntity::class, ProjectEntity::class, JobEntity::class], version = 1, exportSchema = true)
abstract class AppDatabase : RoomDatabase() {
    abstract fun documents(): DocumentDao
    abstract fun projects(): ProjectDao
    abstract fun jobs(): JobDao
}
