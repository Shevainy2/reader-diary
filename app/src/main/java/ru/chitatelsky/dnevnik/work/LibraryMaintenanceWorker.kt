package ru.chitatelsky.dnevnik.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ru.chitatelsky.dnevnik.data.cover.CoverStorage
import ru.chitatelsky.dnevnik.data.repository.BookRepository

@EntryPoint
@InstallIn(SingletonComponent::class)
interface MaintenanceEntryPoint {
    fun repository(): BookRepository
    fun coverStorage(): CoverStorage
}

/**
 * Daily housekeeping: removes cover files not referenced by any Room record and trims temporary caches.
 * It never touches books, notes or backup files exported by the user.
 */
class LibraryMaintenanceWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        return try {
            val entryPoint = EntryPointAccessors.fromApplication(applicationContext, MaintenanceEntryPoint::class.java)
            withContext(Dispatchers.IO) {
                entryPoint.repository().cleanupOrphanCovers()
                entryPoint.coverStorage().clearCache()
            }
            Result.success()
        } catch (e: Exception) {
            if (runAttemptCount < 2) Result.retry() else Result.failure()
        }
    }
}
