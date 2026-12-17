package com.example.domain.model

enum class BackendProviderKind {
  LOCAL_FOUNDATION,
  FIREBASE,
  SUPABASE,
}

enum class BackendConnectionState {
  READY_LOCAL,
  NOT_CONFIGURED,
  CONNECTING,
  CONNECTED,
  UNAVAILABLE,
}

data class BackendDescriptor(
  val provider: BackendProviderKind,
  val state: BackendConnectionState,
  val summary: String,
)

data class FoundationBootstrapSnapshot(
  val stageLabel: String,
  val registeredRouteCount: Int,
  val backends: List<BackendDescriptor>,
)
