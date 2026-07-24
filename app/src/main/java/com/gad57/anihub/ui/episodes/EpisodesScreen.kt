package com.gad57.anihub.ui.episodes

import android.util.Log
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Size
import com.gad57.anihub.data.local.AppDatabase
import com.gad57.anihub.data.remote.parser.AnimeDetails
import com.gad57.anihub.data.remote.parser.AnimeParser
import com.gad57.anihub.data.remote.parser.Episode
import com.gad57.anihub.ui.player.PlayerViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

private val Gold = Color(0xFFFFD700)
private val GoldGradient = Brush.horizontalGradient(
    colors = listOf(Color(0xFFFFB300), Color(0xFFFFD700))
)
private val DarkBackground = Color(0xFF0A0A0A)
private const val TAG = "EpisodesScreen"

@Composable
fun EpisodesScreen(
    animeId: String,
    animeTitle: String,
    viewModel: PlayerViewModel,
    onBack: () -> Unit,
    onEpisodeClick: (Int) -> Unit,
    isSaved: Boolean = false,
    onToggleFavorite: () -> Unit = {}
) {
    val context = LocalContext.current
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()

    var details by remember { mutableStateOf<AnimeDetails?>(null) }
    var isLoadingDetails by remember { mutableStateOf(true) }
    var isLoadingEpisodes by remember { mutableStateOf(true) }
    var isDescriptionExpanded by remember { mutableStateOf(false) }
    var lastWatchedEpisode by remember { mutableStateOf(0) }

    val isScrolledDown by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex >= 3 ||
                    (listState.firstVisibleItemIndex == 2 && listState.firstVisibleItemScrollOffset > 200)
        }
    }

    // ==========================================
    // ЗАГРУЗКА ДАННЫХ + ПРОГРЕСС ПРОСМОТРА
    // ==========================================

    LaunchedEffect(animeId) {
        Log.d(TAG, "🚀 Загружаем данные для animeId=$animeId")
        val parser = AnimeParser()

        // ✅ Загружаем прогресс просмотра из Room
        try {
            val dao = AppDatabase.getInstance(context).watchProgressDao()
            val progress = dao.getByAnimeId(animeId).first()
            lastWatchedEpisode = progress?.episodeNumber ?: 0
            Log.d(TAG, "📺 Последняя просмотренная серия: $lastWatchedEpisode")
        } catch (e: Exception) {
            lastWatchedEpisode = 0
        }

        // Проверяем кэш в ViewModel
        if (viewModel.cachedAnimeId == animeId) {
            details = viewModel.cachedDetails
            if (viewModel.cachedEpisodes.isNotEmpty() && viewModel.episodesList.isEmpty()) {
                viewModel.setEpisodes(animeId, viewModel.cachedDetails?.title ?: animeTitle, viewModel.cachedEpisodes, 0)
            }
            isLoadingDetails = false
            isLoadingEpisodes = false
            Log.d(TAG, "✅ Использован кэш из ViewModel")
        } else {
            val detailsJob = launch {
                try {
                    val fetchedDetails = parser.fetchAnimeDetails(animeId)
                    details = fetchedDetails
                    isLoadingDetails = false
                    Log.d(TAG, "✅ Details загружены: ${fetchedDetails?.title}")
                } catch (e: Exception) {
                    Log.e(TAG, "❌ Ошибка загрузки details: ${e.message}")
                    isLoadingDetails = false
                }
            }

            val episodesJob = launch {
                try {
                    if (viewModel.currentAnimeId != animeId || viewModel.episodesList.isEmpty()) {
                        val episodes = parser.fetchEpisodes(animeId)
                        viewModel.setEpisodes(animeId, animeTitle, episodes, 0)
                    }
                    isLoadingEpisodes = false
                    Log.d(TAG, "✅ Episodes загружены: ${viewModel.episodesList.size} серий")
                } catch (e: Exception) {
                    Log.e(TAG, "❌ Ошибка загрузки episodes: ${e.message}")
                    isLoadingEpisodes = false
                }
            }

            detailsJob.join()
            episodesJob.join()

            viewModel.cacheAnimeData(animeId, details, viewModel.episodesList)
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(DarkBackground)) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize()
        ) {
            // 🎨 БАННЕР
            item {
                BannerSection(
                    details = details,
                    animeTitle = animeTitle,
                    isLoadingDetails = isLoadingDetails,
                    onBack = onBack,
                    isSaved = isSaved,
                    onToggleFavorite = onToggleFavorite
                )
            }

            // ❤️ СЧЁТЧИК ИЗБРАННОГО
            item {
                val favCount = details?.favoritesCount ?: 0
                if (favCount > 0) {
                    Row(
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Favorite,
                            contentDescription = null,
                            tint = Gold,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "$favCount в избранном",
                            color = Color.White.copy(alpha = 0.8f),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }

            // 🏷️ ЖАНРЫ
            item {
                val genresList = details?.genres
                if (!genresList.isNullOrEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        genresList.take(4).forEach { genre ->
                            GenreChip(text = genre)
                        }
                    }
                }
            }

            // 📖 ОПИСАНИЕ
            item {
                val description = details?.description
                if (!description.isNullOrBlank()) {
                    Column(
                        modifier = Modifier
                            .padding(horizontal = 20.dp, vertical = 16.dp)
                            .animateContentSize()
                    ) {
                        Text(
                            text = description,
                            color = Color.White.copy(alpha = 0.85f),
                            style = MaterialTheme.typography.bodyMedium,
                            lineHeight = 22.sp,
                            maxLines = if (isDescriptionExpanded) Int.MAX_VALUE else 3,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (description.length > 150) {
                            Text(
                                text = if (isDescriptionExpanded) "Свернуть ▲" else "Читать далее ▼",
                                color = Gold,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier
                                    .padding(top = 4.dp)
                                    .clickable { isDescriptionExpanded = !isDescriptionExpanded }
                            )
                        }
                    }
                }
            }

            // 📺 ЗАГОЛОВОК СЕРИЙ
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .width(4.dp)
                            .height(24.dp)
                            .background(GoldGradient, RoundedCornerShape(2.dp))
                    )
                    Text(
                        text = "Серии",
                        color = Color.White,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    if (!isLoadingEpisodes) {
                        Text(
                            text = "(${viewModel.episodesList.size})",
                            color = Color.White.copy(alpha = 0.5f),
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                }
            }

            // 📺 СПИСОК СЕРИЙ
            if (isLoadingEpisodes) {
                item {
                    Box(
                        modifier = Modifier.fillMaxWidth().padding(32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = Gold)
                    }
                }
            } else {
                itemsIndexed(
                    items = viewModel.episodesList,
                    key = { _, episode -> episode.id }
                ) { index, episode ->
                    EpisodeItem(
                        episode = episode,
                        isWatched = episode.number <= lastWatchedEpisode,
                        isCurrent = episode.number == lastWatchedEpisode + 1,
                        onClick = { onEpisodeClick(index) }
                    )
                }
            }

            item {
                Spacer(modifier = Modifier.height(100.dp))
            }
        }

        // ✨ УМНАЯ ПЛАВАЮЩАЯ КНОПКА
        SmartFloatingButton(
            isScrolledDown = isScrolledDown,
            onBack = onBack,
            onScrollToTop = {
                coroutineScope.launch {
                    listState.animateScrollToItem(0)
                }
            },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 20.dp, bottom = 20.dp)
        )
    }
}

