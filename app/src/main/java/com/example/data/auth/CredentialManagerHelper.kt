package com.example.data.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

private const val AUTH_TAG = "Auth"

tailrec fun Context?.findActivity(): Activity? =
  when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
  }

sealed interface GoogleCredentialOutcome {
  data class TokenReceived(val idToken: String) : GoogleCredentialOutcome

  data object Cancelled : GoogleCredentialOutcome

  data object NoSavedCredential : GoogleCredentialOutcome

  data class Failed(val message: String) : GoogleCredentialOutcome
}

/**
 * Encapsulates Android Jetpack Credential Manager Google Sign-In calls.
 * Enforces one credential option per GetCredentialRequest for API 36 compatibility.
 */
object CredentialManagerHelper {

  suspend fun attemptSilentSignIn(context: Context): GoogleCredentialOutcome {
    val activity = context.findActivity() ?: return GoogleCredentialOutcome.NoSavedCredential
    val clientId =
      try {
        context.getString(R.string.default_web_client_id)
      } catch (_: Exception) {
        return GoogleCredentialOutcome.NoSavedCredential
      }
    if (clientId.isBlank()) return GoogleCredentialOutcome.NoSavedCredential

    val googleIdOption =
      GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(true)
        .setServerClientId(clientId)
        .setAutoSelectEnabled(true)
        .build()
    val request = GetCredentialRequest.Builder().addCredentialOption(googleIdOption).build()
    val credentialManager = CredentialManager.create(activity)

    return try {
      val cred = credentialManager.getCredential(activity, request).credential
      if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
        val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
activity.runOnUiThread { android.widget.Toast.makeText(activity, "TOKEN OK", android.widget.Toast.LENGTH_LONG).show() }
        GoogleCredentialOutcome.TokenReceived(token)
      } else {
        GoogleCredentialOutcome.NoSavedCredential
      }
    } catch (_: NoCredentialException) {
      GoogleCredentialOutcome.NoSavedCredential
    } catch (e: CancellationException) {
      throw e
    } catch (_: Exception) {
      GoogleCredentialOutcome.NoSavedCredential
    }
  }

  suspend fun launchInteractiveSignIn(context: Context): GoogleCredentialOutcome {
    val activity =
      context.findActivity()
        ?: return GoogleCredentialOutcome.Failed(
          "Unable to launch Google Sign-In without an active screen."
        )

    val clientId =
      try {
        context.getString(R.string.default_web_client_id)
      } catch (_: Exception) {
        return GoogleCredentialOutcome.Failed(
          "Google Sign-In configuration missing: default_web_client_id not found in Firebase config."
        )
      }
    if (clientId.isBlank()) {
      return GoogleCredentialOutcome.Failed(
        "Google Sign-In configuration missing: Web Client ID is empty."
      )
    }

    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val request = GetCredentialRequest.Builder().addCredentialOption(signInOption).build()
    val credentialManager = CredentialManager.create(activity)

    return try {
      val cred = credentialManager.getCredential(activity, request).credential
      if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
        val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
activity.runOnUiThread { android.widget.Toast.makeText(activity, "TOKEN OK", android.widget.Toast.LENGTH_LONG).show() }
        GoogleCredentialOutcome.TokenReceived(token)
      } else {
        GoogleCredentialOutcome.Failed("Unexpected credential type returned.")
      }
    } catch (e: GetCredentialCancellationException) {
      Log.w(AUTH_TAG, "Google Sign-In cancelled or dismissed: ${e.message}", e)
activity.runOnUiThread { android.widget.Toast.makeText(activity, "CANCEL: " + e.message, android.widget.Toast.LENGTH_LONG).show() }
      GoogleCredentialOutcome.Cancelled
    } catch (e: NoCredentialException) {
      Log.w(AUTH_TAG, "No Google credential available on device: ${e.message}", e)
activity.runOnUiThread { android.widget.Toast.makeText(activity, "NOCRED: " + e.message, android.widget.Toast.LENGTH_LONG).show() }
      GoogleCredentialOutcome.Failed(
        "No Google account found on this device. Add or sign in to a Google account in Settings and try again."
      )
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Log.e(AUTH_TAG, "Google Sign-In failed", e)
activity.runOnUiThread { android.widget.Toast.makeText(activity, "ERROR: " + e.message, android.widget.Toast.LENGTH_LONG).show() }
      GoogleCredentialOutcome.Failed(e.localizedMessage ?: "Google Sign-In failed. Please retry.")
    }
  }

  suspend fun clearCredentialStateSafely(context: Context) {
    withContext(NonCancellable) {
      try {
        withTimeoutOrNull(1_000L) {
          CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
        }
      } catch (e: Exception) {
        Log.w(AUTH_TAG, "Failed to clear credential state: ${e.message}")
      }
    }
  }
}
