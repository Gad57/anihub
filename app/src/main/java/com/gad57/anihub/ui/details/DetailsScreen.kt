package com.gad57.anihub.ui.details

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.gad57.anihub.data.remote.parser.AnimeParser
import com.gad57.anihub.domain.model.Anime
import com.gad57.anihub.data.remote.parser.domain

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailsScreen(
    animeId: String,
    onBack: () -> Unit
) {
    var anime by remember { mutableStateOf<Anime?>(null) }
    var isLoading by remember { mutableStateOf(true) }

    LaunchedEffect(animeId) {
        val parser = AnimeParser()
        // Временно загружаем из списка — или просто показываем заглушку
        // Так как мы перешли на EpisodesScreen, детали больше не нужны
        isLoading = false
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(anime?.title ?: "Загрузка...") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.Default.ArrowBack,
                            contentDescription = "Назад"
                        )
                    }
                }
            )
        }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .padding(paddingValues)
                .fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "Детали аниме временно недоступны\nПерейдите к сериям",
                style = MaterialTheme.typography.bodyLarge
            )
        }
    }
}