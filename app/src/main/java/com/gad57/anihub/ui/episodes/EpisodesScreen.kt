package com.gad57.anihub.ui.episodes

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.gad57.anihub.data.remote.parser.AnimeParser
import com.gad57.anihub.data.remote.parser.Episode

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EpisodesScreen(
    animeId: String,
    animeTitle: String,
    onBack: () -> Unit,
    onEpisodeClick: (Episode, Map<String, String>, Int, List<Episode>) -> Unit // ← Добавлен четвёртый параметр (список серий)
) {
    var episodes by remember { mutableStateOf<List<Episode>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    val parser = AnimeParser()

    LaunchedEffect(animeId) {
        episodes = parser.fetchEpisodes(animeId)
        isLoading = false
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("$animeTitle — Серии") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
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
                .fillMaxSize()
        ) {
            when {
                isLoading -> {
                    CircularProgressIndicator(
                        modifier = Modifier.align(Alignment.Center)
                    )
                }
                episodes.isNotEmpty() -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(episodes) { episode ->
                            EpisodeItem(
                                episode = episode,
                                onClick = {
                                    val index = episodes.indexOf(episode)
                                    val qualityMap = mapOf(
                                        "1080" to (episode.videoUrl1080 ?: episode.videoUrl ?: ""),
                                        "720" to (episode.videoUrl720 ?: episode.videoUrl ?: ""),
                                        "480" to (episode.videoUrl480 ?: episode.videoUrl ?: "")
                                    ).filter { it.value.isNotEmpty() }
                                    onEpisodeClick(episode, qualityMap, index, episodes) // ← Передаём список
                                }
                            )
                        }
                    }
                }
                else -> {
                    Text(
                        "Серии не найдены",
                        modifier = Modifier.align(Alignment.Center)
                    )
                }
            }
        }
    }
}

@Composable
fun EpisodeItem(episode: Episode, onClick: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .clickable { onClick() }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Text(
                text = "${episode.number}. ${episode.title}",
                style = MaterialTheme.typography.bodyLarge
            )
        }
    }
}