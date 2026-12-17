package com.example.data.backend

import com.example.domain.model.BackendConnectionState
import com.example.domain.model.BackendDescriptor
import com.example.domain.model.BackendProviderKind
import com.example.domain.repository.BackendGateway
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

/**
 * Architectural boundary for future Supabase integration (Postgres, Realtime, Storage, Edge).
 * Intentionally unconfigured in Part 1 so no external connections or credentials are required.
 */
class SupabaseBackendAdapter : BackendGateway {
  override val provider: BackendProviderKind = BackendProviderKind.SUPABASE

  override fun observeStatus(): Flow<BackendDescriptor> = flowOf(currentDescriptor())

  override suspend fun inspectReadiness(): BackendDescriptor = currentDescriptor()

  private fun currentDescriptor(): BackendDescriptor =
    BackendDescriptor(
      provider = provider,
      state = BackendConnectionState.NOT_CONFIGURED,
      summary = "Supabase adapter isolated behind BackendGateway (awaiting Part 2+).",
    )
}
