package com.gad57.anihub.ui.player

import android.content.res.Configuration
import android.util.Log
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val Gold = Color(0xFFFFD700)
private val BlackTransparent = Color.Black.copy(alpha = 0.7f)
private const val TAG = "PlayerScreen"

@Composable
fun PlayerScreen(
    viewModel: PlayerViewModel,
    animeId: String,
    initialEpisodeIndex: Int,
    onBack: () -> Unit
) {
    // ==========================================
    // 1. КОНТЕКСТ И КОНФИГУРАЦИЯ
    // ==========================================
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    // ==========================================
    // 2. ПРОСТОЕ УПРАВЛЕНИЕ БАРАМИ ПО ОРИЕНТАЦИИ
    // ==========================================
    LaunchedEffect(isLandscape) {
        val activity = context as? android.app.Activity ?: return@LaunchedEffect
        val window = activity.window
        val insetsController = WindowCompat.getInsetsController(window, window.decorView)

        insetsController.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE

        if (isLandscape) {
            insetsController.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            insetsController.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    // ==========================================
    // 3. ЗАГРУЗКА СЕРИЙ (из кэша или с сервера)
    // ==========================================
    LaunchedEffect(animeId) {
        if (viewModel.cachedAnimeId == animeId && viewModel.episodesList.isEmpty()) {
            viewModel.setEpisodes(
                animeId,
                viewModel.cachedDetails?.title ?: "",
                viewModel.cachedEpisodes,
                initialEpisodeIndex
            )
        } else if (viewModel.episodesList.isEmpty()) {
            viewModel.loadEpisodes(animeId, "", initialEpisodeIndex)
        } else if (viewModel.currentEpisodeIndex != initialEpisodeIndex) {
            viewModel.setEpisodes(animeId, viewModel.animeTitle, viewModel.episodesList, initialEpisodeIndex)
        }
    }

    // ==========================================
    // 4. ПОЛУЧЕНИЕ ТЕКУЩЕЙ СЕРИИ
    // ==========================================
    val currentEpisode = viewModel.getCurrentEpisode()
    val videoUrls = viewModel.getCurrentQualityMap()
    val episodeTitle = currentEpisode?.title ?: "Серия ${viewModel.currentEpisodeIndex + 1}"

    if (viewModel.isLoading || currentEpisode == null) {
        Box(
            modifier = Modifier.fillMaxSize().background(Color.Black),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator(color = Gold)
        }
        return
    }

    // ==========================================
    // 5. ОБЪЯВЛЕНИЕ ВСЕХ СОСТОЯНИЙ (ИСПРАВЛЕНО!)
    // ==========================================
    // ✅ Читаем состояние ОДИН РАЗ при первом запуске
    val playerState = remember { viewModel.getPlayerStateToRestore() }
    val restoredPosition = playerState?.first ?: 0L
    val restoredPlaying = playerState?.second ?: true

    var needsRestore by remember { mutableStateOf(restoredPosition > 0L) }
    var restorePosition by remember { mutableStateOf(restoredPosition) }
    var hasClearedState by remember { mutableStateOf(false) }

    // ✅ Очищаем состояние после первого применения
    LaunchedEffect(Unit) {
        if (!hasClearedState && playerState != null) {
            viewModel.clearPlayerState()
            hasClearedState = true
        }
    }

    var showControls by remember { mutableStateOf(true) }
    var isPlaying by remember { mutableStateOf(true) }
    var currentPosition by remember { mutableStateOf(restoredPosition) }
    var duration by remember { mutableStateOf(0L) }
    var isDragging by remember { mutableStateOf(false) }
    var selectedQuality by remember { mutableStateOf("1080") }
    var showRewindAnimation by remember { mutableStateOf(false) }
    var showForwardAnimation by remember { mutableStateOf(false) }
    var rewindText by remember { mutableStateOf("") }
    var forwardText by remember { mutableStateOf("") }

    val scope = rememberCoroutineScope()

    // ==========================================
    // 6. СОЗДАНИЕ EXOPLAYER (ИСПРАВЛЕНО!)
    // ==========================================
    val exoPlayer = remember {
        ExoPlayer.Builder(context)
            .build()
            .apply {
                playWhenReady = true
                repeatMode = Player.REPEAT_MODE_OFF
            }
    }

    // ==========================================
    // 7. LISTENER ДЛЯ ВОССТАНОВЛЕНИЯ ПОЗИЦИИ
    // ==========================================
    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY) {
                    if (needsRestore && restorePosition > 0L) {
                        exoPlayer.seekTo(restorePosition)
                        needsRestore = false
                    }
                    if (isPlaying) {
                        exoPlayer.play()
                    }
                }
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            exoPlayer.removeListener(listener)
        }
    }

    // ==========================================
    // 8. ЗАГРУЗКА НОВОЙ СЕРИИ (ИСПРАВЛЕНО!)
    // ==========================================
    LaunchedEffect(currentEpisode, videoUrls) {
        Log.d(TAG, "🔍 LaunchedEffect: episode=${currentEpisode?.title}, urls=$videoUrls")

        if (currentEpisode == null) {
            Log.w(TAG, "⚠️ currentEpisode = null")
            return@LaunchedEffect
        }

        val urls = videoUrls ?: viewModel.getCurrentQualityMap() ?: emptyMap()

        if (urls.isEmpty()) {
            Log.e(TAG, "❌ Нет URL для видео!")
            return@LaunchedEffect
        }

        val url = urls[selectedQuality]
            ?: urls["1080"]
            ?: urls["720"]
            ?: urls["480"]
            ?: urls.values.firstOrNull()
            ?: ""

        Log.d(TAG, "🎯 URL для ${selectedQuality}p: ${url.take(50)}...")

        if (url.isNotEmpty()) {
            Log.d(TAG, "🎬 Загрузка серии: ${currentEpisode.title}")
            exoPlayer.setMediaItem(MediaItem.fromUri(url))
            exoPlayer.prepare()

            if (viewModel.savedPosition > 0L) {
                Log.d(TAG, "▶️ Восстановление: ${viewModel.savedPosition}ms")
                restorePosition = viewModel.savedPosition
                needsRestore = true
                isPlaying = viewModel.wasPlaying
            }
        } else {
            Log.e(TAG, "❌ URL пустой!")
        }
    }

    // ==========================================
    // 9. ✅ СМЕНА КАЧЕСТВА (ИСПРАВЛЕНО!)
    // ==========================================
    LaunchedEffect(selectedQuality) {
        if (viewModel.isLoading || currentEpisode == null) return@LaunchedEffect
        if (exoPlayer.duration <= 0L && exoPlayer.currentPosition <= 0L) return@LaunchedEffect

        val url = videoUrls?.get(selectedQuality)
            ?: videoUrls?.get("1080")
            ?: videoUrls?.get("720")
            ?: videoUrls?.get("480")
            ?: ""

        if (url.isNotEmpty()) {
            val currentPositionToRestore = exoPlayer.currentPosition
            val wasPlayingBefore = exoPlayer.isPlaying

            Log.d(TAG, "🔄 Смена качества на ${selectedQuality}p, позиция: ${currentPositionToRestore}ms")

            exoPlayer.setMediaItem(MediaItem.fromUri(url))
            exoPlayer.prepare()

            if (currentPositionToRestore > 0L) {
                exoPlayer.addListener(object : Player.Listener {
                    override fun onPlaybackStateChanged(playbackState: Int) {
                        if (playbackState == Player.STATE_READY) {
                            exoPlayer.seekTo(currentPositionToRestore)
                            if (wasPlayingBefore) {
                                exoPlayer.play()
                            }
                            exoPlayer.removeListener(this)
                        }
                    }
                })
            } else if (wasPlayingBefore) {
                exoPlayer.play()
            }
        }
    }

    // ==========================================
    // 10. ОБНОВЛЕНИЕ ПОЗИЦИИ И THROTTLED СОХРАНЕНИЕ
    // ==========================================
    LaunchedEffect(exoPlayer) {
        while (true) {
            if (!isDragging) {
                currentPosition = exoPlayer.currentPosition
                duration = exoPlayer.duration.coerceAtLeast(0L)
                viewModel.savePlayerState(currentPosition, isPlaying)
            }
            delay(500)
        }
    }

    // ==========================================
    // 11. АВТОСКРЫТИЕ КОНТРОЛОВ
    // ==========================================
    LaunchedEffect(showControls, isPlaying) {
        if (showControls && isPlaying) {
            delay(3000)
            showControls = false
        }
    }

    // ==========================================
    // 12. LIFECYCLE OBSERVER
    // ==========================================
    DisposableEffect(lifecycleOwner) {
        viewModel.initRepository(context)

        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> {
                    viewModel.savePlayerStateNow(exoPlayer.currentPosition, isPlaying)
                    exoPlayer.pause()
                }
                Lifecycle.Event.ON_RESUME -> {
                    if (isPlaying) {
                        exoPlayer.play()
                    }
                }
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            viewModel.savePlayerStateNow(exoPlayer.currentPosition, isPlaying)
            exoPlayer.stop()
            exoPlayer.release()
        }
    }

    // ==========================================
    // 13. ОСНОВНОЙ UI
    // ==========================================
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(Unit) {
                detectTapGestures(
                    onDoubleTap = { offset ->
                        val screenWidth = size.width
                        if (offset.x < screenWidth / 2) {
                            val newPosition = (exoPlayer.currentPosition - 10000).coerceAtLeast(0L)
                            exoPlayer.seekTo(newPosition)
                            currentPosition = newPosition
                            rewindText = "-10"
                            showRewindAnimation = true
                            scope.launch {
                                delay(800)
                                showRewindAnimation = false
                            }
                        } else {
                            val newPosition = (exoPlayer.currentPosition + 10000)
                                .coerceAtMost(exoPlayer.duration.coerceAtLeast(0L))
                            exoPlayer.seekTo(newPosition)
                            currentPosition = newPosition
                            forwardText = "+10"
                            showForwardAnimation = true
                            scope.launch {
                                delay(800)
                                showForwardAnimation = false
                            }
                        }
                        showControls = true
                    },
                    onTap = {
                        showControls = !showControls
                    }
                )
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

        AnimatedVisibility(
            visible = showRewindAnimation,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.CenterStart)
        ) {
            Box(
                modifier = Modifier
                    .padding(start = 32.dp)
                    .size(80.dp)
                    .clip(CircleShape)
                    .background(BlackTransparent),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Default.Replay10,
                        contentDescription = null,
                        tint = Gold,
                        modifier = Modifier.size(40.dp)
                    )
                    Text(
                        text = rewindText,
                        color = Gold,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = showForwardAnimation,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.CenterEnd)
        ) {
            Box(
                modifier = Modifier
                    .padding(end = 32.dp)
                    .size(80.dp)
                    .clip(CircleShape)
                    .background(BlackTransparent),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Default.Forward10,
                        contentDescription = null,
                        tint = Gold,
                        modifier = Modifier.size(40.dp)
                    )
                    Text(
                        text = forwardText,
                        color = Gold,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = showControls,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            PlayerControls(
                episodeTitle = episodeTitle,
                selectedQuality = selectedQuality,
                videoUrls = videoUrls ?: emptyMap(),
                onQualityChange = { selectedQuality = it },
                isPlaying = isPlaying,
                currentPosition = currentPosition,
                duration = duration,
                onDragStart = { isDragging = true },
                onDragEnd = { newValue ->
                    exoPlayer.seekTo(newValue.toLong())
                    isDragging = false
                },
                onDrag = { currentPosition = it.toLong() },
                onPlayPause = {
                    if (isPlaying) exoPlayer.pause() else exoPlayer.play()
                    isPlaying = !isPlaying
                },
                onPrevious = { viewModel.previousEpisode() },
                onNext = { viewModel.nextEpisode() },
                onBack = onBack,
                canPrevious = viewModel.currentEpisodeIndex > 0,
                canNext = viewModel.currentEpisodeIndex < viewModel.episodesList.size - 1
            )
        }
    }
}