// ==========================================
// 🎨 БАННЕР
// ==========================================

@Composable
private fun BannerSection(
    details: AnimeDetails?,
    animeTitle: String,
    isLoadingDetails: Boolean,
    onBack: () -> Unit,
    isSaved: Boolean = false,
    onToggleFavorite: () -> Unit = {}
) {
    val context = LocalContext.current
    val posterUrl = details?.posterUrl

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(420.dp)
    ) {
        if (!posterUrl.isNullOrEmpty()) {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(posterUrl)
                    .crossfade(true)
                    .size(Size(1080, 1260))
                    .build(),
                contentDescription = details?.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Box(
                modifier = Modifier.fillMaxSize().background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.DarkGray.copy(alpha = 0.5f),
                            DarkBackground
                        )
                    )
                ),
                contentAlignment = Alignment.Center
            ) {
                if (isLoadingDetails) {
                    CircularProgressIndicator(color = Gold)
                } else {
                    Icon(
                        imageVector = Icons.Default.ImageNotSupported,
                        contentDescription = "Нет изображения",
                        tint = Color.Gray,
                        modifier = Modifier.size(64.dp)
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            DarkBackground.copy(alpha = 0.7f),
                            DarkBackground
                        ),
                        startY = 100f
                    )
                )
        )

        IconButton(
            onClick = onBack,
            modifier = Modifier
                .padding(16.dp)
                .align(Alignment.TopStart)
                .background(
                    Color.Black.copy(alpha = 0.5f),
                    RoundedCornerShape(50)
                )
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Назад",
                tint = Color.White
            )
        }

        IconButton(
            onClick = onToggleFavorite,
            modifier = Modifier
                .padding(16.dp)
                .align(Alignment.TopEnd)
                .background(
                    Color.Black.copy(alpha = 0.5f),
                    RoundedCornerShape(50)
                )
        ) {
            Icon(
                imageVector = if (isSaved) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                contentDescription = if (isSaved) "Убрать из избранного" else "В избранное",
                tint = if (isSaved) Color(0xFFFF5722) else Color.White
            )
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(horizontal = 20.dp, vertical = 24.dp)
        ) {
            Text(
                text = details?.title ?: animeTitle,
                color = Color.White,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            details?.titleEnglish?.takeIf { it.isNotBlank() }?.let { englishTitle ->
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = englishTitle,
                    color = Color.White.copy(alpha = 0.7f),
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (details != null) {
                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    details.year?.let { MetaBadge(text = it.toString()) }
                    details.type?.let { MetaBadge(text = it) }
                    details.ageRating?.let { MetaBadge(text = it, isAccent = true) }
                    details.episodesTotal?.let { MetaBadge(text = "$it серий") }
                }
            }
        }
    }
}

