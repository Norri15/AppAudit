package dev.appaudit.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import dev.appaudit.AppAuditApp

/**
 * Hourly sampling. The timeline is built from OUR observations because the
 * platform does not expose full AppOps history to normal apps. If the OEM
 * kills this worker, the resulting gap is itself surfaced in the UI.
 */
class SampleWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {

    companion object {
        const val UNIQUE_NAME = "appaudit-sample"
    }

    override suspend fun doWork(): Result {
        val db = (applicationContext as AppAuditApp).database
        return try {
            Sampler.run(applicationContext, db)
            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }
}