// ==========================================
// 🎛️ КОНТРОЛЫ
// ==========================================

@Composable
private fun PlayerControls(
    episodeTitle: String,
    selectedQuality: String,
    videoUrls: Map<String, String>,
    onQualityChange: (String) -> Unit,
    isPlaying: Boolean,
    currentPosition: Long,
    duration: Long,
    onDragStart: () -> Unit,
    onDragEnd: (Float) -> Unit,
    onDrag: (Float) -> Unit,
    onPlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onBack: () -> Unit,
    canPrevious: Boolean,
    canNext: Boolean
) {
    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .background(
                    brush = Brush.verticalGradient(
                        colors = listOf(BlackTransparent, Color.Transparent)
                    )
                )
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Назад",
                        tint = Color.White
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = episodeTitle,
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                QualitySelector(
                    selectedQuality = selectedQuality,
                    videoUrls = videoUrls,
                    onQualityChange = onQualityChange
                )
            }
        }

        Row(
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxWidth()
                .padding(horizontal = 32.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onPrevious,
                enabled = canPrevious,
                modifier = Modifier.size(56.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.SkipPrevious,
                    contentDescription = "Предыдущая серия",
                    tint = if (canPrevious) Color.White else Color.Gray,
                    modifier = Modifier.size(40.dp)
                )
            }

            IconButton(
                onClick = onPlayPause,
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(Gold)
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                    contentDescription = if (isPlaying) "Пауза" else "Воспроизвести",
                    tint = Color.Black,
                    modifier = Modifier.size(48.dp)
                )
            }

            IconButton(
                onClick = onNext,
                enabled = canNext,
                modifier = Modifier.size(56.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.SkipNext,
                    contentDescription = "Следующая серия",
                    tint = if (canNext) Color.White else Color.Gray,
                    modifier = Modifier.size(40.dp)
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .background(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color.Transparent, BlackTransparent)
                    )
                )
                .padding(16.dp)
        ) {
            Slider(
                value = currentPosition.toFloat(),
                onValueChange = { newValue ->
                    onDrag(newValue)
                    onDragStart()
                },
                onValueChangeFinished = {
                    onDragEnd(currentPosition.toFloat())
                },
                valueRange = 0f..duration.toFloat().coerceAtLeast(1f),
                modifier = Modifier.fillMaxWidth(),
                colors = SliderDefaults.colors(
                    thumbColor = Gold,
                    activeTrackColor = Gold,
                    inactiveTrackColor = Color.White.copy(alpha = 0.3f)
                )
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = formatTime(currentPosition),
                    color = Color.White,
                    fontSize = 12.sp
                )
                Text(
                    text = formatTime(duration),
                    color = Color.White,
                    fontSize = 12.sp
                )
            }
        }
    }
}

@Composable
private fun QualitySelector(
    selectedQuality: String,
    videoUrls: Map<String, String>,
    onQualityChange: (String) -> Unit
) {
    var showMenu by remember { mutableStateOf(false) }

    Box {
        TextButton(onClick = { showMenu = true }) {
            Text(
                text = "${selectedQuality}p",
                color = Gold,
                fontWeight = FontWeight.Bold
            )
        }

        DropdownMenu(
            expanded = showMenu,
            onDismissRequest = { showMenu = false }
        ) {
            videoUrls.keys.sortedDescending().forEach { quality ->
                DropdownMenuItem(
                    text = { Text("${quality}p") },
                    onClick = {
                        onQualityChange(quality)
                        showMenu = false
                    }
                )
            }
        }
    }
}

private fun formatTime(millis: Long): String {
    val totalSeconds = millis / 1000
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60

    return if (hours > 0) {
        String.format("%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format("%02d:%02d", minutes, seconds)
    }
}