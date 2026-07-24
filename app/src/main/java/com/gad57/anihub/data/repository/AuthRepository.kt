package com.gad57.anihub.data.repository

import android.content.Context
import android.util.Log
import com.gad57.anihub.data.local.AppDatabase
import com.gad57.anihub.data.remote.auth.GoogleAuthHelper
import com.gad57.anihub.data.remote.firestore.FirestoreSync
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.UserProfileChangeRequest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.tasks.await

private const val TAG = "AuthRepository"

/**
 * Результат попытки входа/привязки Google.
 */
sealed class AuthResult {
    data class Success(val user: FirebaseUser) : AuthResult()
    data class Linked(val user: FirebaseUser) : AuthResult()
    data class Migrated(val user: FirebaseUser) : AuthResult()
    data class Error(val message: String) : AuthResult()
    object Cancelled : AuthResult()
}

class AuthRepository(private val context: Context) {

    private val auth = FirebaseAuth.getInstance()

    private val _authState = MutableStateFlow(auth.currentUser)
    val authState: StateFlow<FirebaseUser?> = _authState

    val currentUser: FirebaseUser?
        get() = auth.currentUser

    val isAnonymous: Boolean
        get() = auth.currentUser?.isAnonymous == true

    val isLoggedIn: Boolean
        get() = auth.currentUser != null

    init {
        auth.addAuthStateListener { firebaseAuth ->
            _authState.value = firebaseAuth.currentUser
            Log.d(TAG, "👤 Auth state: uid=${firebaseAuth.currentUser?.uid}, " +
                    "anonymous=${firebaseAuth.currentUser?.isAnonymous}")
        }
    }

    /**
     * Войти через Google и привязать к анонимному аккаунту.
     *
     * Логика:
     * 1. Если пользователь анонимный → привязываем Google к текущему UID
     * 2. Если привязка не удалась (Google уже привязан к другому аккаунту)
     *    → входим через Google и мигрируем данные
     * 3. Если пользователь не анонимный → просто выходим
     */
    suspend fun signInWithGoogle(): AuthResult {
        // 1. Получаем credential от Google
        val credential = GoogleAuthHelper.getGoogleCredential(context)

        if (credential == null) {
            Log.w(TAG, "⚠️ Google Sign-In отменён или ошибка")
            return AuthResult.Cancelled
        }

        val currentUser = auth.currentUser

        // 2. Если пользователь анонимный — привязываем
        if (currentUser != null && currentUser.isAnonymous) {
            return try {
                val result = currentUser.linkWithCredential(credential).await()
                val user = result.user!!

                Log.d(TAG, "✅ Анонимный аккаунт привязан к Google: ${user.uid}")

                // Обновляем имя и аватар из Google
                updateProfileFromGoogle(user)

                // Обновляем firebaseUid в локальном профиле
                updateLocalProfile(user)

                // Синхронизируем данные (UID не изменился!)
                FirestoreSync.fullSync(context)

                AuthResult.Linked(user)
            } catch (e: Exception) {
                Log.w(TAG, "⚠️ Привязка не удалась: ${e.message}")
                Log.d(TAG, "🔄 Пробуем войти через Google и мигрировать данные...")

                // Привязка не удалась — Google уже привязан к другому аккаунту
                migrateToGoogleAccount(credential)
            }
        }

        // 3. Если пользователь не анонимный — просто выходим
        if (currentUser != null && !currentUser.isAnonymous) {
            Log.d(TAG, "ℹ️ Пользователь уже вошёл через Google")
            return AuthResult.Success(currentUser)
        }

        // 4. Нет пользователя — входим через Google
        return try {
            val result = auth.signInWithCredential(credential).await()
            val user = result.user!!

            Log.d(TAG, "✅ Вход через Google: ${user.uid}")

            updateProfileFromGoogle(user)
            updateLocalProfile(user)
            FirestoreSync.fullSync(context)

            AuthResult.Success(user)
        } catch (e: Exception) {
            Log.e(TAG, "❌ Ошибка входа: ${e.message}")
            AuthResult.Error(e.message ?: "Неизвестная ошибка")
        }
    }

    /**
     * Миграция данных: когда Google уже привязан к другому аккаунту.
     *
     * 1. Сохраняем локальные данные
     * 2. Входим через Google (новый UID)
     * 3. Пушим локальные данные под новым UID
     */
    private suspend fun migrateToGoogleAccount(
        credential: com.google.firebase.auth.AuthCredential
    ): AuthResult {
        return try {
            // Сохраняем локальные данные до смены UID
            val db = AppDatabase.getInstance(context)
            val savedAnime = db.savedAnimeDao().getAll()
            val progress = db.watchProgressDao().getAllWatchProgress()

            // Входим через Google
            val result = auth.signInWithCredential(credential).await()
            val user = result.user!!

            Log.d(TAG, "🔄 Миграция: новый UID = ${user.uid}")

            // Обновляем профиль
            updateProfileFromGoogle(user)
            updateLocalProfile(user)

            // Пушим локальные данные под новым UID
            FirestoreSync.fullSync(context)

            Log.d(TAG, "✅ Миграция завершена")

            AuthResult.Migrated(user)
        } catch (e: Exception) {
            Log.e(TAG, "❌ Ошибка миграции: ${e.message}")
            AuthResult.Error(e.message ?: "Ошибка миграции")
        }
    }

    /**
     * Обновить имя и аватар из Google-аккаунта.
     */
    private suspend fun updateProfileFromGoogle(user: FirebaseUser) {
        try {
            val googleName = user.displayName
            val googlePhoto = user.photoUrl?.toString()

            if (googleName != null || googlePhoto != null) {
                val profileUpdate = UserProfileChangeRequest.Builder()
                    .apply {
                        googleName?.let { displayName = it }
                        googlePhoto?.let { photoUri = android.net.Uri.parse(it) }
                    }
                    .build()

                user.updateProfile(profileUpdate).await()
                Log.d(TAG, "✅ Профиль обновлён из Google: $googleName")
            }
        } catch (e: Exception) {
            Log.e(TAG, "❌ Ошибка обновления профиля: ${e.message}")
        }
    }

    /**
     * Обновить firebaseUid в локальном профиле Room.
     */
    private suspend fun updateLocalProfile(user: FirebaseUser) {
        try {
            val db = AppDatabase.getInstance(context)
            val dao = db.userProfileDao()

            val profile = dao.getProfile()

            if (profile != null) {
                val updated = profile.copy(
                    firebaseUid = user.uid,
                    name = user.displayName ?: profile.name,
                    avatarUrl = user.photoUrl?.toString() ?: profile.avatarUrl,
                    updatedAt = System.currentTimeMillis()
                )
                dao.insertProfile(updated)
                Log.d(TAG, "✅ Локальный профиль обновлён: uid=${user.uid}")
            }
        } catch (e: Exception) {
            Log.e(TAG, "❌ Ошибка обновления локального профиля: ${e.message}")
        }
    }

    /**
     * Выйти из аккаунта.
     */
    fun signOut() {
        auth.signOut()
        Log.d(TAG, "👋 Выход выполнен")
    }
}