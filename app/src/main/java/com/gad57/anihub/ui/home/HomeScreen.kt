package com.gad57.anihub.ui.home

import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Scale
import com.gad57.anihub.data.HomeCache
import com.gad57.anihub.data.local.AppDatabase
import com.gad57.anihub.data.local.entity.WatchProgress
import com.gad57.anihub.data.remote.parser.Anime
import com.gad57.anihub.data.remote.parser.AnimeParser
import com.gad57.anihub.data.remote.parser.Collection
import com.gad57.anihub.data.remote.parser.PosterCache
import com.gad57.anihub.data.remote.parser.getFullPosterUrl
import com.gad57.anihub.ui.home.components.CategoriesRow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import com.gad57.anihub.data.local.DiskCache
private val Gold = Color(0xFFFFD700)
private val DarkBackground = Color(0xFF0A0A0A)
private const val TAG = "HomeScreen"
private val SEARCH_BAR_HEIGHT = 80.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    resetSearchTrigger: androidx.lifecycle.LiveData<Long>? = null,
    onAnimeClick: (String, String) -> Unit = { _, _ -> },
    onContinueWatching: (WatchProgress) -> Unit = {},
    onGenreClick: (Int, String) -> Unit = { _, _ -> }
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    var resetTriggerValue by remember { mutableStateOf<Long?>(null) }

    // Наблюдаем за триггером сброса
    androidx.compose.runtime.DisposableEffect(resetSearchTrigger) {
        val observer = androidx.lifecycle.Observer<Long> { timestamp ->
            resetTriggerValue = timestamp
        }
        resetSearchTrigger?.observeForever(observer)
        onDispose {
            resetSearchTrigger?.removeObserver(observer)
        }
    }

    // ==========================================
    // СОСТОЯНИЯ
    // ==========================================

    var heroAnime by remember { mutableStateOf(HomeCache.heroAnime ?: emptyList()) }
    var collections by remember { mutableStateOf(HomeCache.collections ?: emptyList()) }
    var popularAnime by remember { mutableStateOf(HomeCache.popularAnime ?: emptyList()) }
    var watchProgress by remember { mutableStateOf<List<WatchProgress>>(emptyList()) }

    // ✅ Кураторские топы (с сервера)
    var curatedTops by remember { mutableStateOf<List<Collection>>(emptyList()) }
    var isLoadingCurated by remember { mutableStateOf(true) }

    var isLoadingHero by remember { mutableStateOf(!HomeCache.isFresh()) }
    var isLoadingCollections by remember { mutableStateOf(!HomeCache.isFresh()) }
    var isLoadingPopular by remember { mutableStateOf(!HomeCache.isFresh()) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    var searchQuery by remember { mutableStateOf("") }
    var searchResults by remember { mutableStateOf<List<Anime>>(emptyList()) }
    var isSearching by remember { mutableStateOf(false) }
    var hasSearched by remember { mutableStateOf(false) }

    // ==========================================
    // СБРОС ПОИСКА
    // ==========================================

    LaunchedEffect(resetTriggerValue) {
        if (resetTriggerValue != null) {
            Log.d(TAG, "🔄 Сбрасываем поиск по триггеру")
            searchQuery = ""
            searchResults = emptyList()
            isSearching = false
            hasSearched = false
            focusManager.clearFocus()
            keyboardController?.hide()
        }
    }

    // ==========================================
    // ЗАГРУЗКА ДАННЫХ
    // ==========================================

    LaunchedEffect(Unit) {
        Log.d(TAG, "📡 Загрузка данных для HomeScreen...")
        Log.d(TAG, "🔍 DEBUG: isLoadingHero=$isLoadingHero, heroAnime=${heroAnime.size}")
        Log.d(TAG, "🔍 DEBUG: isLoadingPopular=$isLoadingPopular, popularAnime=${popularAnime.size}")
        Log.d(TAG, "🔍 DEBUG: isLoadingCurated=$isLoadingCurated, curatedTops=${curatedTops.size}")
        Log.d(TAG, "🔍 DEBUG: isLoadingCollections=$isLoadingCollections, collections=${collections.size}")
        val parser = AnimeParser()

        // ==========================================
        // 1. МГНОВЕННО показать из кэша (L1 RAM → L2 Disk)
        // ==========================================

        // L1: RAM-кэш (HomeCache)
        if (HomeCache.isFresh()) {
            Log.d(TAG, "✅ L1 RAM кэш свежий")
        } else {
            // L2: Disk-кэш (Room) — даже если устарел!
            Log.d(TAG, "🔄 L1 устарел, пробуем L2 Disk...")

            val diskHero = DiskCache.getList<Anime>(context, "hero", DiskCache.TTL_HERO)
            val diskCollections = DiskCache.getList<Collection>(context, "collections", DiskCache.TTL_COLLECTIONS)
            val diskPopular = DiskCache.getList<Anime>(context, "popular", DiskCache.TTL_POPULAR)
            val diskCurated = DiskCache.getList<Collection>(context, "curated_tops", DiskCache.TTL_CURATED_TOPS)

            if (diskHero != null) {
                heroAnime = diskHero
                isLoadingHero = false
                diskHero.forEach { PosterCache.put(it.id, it.posterUrl) }
            }
            if (diskCollections != null) {
                collections = diskCollections
                isLoadingCollections = false
                diskCollections.flatMap { it.animeList }.forEach { PosterCache.put(it.id, it.posterUrl) }
            }
            if (diskPopular != null) {
                popularAnime = diskPopular
                isLoadingPopular = false
                diskPopular.forEach { PosterCache.put(it.id, it.posterUrl) }
            }
            if (diskCurated != null) {
                curatedTops = diskCurated
                isLoadingCurated = false
            }
        }

        // ==========================================
        // 2. В ФОНЕ загрузить свежие данные с сервера (L3)
        // ==========================================

        val heroJob = launch {
            try {
                val freshHero = parser.fetchHero()
                heroAnime = freshHero
                freshHero.forEach { PosterCache.put(it.id, it.posterUrl) }
                isLoadingHero = false

                // Сохраняем в L1 (RAM) и L2 (Disk)
                HomeCache.update(freshHero, collections, popularAnime)
                DiskCache.put(context, "hero", freshHero)

                Log.d(TAG, "✅ HERO загружено: ${freshHero.size}")
            } catch (e: Exception) {
                Log.e(TAG, "❌ Ошибка HERO: ${e.message}")
                isLoadingHero = false
            }
        }

        val collectionsJob = launch {
            try {
                val freshCollections = parser.fetchCollections()
                collections = freshCollections
                freshCollections.flatMap { it.animeList }.forEach { PosterCache.put(it.id, it.posterUrl) }
                isLoadingCollections = false

                DiskCache.put(context, "collections", freshCollections)

                Log.d(TAG, "✅ Коллекции загружены: ${freshCollections.size}")
            } catch (e: Exception) {
                Log.e(TAG, "❌ Ошибка коллекций: ${e.message}")
                isLoadingCollections = false
            }
        }

        val popularJob = launch {
            try {
                val freshPopular = parser.fetchPopular()
                popularAnime = freshPopular
                freshPopular.forEach { PosterCache.put(it.id, it.posterUrl) }
                isLoadingPopular = false

                DiskCache.put(context, "popular", freshPopular)

                Log.d(TAG, "✅ Популярное загружено: ${freshPopular.size}")
            } catch (e: Exception) {
                Log.e(TAG, "❌ Ошибка популярного: ${e.message}")
                isLoadingPopular = false
            }
        }

        val curatedJob = launch {
            try {
                val tops = parser.fetchCuratedTops()
                curatedTops = tops
                isLoadingCurated = false

                DiskCache.put(context, "curated_tops", tops)

                Log.d(TAG, "✅ Топы загружены: ${tops.size}")
            } catch (e: Exception) {
                Log.e(TAG, "❌ Ошибка топов: ${e.message}")
                isLoadingCurated = false
            }
        }

        heroJob.join()
        collectionsJob.join()
        popularJob.join()
        curatedJob.join()

        // Обновляем RAM-кэш
        HomeCache.update(heroAnime, collections, popularAnime)

        // Загрузка прогресса просмотра
        try {
            val db = AppDatabase.getInstance(context)
            watchProgress = db.watchProgressDao().getAllProgress().first()
            Log.d(TAG, "✅ Прогресс просмотра: ${watchProgress.size}")
        } catch (e: Exception) {
            Log.e(TAG, "❌ Ошибка прогресса: ${e.message}")
        }

        // Очистка устаревших записей disk-кэша
        DiskCache.cleanup(context)
    }

    // ==========================================
    // АВТОПОИСК + ПОИСК ПО ID
    // ==========================================

    LaunchedEffect(searchQuery) {
        if (searchQuery.isBlank()) {
            searchResults = emptyList()
            hasSearched = false
            isSearching = false
            return@LaunchedEffect
        }
        delay(300)
        isSearching = true
        hasSearched = true
        Log.d(TAG, "🔍 Поиск: '$searchQuery'")
        try {
            val parser = AnimeParser()

            // 1. Обычный поиск по названию
            val results = parser.searchAnime(searchQuery).toMutableList()

            // 2. Если запрос — число, дополнительно ищем по ID
            val trimmed = searchQuery.trim()
            if (trimmed.isNotEmpty() && trimmed.all { it.isDigit() }) {
                try {
                    val details = parser.fetchAnimeDetails(trimmed)
                    if (details != null) {
                        val animeById = Anime(
                            id = details.id,
                            title = details.title,
                            posterUrl = details.posterUrl
                        )
                        // Добавляем в начало, если ещё нет в результатах
                        if (results.none { it.id == animeById.id }) {
                            results.add(0, animeById)
                            PosterCache.put(animeById.id, animeById.posterUrl)
                            Log.d(TAG, "🔢 Найдено по ID: ${details.title}")
                        }
                    }
                } catch (e: Exception) {
                    Log.d(TAG, "🔢 По ID не найдено: $trimmed")
                }
            }

            searchResults = results
            Log.d(TAG, "✅ Найдено: ${searchResults.size} аниме")
        } catch (e: Exception) {
            Log.e(TAG, "❌ Ошибка поиска: ${e.message}")
            searchResults = emptyList()
        } finally {
            isSearching = false
        }
    }

    // ==========================================
    // ЭКРАН ОШИБКИ
    // ==========================================

    if (errorMessage != null) {
        Box(
            modifier = Modifier.fillMaxSize().background(DarkBackground),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Default.Error, null, tint = Color.Red, modifier = Modifier.size(64.dp))
                Spacer(modifier = Modifier.height(16.dp))
                Text("Ошибка загрузки", color = Color.White, style = MaterialTheme.typography.titleLarge)
                Spacer(modifier = Modifier.height(8.dp))
                Text(errorMessage ?: "", color = Color.White.copy(alpha = 0.6f))
            }
        }
        return
    }

    // ==========================================
    // ОСНОВНОЙ ЭКРАН
    // ==========================================

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(DarkBackground)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {
                    focusManager.clearFocus()
                    keyboardController?.hide()
                }
            )
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = SEARCH_BAR_HEIGHT)
        ) {
            if (searchQuery.isNotBlank()) {
                // ==========================================
                // РЕЖИМ ПОИСКА
                // ==========================================

                if (isSearching) {
                    item {
                        Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = Gold)
                        }
                    }
                } else if (searchResults.isEmpty() && hasSearched) {
                    item {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(Icons.Default.SearchOff, null, tint = Color.White.copy(alpha = 0.5f), modifier = Modifier.size(80.dp))
                            Spacer(modifier = Modifier.height(16.dp))
                            Text("Ничего не нашлось", color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            Spacer(modifier = Modifier.height(8.dp))
                            Text("Попробуйте изменить запрос или введите ID аниме", color = Color.White.copy(alpha = 0.6f))
                        }
                    }
                } else {
                    items(searchResults, key = { it.id }) { anime ->
                        SearchResultCard(
                            anime = anime,
                            onClick = {
                                Log.d(TAG, "👆 Клик: ${anime.title}")
                                onAnimeClick(anime.id, anime.title)
                            }
                        )
                    }
                }
            } else {
                // ==========================================
                // ОБЫЧНЫЙ РЕЖИМ
                // ==========================================

                // 1. HERO-баннер
                if (isLoadingHero) {
                    item {
                        Box(
                            modifier = Modifier.fillMaxWidth().height(280.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = Gold)
                        }
                    }
                } else if (heroAnime.isNotEmpty()) {
                    item {
                        HeroBanner(animeList = heroAnime, onAnimeClick = onAnimeClick)
                    }
                }

                // 2. Продолжить просмотр
                if (watchProgress.isNotEmpty()) {
                    item { SectionHeader(title = "Продолжить просмотр") }
                    item {
                        ContinueWatchingRow(
                            progressList = watchProgress,
                            onContinueWatching = { progress ->
                                Log.d(TAG, "▶️ Продолжить: ${progress.animeTitle}")
                                onContinueWatching(progress)
                            }
                        )
                    }
                }

                // 3. Последние обновления
                if (isLoadingPopular) {
                    item { SectionHeader(title = "Последние обновления") }
                    item {
                        Box(
                            modifier = Modifier.fillMaxWidth().padding(32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = Gold)
                        }
                    }
                } else if (popularAnime.isNotEmpty()) {
                    item { SectionHeader(title = "Последние обновления") }
                    item { AnimeRow(animeList = popularAnime, onAnimeClick = onAnimeClick) }
                }

                // 4. Категории (жанры)
                item {
                    CategoriesRow(
                        onGenreClick = { genreId, genreName ->
                            onGenreClick(genreId, genreName)
                        }
                    )
                }

                // ==========================================
                // 5. КУРАТОРСКИЕ ТОПЫ (с сервера)
                // ==========================================

                if (isLoadingCurated) {
                    item {
                        Box(
                            modifier = Modifier.fillMaxWidth().padding(32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                CircularProgressIndicator(color = Gold)
                                Spacer(modifier = Modifier.height(8.dp))
                                Text("Загрузка подборок...", color = Color.White.copy(alpha = 0.6f))
                            }
                        }
                    }
                } else {
                    curatedTops.forEach { top ->
                        if (top.animeList.isNotEmpty()) {
                            item { SectionHeader(title = top.title) }
                            item { AnimeRow(animeList = top.animeList, onAnimeClick = onAnimeClick) }
                        }
                    }
                }

                // ==========================================
                // 6. КАСТОМНЫЕ ПОДБОРКИ (с сервера)
                // ==========================================

                if (isLoadingCollections) {
                    item {
                        Box(
                            modifier = Modifier.fillMaxWidth().padding(32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                CircularProgressIndicator(color = Gold)
                                Spacer(modifier = Modifier.height(8.dp))
                                Text("Загрузка подборок...", color = Color.White.copy(alpha = 0.6f))
                            }
                        }
                    }
                } else {
                    collections.forEach { collection ->
                        item { SectionHeader(title = collection.title) }
                        item { AnimeRow(animeList = collection.animeList, onAnimeClick = onAnimeClick) }
                    }
                }

                item { Spacer(modifier = Modifier.height(16.dp)) }
            }
        }

        // ==========================================
        // SEARCHBAR
        // ==========================================

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
        ) {
            SearchBar(
                query = searchQuery,
                onQueryChange = { searchQuery = it },
                onSearch = {},
                focusManager = focusManager,
                keyboardController = keyboardController
            )
        }
    }
}

