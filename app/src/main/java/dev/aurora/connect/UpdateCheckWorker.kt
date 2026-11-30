package dev.aurora.connect

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import androidx.work.WorkManager
import androidx.work.Constraints
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import java.util.concurrent.TimeUnit

class UpdateCheckWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        if (applicationContext.getSharedPreferences("updates", Context.MODE_PRIVATE)
                .getBoolean("opt_out", false)) return Result.success()
        val update = runCatching { DevUpdater(applicationContext).check() }.getOrNull()
        if (update != null) {
            val channelId = "aurora_updates"
            val notifications = applicationContext.getSystemService(NotificationManager::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                notifications.createNotificationChannel(
                    NotificationChannel(channelId, "Обновления Aurora Connect", NotificationManager.IMPORTANCE_DEFAULT)
                )
            }
            notifications.notify(
                1001,
                NotificationCompat.Builder(applicationContext, channelId)
                    .setSmallIcon(android.R.drawable.stat_sys_download_done)
                    .setContentTitle("Доступно обновление Aurora Connect")
                    .setContentText(update.versionName + " · " + update.size + " Б")
                    .setAutoCancel(true)
                    .build()
            )
        }
        return Result.success()
    }

    companion object {
        private const val NAME = "aurora_daily_update_check"
        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<UpdateCheckWorker>(1, TimeUnit.DAYS)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                NAME, androidx.work.ExistingPeriodicWorkPolicy.UPDATE, request
            )
        }
    }
}
