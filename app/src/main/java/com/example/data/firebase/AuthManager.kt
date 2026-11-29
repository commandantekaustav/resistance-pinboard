package com.example.data.firebase

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.Credential
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.example.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.OAuthProvider
import com.google.firebase.auth.UserProfileChangeRequest
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

private const val AUTH_TAG = "AtisaAuth"
private const val FALLBACK_WEB_CLIENT_ID =
    "579454920935-cgm2gd9abn6mgo2qj245lv5gs5bhnk5t.apps.googleusercontent.com"

tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext?.findActivity()
    else -> null
}

private fun resolveWebClientId(context: Context): String {
    val raw = runCatching { context.getString(R.string.default_web_client_id).trim() }.getOrDefault("")
    return if (raw.isNotBlank() && !raw.startsWith("://") && raw.endsWith(".googleusercontent.com")) {
        raw
    } else {
        FALLBACK_WEB_CLIENT_ID
    }
}

private suspend fun exchangeGoogleCredentialWithFirebase(cred: Credential): Boolean {
    if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
        val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
        Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
        return true
    }
    return false
}

fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { auth ->
        trySend(auth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

fun attemptAutoSignIn(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onUnauthenticated: () -> Unit,
    scope: CoroutineScope
) {
    if (Firebase.auth.currentUser != null) {
        onAuthSuccess()
        return
    }
    val activity = context.findActivity()
    if (activity == null) {
        onUnauthenticated()
        return
    }
    val clientId = resolveWebClientId(context)
    val googleIdOption = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(true)
        .setServerClientId(clientId)
        .setAutoSelectEnabled(true)
        .build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()
    scope.launch {
        try {
            val cred = credentialManager.getCredential(activity, request).credential
            if (exchangeGoogleCredentialWithFirebase(cred)) {
                onAuthSuccess()
            } else {
                onUnauthenticated()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            onUnauthenticated()
        }
    }
}

/**
 * Resilient 3-Tier Google Sign-In Cascade:
 * 1. CredentialManager with GetSignInWithGoogleOption (native Google button sheet)
 * 2. CredentialManager with GetGoogleIdOption (unfiltered account picker)
 * 3. Firebase Auth Web OAuthProvider ("google.com") via Chrome Custom Tab / system browser
 *    (succeeds even when Play Services CredentialManager or SHA propagation blocks One Tap).
 */
fun onGoogleSignInClicked(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope,
    onAuthCancelled: () -> Unit = {}
) {
    val activity = context.findActivity()
    if (activity == null) {
        onAuthError("Unable to launch Google Sign-In from current screen context.")
        return
    }
    val clientId = resolveWebClientId(context)

    scope.launch {
        // Tier 1: GetSignInWithGoogleOption via CredentialManager
        try {
            val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
            val req1 = GetCredentialRequest.Builder().addCredentialOption(signInOption).build()
            val cred1 = credentialManager.getCredential(activity, req1).credential
            if (exchangeGoogleCredentialWithFirebase(cred1)) {
                onAuthSuccess()
                return@launch
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w(AUTH_TAG, "Google Sign-In cancelled by user", e)
            onAuthCancelled()
            return@launch
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(AUTH_TAG, "Tier 1 GetSignInWithGoogleOption failed (${e.javaClass.simpleName}: ${e.message}); trying Tier 2 GetGoogleIdOption")
        }

        // Tier 2: GetGoogleIdOption (filterByAuthorizedAccounts = false)
        try {
            val googleIdOption = GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(false)
                .setServerClientId(clientId)
                .setAutoSelectEnabled(false)
                .build()
            val req2 = GetCredentialRequest.Builder().addCredentialOption(googleIdOption).build()
            val cred2 = credentialManager.getCredential(activity, req2).credential
            if (exchangeGoogleCredentialWithFirebase(cred2)) {
                onAuthSuccess()
                return@launch
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w(AUTH_TAG, "Google ID picker cancelled by user", e)
            onAuthCancelled()
            return@launch
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(AUTH_TAG, "Tier 2 GetGoogleIdOption failed (${e.javaClass.simpleName}: ${e.message}); falling back to Tier 3 Firebase Web OAuth")
        }

        // Tier 3: Firebase Auth Browser/Custom-Tab Google OAuth Provider
        try {
            val provider = OAuthProvider.newBuilder("google.com")
                .addCustomParameter("prompt", "select_account")
                .build()
            val pending = Firebase.auth.pendingAuthResult
            if (pending != null) {
                pending.await()
            } else {
                Firebase.auth.startActivityForSignInWithProvider(activity, provider).await()
            }
            if (Firebase.auth.currentUser != null) {
                onAuthSuccess()
            } else {
                onAuthError("Google authentication did not complete. You can also sign in with Email below.")
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(AUTH_TAG, "All 3 Google Sign-In tiers failed", e)
            val msg = e.localizedMessage ?: "Google Sign-In unavailable on this device."
            onAuthError("$msg — try Email & Password sign-in below.")
        }
    }
}

fun onEmailSignInOrRegisterClicked(
    emailRaw: String,
    passwordRaw: String,
    displayNameRaw: String,
    isCreateAccount: Boolean,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope
) {
    val email = emailRaw.trim()
    val password = passwordRaw
    val displayName = displayNameRaw.trim().ifBlank { email.substringBefore("@") }.take(60)

    if (!email.contains("@") || !email.contains(".")) {
        onAuthError("Enter a valid work or personal email address.")
        return
    }
    if (password.length < 6) {
        onAuthError("Password must be at least 6 characters.")
        return
    }

    scope.launch {
        try {
            if (isCreateAccount) {
                val res = Firebase.auth.createUserWithEmailAndPassword(email, password).await()
                res.user?.updateProfile(
                    UserProfileChangeRequest.Builder().setDisplayName(displayName).build()
                )?.await()
            } else {
                try {
                    Firebase.auth.signInWithEmailAndPassword(email, password).await()
                } catch (e: FirebaseAuthInvalidUserException) {
                    // Automatically provision account if user hasn't registered yet
                    val res = Firebase.auth.createUserWithEmailAndPassword(email, password).await()
                    res.user?.updateProfile(
                        UserProfileChangeRequest.Builder().setDisplayName(displayName).build()
                    )?.await()
                }
            }
            onAuthSuccess()
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseAuthInvalidCredentialsException) {
            onAuthError("Incorrect email or password. If creating a new account, switch to Create Account.")
        } catch (e: Exception) {
            Log.e(AUTH_TAG, "Email auth failed", e)
            onAuthError(e.localizedMessage ?: "Authentication failed. Please check your connection.")
        }
    }
}

fun signOutUser(
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onBeforeSignOut: () -> Unit = {},
    onSignOutComplete: () -> Unit = {}
) {
    scope.launch {
        withContext(NonCancellable) {
            try {
                onBeforeSignOut()
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w(AUTH_TAG, "Failed to clear credential state: ${e.message}")
            } finally {
                Firebase.auth.signOut()
                onSignOutComplete()
            }
        }
    }
}