// ==========================================
// 🎬 HERO-БАННЕР
// ==========================================

@Composable
private fun HeroBanner(animeList: List<Anime>, onAnimeClick: (String, String) -> Unit) {
    val pagerState = rememberPagerState(pageCount = { animeList.size })

    LaunchedEffect(pagerState) {
        while (true) {
            delay(5000)
            val nextPage = (pagerState.currentPage + 1) % animeList.size
            pagerState.animateScrollToPage(nextPage)
        }
    }

    Column {
        Box(modifier = Modifier.fillMaxWidth().height(280.dp)) {
            HorizontalPager(state = pagerState, modifier = Modifier.fillMaxSize()) { page ->
                val anime = animeList[page]

                Box(modifier = Modifier.fillMaxSize().clickable { onAnimeClick(anime.id, anime.title) }) {
                    AsyncImage(
                        model = ImageRequest.Builder(LocalContext.current)
                            .data(getFullPosterUrl(anime.posterUrl))
                            .crossfade(true).scale(Scale.FILL).build(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )

                    Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.7f)))

                    Row(modifier = Modifier.fillMaxSize().padding(20.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        AsyncImage(
                            model = ImageRequest.Builder(LocalContext.current)
                                .data(getFullPosterUrl(anime.posterUrl))
                                .crossfade(true).scale(Scale.FILL).build(),
                            contentDescription = anime.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.width(120.dp).fillMaxHeight().clip(RoundedCornerShape(12.dp))
                        )

                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.SpaceBetween) {
                            Column {
                                Text(
                                    anime.title,
                                    color = Color.White,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    "2024 • Сёнэн, Экшен",
                                    color = Color.White.copy(alpha = 0.7f),
                                    style = MaterialTheme.typography.bodySmall
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    "Захватывающая история о приключениях и дружбе.",
                                    color = Color.White.copy(alpha = 0.8f),
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Button(onClick = { onAnimeClick(anime.id, anime.title) }, colors = ButtonDefaults.buttonColors(containerColor = Gold), shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth()) {
                                Icon(Icons.Default.PlayArrow, null, tint = Color.Black)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Смотреть", color = Color.Black, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

        Row(modifier = Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.Center) {
            repeat(animeList.size) { index ->
                val isSelected = pagerState.currentPage == index
                Box(modifier = Modifier.padding(horizontal = 4.dp).size(if (isSelected) 8.dp else 6.dp).clip(CircleShape).background(if (isSelected) Gold else Color.White.copy(alpha = 0.3f)))
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
    }
}

// ==========================================
// 🔍 SEARCHBAR
// ==========================================

@Composable
private fun SearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    onSearch: () -> Unit,
    focusManager: FocusManager,
    keyboardController: androidx.compose.ui.platform.SoftwareKeyboardController?
) {
    var isFocused by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color.Transparent)
            .shadow(elevation = 8.dp, shape = RoundedCornerShape(0.dp))
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            modifier = Modifier
                .fillMaxWidth()
                .onFocusChanged { focusState ->
                    isFocused = focusState.isFocused
                },
            placeholder = {
                Text(
                    "Поиск аниме...",
                    color = Color.White.copy(alpha = 0.5f),
                    fontWeight = FontWeight.Medium
                )
            },
            leadingIcon = {
                Icon(
                    Icons.Default.Search,
                    contentDescription = null,
                    tint = if (isFocused) Gold else Color.White,
                    modifier = Modifier.size(24.dp)
                )
            },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = {
                        onQueryChange("")
                        focusManager.clearFocus()
                        keyboardController?.hide()
                    }) {
                        Icon(
                            Icons.Default.Clear,
                            "Очистить",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            textStyle = MaterialTheme.typography.bodyLarge.copy(
                color = Color.White,
                fontWeight = FontWeight.Medium
            ),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Color.Transparent,
                unfocusedBorderColor = Color.Transparent,
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White,
                cursorColor = Gold,
                focusedContainerColor = Color.Black.copy(alpha = 0.75f),
                unfocusedContainerColor = Color.Black.copy(alpha = 0.50f),
                focusedLeadingIconColor = Gold,
                unfocusedLeadingIconColor = Color.White,
                focusedTrailingIconColor = Color.White,
                unfocusedTrailingIconColor = Color.White,
                focusedPlaceholderColor = Color.White.copy(alpha = 0.4f),
                unfocusedPlaceholderColor = Color.White.copy(alpha = 0.5f)
            )
        )
    }
}

// ==========================================
// ▶️ ПРОДОЛЖИТЬ ПРОСМОТР
// ==========================================

@Composable
private fun ContinueWatchingRow(progressList: List<WatchProgress>, onContinueWatching: (WatchProgress) -> Unit) {
    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        items(progressList, key = { it.animeId }) { progress ->
            ContinueWatchingCard(progress = progress, onClick = { onContinueWatching(progress) })
        }
    }
    Spacer(modifier = Modifier.height(16.dp))
}

@Composable
private fun ContinueWatchingCard(progress: WatchProgress, onClick: () -> Unit) {
    Card(
        modifier = Modifier.width(200.dp).clickable { onClick() },
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = 0.05f))
    ) {
        Column {
            Box(modifier = Modifier.fillMaxWidth().height(120.dp)) {
                AsyncImage(model = getFullPosterUrl(progress.posterUrl), contentDescription = progress.animeTitle, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                Box(modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth().height(4.dp).background(Color.White.copy(alpha = 0.2f))) {
                    Box(modifier = Modifier.fillMaxHeight().fillMaxWidth(progress.progress).background(Gold))
                }
            }
            Column(modifier = Modifier.padding(12.dp)) {
                Text(progress.animeTitle, color = Color.White, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("Серия ${progress.episodeNumber}", color = Color.White.copy(alpha = 0.6f), style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

// ==========================================
// 📋 РЯД АНИМЕ
// ==========================================

@Composable
private fun AnimeRow(animeList: List<Anime>, onAnimeClick: (String, String) -> Unit) {
    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        items(animeList, key = { it.id }) { anime ->
            AnimeCard(anime = anime, onClick = { onAnimeClick(anime.id, anime.title) })
        }
    }
    Spacer(modifier = Modifier.height(16.dp))
}

@Composable
private fun AnimeCard(anime: Anime, onClick: () -> Unit) {
    Card(
        modifier = Modifier.width(150.dp).clickable { onClick() },
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent)
    ) {
        Column {
            AsyncImage(
                model = ImageRequest.Builder(LocalContext.current)
                    .data(getFullPosterUrl(anime.posterUrl))
                    .crossfade(true).scale(Scale.FILL).build(),
                contentDescription = anime.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxWidth().height(220.dp).clip(RoundedCornerShape(12.dp))
            )
            Text(anime.title, color = Color.White, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 8.dp))
        }
    }
}

// ==========================================
// 🔍 РЕЗУЛЬТАТ ПОИСКА
// ==========================================

@Composable
private fun SearchResultCard(anime: Anime, onClick: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .clickable { onClick() },
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = 0.05f))
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            AsyncImage(
                model = ImageRequest.Builder(LocalContext.current)
                    .data(getFullPosterUrl(anime.posterUrl))
                    .crossfade(true).scale(Scale.FILL).build(),
                contentDescription = anime.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.width(80.dp).height(120.dp).clip(RoundedCornerShape(8.dp))
            )

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
                Text(anime.title, color = Color.White, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Spacer(modifier = Modifier.height(4.dp))
                Text("Нажмите для просмотра", color = Color.White.copy(alpha = 0.6f), style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

// ==========================================
// 📌 ЗАГОЛОВОК СЕКЦИИ
// ==========================================

@Composable
private fun SectionHeader(title: String) {
    Text(text = title, color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp))
}