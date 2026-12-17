package com.example.features.upload.camera

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.example.domain.model.CameraFacing
import com.example.domain.model.CameraFlashMode
import com.example.domain.model.CameraResolutionOption
import com.example.domain.model.SelectedVideoSource
import com.example.features.upload.editor.VideoFilterCatalog
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class CameraPermissionStatus {
  UNKNOWN,
  GRANTED,
  DENIED,
}

enum class CameraCaptureMode(val label: String, val maxDurationMs: Long?) {
  TEN_MIN("10m", 600_000L),
  SIXTY_SEC("60s", 60_000L),
  FIFTEEN_SEC("15s", 15_000L),
  PHOTO("PHOTO", null),
  TEXT("TEXT", null),
}

enum class CameraStudioBottomTab {
  CAMERA,
  CREATE,
}

sealed interface CameraRecordingStatus {
  data object Idle : CameraRecordingStatus

  data object Starting : CameraRecordingStatus

  data class Recording(val elapsedMs: Long) : CameraRecordingStatus

  data class Recorded(val clip: SelectedVideoSource) : CameraRecordingStatus

  data class Error(val message: String) : CameraRecordingStatus
}

data class CameraStudioUiState(
  val permissionStatus: CameraPermissionStatus = CameraPermissionStatus.UNKNOWN,
  val isCameraAvailable: Boolean = true,
  val hardwareUnavailableReason: String? = null,
  val facing: CameraFacing = CameraFacing.BACK,
  val hasFrontCamera: Boolean = false,
  val hasBackCamera: Boolean = false,
  val flashSupported: Boolean = false,
  val flashMode: CameraFlashMode = CameraFlashMode.OFF,
  val supportedResolutions: List<CameraResolutionOption> = emptyList(),
  val selectedResolutionId: String = "",
  val captureMode: CameraCaptureMode = CameraCaptureMode.FIFTEEN_SEC,
  val bottomTab: CameraStudioBottomTab = CameraStudioBottomTab.CAMERA,
  val timerSeconds: Int = 0,
  val countdownRemainingSec: Int = 0,
  val selectedFilterId: String = "original",
  val selectedMusicTrackId: String = "none",
  val selectedMusicTitle: String = "",
  val showFiltersTray: Boolean = false,
  val showSoundSheet: Boolean = false,
  val showMoreTools: Boolean = false,
  val showTextStoryDialog: Boolean = false,
  val recordingStatus: CameraRecordingStatus = CameraRecordingStatus.Idle,
)

class CameraStudioViewModel : ViewModel() {

  private val _uiState = MutableStateFlow(CameraStudioUiState())
  val uiState: StateFlow<CameraStudioUiState> = _uiState.asStateFlow()

  fun updatePermissionStatus(cameraGranted: Boolean, audioGranted: Boolean) {
    val nextStatus =
      if (cameraGranted && audioGranted) {
        CameraPermissionStatus.GRANTED
      } else {
        CameraPermissionStatus.DENIED
      }
    _uiState.update { it.copy(permissionStatus = nextStatus) }
  }

  fun onHardwareCapabilitiesResolved(
    hasBack: Boolean,
    hasFront: Boolean,
    flashSupported: Boolean,
    supportedResolutions: List<CameraResolutionOption>,
  ) {
    val anyCamera = hasBack || hasFront
    _uiState.update { state ->
      val validSelected =
        supportedResolutions.firstOrNull { it.id == state.selectedResolutionId }?.id
          ?: listOf("fhd", "hd", "sd", "uhd", "uhd_8k")
            .firstNotNullOfOrNull { preferredId ->
              supportedResolutions.firstOrNull { it.id == preferredId }?.id
            }
          ?: supportedResolutions.firstOrNull()?.id.orEmpty()
      state.copy(
        isCameraAvailable = anyCamera,
        hardwareUnavailableReason =
          if (anyCamera) null else "No front or rear camera was detected on this device.",
        hasBackCamera = hasBack,
        hasFrontCamera = hasFront,
        flashSupported = flashSupported,
        flashMode = if (flashSupported) state.flashMode else CameraFlashMode.OFF,
        supportedResolutions = supportedResolutions,
        selectedResolutionId = validSelected,
      )
    }
  }

