package com.gad57.anihub.ui.feed

import android.content.Context
import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import androidx.compose.runtime.DisposableEffect
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.gson.Gson
import com.google.gson.annotations.SerializedName
import okhttp3.*
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.delay
import kotlin.coroutines.resume

// Цветовая палитра
private val Gold = Color(0xFFFFD700)
private val GoldGradient = Brush.horizontalGradient(
    colors = listOf(Color(0xFFFFB300), Color(0xFFFFD700), Color(0xFFFFEA00))
)
private val BlackTransparent = Color.Black.copy(alpha = 0.7f)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FeedScreen(onAnimeClick: (String) -> Unit) {
    var feedItems by remember { mutableStateOf<List<FeedItem>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    val pagerState = rememberPagerState { feedItems.size }

    LaunchedEffect(Unit) {
        Log.d("FeedScreen", "🚀 Запрос к серверу...")
        val client = OkHttpClient()
        val request = Request.Builder()
            .url("http://192.168.1.3:8000/feed")
            .build()

        val result = suspendCancellableCoroutine { continuation ->
            Thread {
                try {
                    val response = client.newCall(request).execute()
                    val json = response.body?.string()
                    continuation.resume(json)
                } catch (e: Exception) {
                    continuation.resume(null)
                }
            }.start()
        }

        if (result != null) {
            Log.d("FeedScreen", "📦 Получен JSON: ${result.length} симв")
            try {
                val items = Gson().fromJson(result, Array<FeedItem>::class.java).toList()
                feedItems = items
                Log.d("FeedScreen", "✅ Загружено ${items.size} видео")
            } catch (e: Exception) {
                Log.d("FeedScreen", "❌ Ошибка парсинга: ${e.message}")
            }
        } else {
            Log.d("FeedScreen", "❌ Ошибка загрузки ленты: null")
        }
        isLoading = false
    }

    Box(modifier = Modifier.fillMaxSize()) {
        when {
            isLoading -> {
                CircularProgressIndicator(
                    modifier = Modifier.align(Alignment.Center),
                    color = Gold
                )
            }
            feedItems.isNotEmpty() -> {
                VerticalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxSize(),
                    beyondViewportPageCount = 1  // ✅ Грузим только 1 страницу вперёд/назад
                ) { page ->
                    val item = feedItems[page]
                    val isActive = page == pagerState.currentPage
                    val isNearby = kotlin.math.abs(page - pagerState.currentPage) <= 1

                    FeedVideoPlayer(
                        videoUrl = if (isNearby) item.videoUrl else null,
                        title = item.title,
                        animeId = item.animeId,
                        onAnimeClick = onAnimeClick,
                        isVisible = isActive
                    )
                }
            }
            else -> {
                Text(
                    text = "Лента пуста",
                    modifier = Modifier.align(Alignment.Center),
                    color = Color.White
                )
            }
        }
    }
}

