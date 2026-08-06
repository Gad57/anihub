package com.gad57.anihub.ui.feed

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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.gad57.anihub.data.cache.PlayerPool
import com.gad57.anihub.data.remote.parser.AnimeParser
import com.gad57.anihub.data.repository.SavedAnimeRepository
import com.google.gson.Gson
import com.google.gson.annotations.SerializedName
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.Request
import okhttp3.Response
import java.io.IOException
import kotlin.coroutines.resume

// Цветовая палитра
private val Gold = Color(0xFFFFD700)
private val GoldGradient = Brush.horizontalGradient(
    colors = listOf(Color(0xFFFFB300), Color(0xFFFFD700), Color(0xFFFFEA00))
)
private val BlackTransparent = Color.Black.copy(alpha = 0.7f)

private val gson = Gson()

// ==========================================
// 🧠 ПАМЯТЬ ЛЕНТЫ
// Переживает уход с экрана (singleton живёт всё время работы приложения).
// ==========================================
private object FeedState {
    var lastPage: Int = 0
    var lastAnimeId: String? = null   // ✅ надёжный якорь — id текущего аниме
    var cachedItems: List<FeedItem> = emptyList()
    val playbackPositions: MutableMap<String, Long> = mutableMapOf()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FeedScreen(onAnimeClick: (String) -> Unit) {

    val context = LocalContext.current
    val savedRepository = remember { SavedAnimeRepository(context) }
    val savedIds by savedRepository.savedIds.collectAsState(initial = emptySet())
    val scope = rememberCoroutineScope()

    // ✅ Стартуем сразу из кэша (если есть) — без спиннера и мерцания при возврате
    var feedItems by remember { mutableStateOf(FeedState.cachedItems) }
    var isLoading by remember { mutableStateOf(FeedState.cachedItems.isEmpty()) }

    // ✅ Pager стартует с той страницы, на которой остановились
    val pagerState = rememberPagerState(
        initialPage = FeedState.lastPage.coerceIn(
            0, (FeedState.cachedItems.size - 1).coerceAtLeast(0)
        )
    ) { feedItems.size }

    // ==========================================
    // ✅ ПРИ ОБНОВЛЕНИИ СПИСКА — ВОЗВРАТ К НУЖНОМУ ВИДЕО ПО animeId
    //    Спасает, когда сервер вернул список в другом порядке (сдвиг).
    // ==========================================
    LaunchedEffect(feedItems) {
        val targetId = FeedState.lastAnimeId
        if (targetId != null && feedItems.isNotEmpty()) {
            val idx = feedItems.indexOfFirst { it.animeId == targetId }
            if (idx >= 0) {
                pagerState.scrollToPage(idx)
            }
        }
    }

    // ==========================================
    // ЗАГРУЗКА ЛЕНТЫ
    // ==========================================

    LaunchedEffect(Unit) {
        // Если кэш есть — он уже показан (см. инициализацию выше),
        // здесь просто обновляем данные из сети в фоне.
        Log.d("FeedScreen", "📡 Запрос к серверу...")

        val request = Request.Builder()
            .url("${AnimeParser.BASE_URL}/feed")
            .build()

        val result = suspendCancellableCoroutine { continuation ->
            val call = AnimeParser.client.newCall(request)
            continuation.invokeOnCancellation { call.cancel() }

            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    Log.e("FeedScreen", "❌ Сетевая ошибка: ${e.message}")
                    if (continuation.isActive) continuation.resume(null)
                }

                override fun onResponse(call: Call, response: Response) {
                    try {
                        val json = response.body?.string()
                        if (continuation.isActive) continuation.resume(json)
                    } catch (e: Exception) {
                        if (continuation.isActive) continuation.resume(null)
                    }
                }
            })
        }

        if (result != null) {
            try {
                val items = gson.fromJson(result, Array<FeedItem>::class.java).toList()
                feedItems = items
                FeedState.cachedItems = items   // ✅ кешируем список
                Log.d("FeedScreen", "✅ Загружено ${items.size} видео")
            } catch (e: Exception) {
                Log.d("FeedScreen", "❌ Ошибка парсинга: ${e.message}")
            }
        }
        isLoading = false
    }

    // ==========================================
    // 🧠 ЗАПОМИНАЕМ СТРАНИЦУ, animeId И СПИСОК ПРИ УХОДЕ С ЭКРАНА
    // ==========================================
    DisposableEffect(pagerState) {
        onDispose {
            FeedState.lastPage = pagerState.currentPage
            FeedState.lastAnimeId = feedItems.getOrNull(pagerState.currentPage)?.animeId
            FeedState.cachedItems = feedItems
        }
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
                    beyondViewportPageCount = 2
                ) { page ->
                    val item = feedItems[page]
                    val isActive = page == pagerState.currentPage
                    val isNearby = kotlin.math.abs(page - pagerState.currentPage) <= 2

                    FeedVideoPlayer(
                        videoUrl = if (isNearby) item.videoUrl else null,
                        title = item.title,
                        animeId = item.animeId,
                        onAnimeClick = onAnimeClick,
                        isVisible = isActive,
                        isSaved = item.animeId != null && savedIds.contains(item.animeId),
                        onToggleSave = {
                            val id = item.animeId
                            if (id != null) {
                                scope.launch {
                                    savedRepository.toggleSave(
                                        animeId = id,
                                        fallbackTitle = item.title
                                    )
                                }
                            }
                        }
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
    isVisible: Boolean,
    isSaved: Boolean,
    onToggleSave: () -> Unit
) {
    if (videoUrl.isNullOrEmpty()) {
        Box(
            modifier = Modifier.fillMaxSize().background(Color.Black),
            contentAlignment = Alignment.Center
        ) {}
        return
    }

    // ✅ non-null ссылка на url, чтобы её видели лямбды (onDispose и т.д.)
    val currentUrl: String = videoUrl

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var isPlaying by remember { mutableStateOf(true) }
    var currentPosition by remember { mutableStateOf(0L) }
    var duration by remember { mutableStateOf(0L) }
    var isBuffering by remember { mutableStateOf(true) }

    // ==========================================
    // ✅ БЕРЁМ ПЛЕЕР ИЗ ПУЛА + ГРОМКОСТЬ + ВОССТАНОВЛЕНИЕ ПОЗИЦИИ
    // ==========================================

    val exoPlayer = remember {
        val savedPos = FeedState.playbackPositions[currentUrl] ?: 0L
        PlayerPool.acquire(context).apply {
            val mediaItem = MediaItem.fromUri(currentUrl)
            setMediaItem(mediaItem)
            prepare()
            if (savedPos > 0L) seekTo(savedPos)  // ✅ продолжить с того же места
            playWhenReady = true
            volume = 0.7f  // ✅ 70% — громкие тише, тихие почти не меняются
        }
    }

    // ==========================================
    // ОТСЛЕЖИВАНИЕ БУФЕРИЗАЦИИ
    // ==========================================

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                isBuffering = playbackState == Player.STATE_BUFFERING
            }
        }
        exoPlayer.addListener(listener)
        onDispose { exoPlayer.removeListener(listener) }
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
            // ✅ Запоминаем, где остановилось видео, прежде чем вернуть плеер в пул
            FeedState.playbackPositions[currentUrl] = exoPlayer.currentPosition
            PlayerPool.release(exoPlayer)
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

        // ==========================================
        // ИНДИКАТОР БУФЕРИЗАЦИИ
        // ==========================================

        if (isBuffering) {
            CircularProgressIndicator(
                modifier = Modifier
                    .size(48.dp)
                    .align(Alignment.Center),
                color = Gold,
                strokeWidth = 3.dp
            )
        }

        // Прогресс-бар сверху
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

        // Индикатор паузы
        if (!isPlaying && !isBuffering) {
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

        // Нижняя панель с кнопками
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

                // Кнопка "Хочу" / "В моём"
                Button(
                    onClick = { onToggleSave() },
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

@Immutable
data class FeedItem(
    val id: String,
    @SerializedName("video_url") val videoUrl: String,
    @SerializedName("anime_id") val animeId: String?,
    val title: String
)