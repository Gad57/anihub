package com.gad57.anihub.ui.main

import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import com.gad57.anihub.ui.navigation.NavGraph
import com.gad57.anihub.ui.theme.AniHubTheme
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        window.setNavigationBarColor(android.graphics.Color.BLACK)
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = false
        }

        // ✅ Автоматический анонимный вход в Firebase (с Toast вместо логов)
        lifecycleScope.launch {
            try {
                val auth = FirebaseAuth.getInstance()
                if (auth.currentUser == null) {
                    android.widget.Toast.makeText(
                        this@MainActivity,
                        "🔐 Создаю анонимного пользователя...",
                        android.widget.Toast.LENGTH_SHORT
                    ).show()
                    auth.signInAnonymously().await()
                }

                val uid = auth.currentUser?.uid ?: "null"
                android.widget.Toast.makeText(
                    this@MainActivity,
                    "✅ UID: ${uid.take(8)}...",
                    android.widget.Toast.LENGTH_LONG
                ).show()

                Log.d("MainActivity", "✅ UID: $uid")
            } catch (e: Exception) {
                android.widget.Toast.makeText(
                    this@MainActivity,
                    "❌ Ошибка: ${e.message}",
                    android.widget.Toast.LENGTH_LONG
                ).show()
            }
        }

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