@Composable
fun FeedVideoPlayer(
    videoUrl: String?,
    title: String,
    animeId: String?,
    onAnimeClick: (String) -> Unit,
    isVisible: Boolean
) {
    // ✅ Если videoUrl null — чёрный фон (для далёких страниц)
    if (videoUrl.isNullOrEmpty()) {
        Box(
            modifier = Modifier.fillMaxSize().background(Color.Black),
            contentAlignment = Alignment.Center
        ) {}  // ✅ Добавили пустые фигурные скобки
        return
    }

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var isPlaying by remember { mutableStateOf(true) }

    // ✅ Прогресс видео
    var currentPosition by remember { mutableStateOf(0L) }
    var duration by remember { mutableStateOf(0L) }

    // ✅ Простой ExoPlayer без кастомного loadControl
    val exoPlayer = remember {
        ExoPlayer.Builder(context).build().apply {
            val mediaItem = MediaItem.fromUri(videoUrl)
            setMediaItem(mediaItem)
            prepare()
            playWhenReady = true
            repeatMode = Player.REPEAT_MODE_ONE
        }
    }

    // Обновление прогресса
    LaunchedEffect(exoPlayer, isVisible) {
        while (isVisible) {
            currentPosition = exoPlayer.currentPosition
            duration = exoPlayer.duration.coerceAtLeast(0L)
            delay(100)
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> {
                    exoPlayer.pause()
                    isPlaying = false
                }
                Lifecycle.Event.ON_RESUME -> {
                    if (isVisible) {
                        exoPlayer.play()
                        isPlaying = true
                    }
                }
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            exoPlayer.stop()
            exoPlayer.release()
        }
    }

    LaunchedEffect(isVisible) {
        if (!isVisible) {
            exoPlayer.pause()
            isPlaying = false
        } else {
            exoPlayer.play()
            isPlaying = true
        }
    }

    val prefs = context.getSharedPreferences("saved_anime", Context.MODE_PRIVATE)
    val savedSet = prefs.getStringSet("anime_ids", mutableSetOf())
    val isSaved = savedSet?.contains(animeId) == true

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .clickable {
                if (isPlaying) {
                    exoPlayer.pause()
                } else {
                    exoPlayer.play()
                }
                isPlaying = !isPlaying
            }
    ) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    player = exoPlayer
                    useController = false
                    setBackgroundColor(android.graphics.Color.BLACK)
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        // ✅ Прогресс-бар сверху (тонкая золотая полоска)
        if (duration > 0L) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp)
                    .align(Alignment.TopCenter)
                    .background(Color.White.copy(alpha = 0.2f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(
                            (currentPosition.toFloat() / duration.toFloat()).coerceIn(0f, 1f)
                        )
                        .background(Gold)
                )
            }
        }

        // ✅ Индикатор паузы (большая Play по центру)
        if (!isPlaying) {
            Box(
                modifier = Modifier
                    .size(80.dp)
                    .align(Alignment.Center)
                    .background(
                        Color.Black.copy(alpha = 0.5f),
                        RoundedCornerShape(50.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.PlayArrow,
                    contentDescription = "Play",
                    tint = Color.White,
                    modifier = Modifier.size(48.dp)
                )
            }
        }

        // ✅ Нижняя панель с кнопками (без названия)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .background(BlackTransparent)
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Кнопка "Смотреть"
                Button(
                    onClick = { onAnimeClick(animeId ?: "0") },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.Transparent,
                        contentColor = Color.Black
                    ),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(0.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                brush = GoldGradient,
                                shape = RoundedCornerShape(12.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.PlayArrow,
                                contentDescription = null,
                                tint = Color.Black,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Смотреть",
                                color = Color.Black,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.sp
                                )
                            )
                        }
                    }
                }

                // Кнопка "Хочу"
                Button(
                    onClick = {
                        val prefs = context.getSharedPreferences("saved_anime", Context.MODE_PRIVATE)
                        val currentSet = prefs.getStringSet("anime_ids", mutableSetOf())?.toMutableSet() ?: mutableSetOf()
                        if (animeId != null) {
                            if (currentSet.contains(animeId)) {
                                currentSet.remove(animeId)
                            } else {
                                currentSet.add(animeId)
                            }
                            prefs.edit().putStringSet("anime_ids", currentSet).apply()
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isSaved) Gold else Color.Transparent,
                        contentColor = if (isSaved) Color.Black else Gold
                    ),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(0.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = if (isSaved) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                            contentDescription = null,
                            tint = if (isSaved) Color.Black else Gold,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (isSaved) "В моём" else "Хочу",
                            color = if (isSaved) Color.Black else Gold,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp
                            )
                        )
                    }
                }
            }
        }
    }
}

data class FeedItem(
    val id: String,
    @SerializedName("video_url") val videoUrl: String,
    @SerializedName("anime_id") val animeId: String?,
    val title: String
)