package com.gad57.anihub.ui.genre

import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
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
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Scale
import com.gad57.anihub.data.remote.parser.Anime
import com.gad57.anihub.data.remote.parser.AnimeParser
import com.gad57.anihub.data.remote.parser.getFullPosterUrl

private val Gold = Color(0xFFFFD700)
private val DarkBackground = Color(0xFF0A0A0A)
private const val TAG = "GenreScreen"
private const val PAGE_SIZE = 40

@Composable
fun GenreScreen(
    genreId: Int,
    genreName: String,
    onBack: () -> Unit,
    onAnimeClick: (String, String) -> Unit
) {
    // ✅ Оптимизация 1: AnimeParser в remember (один экземпляр)
    val parser = remember { AnimeParser() }

    var animeList by remember { mutableStateOf<List<Anime>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var isLoadingMore by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var currentPage by remember { mutableStateOf(1) }
    var hasMorePages by remember { mutableStateOf(true) }

    // ✅ Оптимизация 2: Пагинация — отслеживание скролла
    val gridState = rememberLazyGridState()

    // Первая загрузка
    LaunchedEffect(genreId) {
        Log.d(TAG, "🎭 Загружаем аниме жанра #$genreId ($genreName)")
        try {
            val results = parser.fetchReleasesByGenre(genreId, page = 1, limit = PAGE_SIZE)
            animeList = results
            currentPage = 1
            hasMorePages = results.size >= PAGE_SIZE
            isLoading = false
            Log.d(TAG, "✅ Найдено: ${results.size} аниме")
        } catch (e: Exception) {
            Log.e(TAG, "❌ Ошибка: ${e.message}")
            errorMessage = e.message
            isLoading = false
        }
    }

    // ✅ Подгрузка при скролле до конца
    val lastVisibleItem by remember {
        derivedStateOf {
            gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
        }
    }

    LaunchedEffect(lastVisibleItem) {
        if (lastVisibleItem >= animeList.size - 6 && hasMorePages && !isLoadingMore && !isLoading) {
            isLoadingMore = true
            val nextPage = currentPage + 1
            Log.d(TAG, "📄 Подгружаем страницу $nextPage...")

            try {
                val moreResults = parser.fetchReleasesByGenre(genreId, page = nextPage, limit = PAGE_SIZE)
                if (moreResults.isNotEmpty()) {
                    // Убираем дубликаты по ID
                    val existingIds = animeList.map { it.id }.toSet()
                    val newItems = moreResults.filter { it.id !in existingIds }
                    animeList = animeList + newItems
                    currentPage = nextPage
                    hasMorePages = moreResults.size >= PAGE_SIZE
                    Log.d(TAG, "✅ Подгружено: ${newItems.size} новых аниме (всего: ${animeList.size})")
                } else {
                    hasMorePages = false
                }
            } catch (e: Exception) {
                Log.e(TAG, "❌ Ошибка подгрузки: ${e.message}")
            }
            isLoadingMore = false
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(DarkBackground)
    ) {
        when {
            isLoading -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = Gold)
                }
            }
            errorMessage != null -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            "Ошибка загрузки",
                            color = Color.White,
                            style = MaterialTheme.typography.titleLarge
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            errorMessage ?: "",
                            color = Color.White.copy(alpha = 0.6f)
                        )
                    }
                }
            }
            animeList.isEmpty() -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Ничего не найдено", color = Color.White)
                }
            }
            else -> {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    state = gridState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        top = 72.dp,
                        start = 16.dp,
                        end = 16.dp,
                        bottom = 100.dp
                    ),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    items(animeList, key = { it.id }) { anime ->
                        AnimeCard(
                            anime = anime,
                            onClick = { onAnimeClick(anime.id, anime.title) }
                        )
                    }

                    // ✅ Индикатор подгрузки внизу
                    if (isLoadingMore) {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(
                                    color = Gold,
                                    modifier = Modifier.size(32.dp),
                                    strokeWidth = 2.dp
                                )
                            }
                        }
                    }
                }
            }
        }

        // TOPBAR
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .background(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.Black.copy(alpha = 0.85f),
                            Color.Black.copy(alpha = 0.5f),
                            Color.Transparent
                        ),
                        startY = 0f,
                        endY = 250f
                    )
                )
                .windowInsetsPadding(WindowInsets.statusBars)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Назад",
                        tint = Color.White,
                        modifier = Modifier.size(28.dp)
                    )
                }
                Text(
                    text = genreName,
                    color = Color.White,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(start = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun AnimeCard(anime: Anime, onClick: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() },
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent)
    ) {
        Column {
            AsyncImage(
                model = ImageRequest.Builder(LocalContext.current)
                    .data(getFullPosterUrl(anime.posterUrl))
                    .crossfade(true)
                    .scale(Scale.FILL)
                    .build(),
                contentDescription = anime.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp)
                    .clip(RoundedCornerShape(12.dp))
            )
            Text(
                text = anime.title,
                color = Color.White,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 8.dp)
            )
        }
    }
}