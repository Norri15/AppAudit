package dev.appaudit

import android.app.Application
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import dev.appaudit.data.db.AppDatabase
import dev.appaudit.work.SampleWorker
import java.util.concurrent.TimeUnit

class AppAuditApp : Application() {

    val database: AppDatabase by lazy { AppDatabase.create(this) }

    override fun onCreate() {
        super.onCreate()
        scheduleSampling()
    }

    /**
     * Periodic sampling builds the behavior timeline from our own observations,
     * because full AppOps history is not readable without system privileges.
     */
    private fun scheduleSampling() {
        val request = PeriodicWorkRequestBuilder<SampleWorker>(1, TimeUnit.HOURS)
            .build()
        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            SampleWorker.UNIQUE_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }
}
