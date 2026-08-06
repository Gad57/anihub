package com.gad57.anihub.data.worker

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.gad57.anihub.data.local.AppDatabase
import com.gad57.anihub.data.remote.parser.AnimeParser
import com.gad57.anihub.ui.main.MainActivity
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
            // ✅ Память о том, сколько серий уже уведомляли по каждому аниме
            val prefs = context.getSharedPreferences("new_episodes_seen", Context.MODE_PRIVATE)

            for (progress in recent) {
                try {
                    val episodes = parser.fetchEpisodes(progress.animeId)
                    val totalAvailable = episodes.size
                    val key = "total_${progress.animeId}"

                    // Первая встреча с аниме — запоминаем baseline, НЕ уведомляем
                    if (!prefs.contains(key)) {
                        prefs.edit().putInt(key, totalAvailable).apply()
                        continue
                    }

                    val lastNotified = prefs.getInt(key, 0)

                    // ✅ Уведомляем ТОЛЬКО если серий стало больше (реально вышла новая)
                    if (totalAvailable > lastNotified) {
                        showNotification(
                            context = context,
                            title = progress.animeTitle,
                            text = "Вышла серия ${lastNotified + 1}! Доступно ${totalAvailable} серий.",
                            animeId = progress.animeId,
                            notificationId = progress.animeId.hashCode()
                        )
                        // Запоминаем, до какого количества уведомили
                        prefs.edit().putInt(key, totalAvailable).apply()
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
        animeId: String,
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

        // ✅ Клик по уведомлению → MainActivity с animeId
        val intent = Intent(context, MainActivity::class.java).apply {
            putExtra("animeId", animeId)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationId,   // уникальный requestCode → у каждого аниме свой intent
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle("🎬 $title")
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)   // ✅ привязываем клик
            .build()

        manager.notify(notificationId, notification)
    }
}