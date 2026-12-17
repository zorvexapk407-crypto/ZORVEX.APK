package com.example.features.upload.editor

import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.validation.VideoPublishValidator
import com.example.domain.model.BuiltInStickerCatalog
import com.example.domain.model.SelectedVideoSource
import com.example.domain.model.StickerOverlayItem
import com.example.domain.model.TextOverlayItem
import com.example.domain.model.TextOverlayPalette
import com.example.domain.model.VideoCropPreset
import com.example.domain.model.VideoDraft
import com.example.domain.model.VideoEditSpec
import com.example.domain.model.VideoExportState
import com.example.domain.model.VideoTransitionType
import com.example.domain.model.VideoVisualEffect
import com.example.domain.repository.VideoDraftRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import androidx.compose.ui.graphics.toArgb

enum class EditorToolTab {
  TRIM,
  TRANSFORM,
  FILTERS,
  EFFECTS,
  OVERLAYS,
  AUDIO,
}

data class VideoEditorUiState(
  val draft: VideoDraft? = null,
  val activeToolTab: EditorToolTab = EditorToolTab.TRIM,
  val timelineThumbnails: List<Bitmap> = emptyList(),
  val selectedTextOverlayId: String? = null,
  val selectedStickerOverlayId: String? = null,
  val exportState: VideoExportState = VideoExportState.Idle,
  val isPreviewingExported: Boolean = false,
  val isSavingDraft: Boolean = false,
  val draftSaveNotice: String? = null,
  val errorMessage: String? = null,
)

