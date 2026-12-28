package com.example.data.auth

import android.app.Activity
import android.content.Context
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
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
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.security.SecureRandom
import java.util.UUID

fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { auth ->
        trySend(auth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

private data class CachedGuestCredentials(
    val email: String,
    val password: String,
    val uid: String = ""
)

object AuthManager {
    private const val TAG = "VdaaAuth"
    // An internal label for guest accounts, never shown and never emailed. Changing it signs old guests out.
    internal const val GUEST_EMAIL_DOMAIN = "@guest.voktalk.app"
    private const val GUEST_CACHE_FILENAME = "voktalk_guest_identity.json"
    private const val PASSWORD_ALPHABET =
        "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789!@#\$%^&*"
    private val authScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    fun isGuestUser(user: FirebaseUser?): Boolean {
        if (user == null) return false
        if (user.isAnonymous) return true
        val email = user.email?.trim().orEmpty()
        return email.endsWith(GUEST_EMAIL_DOMAIN, ignoreCase = true)
    }

    private fun guestCacheFile(context: Context): File =
        File(context.applicationContext.cacheDir, GUEST_CACHE_FILENAME)

    private fun readCachedGuestCredentials(context: Context): CachedGuestCredentials? {
        return try {
            val file = guestCacheFile(context)
            if (!file.exists() || file.length() <= 0L) return null
            val json = JSONObject(file.readText(Charsets.UTF_8))
            val email = json.optString("email").trim()
            val password = json.optString("password").trim()
            val uid = json.optString("uid").trim()
            if (email.endsWith(GUEST_EMAIL_DOMAIN, ignoreCase = true) && password.length >= 12) {
                CachedGuestCredentials(email = email, password = password, uid = uid)
            } else {
                null
            }
        } catch (e: Exception) {
            Log.w(TAG, "Unable to read cached guest identity: ${e.message}")
            null
        }
    }

    private fun saveCachedGuestCredentials(context: Context, creds: CachedGuestCredentials) {
        try {
            val dir = context.applicationContext.cacheDir
            if (!dir.exists()) dir.mkdirs()
            val payload = JSONObject().apply {
                put("email", creds.email)
                put("password", creds.password)
                put("uid", creds.uid)
            }.toString()
            val target = guestCacheFile(context)
            val tmp = File(dir, "$GUEST_CACHE_FILENAME.tmp")
            tmp.writeText(payload, Charsets.UTF_8)
            if (target.exists()) target.delete()
            if (!tmp.renameTo(target)) {
                tmp.copyTo(target, overwrite = true)
                tmp.delete()
            }
        } catch (e: Exception) {
            Log.w(TAG, "Unable to persist cached guest identity: ${e.message}")
        }
    }

    fun clearCachedGuestIdentity(context: Context) {
        try {
            guestCacheFile(context).delete()
        } catch (_: Exception) {
        }
    }

    /**
     * Ensures that if the user cleared app cache in Android Settings while signed in as a Guest,
     * the stale Firebase Auth session is signed out so the next Guest login creates a brand-new user.
     * Regular Google accounts are never affected.
     */
    fun enforceGuestCacheConsistency(context: Context): Boolean {
        val currentUser = try {
            Firebase.auth.currentUser
        } catch (_: Exception) {
            null
        } ?: return false
        if (!isGuestUser(currentUser)) return false
        val cached = readCachedGuestCredentials(context)
        val cacheMissingOrMismatched = cached == null ||
            (cached.uid.isNotBlank() && cached.uid != currentUser.uid)
        if (cacheMissingOrMismatched) {
            Log.i(TAG, "Guest cache was cleared — signing out previous guest session for fresh identity")
            try {
                Firebase.auth.signOut()
            } catch (_: Exception) {
            }
            return true
        }
        return false
    }

    private fun generateFreshGuestCredentials(): CachedGuestCredentials {
        val suffix = UUID.randomUUID().toString().replace("-", "").take(16)
        val email = "guest_$suffix$GUEST_EMAIL_DOMAIN"
        val random = SecureRandom()
        val password = buildString(32) {
            repeat(32) {
                append(PASSWORD_ALPHABET[random.nextInt(PASSWORD_ALPHABET.length)])
            }
        }
        return CachedGuestCredentials(email = email, password = password)
    }

    fun attemptAutoSignIn(
        context: Context,
        credentialManager: CredentialManager,
        onAuthSuccess: () -> Unit,
        onUnauthenticated: () -> Unit,
        @Suppress("UNUSED_PARAMETER") scope: CoroutineScope = authScope
    ) {
        if (Firebase.auth.currentUser != null) {
            onAuthSuccess()
            return
        }
        val appCtx = context.applicationContext
        val clientId = try {
            appCtx.getString(R.string.default_web_client_id)
        } catch (_: Exception) {
            onUnauthenticated()
            return
        }
        val googleIdOption = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(true)
            .setServerClientId(clientId)
            .setAutoSelectEnabled(true)
            .build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()

        authScope.launch {
            try {
                val cred = credentialManager.getCredential(context, request).credential
                if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                    val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                    withContext(NonCancellable) {
                        Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                    }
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

    fun onGoogleSignInClicked(
        context: Context,
        credentialManager: CredentialManager,
        onAuthSuccess: () -> Unit,
        onAuthError: (String) -> Unit,
        @Suppress("UNUSED_PARAMETER") scope: CoroutineScope = authScope,
        onAuthCancelled: () -> Unit = {}
    ) {
        val clientId = try {
            context.getString(R.string.default_web_client_id)
        } catch (_: Exception) {
            onAuthError("Google Sign-In configuration missing: default_web_client_id not found")
            return
        }
        val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(signInOption)
            .build()

        authScope.launch {
            try {
                val activity = context as? Activity
                val cred = if (activity != null) {
                    credentialManager.getCredential(activity, request).credential
                } else {
                    credentialManager.getCredential(context, request).credential
                }
                if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                    val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                    withContext(NonCancellable) {
                        Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                    }
                    onAuthSuccess()
                } else {
                    onAuthError("Unexpected credential type received")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: GetCredentialCancellationException) {
                Log.w(TAG, "Google Sign-In cancelled or dismissed: ${e.message}", e)
                onAuthCancelled()
            } catch (e: Exception) {
                Log.e(TAG, "Google Sign-In failed", e)
                onAuthError(e.localizedMessage ?: "Google Sign-In failed")
            }
        }
    }

    /**
     * Signs in as a persistent Guest backed by app cache (`cacheDir`):
     * - Reuses the EXACT SAME Firebase UID across logouts and re-logins as long as app cache is intact.
     * - Automatically creates a brand-new Guest UID if the user clears app cache.
     */
    fun onGuestSignInClicked(
        context: Context,
        onAuthSuccess: () -> Unit,
        onAuthError: (String) -> Unit,
        @Suppress("UNUSED_PARAMETER") scope: CoroutineScope = authScope
    ) {
        val appCtx = context.applicationContext
        authScope.launch {
            try {
                val cached = withContext(NonCancellable + Dispatchers.IO) {
                    readCachedGuestCredentials(appCtx)
                }
                if (cached != null) {
                    try {
                        val signInResult = withContext(NonCancellable) {
                            Firebase.auth
                                .signInWithEmailAndPassword(cached.email, cached.password)
                                .await()
                        }
                        val uid = signInResult.user?.uid.orEmpty()
                        if (uid.isNotBlank() && cached.uid != uid) {
                            withContext(NonCancellable + Dispatchers.IO) {
                                saveCachedGuestCredentials(appCtx, cached.copy(uid = uid))
                            }
                        }
                        onAuthSuccess()
                        return@launch
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        val isStaleAccount = e is FirebaseAuthInvalidUserException ||
                            e is FirebaseAuthInvalidCredentialsException
                        if (isStaleAccount) {
                            Log.w(TAG, "Stored guest account no longer valid; creating fresh guest", e)
                            withContext(NonCancellable + Dispatchers.IO) {
                                clearCachedGuestIdentity(appCtx)
                            }
                        } else {
                            throw e
                        }
                    }
                }

                // Fresh guest account (first guest login or after Clear Cache)
                val fresh = generateFreshGuestCredentials()
                withContext(NonCancellable) {
                    val createResult = Firebase.auth
                        .createUserWithEmailAndPassword(fresh.email, fresh.password)
                        .await()
                    val uid = createResult.user?.uid.orEmpty()
                    withContext(Dispatchers.IO) {
                        saveCachedGuestCredentials(appCtx, fresh.copy(uid = uid))
                    }
                }
                onAuthSuccess()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Guest Sign-In failed", e)
                onAuthError(e.localizedMessage ?: "Guest sign-in failed. Please try again.")
            }
        }
    }

    /**
     * Rotates an emulator guest session whose profile had previously been banned on device_registry
     * before emulator exemption was enabled, issuing a fresh clean guest UID cleanly.
     */
    suspend fun rotateBannedEmulatorGuest(context: Context): Result<Unit> {
        val appCtx = context.applicationContext
        return withContext(NonCancellable) {
            try {
                withContext(Dispatchers.IO) { clearCachedGuestIdentity(appCtx) }
                Firebase.auth.signOut()
                val fresh = generateFreshGuestCredentials()
                val createResult = Firebase.auth
                    .createUserWithEmailAndPassword(fresh.email, fresh.password)
                    .await()
                val uid = createResult.user?.uid.orEmpty()
                withContext(Dispatchers.IO) {
                    saveCachedGuestCredentials(appCtx, fresh.copy(uid = uid))
                }
                Result.success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Emulator guest rotation failed: ${e.message}")
                Result.failure(e)
            }
        }
    }

    fun signOut(
        credentialManager: CredentialManager,
        @Suppress("UNUSED_PARAMETER") scope: CoroutineScope = authScope,
        onSignOutComplete: () -> Unit = {}
    ) {
        authScope.launch {
            withContext(NonCancellable) {
                clearCredentialsAndSignOut(credentialManager)
                onSignOutComplete()
            }
        }
    }

    /**
     * Re-authenticates a cache-backed guest account silently using its cached credentials
     * prior to permanent account deletion.
     */
    suspend fun reauthenticateGuest(context: Context): Result<Unit> {
        val currentUser = Firebase.auth.currentUser
            ?: return Result.failure(IllegalStateException("Not signed in"))
        if (currentUser.isAnonymous) return Result.success(Unit)
        val cached = withContext(Dispatchers.IO) { readCachedGuestCredentials(context) }
            ?: return Result.success(Unit)
        return try {
            val cred = EmailAuthProvider.getCredential(cached.email, cached.password)
            currentUser.reauthenticate(cred).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Log.w(TAG, "Guest re-authentication skipped: ${e.message}")
            Result.failure(e)
        }
    }

    /**
     * Re-authenticates the currently signed-in Google user via Jetpack Credential Manager
     * prior to sensitive operations like permanent account deletion.
     */
    suspend fun reauthenticateWithGoogle(
        context: Context,
        credentialManager: CredentialManager
    ): Result<Unit> {
        val currentUser = Firebase.auth.currentUser
            ?: return Result.failure(IllegalStateException("Not signed in"))
        val clientId = try {
            context.getString(R.string.default_web_client_id)
        } catch (_: Exception) {
            return Result.failure(IllegalStateException("Google Sign-In configuration missing"))
        }
        val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(signInOption)
            .build()
        return try {
            val activity = context as? Activity
            val cred = if (activity != null) {
                credentialManager.getCredential(activity, request).credential
            } else {
                credentialManager.getCredential(context, request).credential
            }
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                currentUser.reauthenticate(GoogleAuthProvider.getCredential(token, null)).await()
                Result.success(Unit)
            } else {
                Result.failure(IllegalStateException("Unexpected Google credential received"))
            }
        } catch (e: GetCredentialCancellationException) {
            Result.failure(IllegalStateException("Google verification was cancelled."))
        } catch (e: Exception) {
            Log.w(TAG, "Re-authentication failed: ${e.message}")
            Result.failure(e)
        }
    }

    suspend fun clearCredentialsAndSignOut(credentialManager: CredentialManager) {
        withContext(NonCancellable) {
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w(TAG, "Failed to clear credential state: ${e.message}")
            } finally {
                // Intentionally keep cacheDir guest identity file intact across logout
                // so re-logging in as Guest returns to the exact same UID until Clear Cache.
                Firebase.auth.signOut()
            }
        }
    }
}
