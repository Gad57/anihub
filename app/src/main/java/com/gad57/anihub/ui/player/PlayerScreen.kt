package com.gad57.anihub.ui.player

import android.net.Uri
import android.view.ViewGroup
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.delay
import java.util.Locale

// --- Цветовая схема ---
private object PlayerTheme {
    val Background = Color(0xFF050505)
    val Gold = Color(0xFFFFD700)
    val White = Color.White
    val BlackOverlay = Color(0x99000000)
    val GlassPanel = Color(0x55000000)
    val Gray = Color(0xFF808080)
    val TopGradient = listOf(Color(0xCC000000), Color.Transparent)
    val BottomGradient = listOf(Color.Transparent, Color(0xDD000000))
}

// --- Форматтер времени ---
private object TimeFormatter {
    fun format(milliseconds: Long): String {
        if (milliseconds <= 0) return "00:00"
        val totalSeconds = milliseconds / 1000
        val hours = totalSeconds / 3600
        val minutes = (totalSeconds % 3600) / 60
        val seconds = totalSeconds % 60
        return if (hours > 0) {
            String.format(Locale.getDefault(), "%02d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.getDefault(), "%02d:%02d", minutes, seconds)
        }
    }
}

// --- Состояние плеера ---
private class PlayerState {
    var isPlaying by mutableStateOf(false)
    var controlsVisible by mutableStateOf(true)
    var currentPosition by mutableStateOf(0L)
    var duration by mutableStateOf(0L)
    var currentQuality by mutableStateOf("1080")
    var showSeekForward by mutableStateOf(false)
    var showSeekBackward by mutableStateOf(false)

