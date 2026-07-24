package com.gad57.anihub.data.worker

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.gad57.anihub.data.local.AppDatabase
import com.gad57.anihub.data.remote.parser.AnimeParser
import kotlinx.coroutines.flow.first

class NewEpisodesWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        return try {
            val context = applicationContext
            val dao = AppDatabase.getInstance(context).watchProgressDao()
            val recent = dao.getRecent(20).first()

            if (recent.isEmpty()) return Result.success()

            val parser = AnimeParser()

            for (progress in recent) {
                try {
                    val episodes = parser.fetchEpisodes(progress.animeId)
                    val lastWatched = progress.episodeNumber
                    val totalAvailable = episodes.size

                    if (totalAvailable > lastWatched) {
                        showNotification(
                            context = context,
                            title = progress.animeTitle,
                            text = "Вышла серия ${lastWatched + 1}! Доступно ${totalAvailable} серий.",
                            notificationId = progress.animeId.hashCode()
                        )
                    }
                } catch (e: Exception) {
                    Log.e("NewEpisodesWorker", "Ошибка ${progress.animeId}: ${e.message}")
                }
            }

            Result.success()
        } catch (e: Exception) {
            Log.e("NewEpisodesWorker", "❌ ${e.message}")
            Result.retry()
        }
    }

    private fun showNotification(
        context: Context,
        title: String,
        text: String,
        notificationId: Int
    ) {
        val channelId = "new_episodes"
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                "Новые серии",
                NotificationManager.IMPORTANCE_DEFAULT
            )
            manager.createNotificationChannel(channel)
        }

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle("🎬 $title")
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setAutoCancel(true)
            .build()

        manager.notify(notificationId, notification)
    }
}