package com.example

import com.example.core.common.DispatchersProvider
import com.example.core.config.AppEnvironment
import com.example.data.backend.FirebaseBackendAdapter
import com.example.data.backend.LocalFoundationGateway
import com.example.data.backend.SupabaseBackendAdapter
import com.example.domain.model.BackendConnectionState
import com.example.domain.model.BackendProviderKind
import com.example.features.welcome.BootstrapPhase
import com.example.features.welcome.WelcomeViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class WelcomeViewModelTest {

  private val testDispatcher = StandardTestDispatcher()

  private val testDispatchers =
    object : DispatchersProvider {
      override val main: CoroutineDispatcher = testDispatcher
      override val io: CoroutineDispatcher = testDispatcher
      override val default: CoroutineDispatcher = testDispatcher
    }

  @Before
  fun setUp() {
    Dispatchers.setMain(testDispatcher)
  }

  @After
  fun tearDown() {
    Dispatchers.resetMain()
  }

  @Test
  fun bootstrapSequence_completesReadyWithIsolatedBackendContracts() =
    runTest(testDispatcher) {
      val viewModel =
        WelcomeViewModel(
          environment = AppEnvironment(),
          dispatchers = testDispatchers,
          backendGateways =
            listOf(
              LocalFoundationGateway(),
              FirebaseBackendAdapter(),
              SupabaseBackendAdapter(),
            ),
          stepDelayMs = 0L,
        )

      advanceUntilIdle()

      val state = viewModel.uiState.value
      assertEquals(BootstrapPhase.READY, state.phase)
      assertTrue(state.isReady)
      assertEquals(1.0f, state.progress)
      assertEquals(16, state.registeredRouteCount)
      assertEquals(3, state.backends.size)
      assertEquals(
        BackendConnectionState.READY_LOCAL,
        state.backends.first { it.provider == BackendProviderKind.LOCAL_FOUNDATION }.state,
      )
      assertEquals(
        BackendConnectionState.NOT_CONFIGURED,
        state.backends.first { it.provider == BackendProviderKind.FIREBASE }.state,
      )
      assertEquals(
        BackendConnectionState.NOT_CONFIGURED,
        state.backends.first { it.provider == BackendProviderKind.SUPABASE }.state,
      )
    }
}
