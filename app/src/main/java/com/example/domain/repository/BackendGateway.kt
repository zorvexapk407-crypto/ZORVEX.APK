package com.example.domain.repository

import com.example.domain.model.BackendDescriptor
import com.example.domain.model.BackendProviderKind
import kotlinx.coroutines.flow.Flow

/**
 * Contract isolating future cloud backend integrations (Firebase, Supabase) from UI and domain
 * logic. Stage 01 ships with a local foundation implementation and non-connected provider stubs.
 */
interface BackendGateway {
  val provider: BackendProviderKind

  fun observeStatus(): Flow<BackendDescriptor>

  suspend fun inspectReadiness(): BackendDescriptor
}
