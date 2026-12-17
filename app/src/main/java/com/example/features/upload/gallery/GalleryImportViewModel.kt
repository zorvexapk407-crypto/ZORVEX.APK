package com.example.features.upload.gallery

import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.domain.model.SelectedVideoSource
import com.example.features.upload.editor.VideoProcessor
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface GalleryImportStatus {
  data object Idle : GalleryImportStatus

  data object Inspecting : GalleryImportStatus

  data class Selected(
    val video: SelectedVideoSource,
    val thumbnail: Bitmap?,
  ) : GalleryImportStatus

  data object Cancelled : GalleryImportStatus

  data class Error(val message: String) : GalleryImportStatus
}

class GalleryImportViewModel(
  private val videoProcessor: VideoProcessor,
) : ViewModel() {

  private val _status = MutableStateFlow<GalleryImportStatus>(GalleryImportStatus.Idle)
  val status: StateFlow<GalleryImportStatus> = _status.asStateFlow()

  fun onPickerCancelled() {
    if (_status.value is GalleryImportStatus.Idle || _status.value is GalleryImportStatus.Cancelled) {
      _status.value = GalleryImportStatus.Cancelled
    }
  }

  fun onMediaUriSelected(
    uriString: String,
    onError: (String) -> Unit = {},
    onValidVideoAutoOpen: (SelectedVideoSource) -> Unit = {},
  ) {
    _status.update { GalleryImportStatus.Inspecting }
    viewModelScope.launch {
      val metadataResult = videoProcessor.inspectVideoMetadata(uriString, fromCamera = false)
      metadataResult.fold(
        onSuccess = { video ->
          val thumbs =
            videoProcessor.extractTimelineThumbnails(
              uriString = video.uriString,
              durationMs = video.durationMs,
              frameCount = 1,
            )
          _status.value = GalleryImportStatus.Selected(video = video, thumbnail = thumbs.firstOrNull())
          onValidVideoAutoOpen(video)
        },
        onFailure = { err ->
          val message = err.message ?: "Unable to read the selected video format or file."
          _status.value = GalleryImportStatus.Error(message)
          onError(message)
        },
      )
    }
  }

  fun resetSelection() {
    _status.value = GalleryImportStatus.Idle
  }

  class Factory(
    private val videoProcessor: VideoProcessor,
  ) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T =
      GalleryImportViewModel(videoProcessor = videoProcessor) as T
  }
}
