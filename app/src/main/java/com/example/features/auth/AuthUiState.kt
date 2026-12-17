package com.example.features.auth

enum class AuthScreenMode {
  LOGIN,
  REGISTER,
}

enum class UsernameAvailabilityState {
  IDLE,
  CHECKING,
  AVAILABLE,
  TAKEN,
}

data class AuthFormState(
  val mode: AuthScreenMode = AuthScreenMode.LOGIN,
  val email: String = "",
  val password: String = "",
  val displayName: String = "",
  val username: String = "",
  val bio: String = "",
  val countryCode: String = "",
  val emailError: String? = null,
  val passwordError: String? = null,
  val displayNameError: String? = null,
  val usernameError: String? = null,
  val bioError: String? = null,
  val countryCodeError: String? = null,
  val usernameAvailability: UsernameAvailabilityState = UsernameAvailabilityState.IDLE,
  val isSubmitting: Boolean = false,
  val errorBanner: String? = null,
  val infoBanner: String? = null,
)
