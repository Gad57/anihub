package com.gad57.anihub.ui.profile

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.gad57.anihub.data.local.entity.SavedAnime
import com.gad57.anihub.data.local.entity.WatchProgress
import com.gad57.anihub.data.remote.parser.getFullPosterUrl
import com.gad57.anihub.ui.profile.components.ProfileHeader
import com.gad57.anihub.ui.profile.components.StatsCard

private val Gold = Color(0xFFFFD700)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    viewModel: ProfileViewModel = viewModel(),
    onContinueWatching: (WatchProgress) -> Unit = {},
    onSavedAnimeClick: (String, String) -> Unit = { _, _ -> }
) {
    val profile by viewModel.profile.collectAsState()
    val stats by viewModel.stats.collectAsState()
    val recentProgress by viewModel.recentProgress.collectAsState()
    val savedAnime by viewModel.savedAnime.collectAsState()
    val isAnonymous by viewModel.isAnonymous.collectAsState()
    val isSigningIn by viewModel.isSigningIn.collectAsState()
    val authMessage by viewModel.authMessage.collectAsState()

    var showSignOutDialog by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.refresh()
    }

    // ✅ Scaffold БЕЗ TopAppBar
    Scaffold(
        containerColor = Color.Black
    ) { paddingValues ->

        if (profile == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = Gold)
            }
            return@Scaffold
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues),
            contentPadding = PaddingValues(bottom = 100.dp)
        ) {

            // ==========================================
            // ПРОФИЛЬ (поднят выше, без TopAppBar)
            // ==========================================

            item {
                Spacer(modifier = Modifier.height(8.dp))
            }

            item {
                ProfileHeader(
                    profile = profile!!,
                    onNameChange = { newName ->
                        viewModel.updateName(newName)
                    },
                    onAvatarClick = {
                        // TODO: выбор аватара
                    }
                )
            }

            // ==========================================
            // GOOGLE SIGN-IN / SIGN-OUT
            // ==========================================

            item {
                Spacer(modifier = Modifier.height(12.dp))
            }

            if (isAnonymous) {
                item {
                    GoogleSignInSection(
                        isSigningIn = isSigningIn,
                        onSignIn = { viewModel.signInWithGoogle() }
                    )
                }
            } else {
                item {
                    SignedInSection(
                        onSignOut = { showSignOutDialog = true }
                    )
                }
            }

            // ==========================================
            // СООБЩЕНИЕ ОБ АВТОРИЗАЦИИ
            // ==========================================

            if (authMessage != null) {
                item {
                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = authMessage ?: "",
                        color = if (authMessage?.startsWith("✅") == true ||
                            authMessage?.startsWith("👋") == true
                        ) {
                            Color(0xFF4CAF50)
                        } else {
                            Color(0xFFFF5722)
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp)
                    )
                }
            }

            // ==========================================
            // СТАТИСТИКА
            // ==========================================

            item {
                Spacer(modifier = Modifier.height(16.dp))
            }

            item {
                StatsCard(stats = stats)
            }

            item {
                Spacer(modifier = Modifier.height(24.dp))
            }

            // ==========================================
            // СОХРАНЁННЫЕ (горизонтальный скролл)
            // ==========================================

            item {
                SectionTitle("Сохранённые")
            }

            if (savedAnime.isEmpty()) {
                item {
                    EmptyText("Нет сохранённых аниме")
                }
            } else {
                item {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(
                            items = savedAnime,
                            key = { it.animeId }
                        ) { saved ->
                            SavedAnimeCard(
                                saved = saved,
                                onClick = {
                                    onSavedAnimeClick(saved.animeId, saved.title)
                                },
                                onRemove = {
                                    viewModel.removeSavedAnime(saved.animeId)
                                }
                            )
                        }
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(24.dp))
            }

            // ==========================================
            // ИСТОРИЯ ПРОСМОТРОВ (вертикальный список)
            // ==========================================

            item {
                SectionTitle("История просмотров")
            }

            if (recentProgress.isEmpty()) {
                item {
                    EmptyText("Пока ничего не смотрели")
                }
            } else {
                items(
                    items = recentProgress.take(20),
                    key = { it.animeId }
                ) { progress ->
                    HistoryCard(
                        progress = progress,
                        onClick = {
                            onContinueWatching(progress)
                        }
                    )
                }
            }
        }
    }

    // ==========================================
    // ДИАЛОГ ВЫХОДА ИЗ АККАУНТА
    // ==========================================

    if (showSignOutDialog) {
        AlertDialog(
            onDismissRequest = { showSignOutDialog = false },
            containerColor = Color(0xFF1A1A1A),
            title = {
                Text(
                    text = "Выйти из аккаунта?",
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "Вы сможете войти снова позже. " +
                            "Данные, сохранённые в облаке, останутся в вашем Google-аккаунте.",
                    color = Color.White.copy(alpha = 0.7f)
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showSignOutDialog = false
                        viewModel.signOut()
                    }
                ) {
                    Text(
                        text = "Выйти",
                        color = Color(0xFFFF5722),
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showSignOutDialog = false }
                ) {
                    Text(
                        text = "Отмена",
                        color = Color.White.copy(alpha = 0.6f)
                    )
                }
            }
        )
    }
}

