package com.khetantechnologies.urja.auth

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

actual suspend fun launchGoogleSignIn(): Result<GoogleSignInResult> {
    val activity = GoogleSignInActivityHolder.activity
        ?: return Result.failure(IllegalStateException("Sign-in is unavailable right now."))
    val context: Context = activity
    // Fail fast with a clear message instead of hanging on a dead connection.
    if (!isNetworkAvailable(context)) {
        return Result.failure(IllegalStateException("No Internet. Check your connection and try again."))
    }
    return try {
        withContext(Dispatchers.Main) {
            val credentialManager = CredentialManager.create(context)
            // The bottom-sheet account chooser (one-tap) first. Google pauses it after a dismissal
            // or while it refreshes, and then reports "no credential" even when the phone has
            // accounts (phone test). Only then, fall back to the button flow's centred chooser,
            // which always shows the accounts. A deliberate cancel is not retried.
            val bottomSheet = GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(false)
                .setServerClientId(WEB_CLIENT_ID)
                .setAutoSelectEnabled(false)
                .build()
            val result = try {
                credentialManager.getCredential(activity, GetCredentialRequest.Builder().addCredentialOption(bottomSheet).build())
            } catch (e: androidx.credentials.exceptions.NoCredentialException) {
                val chooser = GetSignInWithGoogleOption.Builder(serverClientId = WEB_CLIENT_ID).build()
                credentialManager.getCredential(activity, GetCredentialRequest.Builder().addCredentialOption(chooser).build())
            }
            val credential = result.credential
            if (credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val googleCredential = GoogleIdTokenCredential.createFrom(credential.data)
                Result.success(GoogleSignInResult(idToken = googleCredential.idToken))
            } else {
                Result.failure(IllegalArgumentException("Google sign-in did not return a valid credential."))
            }
        }
    } catch (e: GetCredentialException) {
        val msg = e.message?.lowercase().orEmpty()
        when {
            e is androidx.credentials.exceptions.GetCredentialCancellationException ->
                Result.failure(IllegalStateException("Sign-in cancelled. Try again."))
            e is androidx.credentials.exceptions.NoCredentialException ->
                Result.failure(IllegalStateException("No Google account found on this device. Add an account and try again."))
            msg.contains("network") || msg.contains("timeout") || msg.contains("unable to resolve") || msg.contains("ioexception") ->
                Result.failure(IllegalStateException("No Internet. Check your connection and try again.", e))
            else ->
                Result.failure(IllegalStateException("Google sign-in failed. Try again. (${e.type})", e))
        }
    } catch (e: GoogleIdTokenParsingException) {
        Result.failure(IllegalArgumentException("Google sign-in failed. Please try again.", e))
    } catch (e: Exception) {
        val message = e.message?.lowercase().orEmpty()
        if (message.contains("network") || message.contains("unable to resolve host") || message.contains("timeout")) {
            Result.failure(IllegalStateException("No Internet. Check your connection and try again.", e))
        } else {
            Result.failure(IllegalArgumentException("Google sign-in failed. Please try again.", e))
        }
    }
}

actual suspend fun clearSignInCredentialState() {
    val activity = GoogleSignInActivityHolder.activity ?: return
    runCatching { CredentialManager.create(activity).clearCredentialState(androidx.credentials.ClearCredentialStateRequest()) }
}

private fun isNetworkAvailable(context: Context): Boolean {
    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
    val network = cm.activeNetwork ?: return false
    val caps = cm.getNetworkCapabilities(network) ?: return false
    return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
        caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
}

/** The backend's web OAuth client: Google issues the ID token for it. */
private const val WEB_CLIENT_ID = "1005422083260-c6dqg27334dv1pgtl5shehjo76fahdon.apps.googleusercontent.com"
