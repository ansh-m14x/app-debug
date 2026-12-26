package com.tapas.redminote12.notify

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.tapas.redminote12.network.TelegramRepository
import com.tapas.redminote12.update.Updater
import java.util.concurrent.TimeUnit

/** Looks for new posts and app updates while the app is closed. */
class CheckWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        runCatching { Notifier.onPosts(applicationContext, TelegramRepository().fetchFeed().posts) }
        runCatching { Updater.check()?.let { Notifier.onUpdate(applicationContext, it.version) } }
        return Result.success()
    }

    companion object {
        /** Android's shortest interval is 15 minutes, and it may delay runs to save battery. */
        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<CheckWorker>(15, TimeUnit.MINUTES)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()
            WorkManager.getInstance(context)
                .enqueueUniquePeriodicWork("check", ExistingPeriodicWorkPolicy.KEEP, request)
        }
    }
}