  fun onCameraProviderUnavailable(reason: String) {
    _uiState.update {
      it.copy(
        isCameraAvailable = false,
        hardwareUnavailableReason = reason,
        recordingStatus = CameraRecordingStatus.Error(reason),
      )
    }
  }

  fun switchCamera() {
    _uiState.update { state ->
      if (state.recordingStatus is CameraRecordingStatus.Recording ||
        state.recordingStatus is CameraRecordingStatus.Starting
      ) {
        return@update state
      }
      val nextFacing =
        if (state.facing == CameraFacing.BACK && state.hasFrontCamera) {
          CameraFacing.FRONT
        } else if (state.facing == CameraFacing.FRONT && state.hasBackCamera) {
          CameraFacing.BACK
        } else {
          state.facing
        }
      state.copy(facing = nextFacing, flashMode = CameraFlashMode.OFF)
    }
  }

  fun cycleFlashMode() {
    _uiState.update { state ->
      if (!state.flashSupported) return@update state
      val next =
        when (state.flashMode) {
          CameraFlashMode.OFF -> CameraFlashMode.TORCH
          CameraFlashMode.TORCH -> CameraFlashMode.OFF
          else -> CameraFlashMode.OFF
        }
      state.copy(flashMode = next)
    }
  }

  fun selectResolution(resolutionId: String) {
    _uiState.update { state ->
      if (state.supportedResolutions.any { it.id == resolutionId }) {
        state.copy(selectedResolutionId = resolutionId)
      } else {
        state
      }
    }
  }

  fun selectCaptureMode(mode: CameraCaptureMode) {
    _uiState.update { state ->
      if (state.recordingStatus is CameraRecordingStatus.Recording) return@update state
      state.copy(
        captureMode = mode,
        showTextStoryDialog = mode == CameraCaptureMode.TEXT,
      )
    }
  }

  fun selectBottomTab(tab: CameraStudioBottomTab) {
    _uiState.update { it.copy(bottomTab = tab) }
  }

  fun cycleTimer() {
    _uiState.update { state ->
      val next =
        when (state.timerSeconds) {
          0 -> 3
          3 -> 10
          else -> 0
        }
      state.copy(timerSeconds = next)
    }
  }

  fun setCountdownRemaining(seconds: Int) {
    _uiState.update { it.copy(countdownRemainingSec = seconds.coerceAtLeast(0)) }
  }

  fun selectFilter(filterId: String) {
    val valid = VideoFilterCatalog.findById(filterId).id
    _uiState.update { it.copy(selectedFilterId = valid) }
  }

  fun selectMusicTrack(trackId: String, title: String) {
    _uiState.update {
      it.copy(
        selectedMusicTrackId = trackId,
        selectedMusicTitle = if (trackId == "none") "" else title,
        showSoundSheet = false,
      )
    }
  }

  fun toggleFiltersTray() {
    _uiState.update { it.copy(showFiltersTray = !it.showFiltersTray) }
  }

  fun setShowSoundSheet(show: Boolean) {
    _uiState.update { it.copy(showSoundSheet = show) }
  }

  fun toggleMoreTools() {
    _uiState.update { it.copy(showMoreTools = !it.showMoreTools) }
  }

  fun setShowTextStoryDialog(show: Boolean) {
    _uiState.update { it.copy(showTextStoryDialog = show) }
  }

  fun onRecordingStarting() {
    _uiState.update { it.copy(recordingStatus = CameraRecordingStatus.Starting) }
  }

  fun onRecordingProgress(elapsedMs: Long) {
    _uiState.update { it.copy(recordingStatus = CameraRecordingStatus.Recording(elapsedMs)) }
  }

  fun onRecordingCompleted(source: SelectedVideoSource) {
    _uiState.update { it.copy(recordingStatus = CameraRecordingStatus.Recorded(source)) }
  }

  fun onRecordingError(message: String) {
    _uiState.update { it.copy(recordingStatus = CameraRecordingStatus.Error(message)) }
  }

  fun discardRecordedClip() {
    _uiState.update { it.copy(recordingStatus = CameraRecordingStatus.Idle) }
  }

  class Factory : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T = CameraStudioViewModel() as T
  }
}
