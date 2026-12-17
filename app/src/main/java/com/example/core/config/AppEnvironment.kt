package com.example.core.config

/**
 * Immutable runtime metadata for the ZORVEX foundation.
 * Contains no secrets or hardcoded service credentials.
 */
data class AppEnvironment(
  val appTitle: String = "ZORVEX",
  val tagline: String = "BEYOND SOCIAL. BEYOND ORDINARY.",
  val stageNumber: Int = 1,
  val stageTitle: String = "PROJECT FOUNDATION",
  val isExternalBackendEnabled: Boolean = false,
)
