package com.example.domain.model

/**
 * Domain representation of the current session state, decoupled from concrete Firebase SDK types.
 */
sealed interface UserSessionState {
  data object Restoring : UserSessionState

  data object Unauthenticated : UserSessionState

  data class NeedsRegistration(
    val account: AuthAccountSnapshot,
    val suggestedUsername: String,
  ) : UserSessionState

  data class Authenticated(
    val account: AuthAccountSnapshot,
    val profile: PublicUserProfile,
    val privateAccount: PrivateUserAccount?,
  ) : UserSessionState
}