    fun toggleControls() { controlsVisible = !controlsVisible }
    fun showControls() { controlsVisible = true }
    fun hideControls() { controlsVisible = false }
    fun updatePosition(position: Long) { currentPosition = position }
    fun updateDuration(videoDuration: Long) { duration = videoDuration }
    fun play() { isPlaying = true }
    fun pause() { isPlaying = false }
    fun showForwardAnimation() { showSeekForward = true }
    fun hideForwardAnimation() { showSeekForward = false }
    fun showBackwardAnimation() { showSeekBackward = true }
    fun hideBackwardAnimation() { showSeekBackward = false }
}

// --- Основной экран плеера ---
@OptIn(UnstableApi::class)
@Composable
fun PlayerScreen(
    videoUrls: Map<String, String>,
    episodeTitle: String,
    onBack: () -> Unit,
    onPrevious: (() -> Unit)? = null,
    onNext: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val state = remember { PlayerState() }
    var currentQuality by rememberSaveable {
        mutableStateOf(
            videoUrls.keys.firstOrNull() ?: "1080"
        )
    }
    var showQualityDialog by remember { mutableStateOf(false) }

    var savedPosition by rememberSaveable { mutableStateOf(0L) }
    var savedPlayWhenReady by rememberSaveable { mutableStateOf(true) }

    var sliderValue by remember { mutableStateOf(0f) }
    var isDragging by remember { mutableStateOf(false) }
    var dragPosition by remember { mutableStateOf(0L) }

    val player = remember {
        ExoPlayer.Builder(context).build().apply {
            val url = videoUrls[currentQuality] ?: videoUrls.values.first()
            setMediaItem(MediaItem.fromUri(Uri.parse(url)))
            prepare()
            playWhenReady = savedPlayWhenReady
            seekTo(savedPosition)
        }
    }

    // --- Остановка звука при сворачивании приложения ---
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> {
                    player.pause()
                    savedPlayWhenReady = false
                }

                Lifecycle.Event.ON_RESUME -> {
                    if (savedPlayWhenReady) {
                        player.play()
                    }
                }

                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(currentQuality) {
        player.seekTo(savedPosition)
        player.playWhenReady = savedPlayWhenReady
    }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                if (isPlaying) state.play() else state.pause()
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY) {
                    state.updateDuration(player.duration)
                }
            }
        }
        player.addListener(listener)
        onDispose {
            savedPosition = player.currentPosition
            savedPlayWhenReady = player.playWhenReady
            player.removeListener(listener)
            player.release()
        }
    }

    LaunchedEffect(Unit) {
        while (true) {
            if (!isDragging) {
                state.updatePosition(player.currentPosition)
                sliderValue =
                    if (state.duration > 0) player.currentPosition.toFloat() / state.duration.toFloat() else 0f
            }
            delay(500)
        }
    }

    LaunchedEffect(state.controlsVisible) {
        if (state.controlsVisible) {
            delay(3000)
            state.hideControls()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PlayerTheme.Background)
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = { state.toggleControls() },
                    onDoubleTap = { offset ->
                        if (offset.x < size.width / 2) {
                            player.seekTo(player.currentPosition - 10000)
                            state.showBackwardAnimation()
                        } else {
                            player.seekTo(player.currentPosition + 10000)
                            state.showForwardAnimation()
                        }
                    }
                )
            }
    ) {
        // --- Видео ---
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = {
                PlayerView(it).apply {
                    this.player = player
                    useController = false
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                    keepScreenOn = true
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                }
            }
        )

        // --- Оверлей с контролами ---
        AnimatedVisibility(
            visible = state.controlsVisible,
            enter = fadeIn(tween(250)),
            exit = fadeOut(tween(250))
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                // Верхняя панель
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.verticalGradient(PlayerTheme.TopGradient))
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { player.pause(); onBack() }) {
                        Icon(Icons.Default.ArrowBack, null, tint = PlayerTheme.White)
                    }
                    Text(
                        text = episodeTitle,
                        color = PlayerTheme.White,
                        fontSize = 17.sp,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = { showQualityDialog = true }) {
                        Icon(Icons.Default.Settings, null, tint = PlayerTheme.Gold)
                    }
                }

                // Центральные кнопки
                Row(
                    modifier = Modifier.align(Alignment.Center),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    if (onPrevious != null) {
                        IconButton(onClick = onPrevious) {
                            Icon(
                                Icons.Default.SkipPrevious,
                                null,
                                tint = PlayerTheme.White,
                                modifier = Modifier.size(45.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(25.dp))

                    Box(
                        modifier = Modifier
                            .size(75.dp)
                            .clip(CircleShape)
                            .background(PlayerTheme.GlassPanel),
                        contentAlignment = Alignment.Center
                    ) {
                        IconButton(onClick = {
                            if (player.isPlaying) player.pause() else player.play()
                        }) {
                            Icon(
                                if (player.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                null,
                                tint = PlayerTheme.White,
                                modifier = Modifier.size(42.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(25.dp))
                    if (onNext != null) {
                        IconButton(onClick = {
                            player.pause()
                            savedPosition = 0
                            savedPlayWhenReady = true
                            onNext()
                        }) {
                            Icon(
                                Icons.Default.SkipNext,
                                null,
                                tint = PlayerTheme.White,
                                modifier = Modifier.size(45.dp)
                            )
                        }
                    }
                }

                // Нижняя панель (ползунок + время)
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(Brush.verticalGradient(PlayerTheme.BottomGradient))
                        .padding(start = 20.dp, end = 20.dp, bottom = 18.dp)
                ) {
                    if (isDragging) {
                        Text(
                            text = TimeFormatter.format(dragPosition),
                            color = PlayerTheme.Gold,
                            fontSize = 14.sp,
                            modifier = Modifier.padding(bottom = 4.dp)
                        )
                    }

                    Slider(
                        value = sliderValue,
                        onValueChange = { newValue ->
                            sliderValue = newValue
                            isDragging = true
                            dragPosition = (newValue * state.duration).toLong()
                        },
                        onValueChangeFinished = {
                            val position = (sliderValue * state.duration).toLong()
                            player.seekTo(position)
                            isDragging = false
                        },
                        colors = SliderDefaults.colors(
                            thumbColor = PlayerTheme.Gold,
                            activeTrackColor = PlayerTheme.Gold,
                            inactiveTrackColor = PlayerTheme.Gray
                        )
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (isDragging) TimeFormatter.format(dragPosition) else TimeFormatter.format(
                                state.currentPosition
                            ),
                            color = PlayerTheme.White,
                            fontSize = 13.sp
                        )
                        Text(
                            text = TimeFormatter.format(state.duration),
                            color = PlayerTheme.White,
                            fontSize = 13.sp
                        )
                    }
                }
            }
        }

        // --- Анимация двойного тапа (по краям) ---
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 40.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            AnimatedVisibility(
                visible = state.showSeekBackward,
                enter = fadeIn(tween(200)),
                exit = fadeOut(tween(200))
            ) {
                Box(modifier = Modifier.background(PlayerTheme.GlassPanel).padding(20.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.FastRewind, null, tint = PlayerTheme.Gold)
                        Text("-10", color = PlayerTheme.White, fontSize = 18.sp)
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(end = 40.dp),
            contentAlignment = Alignment.CenterEnd
        ) {
            AnimatedVisibility(
                visible = state.showSeekForward,
                enter = fadeIn(tween(200)),
                exit = fadeOut(tween(200))
            ) {
                Box(modifier = Modifier.background(PlayerTheme.GlassPanel).padding(20.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.FastForward, null, tint = PlayerTheme.Gold)
                        Text("+10", color = PlayerTheme.White, fontSize = 18.sp)
                    }
                }
            }
        }

        // --- Диалог выбора качества ---
        if (showQualityDialog) {
            AlertDialog(
                onDismissRequest = { showQualityDialog = false },
                title = { Text("Качество", color = PlayerTheme.White) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        videoUrls.keys.forEach { quality ->
                            Button(
                                onClick = {
                                    savedPosition = player.currentPosition
                                    savedPlayWhenReady = player.playWhenReady
                                    currentQuality = quality
                                    val newUrl = videoUrls[quality]
                                    if (newUrl != null) {
                                        player.setMediaItem(MediaItem.fromUri(Uri.parse(newUrl)))
                                        player.prepare()
                                        player.seekTo(savedPosition)
                                        player.playWhenReady = savedPlayWhenReady
                                    }
                                    showQualityDialog = false
                                },
                                modifier = Modifier.width(220.dp)
                            ) {
                                Text(quality + "p")
                            }
                        }
                    }
                },
                confirmButton = {},
                containerColor = PlayerTheme.Background
            )
        }

        // --- Сброс анимаций перемотки ---
        LaunchedEffect(state.showSeekForward) {
            if (state.showSeekForward) {
                delay(800)
                state.hideForwardAnimation()
            }
        }
        LaunchedEffect(state.showSeekBackward) {
            if (state.showSeekBackward) {
                delay(800)
                state.hideBackwardAnimation()
            }
        }
    }
}