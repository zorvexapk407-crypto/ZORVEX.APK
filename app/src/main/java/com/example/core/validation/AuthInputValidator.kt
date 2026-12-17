package com.example.core.validation

sealed interface ValidationResult {
  data object Valid : ValidationResult

  data class Invalid(val message: String) : ValidationResult

  val isValid: Boolean
    get() = this is Valid

  val errorMessageOrNull: String?
    get() = (this as? Invalid)?.message
}

/**
 * Pure Kotlin input validator aligned with ZORVEX Firestore security rules bounds.
 */
object AuthInputValidator {
  private val EMAIL_REGEX = Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")
  private val USERNAME_REGEX = Regex("^[a-z0-9_]{3,24}$")
  private val COUNTRY_CODE_REGEX = Regex("^$|^[A-Z]{2,3}$")
  private val RESERVED_USERNAMES =
    setOf("admin", "administrator", "zorvex", "support", "system", "root", "moderator", "official")

  fun validateEmail(rawEmail: String): ValidationResult {
    val email = rawEmail.trim()
    return when {
      email.isEmpty() -> ValidationResult.Invalid("Email address is required.")
      email.length > 254 -> ValidationResult.Invalid("Email address is too long.")
      !EMAIL_REGEX.matches(email) -> ValidationResult.Invalid("Enter a valid email address.")
      else -> ValidationResult.Valid
    }
  }

  fun validatePassword(password: String): ValidationResult {
    return when {
      password.isEmpty() -> ValidationResult.Invalid("Password is required.")
      password.length < 8 -> ValidationResult.Invalid("Password must be at least 8 characters.")
      password.length > 128 -> ValidationResult.Invalid("Password must be 128 characters or fewer.")
      !password.any { it.isUpperCase() } ->
        ValidationResult.Invalid("Password must include an uppercase letter.")
      !password.any { it.isLowerCase() } ->
        ValidationResult.Invalid("Password must include a lowercase letter.")
      !password.any { it.isDigit() } ->
        ValidationResult.Invalid("Password must include at least one number.")
      else -> ValidationResult.Valid
    }
  }

  fun normalizeUsername(rawUsername: String): String =
    rawUsername.trim().lowercase().removePrefix("@")

  fun validateUsername(rawUsername: String): ValidationResult {
    val normalized = normalizeUsername(rawUsername)
    return when {
      normalized.isEmpty() -> ValidationResult.Invalid("Username is required.")
      normalized.length < 3 -> ValidationResult.Invalid("Username must be at least 3 characters.")
      normalized.length > 24 -> ValidationResult.Invalid("Username must be 24 characters or fewer.")
      !USERNAME_REGEX.matches(normalized) ->
        ValidationResult.Invalid("Use only lowercase letters, numbers, and underscores.")
      normalized in RESERVED_USERNAMES ->
        ValidationResult.Invalid("This username is reserved. Choose another handle.")
      else -> ValidationResult.Valid
    }
  }

  fun validateDisplayName(rawName: String): ValidationResult {
    val name = rawName.trim()
    return when {
      name.isEmpty() -> ValidationResult.Invalid("Display name is required.")
      name.length > 50 -> ValidationResult.Invalid("Display name must be 50 characters or fewer.")
      else -> ValidationResult.Valid
    }
  }

  fun validateBio(rawBio: String): ValidationResult {
    val bio = rawBio.trim()
    return if (bio.length > 160) {
      ValidationResult.Invalid("Bio must be 160 characters or fewer.")
    } else {
      ValidationResult.Valid
    }
  }

  fun validateCountryCode(rawCountryCode: String): ValidationResult {
    val normalized = rawCountryCode.trim().uppercase()
    return if (COUNTRY_CODE_REGEX.matches(normalized)) {
      ValidationResult.Valid
    } else {
      ValidationResult.Invalid("Use a 2-letter ISO country code (e.g. US) or leave blank.")
    }
  }

  fun validateImageUrl(rawUrl: String): ValidationResult {
    val trimmed = rawUrl.trim()
    val allowedScheme =
      trimmed.startsWith("https://", ignoreCase = true) ||
        trimmed.startsWith("content://", ignoreCase = true) ||
        trimmed.startsWith("file://", ignoreCase = true)
    return when {
      trimmed.isEmpty() -> ValidationResult.Valid
      trimmed.length > 500 -> ValidationResult.Invalid("Image URL must be 500 characters or fewer.")
      !allowedScheme ->
        ValidationResult.Invalid("Image URL must use https://, or pick a photo from your device.")
      else -> ValidationResult.Valid
    }
  }

  fun suggestUsername(displayName: String?, email: String?): String {
    val seed =
      (displayName?.takeIf { it.isNotBlank() } ?: email?.substringBefore("@") ?: "zorvex_user")
        .lowercase()
        .replace(Regex("[^a-z0-9_]+"), "_")
        .trim('_')
        .take(20)
    val base = if (seed.length >= 3) seed else "zorvex_${seed.ifEmpty { "user" }}"
    return if (base in RESERVED_USERNAMES) "${base}_01" else base.take(24)
  }
}
