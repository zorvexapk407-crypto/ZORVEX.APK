package com.example.features.upload.publish

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.validation.HashtagAnalytics
import com.example.core.validation.VideoPublishValidator
import com.example.data.demo.DemoSocialCatalog
import com.example.domain.model.HashtagStatItem
import com.example.domain.model.PublicUserProfile
import com.example.domain.model.PublishAudience
import com.example.domain.model.PublishPipelineStage
import com.example.domain.model.VideoDraft
import com.example.domain.model.VideoExportState
import com.example.domain.model.VideoPublishPipelineState
import com.example.domain.repository.MediaAccessPolicy
import com.example.domain.repository.MediaStorageRepository
import com.example.domain.repository.MediaUploadKind
import com.example.domain.repository.PublishVideoPostInput
import com.example.domain.repository.SocialRepository
import com.example.domain.repository.UploadProgressEvent
import com.example.domain.repository.VideoDraftRepository
import com.example.domain.repository.VideoUploadRequest
import com.example.features.upload.editor.VideoProcessor
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID

data class VideoPublishUiState(
  val draft: VideoDraft? = null,
  val title: String = "",
  val caption: String = "",
  val hashtagsInput: String = "",
  val parsedHashtags: List<String> = emptyList(),
  val audience: PublishAudience = PublishAudience.PUBLIC,
  val allowComments: Boolean = true,
  val allowDuetRemix: Boolean = true,
  val isAiGenerated: Boolean = false,
  val coverImageUri: String = "",
  val locationName: String = "",
  val videoLanguage: String = "English",
  val contentDisclosure: Boolean = false,
  val autoCheckCopyright: Boolean = false,
  val allowVisualSearch: Boolean = true,
  val allowHighQualityUpload: Boolean = true,
  val postAsTemplate: Boolean = false,
  val ageRestricted: Boolean = false,
  val hashtagStats: List<HashtagStatItem> = HashtagAnalytics.computeStats(emptyList()),
  val suggestedMentions: List<String> = DemoSocialCatalog.suggestedCreators.map { it.username },
  val titleError: String? = null,
  val captionError: String? = null,
  val hashtagError: String? = null,
  val isSavingDraft: Boolean = false,
  val draftNotice: String? = null,
  val pipelineState: VideoPublishPipelineState = VideoPublishPipelineState.Idle,
) {
  val titleWordCount: Int
    get() = VideoPublishValidator.countWords(title)

  val remainingCaptionChars: Int
    get() = VideoPublishValidator.remainingCaptionCharacters(caption)

  val isPipelineActive: Boolean
    get() =
      pipelineState is VideoPublishPipelineState.Validating ||
        pipelineState is VideoPublishPipelineState.Exporting ||
        pipelineState is VideoPublishPipelineState.PreparingUpload ||
        pipelineState is VideoPublishPipelineState.Uploading
}