// ==========================================
// GOOGLE SIGN-IN СЕКЦИЯ
// ==========================================

@Composable
private fun GoogleSignInSection(
    isSigningIn: Boolean,
    onSignIn: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "Войдите через Google, чтобы сохранить данные между устройствами",
            color = Color.White.copy(alpha = 0.6f),
            style = MaterialTheme.typography.bodySmall,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(12.dp))

        Button(
            onClick = onSignIn,
            enabled = !isSigningIn,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color.White,
                contentColor = Color.Black
            ),
            shape = RoundedCornerShape(12.dp)
        ) {
            if (isSigningIn) {
                CircularProgressIndicator(
                    color = Color.Black,
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.dp
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Вход...")
            } else {
                Text(
                    text = "Войти через Google",
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

// ==========================================
// СЕКЦИЯ ПОДКЛЮЧЁННОГО АККАУНТА
// ==========================================

@Composable
private fun SignedInSection(
    onSignOut: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF4CAF50))
            )

            Spacer(modifier = Modifier.width(8.dp))

            Text(
                text = "Google-аккаунт подключён",
                color = Color(0xFF4CAF50),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        OutlinedButton(
            onClick = onSignOut,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.outlinedButtonColors(
                contentColor = Color(0xFFFF5722)
            ),
            border = BorderStroke(
                width = 1.dp,
                color = Color(0xFFFF5722).copy(alpha = 0.5f)
            )
        ) {
            Text(
                text = "Выйти из аккаунта",
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

// ==========================================
// СЕКЦИИ
// ==========================================

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        color = Color.White,
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(
            horizontal = 16.dp,
            vertical = 12.dp
        )
    )
}

@Composable
private fun EmptyText(text: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = Color.White.copy(alpha = 0.5f),
            style = MaterialTheme.typography.bodyLarge
        )
    }
}

// ==========================================
// КАРТОЧКА СОХРАНЁННОГО (горизонтальная)
// ==========================================

@Composable
private fun SavedAnimeCard(
    saved: SavedAnime,
    onClick: () -> Unit,
    onRemove: () -> Unit
) {
    Box(
        modifier = Modifier
            .width(150.dp)
            .clickable { onClick() }
    ) {
        Column {
            // Постер с иконкой удаления
            Box {
                AsyncImage(
                    model = getFullPosterUrl(saved.posterUrl),
                    contentDescription = saved.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp)
                        .clip(RoundedCornerShape(12.dp))
                )

                // ✕ в правом верхнем углу
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.6f))
                        .clickable { onRemove() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Удалить",
                        tint = Color.White,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Название
            Text(
                text = saved.title,
                color = Color.White,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

// ==========================================
// КАРТОЧКА ИСТОРИИ (вертикальная)
// ==========================================

@Composable
private fun HistoryCard(
    progress: WatchProgress,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .clickable { onClick() },
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = Color.White.copy(alpha = 0.05f)
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AsyncImage(
                model = getFullPosterUrl(progress.posterUrl),
                contentDescription = progress.animeTitle,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .width(64.dp)
                    .height(90.dp)
                    .clip(RoundedCornerShape(10.dp))
            )

            Spacer(modifier = Modifier.width(12.dp))

            Column(
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = progress.animeTitle,
                    color = Color.White,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = "Серия ${progress.episodeNumber}",
                    color = Color.White.copy(alpha = 0.6f),
                    style = MaterialTheme.typography.bodySmall
                )

                Spacer(modifier = Modifier.height(8.dp))

                // Прогресс-бар
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(Color.White.copy(alpha = 0.15f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(progress.progress)
                            .background(Gold)
                    )
                }
            }
        }
    }
}