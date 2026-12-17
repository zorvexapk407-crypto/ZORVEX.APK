package com.example.core.common

/**
 * Typed domain outcome wrapper used across ZORVEX repositories and use cases.
 */
sealed interface AppResult<out T> {
  data object Loading : AppResult<Nothing>

  data class Success<T>(val data: T) : AppResult<T>

  data class Error(
    val message: String,
    val cause: Throwable? = null,
  ) : AppResult<Nothing>
}
