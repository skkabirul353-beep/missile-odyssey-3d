package com.pdfmaster.docs.work

import android.Manifest
import android.app.ActivityManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.ForegroundInfo
import com.pdfmaster.docs.MainActivity
import com.pdfmaster.docs.R
import com.pdfmaster.docs.data.JobEntity
import com.pdfmaster.docs.ui.Tool
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/** Notifications about long jobs. They name the tool but never the document, because a lock screen is public. */
@Singleton
class JobNotices @Inject constructor(@ApplicationContext private val context: Context) {
    private val manager = NotificationManagerCompat.from(context)

    private fun channels() = manager.createNotificationChannelsCompat(
        listOf(
            NotificationChannelCompat.Builder(RUNNING, NotificationManagerCompat.IMPORTANCE_LOW).setName("Work in progress").setDescription("Shows that a long job is still running").setShowBadge(false).build(),
            NotificationChannelCompat.Builder(FINISHED, NotificationManagerCompat.IMPORTANCE_DEFAULT).setName("Finished files").setDescription("Tells when a long job is done").build(),
        ),
    )

    private fun base(channel: String, batch: String?) = NotificationCompat.Builder(context, channel)
        .setSmallIcon(R.drawable.ic_notify)
        .setContentIntent(
            PendingIntent.getActivity(
                context, 0, Intent(context, MainActivity::class.java).setAction(SHOW_JOB).putExtra(BATCH, batch),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            ),
        )

    private fun progress(job: JobEntity?) = base(RUNNING, job?.batchId)
        .setContentTitle(job?.let { Tool.of(it.tool)?.title } ?: "Working on your document")
        .setContentText(if (job != null && job.total > 1) "${job.done} of ${job.total}" else "Your file is being created")
        .setProgress(job?.total ?: 0, job?.done ?: 0, (job?.total ?: 0) == 0)
        .setOngoing(true).setOnlyAlertOnce(true).setCategory(NotificationCompat.CATEGORY_PROGRESS).build()

    /** Tells Android that this work was started by the user and has to go on while another app is open. */
    fun foreground(job: JobEntity?): ForegroundInfo {
        channels()
        val n = progress(job)
        return if (Build.VERSION.SDK_INT >= 29) ForegroundInfo(ID_RUNNING, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC) else ForegroundInfo(ID_RUNNING, n)
    }

    private val allowed get() = Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    fun update(job: JobEntity) = post(ID_RUNNING) { progress(job) }

    /** Only for users who are looking at something else. */
    fun finished(d: Drained) {
        if (d.batch == null || visible()) return
        channels()
        post(ID_FINISHED) {
            base(FINISHED, d.batch)
                .setContentTitle(if (d.failed == 0) "Your files are ready" else if (d.ok == 0) "A job didn’t finish" else "${d.ok} ready, ${d.failed} not finished")
                .setContentText("Tap to see the result").setAutoCancel(true).build()
        }
    }

    private fun post(id: Int, n: () -> android.app.Notification) {
        if (allowed) try {
            manager.notify(id, n())
        } catch (_: SecurityException) {
            // The permission was taken away in this moment.
        }
    }

    private fun visible() = ActivityManager.RunningAppProcessInfo().also { ActivityManager.getMyMemoryState(it) }.importance <= ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND

    companion object {
        const val SHOW_JOB = "com.pdfmaster.docs.SHOW_JOB"
        const val BATCH = "batch"
        private const val RUNNING = "running"
        private const val FINISHED = "finished"
        private const val ID_RUNNING = 1
        private const val ID_FINISHED = 2
    }
}
