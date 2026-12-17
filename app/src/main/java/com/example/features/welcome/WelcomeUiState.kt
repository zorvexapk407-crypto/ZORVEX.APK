package com.example.features.welcome

import com.example.domain.model.BackendDescriptor

enum class BootstrapPhase {
  INITIALIZING,
  VERIFYING_NAVIGATION,
  PREPARING_GATEWAYS,
  READY,
}

data class WelcomeUiState(
  val phase: BootstrapPhase = BootstrapPhase.INITIALIZING,
  val progress: Float = 0.25f,
  val stageBadge: String = "STAGE 01",
  val registeredRouteCount: Int = 0,
  val backends: List<BackendDescriptor> = emptyList(),
) {
  val isReady: Boolean
    get() = phase == BootstrapPhase.READY
}
