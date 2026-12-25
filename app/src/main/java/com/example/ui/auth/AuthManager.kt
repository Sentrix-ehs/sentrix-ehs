package com.example.ui.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.security.MessageDigest
import java.util.UUID

sealed interface AuthUiState {
    data object Loading : AuthUiState
    data object SignedOut : AuthUiState
    data class SignedIn(val user: FirebaseUser) : AuthUiState
}

tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

class AuthManager(private val appContext: Context) {

    private val auth: FirebaseAuth = Firebase.auth
    private val credentialManager: CredentialManager = CredentialManager.create(appContext)

    fun observeAuthState(): Flow<AuthUiState> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            val current = firebaseAuth.currentUser
            if (current != null) {
                trySend(AuthUiState.SignedIn(current))
            } else {
                trySend(AuthUiState.SignedOut)
            }
        }
        auth.addAuthStateListener(listener)
        awaitClose { auth.removeAuthStateListener(listener) }
    }

    suspend fun attemptSilentSignIn(activityContext: Context): Boolean {
        if (auth.currentUser != null) return true
        val webClientId = resolveWebClientId() ?: return false
        val activity = activityContext.findActivity() ?: return false
        return try {
            val rawNonce = UUID.randomUUID().toString()
            val hashedNonce = sha256Hex(rawNonce)
            val googleIdOption = GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(true)
                .setServerClientId(webClientId)
                .setAutoSelectEnabled(true)
                .setNonce(hashedNonce)
                .build()
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(googleIdOption)
                .build()
            val result = credentialManager.getCredential(activity, request)
            val credential = result.credential
            if (credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val googleToken = GoogleIdTokenCredential.createFrom(credential.data)
                auth.signInWithCredential(GoogleAuthProvider.getCredential(googleToken.idToken, null)).await()
                true
            } else {
                false
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: NoCredentialException) {
            Log.d("Auth", "No previously authorized Google account for silent sign-in")
            false
        } catch (e: GetCredentialCancellationException) {
            Log.w("Auth", "Silent Google Sign-In dismissed by user", e)
            false
        } catch (e: GetCredentialException) {
            Log.w("Auth", "Silent Google Sign-In skipped: ${e.message}")
            false
        } catch (e: Exception) {
            Log.w("Auth", "Silent Google Sign-In error: ${e.message}")
            false
        }
    }

    suspend fun signInWithGoogle(activityContext: Context): Result<FirebaseUser> {
        val webClientId = resolveWebClientId()
            ?: return Result.failure(
                IllegalStateException("Google Sign-In is not configured. Missing default_web_client_id.")
            )
        val activity = activityContext.findActivity()
            ?: return Result.failure(
                IllegalStateException("Unable to launch Google Sign-In from the current screen.")
            )
        return try {
            val rawNonce = UUID.randomUUID().toString()
            val hashedNonce = sha256Hex(rawNonce)
            val signInOption = GetSignInWithGoogleOption.Builder(webClientId)
                .setNonce(hashedNonce)
                .build()
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(signInOption)
                .build()
            val result = credentialManager.getCredential(activity, request)
            val credential = result.credential
            if (credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val googleToken = GoogleIdTokenCredential.createFrom(credential.data)
                val authResult = auth
                    .signInWithCredential(GoogleAuthProvider.getCredential(googleToken.idToken, null))
                    .await()
                val user = authResult.user
                    ?: return Result.failure(IllegalStateException("Firebase sign-in returned no user."))
                Result.success(user)
            } else {
                Result.failure(IllegalStateException("Unsupported credential type returned."))
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: GetCredentialCancellationException) {
            Log.w("Auth", "Google Sign-In cancelled by user", e)
            Result.failure(IllegalStateException("Sign-in cancelled. Please select a Google account to continue."))
        } catch (e: NoCredentialException) {
            Log.w("Auth", "No Google account available on device", e)
            Result.failure(IllegalStateException("No Google account found on this device. Add a Google account in device settings."))
        } catch (e: GetCredentialException) {
            Log.e("Auth", "Google Credential Manager failed: ${e.type} - ${e.message}", e)
            Result.failure(IllegalStateException("Google Sign-In failed: ${e.errorMessage ?: e.message}"))
        } catch (e: Exception) {
            Log.e("Auth", "Firebase Google auth failed", e)
            Result.failure(e)
        }
    }

    suspend fun signOut() {
        withContext(NonCancellable) {
            runCatching { auth.signOut() }
            runCatching { credentialManager.clearCredentialState(ClearCredentialStateRequest()) }
        }
    }

    private fun resolveWebClientId(): String? {
        return runCatching {
            appContext.getString(R.string.default_web_client_id).trim().takeIf { it.isNotEmpty() }
        }.getOrNull()
    }

    private fun sha256Hex(raw: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray())
        return digest.joinToString("") { "%02x".format(it) }
    }
}
