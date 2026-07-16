package com.gad57.anihub.ui.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.gad57.anihub.ui.episodes.EpisodesScreen
import com.gad57.anihub.ui.feed.FeedScreen
import com.gad57.anihub.ui.home.HomeScreen
import com.gad57.anihub.ui.player.PlayerScreen
import com.gad57.anihub.ui.player.PlayerViewModel
import com.gad57.anihub.ui.profile.ProfileScreen
import com.gad57.anihub.ui.main.MainActivity
import com.gad57.anihub.data.remote.parser.Episode
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import java.net.URLDecoder
import java.net.URLEncoder
import androidx.activity.compose.LocalActivity

private val Gold = Color(0xFFFFD700)

@Composable
fun NavGraph() {
    val navController = rememberNavController()
    val activity = LocalContext.current as? MainActivity
    val playerViewModel: PlayerViewModel = viewModel()
    val hiddenNavRoutes = listOf("player", "episodes")

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route?.substringBefore("/") ?: ""

    LaunchedEffect(currentRoute) {
        if (currentRoute == "player" || currentRoute == "episodes") {
            activity?.hideSystemBars()
        } else {
            activity?.showSystemBars()
        }
    }

    Scaffold(
        bottomBar = {
            val shouldShowBottomBar = currentRoute !in hiddenNavRoutes

            if (shouldShowBottomBar) {
                NavigationBar(
                    containerColor = Color.Black,
                    tonalElevation = 0.dp
                ) {
                    val currentDestination = navBackStackEntry?.destination

                    listOf(
                        NavItem("feed", "Лента", Icons.Filled.VideoLibrary),
                        NavItem("search", "Поиск", Icons.Filled.Home),
                        NavItem("profile", "Моё", Icons.Filled.Person)
                    ).forEach { item ->
                        val isSelected = currentDestination?.hierarchy?.any { it.route == item.route } == true
                        NavigationBarItem(
                            selected = isSelected,
                            onClick = {
                                navController.navigate(item.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = {
                                Icon(
                                    imageVector = item.icon,
                                    contentDescription = null,
                                    tint = if (isSelected) Gold else Color.White
                                )
                            },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = Gold,
                                unselectedIconColor = Color.White,
                                indicatorColor = Color.Transparent
                            ),
                            label = null
                        )
                    }
                }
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

            composable("search") {
                HomeScreen(
                    onAnimeClick = { animeId, _ ->
                        navController.navigate("episodes/$animeId")
                    }
                )
            }

            composable("profile") {
                ProfileScreen()
            }

            composable(
                route = "episodes/{animeId}",
                arguments = listOf(navArgument("animeId") { type = NavType.StringType })
            ) { backStackEntry ->
                val animeId = backStackEntry.arguments?.getString("animeId") ?: ""

                EpisodesScreen(
                    animeId = animeId,
                    animeTitle = "Загрузка...",
                    onBack = { navController.popBackStack() },
                    onEpisodeClick = { episode, qualityMap, index, episodes ->
                        playerViewModel.episodesList = episodes
                        playerViewModel.currentEpisodeIndex = index

                        val json = Gson().toJson(qualityMap)
                        val encodedJson = URLEncoder.encode(json, "UTF-8")
                        val encodedTitle = URLEncoder.encode(episode.title, "UTF-8")
                        navController.navigate("player/$encodedJson/$encodedTitle")
                    }
                )
            }

            composable(
                route = "player/{qualityMapJson}/{episodeTitle}",
                arguments = listOf(
                    navArgument("qualityMapJson") { type = NavType.StringType },
                    navArgument("episodeTitle") { type = NavType.StringType }
                )
            ) { backStackEntry ->
                val encodedJson = backStackEntry.arguments?.getString("qualityMapJson") ?: ""
                val encodedTitle = backStackEntry.arguments?.getString("episodeTitle") ?: "Серия"

                val json = URLDecoder.decode(encodedJson, "UTF-8")
                val type = object : TypeToken<Map<String, String>>() {}.type
                val qualityMap: Map<String, String> = Gson().fromJson(json, type)

                val episodeTitle = URLDecoder.decode(encodedTitle, "UTF-8")

                val episodesList = playerViewModel.episodesList
                var currentEpisodeIndex by remember { mutableStateOf(playerViewModel.currentEpisodeIndex) }

                val onPrevious: (() -> Unit)? = if (currentEpisodeIndex > 0) {
                    {
                        val prevIndex = currentEpisodeIndex - 1
                        val prevEpisode = episodesList.getOrNull(prevIndex)
                        if (prevEpisode != null) {
                            currentEpisodeIndex = prevIndex
                            playerViewModel.currentEpisodeIndex = prevIndex
                            val prevQualityMap = mapOf(
                                "1080" to (prevEpisode.videoUrl1080 ?: prevEpisode.videoUrl ?: ""),
                                "720" to (prevEpisode.videoUrl720 ?: prevEpisode.videoUrl ?: ""),
                                "480" to (prevEpisode.videoUrl480 ?: prevEpisode.videoUrl ?: "")
                            ).filter { it.value.isNotEmpty() }

                            val prevJson = Gson().toJson(prevQualityMap)
                            val encodedPrevJson = URLEncoder.encode(prevJson, "UTF-8")
                            val encodedPrevTitle = URLEncoder.encode(prevEpisode.title, "UTF-8")
                            navController.navigate("player/$encodedPrevJson/$encodedPrevTitle")
                        }
                    }
                } else null

                val onNext: (() -> Unit)? = if (currentEpisodeIndex < episodesList.size - 1) {
                    {
                        val nextIndex = currentEpisodeIndex + 1
                        val nextEpisode = episodesList.getOrNull(nextIndex)
                        if (nextEpisode != null) {
                            currentEpisodeIndex = nextIndex
                            playerViewModel.currentEpisodeIndex = nextIndex
                            val nextQualityMap = mapOf(
                                "1080" to (nextEpisode.videoUrl1080 ?: nextEpisode.videoUrl ?: ""),
                                "720" to (nextEpisode.videoUrl720 ?: nextEpisode.videoUrl ?: ""),
                                "480" to (nextEpisode.videoUrl480 ?: nextEpisode.videoUrl ?: "")
                            ).filter { it.value.isNotEmpty() }

                            val nextJson = Gson().toJson(nextQualityMap)
                            val encodedNextJson = URLEncoder.encode(nextJson, "UTF-8")
                            val encodedNextTitle = URLEncoder.encode(nextEpisode.title, "UTF-8")
                            navController.navigate("player/$encodedNextJson/$encodedNextTitle")
                        }
                    }
                } else null

                PlayerScreen(
                    videoUrls = qualityMap,
                    episodeTitle = episodeTitle,
                    onBack = {
                        navController.popBackStack()
                        activity?.showSystemBars()
                    },
                    onPrevious = onPrevious,
                    onNext = onNext
                )
            }
        }
    }
}

data class NavItem(
    val route: String,
    val label: String,
    val icon: ImageVector
)