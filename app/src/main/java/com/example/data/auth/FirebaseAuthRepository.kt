package com.example.data.auth

import com.example.core.telemetry.CrashReporter
import com.example.data.remote.mapFirebaseErrorToUserMessage
import com.example.domain.model.AuthAccountSnapshot
import com.example.domain.repository.AuthRepository
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

/**
 * Firebase Authentication repository using Google Sign-In credentials.
 */
class FirebaseAuthRepository(
  private val firebaseAuth: FirebaseAuth,
  private val crashReporter: CrashReporter,
) : AuthRepository {

  override fun observeAuthAccount(): Flow<AuthAccountSnapshot?> = callbackFlow {
    val listener =
      FirebaseAuth.AuthStateListener { auth ->
        val snapshot = auth.currentUser?.toDomainSnapshot()
        crashReporter.setUserIdentifier(snapshot?.uid)
        trySend(snapshot)
      }
    firebaseAuth.addAuthStateListener(listener)
    trySend(firebaseAuth.currentUser?.toDomainSnapshot())
    awaitClose { firebaseAuth.removeAuthStateListener(listener) }
  }

  override fun currentAccount(): AuthAccountSnapshot? = firebaseAuth.currentUser?.toDomainSnapshot()

  override suspend fun signInWithGoogleIdToken(idToken: String): Result<AuthAccountSnapshot> {
    return try {
      require(idToken.isNotBlank()) { "Google ID token cannot be blank." }
      val credential = GoogleAuthProvider.getCredential(idToken, null)
      val authResult = firebaseAuth.signInWithCredential(credential).await()
      val user =
        authResult.user
          ?: return Result.failure(IllegalStateException("Authenticated user unavailable."))
      val snapshot = user.toDomainSnapshot()
      crashReporter.setUserIdentifier(snapshot.uid)
      Result.success(snapshot)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      crashReporter.recordNonFatal("ZorvexAuth", "Google credential sign-in failed", e)
      Result.failure(
        IllegalStateException(
          mapFirebaseErrorToUserMessage(e, "Unable to sign in with Google right now."),
          e,
        )
      )
    }
  }

  override suspend fun signOut() {
    withContext(NonCancellable) {
      crashReporter.setUserIdentifier(null)
      firebaseAuth.signOut()
    }
  }

  override fun emailAuthConsoleInstruction(): String =
    "Email/Password sign-in is not enabled in the current Firebase configuration. " +
      "Enable Authentication -> Sign-in method -> Email/Password in Firebase Console, " +
      "or continue with Google Sign-In below."

  private fun FirebaseUser.toDomainSnapshot(): AuthAccountSnapshot =
    AuthAccountSnapshot(
      uid = uid,
      email = email.orEmpty(),
      displayName = displayName.orEmpty(),
      photoUrl = photoUrl?.toString().orEmpty(),
      isEmailVerified = isEmailVerified,
    )
}
