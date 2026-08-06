package com.gad57.anihub.ui.main

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.gad57.anihub.data.cache.PlayerPool
import com.gad57.anihub.data.local.DiskCache
import com.gad57.anihub.data.remote.firestore.FirestoreSync
import com.gad57.anihub.data.remote.parser.AnimeParser
import com.gad57.anihub.data.worker.NewEpisodesWorker
import com.gad57.anihub.ui.navigation.DeepLinkState
import com.gad57.anihub.ui.navigation.NavGraph
import com.gad57.anihub.ui.theme.AniHubTheme
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.util.concurrent.TimeUnit

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // ✅ Инициализация HTTP-кэша OkHttp (10 МБ)
        AnimeParser.init(this)

        // ✅ Инициализация пула ExoPlayer (3 плеера + кэш видео 200 МБ)
        PlayerPool.init(this)

        // ✅ Уведомления о новых сериях (каждый час)
        scheduleNewEpisodesCheck()

        // ✅ Запрос разрешения на уведомления (Android 13+)
        requestNotificationPermission()

        lifecycleScope.launch {
            DiskCache.cleanup(this@MainActivity)
        }

        window.setNavigationBarColor(android.graphics.Color.BLACK)
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = false
        }

        // ✅ Отложенная инициализация Firebase (через 2 секунды после старта)
        lifecycleScope.launch {
            kotlinx.coroutines.delay(2000)
            try {
                val auth = FirebaseAuth.getInstance()
                if (auth.currentUser == null) {
                    auth.signInAnonymously().await()
                }
                val uid = auth.currentUser?.uid ?: "null"
                Log.d("MainActivity", "✅ UID: $uid")
                FirestoreSync.fullSync(this@MainActivity)
            } catch (e: Exception) {
                Log.e("MainActivity", "❌ Ошибка авторизации/синхронизации: ${e.message}")
            }
        }

        // ✅ Обработка клика по уведомлению (холодный старт)
        handleDeepLink(intent)

        setContent {
            AniHubTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    NavGraph()
                }
            }
        }
    }

    // ==========================================
    // ✅ КЛИК ПО УВЕДОМЛЕНИЮ (приложение в фоне)
    // ==========================================
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleDeepLink(intent)
    }

    private fun handleDeepLink(intent: Intent?) {
        val animeId = intent?.getStringExtra("animeId")
        if (!animeId.isNullOrEmpty()) {
            DeepLinkState.pendingAnimeId.value = animeId
            intent.removeExtra("animeId")   // чтобы не сработало повторно
        }
    }

    // ==========================================
    // УВЕДОМЛЕНИЯ О НОВЫХ СЕРИЯХ
    // ==========================================

    private fun scheduleNewEpisodesCheck() {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val request = PeriodicWorkRequestBuilder<NewEpisodesWorker>(
            1, TimeUnit.HOURS   // ✅ каждый час (было 6)
        )
            .setConstraints(constraints)
            .build()

        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            "new_episodes_check",
            ExistingPeriodicWorkPolicy.REPLACE,   // ✅ работает во всех версиях
            request
        )
    }

    private fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) {
                ActivityCompat.requestPermissions(
                    this,
                    arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                    1001
                )
            }
        }
    }

    // ==========================================
    // ЖИЗНЕННЫЙ ЦИКЛ
    // ==========================================

    override fun onDestroy() {
        super.onDestroy()
        if (isFinishing) {
            PlayerPool.destroy()
        }
    }

    fun hideSystemBars() {
        WindowCompat.getInsetsController(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }

    fun showSystemBars() {
        WindowCompat.getInsetsController(window, window.decorView).apply {
            show(WindowInsetsCompat.Type.systemBars())
        }
    }
}