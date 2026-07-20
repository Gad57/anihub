package com.gad57.anihub.ui.home.components

import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.gad57.anihub.data.remote.parser.AnimeParser
import com.gad57.anihub.data.remote.parser.Genre
import com.gad57.anihub.data.remote.parser.GenreCatalog
import com.gad57.anihub.data.remote.parser.getFullImageUrl

private val Gold = Color(0xFFFFD700)
private const val TAG = "CategoriesRow"

@Composable
fun CategoriesRow(
    onGenreClick: (Int, String) -> Unit
) {
    Log.d(TAG, "🎬 CategoriesRow отрисовывается")

    var genres by remember { mutableStateOf<List<Genre>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        Log.d(TAG, "🚀 LaunchedEffect запущен")
        try {
            Log.d(TAG, "📡 Создаём AnimeParser...")
            val parser = AnimeParser()

            Log.d(TAG, "📡 Вызываем GenreCatalog.getGenres()...")
            val result = GenreCatalog.getGenres(parser)

            Log.d(TAG, "✅ Получено жанров: ${result.size}")
            genres = result
            isLoading = false

            if (result.isEmpty()) {
                Log.w(TAG, "⚠️ Список жанров пустой!")
                error = "Список жанров пустой"
            }
        } catch (e: Exception) {
            Log.e(TAG, "❌ Ошибка: ${e.message}", e)
            error = e.message
            isLoading = false
        }
    }

    Column {
        Text(
            text = "Категории",
            color = Color.White,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
        )

        when {
            isLoading -> {
                Log.d(TAG, "⏳ Показываем лоадер")
                Box(
                    modifier = Modifier.fillMaxWidth().padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = Gold)
                }
            }
            error != null -> {
                Log.d(TAG, "❌ Показываем ошибку: $error")
                Box(
                    modifier = Modifier.fillMaxWidth().padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Ошибка: $error",
                        color = Color.Red.copy(alpha = 0.8f),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
            genres.isEmpty() -> {
                Log.d(TAG, "⚠️ genres.isEmpty() = true")
                Box(
                    modifier = Modifier.fillMaxWidth().padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Жанры не найдены",
                        color = Color.White.copy(alpha = 0.5f),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
            else -> {
                Log.d(TAG, "✅ Показываем ${genres.size} жанров")
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    itemsIndexed(genres) { index, genre ->
                        GenreCard(
                            genre = genre,
                            gradient = GenreCatalog.getGradient(index),
                            onClick = { onGenreClick(genre.id, genre.name) }
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Composable
private fun GenreCard(
    genre: Genre,
    gradient: Pair<Long, Long>,
    onClick: () -> Unit
) {
    val startColor = Color(gradient.first)
    val endColor = Color(gradient.second)
    val context = LocalContext.current

    Box(
        modifier = Modifier
            .width(120.dp)
            .height(140.dp)
            .shadow(
                elevation = 4.dp,
                shape = RoundedCornerShape(16.dp),
                ambientColor = endColor,
                spotColor = endColor
            )
            .clip(RoundedCornerShape(16.dp))
            .clickable { onClick() }
    ) {
        val imageUrl = genre.image?.preview ?: genre.image?.thumbnail
        if (imageUrl != null) {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(getFullImageUrl(imageUrl))
                    .crossfade(true)
                    .build(),
                contentDescription = genre.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                endColor.copy(alpha = 0.9f)
                            ),
                            startY = 100f
                        )
                    )
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(startColor, endColor)
                        )
                    )
            )
        }

        Text(
            text = genre.name,
            color = Color.White,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(12.dp)
        )
    }
}