// ==========================================
// 📺 КАРТОЧКА СЕРИИ (с прогрессом просмотра)
// ==========================================

@Composable
private fun EpisodeItem(
    episode: Episode,
    isWatched: Boolean,
    isCurrent: Boolean,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 6.dp)
            .clickable { onClick() },
        colors = CardDefaults.cardColors(
            containerColor = when {
                isCurrent -> Gold.copy(alpha = 0.1f)
                isWatched -> Color.White.copy(alpha = 0.02f)
                else -> Color.White.copy(alpha = 0.05f)
            }
        ),
        shape = RoundedCornerShape(12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Кружок с номером серии
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .background(
                        brush = when {
                            isWatched -> Brush.horizontalGradient(
                                colors = listOf(
                                    Color.Gray.copy(alpha = 0.4f),
                                    Color.Gray.copy(alpha = 0.3f)
                                )
                            )
                            else -> GoldGradient
                        },
                        shape = RoundedCornerShape(50)
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (isWatched) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.6f),
                        modifier = Modifier.size(18.dp)
                    )
                } else {
                    Text(
                        text = "${episode.number}",
                        color = Color.Black,  // ✅ всегда чёрный на золотом фоне
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    )
                }
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = episode.title ?: "Серия ${episode.number}",
                    color = when {
                        isWatched -> Color.White.copy(alpha = 0.35f)
                        isCurrent -> Gold
                        else -> Color.White
                    },
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = when {
                        isWatched -> "Просмотрено"
                        isCurrent -> "Продолжить"
                        else -> "Серия ${episode.number}"
                    },
                    color = when {
                        isWatched -> Color.White.copy(alpha = 0.25f)
                        isCurrent -> Gold.copy(alpha = 0.7f)
                        else -> Color.White.copy(alpha = 0.5f)
                    },
                    style = MaterialTheme.typography.bodySmall
                )
            }

            // Иконка справа
            Icon(
                imageVector = when {
                    isWatched -> Icons.Default.CheckCircle
                    else -> Icons.Default.PlayCircle
                },
                contentDescription = null,
                tint = when {
                    isWatched -> Color.White.copy(alpha = 0.2f)
                    isCurrent -> Gold
                    else -> Gold.copy(alpha = 0.6f)
                },
                modifier = Modifier.size(32.dp)
            )
        }
    }
}

// ==========================================
// ВСПОМОГАТЕЛЬНЫЕ КОМПОНЕНТЫ
// ==========================================

@Composable
private fun SmartFloatingButton(
    isScrolledDown: Boolean,
    onBack: () -> Unit,
    onScrollToTop: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(56.dp)
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.75f))
            .clickable {
                if (isScrolledDown) {
                    onScrollToTop()
                } else {
                    onBack()
                }
            },
        contentAlignment = Alignment.Center
    ) {
        AnimatedContent(
            targetState = isScrolledDown,
            transitionSpec = {
                (fadeIn(animationSpec = tween(200))) togetherWith
                        (fadeOut(animationSpec = tween(200)))
            },
            label = "smart_button_icon"
        ) { scrolled ->
            Icon(
                imageVector = if (scrolled) {
                    Icons.Default.KeyboardArrowUp
                } else {
                    Icons.AutoMirrored.Filled.ArrowBack
                },
                contentDescription = if (scrolled) "Наверх" else "Назад",
                tint = Gold,
                modifier = Modifier.size(32.dp)
            )
        }
    }
}

@Composable
private fun MetaBadge(text: String, isAccent: Boolean = false) {
    Box(
        modifier = Modifier
            .background(
                color = if (isAccent) Gold.copy(alpha = 0.2f) else Color.White.copy(alpha = 0.15f),
                shape = RoundedCornerShape(4.dp)
            )
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Text(
            text = text,
            color = if (isAccent) Gold else Color.White,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun GenreChip(text: String) {
    Box(
        modifier = Modifier
            .background(
                color = Color.White.copy(alpha = 0.08f),
                shape = RoundedCornerShape(16.dp)
            )
            .padding(horizontal = 14.dp, vertical = 6.dp)
    ) {
        Text(
            text = text,
            color = Gold,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Medium
        )
    }
}