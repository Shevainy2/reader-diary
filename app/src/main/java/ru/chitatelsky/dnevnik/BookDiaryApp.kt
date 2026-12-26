package ru.chitatelsky.dnevnik

import android.app.Application
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import dagger.hilt.android.HiltAndroidApp
import ru.chitatelsky.dnevnik.work.LibraryMaintenanceWorker
import java.util.concurrent.TimeUnit

@HiltAndroidApp
class BookDiaryApp : Application() {
    override fun onCreate() {
        super.onCreate()
        val request = PeriodicWorkRequestBuilder<LibraryMaintenanceWorker>(24, TimeUnit.HOURS)
            .setConstraints(
                Constraints.Builder()
                    .setRequiresBatteryNotLow(true)
                    .build()
            )
            .build()
        WorkManager.getInstance(this)
            .enqueueUniquePeriodicWork("reader-diary-maintenance", ExistingPeriodicWorkPolicy.KEEP, request)
    }
}
