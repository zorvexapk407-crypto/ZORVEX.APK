package com.example.data.remote

import android.util.Log
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import org.json.JSONArray
import org.json.JSONObject

enum class OperationType(val value: String) {
  CREATE("create"),
  UPDATE("update"),
  DELETE("delete"),
  LIST("list"),
  GET("get"),
  WRITE("write"),
}

fun handleFirestoreError(
  exception: Throwable,
  operationType: OperationType,
  path: String?,
): String {
  val causes = generateSequence(exception) { it.cause }
  val rootError =
    causes.firstOrNull { it is FirebaseFirestoreException }
      ?: causes.firstOrNull { it !is CancellationException }
      ?: exception

  val currentUser =
    try {
      FirebaseAuth.getInstance().currentUser
    } catch (_: Exception) {
      null
    }

  val providerInfoList =
    currentUser?.providerData?.map { provider ->
      JSONObject().apply {
        put("providerId", provider.providerId)
        put("email", provider.email)
      }
    } ?: emptyList()

  val authInfoJson =
    JSONObject().apply {
      put("userId", currentUser?.uid)
      put("email", currentUser?.email)
      put("emailVerified", currentUser?.isEmailVerified)
      put("tenantId", currentUser?.tenantId)
      put("providerInfo", JSONArray(providerInfoList))
    }

  val errorInfoJson =
    JSONObject().apply {
      put("error", rootError.message ?: rootError.toString())
      put("operationType", operationType.value)
      put("path", path)
      put("authInfo", authInfoJson)
    }

  val jsonString = errorInfoJson.toString()
  Log.e("FirestoreError", "Firestore Error: $jsonString")
  return jsonString
}

fun mapFirebaseErrorToUserMessage(
  throwable: Throwable,
  fallbackMessage: String = "Unable to complete request. Please try again.",
): String {
  val root =
    generateSequence(throwable) { it.cause }
      .firstOrNull {
        it is FirebaseFirestoreException ||
          it is FirebaseNetworkException ||
          it is FirebaseAuthUserCollisionException ||
          it is FirebaseAuthInvalidCredentialsException ||
          it is FirebaseAuthInvalidUserException
      } ?: throwable

  return when (root) {
    is FirebaseNetworkException ->
      "Network connection unavailable. Check your internet connection and retry."
    is FirebaseAuthUserCollisionException ->
      "An account with this email already exists. Sign in with the original method."
    is FirebaseAuthInvalidCredentialsException ->
      "Authentication credentials are invalid or expired. Please try again."
    is FirebaseAuthInvalidUserException ->
      "This account is unavailable or disabled."
    is FirebaseFirestoreException ->
      when (root.code) {
        FirebaseFirestoreException.Code.PERMISSION_DENIED ->
          "Access denied by security rules. Please verify your session and input values."
        FirebaseFirestoreException.Code.ALREADY_EXISTS ->
          "That username is already taken. Choose a different handle."
        FirebaseFirestoreException.Code.UNAVAILABLE,
        FirebaseFirestoreException.Code.DEADLINE_EXCEEDED ->
          "Service temporarily unreachable. Check your connection and try again."
        else -> fallbackMessage
      }
    else -> root.localizedMessage?.takeIf { it.isNotBlank() } ?: fallbackMessage
  }
}
