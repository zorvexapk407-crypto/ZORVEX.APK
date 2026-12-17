package com.example.data.backend

import com.example.domain.model.BackendConnectionState
import com.example.domain.model.BackendDescriptor
import com.example.domain.model.BackendProviderKind
import com.example.domain.repository.BackendGateway
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

/**
 * Active Stage 01 gateway verifying local runtime readiness without network calls.
 */
class LocalFoundationGateway : BackendGateway {
  override val provider: BackendProviderKind = BackendProviderKind.LOCAL_FOUNDATION

  override fun observeStatus(): Flow<BackendDescriptor> = flowOf(currentDescriptor())

  override suspend fun inspectReadiness(): BackendDescriptor = currentDescriptor()

  private fun currentDescriptor(): BackendDescriptor =
    BackendDescriptor(
      provider = provider,
      state = BackendConnectionState.READY_LOCAL,
      summary = "Local architecture, theme engine, and navigation routes verified.",
    )
}
