package com.gad57.anihub.ui.profile

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.gad57.anihub.data.local.AppDatabase
import com.gad57.anihub.data.local.entity.SavedAnime
import com.gad57.anihub.data.local.entity.UserProfile
import com.gad57.anihub.data.local.entity.WatchProgress
import com.gad57.anihub.data.repository.AuthRepository
import com.gad57.anihub.data.repository.AuthResult
import com.gad57.anihub.data.repository.ProfileRepository
import com.gad57.anihub.data.repository.ProfileStats
import com.gad57.anihub.data.repository.SavedAnimeRepository
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

class ProfileViewModel(application: Application) : AndroidViewModel(application) {

    private val db = AppDatabase.getInstance(application)
    private val repository = ProfileRepository(db)
    private val savedRepository = SavedAnimeRepository(application)
    private val authRepository = AuthRepository(application)

    // ==========================================
    // ПРОФИЛЬ И СТАТИСТИКА
    // ==========================================

    private val _profile = MutableStateFlow<UserProfile?>(null)
    val profile: StateFlow<UserProfile?> = _profile

    private val _stats = MutableStateFlow(
        ProfileStats(
            animeCount = 0,
            totalEpisodes = 0,
            hoursWatched = 0f,
            favoriteGenre = "—",
            streakDays = 0
        )
    )
    val stats: StateFlow<ProfileStats> = _stats

    // ==========================================
    // ИСТОРИЯ И СОХРАНЁННЫЕ
    // ==========================================

    val recentProgress: StateFlow<List<WatchProgress>> = db.watchProgressDao()
        .getAllProgress()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val savedAnime: StateFlow<List<SavedAnime>> = db.savedAnimeDao()
        .getAll()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    // ==========================================
    // AUTH STATE
    // ==========================================

    private val _isAnonymous = MutableStateFlow(authRepository.isAnonymous)
    val isAnonymous: StateFlow<Boolean> = _isAnonymous

    private val _isSigningIn = MutableStateFlow(false)
    val isSigningIn: StateFlow<Boolean> = _isSigningIn

    private val _authMessage = MutableStateFlow<String?>(null)
    val authMessage: StateFlow<String?> = _authMessage

    // ==========================================
    // INIT
    // ==========================================

    init {
        refresh()
        repairSavedAnimeOnce()

        // Следим за изменениями авторизации
        viewModelScope.launch {
            authRepository.authState.collect { user ->
                if (user != null) {
                    refresh()
                }
            }
        }
    }

    // ==========================================
    // ОБНОВЛЕНИЕ ДАННЫХ
    // ==========================================

    fun refresh() {
        viewModelScope.launch {
            try {
                _profile.value = repository.getProfile()
                _stats.value = repository.getStats()
                _isAnonymous.value = authRepository.isAnonymous
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    // ==========================================
    // GOOGLE SIGN-IN
    // ==========================================

    fun signInWithGoogle() {
        if (_isSigningIn.value) return

        viewModelScope.launch {
            _isSigningIn.value = true
            _authMessage.value = null

            try {
                val result = authRepository.signInWithGoogle()

                when (result) {
                    is AuthResult.Linked -> {
                        _authMessage.value = "✅ Аккаунт привязан к Google"
                    }
                    is AuthResult.Success -> {
                        _authMessage.value = "✅ Вход выполнен"
                    }
                    is AuthResult.Migrated -> {
                        _authMessage.value = "✅ Данные перенесены на Google-аккаунт"
                    }
                    is AuthResult.Cancelled -> {
                        _authMessage.value = null
                    }
                    is AuthResult.Error -> {
                        _authMessage.value = "❌ ${result.message}"
                    }
                }

                refresh()
            } catch (e: Exception) {
                _authMessage.value = "❌ ${e.message}"
            } finally {
                _isSigningIn.value = false
            }
        }
    }

    // ==========================================
    // SIGN OUT
    // ==========================================

    fun signOut() {
        viewModelScope.launch {
            try {
                authRepository.signOut()

                // Создаём нового анонимного пользователя,
                // чтобы приложение продолжало работать с Firestore
                FirebaseAuth.getInstance().signInAnonymously().await()

                _authMessage.value = "👋 Вы вышли из аккаунта"
                refresh()
            } catch (e: Exception) {
                _authMessage.value = "❌ ${e.message}"
            }
        }
    }

    // ==========================================
    // ПРОФИЛЬ
    // ==========================================

    fun updateName(newName: String) {
        viewModelScope.launch {
            repository.updateName(newName)
            refresh()
        }
    }

    fun updateAvatar(newAvatarUrl: String) {
        viewModelScope.launch {
            repository.updateAvatar(newAvatarUrl)
            refresh()
        }
    }

    // ==========================================
    // СОХРАНЁННЫЕ
    // ==========================================

    fun removeSavedAnime(animeId: String) {
        viewModelScope.launch {
            db.savedAnimeDao().deleteById(animeId)
        }
    }

    // ==========================================
    // ПОЧИНКА СТАРЫХ ЗАПИСЕЙ
    // ==========================================

    private fun repairSavedAnimeOnce() {
        if (hasRepairedThisSession) return
        hasRepairedThisSession = true

        viewModelScope.launch {
            try {
                val saved = db.savedAnimeDao().getAll().first()
                saved.forEach { item ->
                    savedRepository.enrichFromDetails(item.animeId)
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    companion object {
        private var hasRepairedThisSession = false
    }
}