package com.example.features.welcome

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.common.DispatchersProvider
import com.example.core.config.AppEnvironment
import com.example.domain.repository.BackendGateway
import com.example.navigation.ZorvexDestination
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class WelcomeViewModel(
  private val environment: AppEnvironment,
  private val dispatchers: DispatchersProvider,
  private val backendGateways: List<BackendGateway>,
  private val stepDelayMs: Long = 320L,
) : ViewModel() {

  private val _uiState =
    MutableStateFlow(
      WelcomeUiState(
        phase = BootstrapPhase.INITIALIZING,
        progress = 0.22f,
        stageBadge = "STAGE 0${environment.stageNumber}",
        registeredRouteCount = ZorvexDestination.allDestinations.size,
      ),
    )
  val uiState: StateFlow<WelcomeUiState> = _uiState.asStateFlow()

  init {
    runBootstrapSequence()
  }

  private fun runBootstrapSequence() {
    viewModelScope.launch {
      if (stepDelayMs > 0L) delay(stepDelayMs)
      _uiState.update {
        it.copy(
          phase = BootstrapPhase.VERIFYING_NAVIGATION,
          progress = 0.56f,
          registeredRouteCount = ZorvexDestination.allDestinations.size,
        )
      }

      if (stepDelayMs > 0L) delay(stepDelayMs)
      _uiState.update {
        it.copy(
          phase = BootstrapPhase.PREPARING_GATEWAYS,
          progress = 0.84f,
        )
      }

      val inspectedBackends =
        withContext(dispatchers.io) { backendGateways.map { gateway -> gateway.inspectReadiness() } }

      if (stepDelayMs > 0L) delay(stepDelayMs)
      _uiState.update {
        it.copy(
          phase = BootstrapPhase.READY,
          progress = 1.0f,
          backends = inspectedBackends,
        )
      }
    }
  }

  class Factory(
    private val environment: AppEnvironment,
    private val dispatchers: DispatchersProvider,
    private val backendGateways: List<BackendGateway>,
  ) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
      require(modelClass.isAssignableFrom(WelcomeViewModel::class.java)) {
        "Unknown ViewModel class: ${modelClass.name}"
      }
      return WelcomeViewModel(
        environment = environment,
        dispatchers = dispatchers,
        backendGateways = backendGateways,
      ) as T
    }
  }
}
