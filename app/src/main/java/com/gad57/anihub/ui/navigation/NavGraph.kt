package com.gad57.anihub.ui.navigation

import android.util.Log
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.gad57.anihub.ui.components.AnimatedBottomBar
import com.gad57.anihub.ui.components.BottomNavItem
import com.gad57.anihub.ui.episodes.EpisodesScreen
import com.gad57.anihub.ui.feed.FeedScreen
import com.gad57.anihub.ui.genre.GenreScreen
import com.gad57.anihub.ui.home.HomeScreen
import com.gad57.anihub.ui.main.MainActivity
import com.gad57.anihub.ui.player.PlayerScreen
import com.gad57.anihub.ui.player.PlayerViewModel
import com.gad57.anihub.ui.profile.ProfileScreen
import java.net.URLEncoder
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import com.gad57.anihub.data.repository.SavedAnimeRepository
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collect
// ==========================================
// 📲 ПРИЁМНИК КЛИКОВ ПО УВЕДОМЛЕНИЯМ
// MainActivity пишет сюда animeId, NavGraph — открывает карточку
// ==========================================
object DeepLinkState {
    val pendingAnimeId = MutableStateFlow<String?>(null)
}
@Composable
fun NavGraph() {

    val navController = rememberNavController()

    // ✅ Клик по уведомлению → открыть карточку аниме
    LaunchedEffect(Unit) {
        DeepLinkState.pendingAnimeId.collect { animeId ->
            if (animeId != null) {
                navController.navigate("episodes/$animeId") {
                    launchSingleTop = true
                }
                DeepLinkState.pendingAnimeId.value = null   // сбрасываем, чтобы не повторилось
            }
        }
    }


    val context = LocalContext.current
    val activity = context as? MainActivity
    val playerViewModel: PlayerViewModel = viewModel()

    val hiddenBottomBarRoutes = listOf("player")

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route?.substringBefore("/") ?: ""

    var lastVisibleTab by remember { mutableStateOf("feed") }

    if (currentRoute !in hiddenBottomBarRoutes) {
        lastVisibleTab = when (currentRoute) {
            "feed" -> "feed"
            "search", "episodes", "genre" -> "search"
            "profile" -> "profile"
            else -> "feed"
        }
    }

    val selectedTab = lastVisibleTab

    LaunchedEffect(currentRoute) {
        if (currentRoute != "player") {
            activity?.showSystemBars()
        }
    }

    Scaffold(
        bottomBar = {
            val shouldShowBottomBar = currentRoute !in hiddenBottomBarRoutes

            if (shouldShowBottomBar) {
                AnimatedBottomBar(
                    items = listOf(
                        BottomNavItem("feed", "Лента", Icons.Filled.VideoLibrary),
                        BottomNavItem("search", "Главная", Icons.Filled.Home),
                        BottomNavItem("profile", "Моё", Icons.Filled.Person)
                    ),
                    selectedRoute = selectedTab,
                    onItemSelected = { item ->
                        Log.d("NavGraph", "🎯 Клик по табу: ${item.route}, current=$currentRoute")

                        // Сброс поиска при повторном клике на "Главная"
                        if (item.route == "search" && currentRoute == "search") {
                            navController.currentBackStackEntry
                                ?.savedStateHandle
                                ?.set("reset_search", System.currentTimeMillis())
                        }

                        // Пытаемся вернуться на корень выбранного таба
                        val popped = navController.popBackStack(item.route, inclusive = false)

                        if (!popped) {
                            // Таб не найден в стеке — navigate на него
                            navController.navigate(item.route) {
                                popUpTo(navController.graph.findStartDestination().id) {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        }
                    }
                )
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = "feed",
            modifier = Modifier.padding(innerPadding)
        ) {
            composable("feed") {
                FeedScreen(
                    onAnimeClick = { animeId ->
                        navController.navigate("episodes/$animeId")
                    }
                )
            }

            composable("search") { backStackEntry ->
                // ✅ Передаём timestamp сброса в HomeScreen
                val resetSearchTimestamp = backStackEntry.savedStateHandle
                    .getLiveData<Long>("reset_search")

                HomeScreen(
                    resetSearchTrigger = resetSearchTimestamp,
                    onAnimeClick = { animeId, _ ->
                        Log.d("NavGraph", "🎬 Переход на episodes: $animeId")
                        navController.navigate("episodes/$animeId")
                    },
                    onContinueWatching = { progress ->
                        Log.d(
                            "NavGraph",
                            "▶️ Продолжить: ${progress.animeTitle}, " +
                                    "серия ${progress.episodeIndex}, " +
                                    "позиция ${progress.position}ms"
                        )

                        playerViewModel.prepareContinueWatching(
                            animeId = progress.animeId,
                            title = progress.animeTitle,
                            position = progress.position,
                            episodeIndex = progress.episodeIndex
                        )

                        navController.navigate("player/${progress.animeId}/${progress.episodeIndex}")
                    },
                    onGenreClick = { genreId, genreName ->
                        Log.d("NavGraph", "🎭 Переход к жанру: $genreName (ID: $genreId)")
                        val encodedName = URLEncoder.encode(genreName, "UTF-8")
                        navController.navigate("genre/$genreId/$encodedName")
                    }
                )
            }

            composable("profile") {
                ProfileScreen(
                    onContinueWatching = { progress ->
                        playerViewModel.prepareContinueWatching(
                            animeId = progress.animeId,
                            title = progress.animeTitle,
                            position = progress.position,
                            episodeIndex = progress.episodeIndex
                        )

                        navController.navigate("player/${progress.animeId}/${progress.episodeIndex}")
                    },
                    onSavedAnimeClick = { animeId, _ ->
                        Log.d("NavGraph", "💛 Клик по сохранённому: $animeId")
                        navController.navigate("episodes/$animeId")
                    }
                )
            }

            composable(
                route = "episodes/{animeId}",
                arguments = listOf(navArgument("animeId") { type = NavType.StringType })
            ) { backStackEntry ->
                val animeId = backStackEntry.arguments?.getString("animeId") ?: ""

                val savedRepository = remember { SavedAnimeRepository(context) }
                val savedIds by savedRepository.savedIds.collectAsState(initial = emptySet())
                val scope = rememberCoroutineScope()

                EpisodesScreen(
                    animeId = animeId,
                    animeTitle = "Загрузка...",
                    viewModel = playerViewModel,
                    onBack = { navController.popBackStack() },
                    onEpisodeClick = { index ->
                        playerViewModel.applyResumePosition(position = 0L, episodeIndex = index)
                        navController.navigate("player/$animeId/$index")
                    },
                    isSaved = savedIds.contains(animeId),
                    onToggleFavorite = {
                        scope.launch {
                            savedRepository.toggleSave(
                                animeId = animeId,
                                fallbackTitle = playerViewModel.animeTitle.ifBlank { "Аниме" }
                            )
                        }
                    }
                )
            }

            composable(
                route = "genre/{genreId}/{genreName}",
                arguments = listOf(
                    navArgument("genreId") { type = NavType.IntType },
                    navArgument("genreName") { type = NavType.StringType }
                )
            ) { backStackEntry ->
                val genreId = backStackEntry.arguments?.getInt("genreId") ?: 0
                val genreNameEncoded = backStackEntry.arguments?.getString("genreName") ?: ""
                val genreName = try {
                    java.net.URLDecoder.decode(genreNameEncoded, "UTF-8")
                } catch (e: Exception) {
                    genreNameEncoded
                }

                GenreScreen(
                    genreId = genreId,
                    genreName = genreName,
                    onBack = { navController.popBackStack() },
                    onAnimeClick = { animeId, _ ->
                        navController.navigate("episodes/$animeId")
                    }
                )
            }

            composable(
                route = "player/{animeId}/{episodeIndex}",
                arguments = listOf(
                    navArgument("animeId") { type = NavType.StringType },
                    navArgument("episodeIndex") { type = NavType.IntType }
                )
            ) { backStackEntry ->
                val animeId = backStackEntry.arguments?.getString("animeId") ?: ""
                val episodeIndex = backStackEntry.arguments?.getInt("episodeIndex") ?: 0

                PlayerScreen(
                    viewModel = playerViewModel,
                    animeId = animeId,
                    initialEpisodeIndex = episodeIndex,
                    onBack = {
                        navController.navigate("episodes/$animeId") {
                            popUpTo("player/{animeId}/{episodeIndex}") { inclusive = true }
                            launchSingleTop = true
                        }
                        activity?.showSystemBars()
                    }
                )
            }
        }
    }
}