class VideoPublishViewModel(
  private val videoDraftRepository: VideoDraftRepository,
  private val mediaStorageRepository: MediaStorageRepository,
  private val videoProcessor: VideoProcessor,
  private val socialRepository: SocialRepository? = null,
  private val creatorProfileProvider: () -> PublicUserProfile? = { null },
) : ViewModel() {

  private val _uiState = MutableStateFlow(VideoPublishUiState())
  val uiState: StateFlow<VideoPublishUiState> = _uiState.asStateFlow()

  private var activeUploadId: String? = null
  private var publishJob: Job? = null

  init {
    socialRepository?.let { repo ->
      viewModelScope.launch {
        repo.observePublicPosts()
          .catch { emit(emptyList()) }
          .collect { posts ->
            _uiState.update { it.copy(hashtagStats = HashtagAnalytics.computeStats(posts)) }
          }
      }
      viewModelScope.launch {
        repo.observePublicCreators()
          .catch { emit(emptyList()) }
          .collect { creators ->
            val usernames =
              (creators.map { it.username } + DemoSocialCatalog.suggestedCreators.map { it.username })
                .filter { it.isNotBlank() }
                .distinct()
            _uiState.update { it.copy(suggestedMentions = usernames) }
          }
      }
    }
  }

  fun loadDraft(draft: VideoDraft) {
    publishJob?.cancel()
    activeUploadId = null
    val rawTags = draft.hashtags.joinToString(" ") { "#$it" }
    _uiState.update { prev ->
      VideoPublishUiState(
        draft = draft,
        title = draft.title,
        caption = draft.caption,
        hashtagsInput = rawTags,
        parsedHashtags = draft.hashtags,
        audience = draft.audience,
        allowComments = draft.allowComments,
        allowDuetRemix = draft.allowDuetRemix,
        isAiGenerated = draft.isAiGenerated,
        coverImageUri = draft.coverImageUri,
        locationName = draft.locationName,
        videoLanguage = draft.videoLanguage.ifBlank { "English" },
        contentDisclosure = draft.contentDisclosure,
        autoCheckCopyright = draft.autoCheckCopyright,
        allowVisualSearch = draft.allowVisualSearch,
        allowHighQualityUpload = draft.allowHighQualityUpload,
        postAsTemplate = draft.postAsTemplate,
        ageRestricted = draft.ageRestricted,
        hashtagStats = prev.hashtagStats,
        suggestedMentions = prev.suggestedMentions,
      )
    }
  }

  fun onTitleChanged(value: String) {
    val err = VideoPublishValidator.validateTitle(value).errorMessageOrNull
    _uiState.update { it.copy(title = value, titleError = err, draftNotice = null) }
  }

  fun onCaptionChanged(value: String) {
    val err = VideoPublishValidator.validateCaption(value).errorMessageOrNull
    _uiState.update { it.copy(caption = value, captionError = err, draftNotice = null) }
  }

  fun onHashtagsInputChanged(value: String) {
    val parsed = VideoPublishValidator.parseAndValidateHashtags(value)
    _uiState.update {
      it.copy(
        hashtagsInput = value,
        parsedHashtags = parsed.hashtags,
        hashtagError = parsed.validationResult.errorMessageOrNull,
        draftNotice = null,
      )
    }
  }

  fun appendHashtag(rawTag: String) {
    val clean = rawTag.trim().removePrefix("#").lowercase()
    if (clean.isBlank()) return
    val current = _uiState.value.parsedHashtags
    if (current.any { it.equals(clean, ignoreCase = true) }) {
      val updated = current.filterNot { it.equals(clean, ignoreCase = true) }
      onHashtagsInputChanged(updated.joinToString(" ") { "#$it" })
      return
    }
    if (current.size >= VideoPublishValidator.MAX_HASHTAGS) {
      _uiState.update {
        it.copy(hashtagError = "Maximum ${VideoPublishValidator.MAX_HASHTAGS} hashtags allowed.")
      }
      return
    }
    val next = current + clean
    onHashtagsInputChanged(next.joinToString(" ") { "#$it" })
  }

  fun appendMention(rawUsername: String) {
    val clean = rawUsername.trim().removePrefix("@")
    if (clean.isBlank()) return
    val current = _uiState.value.caption
    val suffix = if (current.isEmpty() || current.endsWith(" ")) "@$clean " else " @$clean "
    val next = (current + suffix).take(VideoPublishValidator.MAX_CAPTION_LENGTH)
    onCaptionChanged(next)
  }

  fun onLocationChanged(location: String) {
    _uiState.update { it.copy(locationName = location.take(80), draftNotice = null) }
  }

  fun onCoverImagePicked(uriString: String) {
    _uiState.update { it.copy(coverImageUri = uriString, draftNotice = null) }
  }

  fun onVideoLanguageChanged(language: String) {
    _uiState.update { it.copy(videoLanguage = language.ifBlank { "English" }, draftNotice = null) }
  }

  fun onContentDisclosureChanged(enabled: Boolean) {
    _uiState.update { it.copy(contentDisclosure = enabled, draftNotice = null) }
  }

  fun onAutoCheckCopyrightChanged(enabled: Boolean) {
    _uiState.update { it.copy(autoCheckCopyright = enabled, draftNotice = null) }
  }

  fun onAllowVisualSearchChanged(enabled: Boolean) {
    _uiState.update { it.copy(allowVisualSearch = enabled, draftNotice = null) }
  }

  fun onAllowHighQualityUploadChanged(enabled: Boolean) {
    _uiState.update { it.copy(allowHighQualityUpload = enabled, draftNotice = null) }
  }

  fun onPostAsTemplateChanged(enabled: Boolean) {
    _uiState.update { it.copy(postAsTemplate = enabled, draftNotice = null) }
  }

  fun onAgeRestrictedChanged(enabled: Boolean) {
    _uiState.update { it.copy(ageRestricted = enabled, draftNotice = null) }
  }

  fun onAudienceSelected(audience: PublishAudience) {
    _uiState.update { it.copy(audience = audience, draftNotice = null) }
  }

  fun onAllowCommentsChanged(allowed: Boolean) {
    _uiState.update { it.copy(allowComments = allowed, draftNotice = null) }
  }

  fun onAllowDuetRemixChanged(allowed: Boolean) {
    _uiState.update { it.copy(allowDuetRemix = allowed, draftNotice = null) }
  }

  fun onAiGeneratedChanged(isAi: Boolean) {
    // AI disclosure is strictly user-controlled and never inferred automatically
    _uiState.update { it.copy(isAiGenerated = isAi, draftNotice = null) }
  }

  fun saveDraftLocally() {
    val current = _uiState.value
    val base = current.draft ?: return
    val hashtagCheck = VideoPublishValidator.parseAndValidateHashtags(current.hashtagsInput)
    val merged =
      base.copy(
        title = current.title.trim().take(VideoPublishValidator.MAX_TITLE_LENGTH),
        caption = current.caption.trim(),
        hashtags = hashtagCheck.hashtags,
        audience = current.audience,
        allowComments = current.allowComments,
        allowDuetRemix = current.allowDuetRemix,
        isAiGenerated = current.isAiGenerated,
        coverImageUri = current.coverImageUri,
        locationName = current.locationName.trim(),
        videoLanguage = current.videoLanguage,
        contentDisclosure = current.contentDisclosure,
        autoCheckCopyright = current.autoCheckCopyright,
        allowVisualSearch = current.allowVisualSearch,
        allowHighQualityUpload = current.allowHighQualityUpload,
        postAsTemplate = current.postAsTemplate,
        ageRestricted = current.ageRestricted,
      )
    _uiState.update { it.copy(isSavingDraft = true, draftNotice = null) }
    viewModelScope.launch {
      videoDraftRepository.saveDraft(merged).fold(
        onSuccess = { saved ->
          _uiState.update {
            it.copy(
              draft = saved,
              isSavingDraft = false,
              draftNotice = "Draft & publishing metadata saved locally.",
            )
          }
        },
        onFailure = { err ->
          _uiState.update {
            it.copy(
              isSavingDraft = false,
              pipelineState =
                VideoPublishPipelineState.Failed(
                  stage = PublishPipelineStage.VALIDATION,
                  message = err.message ?: "Failed to save draft.",
                ),
            )
          }
        },
      )
    }
  }

  fun publishVideo() {
    val current = _uiState.value
    if (current.isPipelineActive) return // Prevent duplicate publishing from rapid repeated taps

    val baseDraft = current.draft ?: return
    val titleRes = VideoPublishValidator.validateTitle(current.title)
    val captionRes = VideoPublishValidator.validateCaption(current.caption)
    val hashtagRes = VideoPublishValidator.parseAndValidateHashtags(current.hashtagsInput)
    val videoRes =
      VideoPublishValidator.validateVideoForPublish(
        sourceUri = baseDraft.sourceUri,
        durationMs = baseDraft.durationMs,
        editSpec = baseDraft.editSpec,
        isMediaMissing = baseDraft.isMediaMissing,
      )

    if (!titleRes.isValid || !captionRes.isValid || !hashtagRes.validationResult.isValid || !videoRes.isValid) {
      _uiState.update {
        it.copy(
          titleError = titleRes.errorMessageOrNull,
          captionError = captionRes.errorMessageOrNull,
          hashtagError = hashtagRes.validationResult.errorMessageOrNull,
          pipelineState =
            VideoPublishPipelineState.Failed(
              stage = PublishPipelineStage.VALIDATION,
              message =
                videoRes.errorMessageOrNull
                  ?: titleRes.errorMessageOrNull
                  ?: captionRes.errorMessageOrNull
                  ?: hashtagRes.validationResult.errorMessageOrNull
                  ?: "Review publishing fields.",
            ),
        )
      }
      return
    }

    val updatedDraft =
      baseDraft.copy(
        title = current.title.trim(),
        caption = current.caption.trim(),
        hashtags = hashtagRes.hashtags,
        audience = current.audience,
        allowComments = current.allowComments,
        allowDuetRemix = current.allowDuetRemix,
        isAiGenerated = current.isAiGenerated,
        coverImageUri = current.coverImageUri,
        locationName = current.locationName.trim(),
        videoLanguage = current.videoLanguage,
        contentDisclosure = current.contentDisclosure,
        autoCheckCopyright = current.autoCheckCopyright,
        allowVisualSearch = current.allowVisualSearch,
        allowHighQualityUpload = current.allowHighQualityUpload,
        postAsTemplate = current.postAsTemplate,
        ageRestricted = current.ageRestricted,
      )

    _uiState.update {
      it.copy(
        draft = updatedDraft,
        titleError = null,
        captionError = null,
        hashtagError = null,
        pipelineState = VideoPublishPipelineState.Validating,
      )
    }

    publishJob?.cancel()
    publishJob =
      viewModelScope.launch {
        val savedDraft = videoDraftRepository.saveDraft(updatedDraft).getOrElse { updatedDraft }
        _uiState.update { it.copy(draft = savedDraft) }

        val hasValidExport =
          savedDraft.exportedOutputPath.isNotBlank() &&
            (!savedDraft.exportedOutputPath.startsWith("/") ||
              File(savedDraft.exportedOutputPath).let { it.exists() && it.length() > 0L })
        if (hasValidExport) {
          startUploadPhase(savedDraft, savedDraft.exportedOutputPath)
        } else {
          _uiState.update { it.copy(pipelineState = VideoPublishPipelineState.Exporting(0f)) }
          videoProcessor.startExport(
            sourceUri = savedDraft.sourceUri,
            durationMs = savedDraft.durationMs,
            sourceWidth = savedDraft.width,
            sourceHeight = savedDraft.height,
            editSpec = savedDraft.editSpec,
          ) { exportState ->
            when (exportState) {
              is VideoExportState.Exporting -> {
                _uiState.update {
                  it.copy(pipelineState = VideoPublishPipelineState.Exporting(exportState.progressFraction))
                }
              }
              is VideoExportState.Completed -> {
                val withExport = savedDraft.copy(exportedOutputPath = exportState.outputPath)
                publishJob =
                  viewModelScope.launch {
                    videoDraftRepository.saveDraft(withExport)
                    _uiState.update { it.copy(draft = withExport) }
                    startUploadPhase(withExport, exportState.outputPath)
                  }
              }
              VideoExportState.Cancelled -> {
                _uiState.update {
                  it.copy(
                    pipelineState =
                      VideoPublishPipelineState.Failed(
                        stage = PublishPipelineStage.EXPORT,
                        message = "Video export was cancelled.",
                        retryable = true,
                      ),
                  )
                }
              }
              is VideoExportState.Failed -> {
                _uiState.update {
                  it.copy(
                    pipelineState =
                      VideoPublishPipelineState.Failed(
                        stage = PublishPipelineStage.EXPORT,
                        message = exportState.message,
                        retryable = true,
                      ),
                  )
                }
              }
              VideoExportState.Idle -> Unit
            }
          }
        }
      }
  }

  private suspend fun startUploadPhase(draft: VideoDraft, outputPath: String) {
    val uploadId = UUID.randomUUID().toString()
    activeUploadId = uploadId
    _uiState.update { it.copy(pipelineState = VideoPublishPipelineState.PreparingUpload) }

    val localUri =
      if (outputPath.startsWith("/")) "file://$outputPath" else outputPath.ifBlank { draft.sourceUri }
    val isLocal = { u: String -> u.startsWith("file:") || u.startsWith("content:") || u.startsWith("/") }
    val resolvedUri: String =
      if (isLocal(localUri)) {
        val up =
          if (draft.isPhotoDraft) {
            mediaStorageRepository.uploadProfileMedia("posts", MediaUploadKind.PROFILE_COVER, localUri)
          } else {
            mediaStorageRepository.uploadPostMedia(localUri, true) { f ->
              _uiState.update { it.copy(pipelineState = VideoPublishPipelineState.Uploading(f)) }
            }
          }
        val url = up.getOrNull()
        if (url == null) {
          activeUploadId = null
          _uiState.update {
            it.copy(
              pipelineState =
                VideoPublishPipelineState.Failed(
                  stage = PublishPipelineStage.UPLOAD,
                  message = "Upload fail: ${up.exceptionOrNull()?.message}",
                  retryable = true,
                ),
            )
          }
          return
        }
        url
      } else {
        localUri
      }
    val coverUrl: String =
      if (draft.coverImageUri.startsWith("file:") || draft.coverImageUri.startsWith("content:")) {
        mediaStorageRepository
          .uploadProfileMedia("posts", MediaUploadKind.PROFILE_COVER, draft.coverImageUri)
          .getOrDefault("")
      } else {
        draft.coverImageUri
      }
    val profile = creatorProfileProvider()
    var firestoreMetadataPublished = false
    if (socialRepository != null) {
      if (profile == null) {
        activeUploadId = null
        _uiState.update {
          it.copy(
            pipelineState =
              VideoPublishPipelineState.Failed(
                stage = PublishPipelineStage.UPLOAD,
                message = "Signed-in creator profile unavailable. Please sign in and retry.",
                retryable = true,
              ),
          )
        }
        return
      }
      val effectiveEnd =
        if (draft.editSpec.trimEndMs > draft.editSpec.trimStartMs) {
          draft.editSpec.trimEndMs
        } else {
          draft.durationMs
        }
      val trimmedDuration = (effectiveEnd - draft.editSpec.trimStartMs).coerceAtLeast(500L)
      val postResult =
        socialRepository.publishVideoPost(
          PublishVideoPostInput(
            postId = "post_${draft.draftId.take(28)}",
            ownerProfile = profile,
            title = draft.title,
            caption = draft.caption,
            hashtags = draft.hashtags,
            audience = draft.audience,
            videoUri = resolvedUri,
            coverImageUrl = coverUrl,
            soundTitle = draft.editSpec.musicTrackTitle.ifBlank { "Original Sound" },
            durationMs = trimmedDuration,
            allowComments = draft.allowComments,
            allowDuetRemix = draft.allowDuetRemix,
            aiGenerated = draft.isAiGenerated,
            mediaType = if (draft.isPhotoDraft) "photo" else "video",
            locationName = draft.locationName,
            videoLanguage = draft.videoLanguage,
            contentDisclosure = draft.contentDisclosure,
            autoCheckCopyright = draft.autoCheckCopyright,
            allowVisualSearch = draft.allowVisualSearch,
            allowHighQualityUpload = draft.allowHighQualityUpload,
            postAsTemplate = draft.postAsTemplate,
            ageRestricted = draft.ageRestricted,
          ),
        )
      if (postResult.isFailure) {
        activeUploadId = null
        _uiState.update {
          it.copy(
            pipelineState =
              VideoPublishPipelineState.Failed(
                stage = PublishPipelineStage.UPLOAD,
                message =
                  postResult.exceptionOrNull()?.message
                    ?: "Failed to publish video metadata to Firestore.",
                retryable = true,
              ),
          )
        }
        return
      }
      firestoreMetadataPublished = true
    }

    val request =
      VideoUploadRequest(
        uploadId = uploadId,
        ownerUid = draft.ownerUid,
        localFilePath = outputPath,
        mimeType = draft.mimeType,
        accessPolicy = MediaAccessPolicy.PRIVATE_SIGNED_URL,
        durationMs = draft.durationMs,
        caption = draft.caption,
        hashtags = draft.hashtags,
        audience = draft.audience,
        isAiGenerated = draft.isAiGenerated,
      )

    mediaStorageRepository.uploadEditedVideo(request)
      .catch { err ->
        emit(
          UploadProgressEvent.Failed(
            message = err.message ?: "Unexpected upload error.",
            retryable = true,
          ),
        )
      }
      .collect { event ->
        val nextPipelineState =
          when (event) {
            UploadProgressEvent.Preparing -> VideoPublishPipelineState.PreparingUpload
            is UploadProgressEvent.Progress ->
              VideoPublishPipelineState.Uploading(event.fraction)
            is UploadProgressEvent.PendingBackend -> {
              val detail =
                if (firestoreMetadataPublished) {
                  "Post metadata is now live in your ZORVEX Feed & Profile! ${event.reason}"
                } else {
                  event.reason
                }
              VideoPublishPipelineState.PendingBackend(draftId = draft.draftId, message = detail)
            }
            is UploadProgressEvent.Completed ->
              VideoPublishPipelineState.Published(remotePostId = event.remoteObjectKey)
            UploadProgressEvent.Cancelled ->
              VideoPublishPipelineState.Failed(
                stage = PublishPipelineStage.UPLOAD,
                message = "Upload cancelled.",
                retryable = true,
              )
            is UploadProgressEvent.Failed ->
              VideoPublishPipelineState.Failed(
                stage = PublishPipelineStage.UPLOAD,
                message = event.message,
                retryable = event.retryable,
              )
          }
        _uiState.update { it.copy(pipelineState = nextPipelineState) }
      }
  }

  fun cancelActivePipeline() {
    val id = activeUploadId
    activeUploadId = null
    publishJob?.cancel()
    publishJob = null
    videoProcessor.cancelExport()
    viewModelScope.launch {
      if (id != null) {
        mediaStorageRepository.cancelUpload(id)
      }
      _uiState.update { it.copy(pipelineState = VideoPublishPipelineState.Idle) }
    }
  }

  class Factory(
    private val videoDraftRepository: VideoDraftRepository,
    private val mediaStorageRepository: MediaStorageRepository,
    private val videoProcessor: VideoProcessor,
    private val socialRepository: SocialRepository? = null,
    private val creatorProfileProvider: () -> PublicUserProfile? = { null },
  ) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T =
      VideoPublishViewModel(
        videoDraftRepository = videoDraftRepository,
        mediaStorageRepository = mediaStorageRepository,
        videoProcessor = videoProcessor,
        socialRepository = socialRepository,
        creatorProfileProvider = creatorProfileProvider,
      ) as T
  }
}