class VideoEditorViewModel(
  private val videoDraftRepository: VideoDraftRepository,
  private val videoProcessor: VideoProcessor,
) : ViewModel() {

  private val _uiState = MutableStateFlow(VideoEditorUiState())
  val uiState: StateFlow<VideoEditorUiState> = _uiState.asStateFlow()

  fun openNewSource(
    ownerUid: String,
    source: SelectedVideoSource,
    initialFilterId: String = "original",
    initialMusicTrackId: String = "none",
    initialMusicTitle: String = "",
  ) {
    val validFilter = VideoFilterCatalog.findById(initialFilterId).id
    val newDraft =
      VideoDraft(
        ownerUid = ownerUid,
        sourceUri = source.uriString,
        sourceDisplayName = source.displayName,
        durationMs = source.durationMs,
        width = source.width,
        height = source.height,
        mimeType = source.mimeType,
        editSpec =
          VideoEditSpec(
            trimStartMs = 0L,
            trimEndMs = source.durationMs,
            selectedFilterId = validFilter,
            musicTrackId = initialMusicTrackId,
            musicTrackTitle = initialMusicTitle,
          ),
      )
    val initialTab =
      if (newDraft.isPhotoDraft) EditorToolTab.FILTERS else EditorToolTab.TRIM
    _uiState.value = VideoEditorUiState(draft = newDraft, activeToolTab = initialTab)
    loadThumbnails(source.uriString, source.durationMs)
  }

  fun openDraft(draft: VideoDraft) {
    val missing = draft.isMediaMissing || !videoDraftRepository.isMediaUriReadable(draft.sourceUri)
    val initialTab =
      if (draft.isPhotoDraft) EditorToolTab.FILTERS else EditorToolTab.TRIM
    _uiState.value =
      VideoEditorUiState(
        draft = draft.copy(isMediaMissing = missing),
        activeToolTab = initialTab,
        errorMessage = if (missing) "Original video file for this draft is missing or inaccessible." else null,
      )
    if (!missing) {
      loadThumbnails(draft.sourceUri, draft.durationMs)
    }
  }

  private fun loadThumbnails(uriString: String, durationMs: Long) {
    viewModelScope.launch {
      val frames = videoProcessor.extractTimelineThumbnails(uriString, durationMs, frameCount = 6)
      _uiState.update { state ->
        if (state.draft?.sourceUri == uriString) {
          state.copy(timelineThumbnails = frames)
        } else {
          state
        }
      }
    }
  }

  fun selectToolTab(tab: EditorToolTab) {
    _uiState.update { it.copy(activeToolTab = tab, draftSaveNotice = null) }
  }

  fun updateTrimRange(startMs: Long, endMs: Long) {
    updateEditSpec { spec, duration ->
      val clampedStart = startMs.coerceIn(0L, (duration - VideoPublishValidator.MIN_TRIM_DURATION_MS).coerceAtLeast(0L))
      val clampedEnd = endMs.coerceIn(clampedStart + VideoPublishValidator.MIN_TRIM_DURATION_MS, duration.coerceAtLeast(VideoPublishValidator.MIN_TRIM_DURATION_MS))
      spec.copy(trimStartMs = clampedStart, trimEndMs = clampedEnd)
    }
  }

  fun setCropPreset(preset: VideoCropPreset) {
    updateEditSpec { spec, _ -> spec.copy(cropPreset = preset) }
  }

  fun rotate90Degrees() {
    updateEditSpec { spec, _ -> spec.copy(rotationDegrees = (spec.rotationDegrees + 90) % 360) }
  }

  fun setPlaybackSpeed(speed: Float) {
    val safeSpeed = speed.coerceIn(0.25f, 3.0f)
    updateEditSpec { spec, _ -> spec.copy(playbackSpeed = safeSpeed) }
  }

  fun selectFilter(filterId: String) {
    val preset = VideoFilterCatalog.findById(filterId)
    updateEditSpec { spec, _ -> spec.copy(selectedFilterId = preset.id) }
  }

  fun resetFilter() {
    selectFilter("original")
  }

  fun setVisualEffect(effect: VideoVisualEffect) {
    updateEditSpec { spec, _ -> spec.copy(visualEffect = effect) }
  }

  fun setTransition(transition: VideoTransitionType) {
    updateEditSpec { spec, _ -> spec.copy(transitionType = transition) }
  }

  fun selectMusicTrack(trackId: String, title: String) {
    updateEditSpec { spec, _ -> spec.copy(musicTrackId = trackId, musicTrackTitle = title) }
  }

  fun setOriginalVolume(volume: Float) {
    updateEditSpec { spec, _ -> spec.copy(originalVolume = volume.coerceIn(0f, 1f)) }
  }

  fun setAddedMusicVolume(volume: Float) {
    updateEditSpec { spec, _ -> spec.copy(addedMusicVolume = volume.coerceIn(0f, 1f)) }
  }

  fun onVoiceoverRecorded(uri: String) {
    updateEditSpec { spec, _ -> spec.copy(voiceoverUri = uri) }
  }

  fun clearVoiceover() {
    updateEditSpec { spec, _ -> spec.copy(voiceoverUri = "") }
  }

  fun setVoiceoverVolume(volume: Float) {
    updateEditSpec { spec, _ -> spec.copy(voiceoverVolume = volume.coerceIn(0f, 1f)) }
  }

  fun addTextOverlay(text: String, colorArgb: Long = TextOverlayPalette.options.first().toArgb().toLong()) {
    val clean = text.trim()
    if (clean.isEmpty()) return
    val newItem = TextOverlayItem(text = clean.take(80), colorArgb = colorArgb)
    updateEditSpec { spec, _ -> spec.copy(textOverlays = spec.textOverlays + newItem) }
    _uiState.update { it.copy(selectedTextOverlayId = newItem.id) }
  }

  fun selectTextOverlay(id: String?) {
    _uiState.update { it.copy(selectedTextOverlayId = id) }
  }

  fun updateTextOverlay(
    id: String,
    text: String? = null,
    colorArgb: Long? = null,
    xFraction: Float? = null,
    yFraction: Float? = null,
    scale: Float? = null,
  ) {
    updateEditSpec { spec, _ ->
      spec.copy(
        textOverlays =
          spec.textOverlays.map { item ->
            if (item.id == id) {
              item.copy(
                text = (text ?: item.text).take(80),
                colorArgb = colorArgb ?: item.colorArgb,
                xFraction = (xFraction ?: item.xFraction).coerceIn(0.1f, 0.9f),
                yFraction = (yFraction ?: item.yFraction).coerceIn(0.1f, 0.9f),
                scale = (scale ?: item.scale).coerceIn(0.6f, 2.2f),
              )
            } else {
              item
            }
          },
      )
    }
  }

  fun deleteTextOverlay(id: String) {
    updateEditSpec { spec, _ ->
      spec.copy(textOverlays = spec.textOverlays.filterNot { it.id == id })
    }
    _uiState.update { state ->
      if (state.selectedTextOverlayId == id) state.copy(selectedTextOverlayId = null) else state
    }
  }

  fun addStickerOverlay(stickerId: String) {
    if (BuiltInStickerCatalog.findById(stickerId) == null) return
    val newItem = StickerOverlayItem(stickerId = stickerId)
    updateEditSpec { spec, _ -> spec.copy(stickerOverlays = spec.stickerOverlays + newItem) }
    _uiState.update { it.copy(selectedStickerOverlayId = newItem.id) }
  }

  fun selectStickerOverlay(id: String?) {
    _uiState.update { it.copy(selectedStickerOverlayId = id) }
  }

  fun updateStickerOverlay(
    id: String,
    xFraction: Float? = null,
    yFraction: Float? = null,
    scale: Float? = null,
  ) {
    updateEditSpec { spec, _ ->
      spec.copy(
        stickerOverlays =
          spec.stickerOverlays.map { item ->
            if (item.id == id) {
              item.copy(
                xFraction = (xFraction ?: item.xFraction).coerceIn(0.1f, 0.9f),
                yFraction = (yFraction ?: item.yFraction).coerceIn(0.1f, 0.9f),
                scale = (scale ?: item.scale).coerceIn(0.6f, 2.2f),
              )
            } else {
              item
            }
          },
      )
    }
  }

  fun deleteStickerOverlay(id: String) {
    updateEditSpec { spec, _ ->
      spec.copy(stickerOverlays = spec.stickerOverlays.filterNot { it.id == id })
    }
    _uiState.update { state ->
      if (state.selectedStickerOverlayId == id) state.copy(selectedStickerOverlayId = null) else state
    }
  }

  fun saveDraftLocally() {
    val currentDraft = _uiState.value.draft ?: return
    _uiState.update { it.copy(isSavingDraft = true, draftSaveNotice = null, errorMessage = null) }
    viewModelScope.launch {
      val result = videoDraftRepository.saveDraft(currentDraft)
      result.fold(
        onSuccess = { saved ->
          _uiState.update {
            it.copy(
              draft = saved,
              isSavingDraft = false,
              draftSaveNotice = "Draft saved locally to device storage.",
            )
          }
        },
        onFailure = { err ->
          _uiState.update {
            it.copy(
              isSavingDraft = false,
              errorMessage = err.message ?: "Failed to save draft locally.",
            )
          }
        },
      )
    }
  }

  fun startExport() {
    val currentDraft = _uiState.value.draft ?: return
    val validation =
      VideoPublishValidator.validateVideoForPublish(
        sourceUri = currentDraft.sourceUri,
        durationMs = currentDraft.durationMs,
        editSpec = currentDraft.editSpec,
        isMediaMissing = currentDraft.isMediaMissing,
      )
    if (!validation.isValid) {
      _uiState.update {
        it.copy(exportState = VideoExportState.Failed(validation.errorMessageOrNull ?: "Invalid edit state."))
      }
      return
    }
    if (_uiState.value.exportState is VideoExportState.Exporting) return

    _uiState.update { it.copy(exportState = VideoExportState.Exporting(0f), errorMessage = null) }
    videoProcessor.startExport(
      sourceUri = currentDraft.sourceUri,
      durationMs = currentDraft.durationMs,
      sourceWidth = currentDraft.width,
      sourceHeight = currentDraft.height,
      editSpec = currentDraft.editSpec,
    ) { exportState ->
      _uiState.update { state ->
        val nextDraft =
          if (exportState is VideoExportState.Completed) {
            state.draft?.copy(exportedOutputPath = exportState.outputPath)
          } else {
            state.draft
          }
        state.copy(
          draft = nextDraft,
          exportState = exportState,
        )
      }
    }
  }

  fun cancelExport() {
    videoProcessor.cancelExport()
    _uiState.update { it.copy(exportState = VideoExportState.Cancelled, isPreviewingExported = false) }
  }

  fun togglePreviewExported() {
    val state = _uiState.value
    if (state.draft?.exportedOutputPath.isNullOrBlank()) return
    _uiState.update { it.copy(isPreviewingExported = !it.isPreviewingExported) }
  }

  fun clearNotices() {
    _uiState.update { it.copy(draftSaveNotice = null, errorMessage = null) }
  }

  private fun updateEditSpec(transform: (VideoEditSpec, Long) -> VideoEditSpec) {
    _uiState.update { state ->
      val current = state.draft ?: return@update state
      val nextSpec = transform(current.editSpec, current.durationMs)
      state.copy(
        draft =
          current.copy(
            editSpec = nextSpec,
            exportedOutputPath = "", // Invalidate stale export after new edit
          ),
        exportState = VideoExportState.Idle,
        isPreviewingExported = false,
        draftSaveNotice = null,
      )
    }
  }

  class Factory(
    private val videoDraftRepository: VideoDraftRepository,
    private val videoProcessor: VideoProcessor,
  ) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T =
      VideoEditorViewModel(
        videoDraftRepository = videoDraftRepository,
        videoProcessor = videoProcessor,
      ) as T
  }
}
