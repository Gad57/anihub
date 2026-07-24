package com.gad57.anihub.data.remote.auth

import android.content.Context
import android.util.Log
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialException
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.auth.AuthCredential
import com.google.firebase.auth.GoogleAuthProvider

private const val TAG = "GoogleAuthHelper"

object GoogleAuthHelper {

    private const val WEB_CLIENT_ID = "887925848247-p1jbt1305pq2cm8l80oeqqj6p7fheeb8.apps.googleusercontent.com"

    suspend fun getGoogleCredential(context: Context): AuthCredential? {
        return try {
            val credentialManager = CredentialManager.create(context)

            val googleIdOption = GetSignInWithGoogleOption.Builder(
                serverClientId = WEB_CLIENT_ID
            ).build()

            val request = GetCredentialRequest.Builder()
                .addCredentialOption(googleIdOption)
                .build()

            val result = credentialManager.getCredential(
                request = request,
                context = context
            )

            // ✅ ПРАВИЛЬНЫЙ СПОСОБ: создаём из data, а не проверяем тип
            val googleIdTokenCredential = GoogleIdTokenCredential.createFrom(
                result.credential.data
            )

            val idToken = googleIdTokenCredential.idToken

            Log.d(TAG, "✅ Google ID Token получен")
            Log.d(TAG, "👤 Google аккаунт: ${googleIdTokenCredential.id}")

            GoogleAuthProvider.getCredential(idToken, null)

        } catch (e: GetCredentialException) {
            Log.e(TAG, "❌ Ошибка Credential Manager: ${e.message}")
            null
        } catch (e: Exception) {
            Log.e(TAG, "❌ Ошибка Google Sign-In: ${e.message}")
            null
        }
    }
}