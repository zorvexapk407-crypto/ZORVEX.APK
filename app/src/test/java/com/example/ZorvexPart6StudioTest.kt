package com.example

import android.content.Context
import android.graphics.Bitmap
import android.os.Looper
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.validation.VideoPublishValidator
import com.example.data.local.drafts.RoomVideoDraftRepository
import com.example.data.local.drafts.ZorvexDraftDatabase
import com.example.data.remote.SupabaseMediaStoragePlaceholder
import com.example.domain.model.BuiltInMusicCatalog
import com.example.domain.model.BuiltInStickerCatalog
import com.example.domain.model.CameraFacing
import com.example.domain.model.CameraFlashMode
import com.example.domain.model.CameraResolutionOption
import com.example.domain.model.PublishAudience
import com.example.domain.model.SelectedVideoSource
import com.example.domain.model.StickerOverlayItem
import com.example.domain.model.TextOverlayItem
import com.example.domain.model.TextOverlayPalette
import com.example.domain.model.VideoCropPreset
import com.example.domain.model.VideoDraft
import com.example.domain.model.VideoEditSpec
import com.example.domain.model.VideoExportState
import com.example.domain.model.VideoPublishPipelineState
import com.example.domain.model.VideoTransitionType
import com.example.domain.model.VideoVisualEffect
import com.example.domain.repository.MediaAccessPolicy
import com.example.domain.repository.MediaStorageAvailability
import com.example.domain.repository.MediaStorageRepository
import com.example.domain.repository.MediaUploadKind
import com.example.domain.repository.UploadProgressEvent
import com.example.domain.repository.VideoDraftRepository
import com.example.domain.repository.VideoUploadRequest
import com.example.features.upload.camera.CameraPermissionStatus
import com.example.features.upload.camera.CameraRecordingStatus
import com.example.features.upload.camera.CameraStudioScreen
import com.example.features.upload.camera.CameraStudioUiState
import com.example.features.upload.camera.CameraStudioViewModel
import com.example.features.upload.editor.EditorToolTab
import com.example.features.upload.editor.VideoEditorScreen
import com.example.features.upload.editor.VideoEditorUiState
import com.example.features.upload.editor.VideoEditorViewModel
import com.example.features.upload.editor.VideoFilterCatalog
import com.example.features.upload.editor.VideoProcessor
import com.example.features.upload.gallery.GalleryImportScreen
import com.example.features.upload.gallery.GalleryImportStatus
import com.example.features.upload.gallery.GalleryImportViewModel
import com.example.features.upload.publish.VideoPublishScreen
import com.example.features.upload.publish.VideoPublishViewModel
import com.example.ui.theme.ZorvexTheme
import com.example.ui.theme.ZorvexThemeMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
class ZorvexPart6UnitTest {

  private val testDispatcher = StandardTestDispatcher()

  @Before
  fun setUp() {
    Dispatchers.setMain(testDispatcher)
  }

  @After
  fun tearDown() {
    Dispatchers.resetMain()
  }

  @Test
  fun cameraStudioViewModel_handlesPermissionsCapabilitiesFlipFlashAndUnavailableHardware() {
    val vm = CameraStudioViewModel()
    assertEquals(CameraPermissionStatus.UNKNOWN, vm.uiState.value.permissionStatus)

    vm.updatePermissionStatus(cameraGranted = true, audioGranted = false)
    assertEquals(CameraPermissionStatus.DENIED, vm.uiState.value.permissionStatus)

    vm.updatePermissionStatus(cameraGranted = true, audioGranted = true)
    assertEquals(CameraPermissionStatus.GRANTED, vm.uiState.value.permissionStatus)

    vm.onHardwareCapabilitiesResolved(
      hasBack = false,
      hasFront = false,
      flashSupported = false,
      supportedResolutions = emptyList(),
    )
    assertFalse(vm.uiState.value.isCameraAvailable)
    assertNotNull(vm.uiState.value.hardwareUnavailableReason)

    val resolutions =
      listOf(
        CameraResolutionOption("fhd", "1080p"),
        CameraResolutionOption("hd", "720p"),
      )
    vm.onHardwareCapabilitiesResolved(
      hasBack = true,
      hasFront = true,
      flashSupported = true,
      supportedResolutions = resolutions,
    )
    assertTrue(vm.uiState.value.isCameraAvailable)
    assertEquals("fhd", vm.uiState.value.selectedResolutionId)

    vm.selectResolution("hd")
    assertEquals("hd", vm.uiState.value.selectedResolutionId)

    vm.cycleFlashMode()
    assertEquals(CameraFlashMode.TORCH, vm.uiState.value.flashMode)

    vm.switchCamera()
    assertEquals(CameraFacing.FRONT, vm.uiState.value.facing)
    // Flash resets to OFF on camera flip
    assertEquals(CameraFlashMode.OFF, vm.uiState.value.flashMode)

    vm.onRecordingStarting()
    assertTrue(vm.uiState.value.recordingStatus is CameraRecordingStatus.Starting)
    vm.onRecordingProgress(2_400L)
    assertEquals(CameraRecordingStatus.Recording(2_400L), vm.uiState.value.recordingStatus)
    val clip = SelectedVideoSource("file:///tmp/cam.mp4", "cam.mp4", 2_400L, 1080, 1920, "video/mp4", true)
    vm.onRecordingCompleted(clip)
    assertEquals(CameraRecordingStatus.Recorded(clip), vm.uiState.value.recordingStatus)
    vm.discardRecordedClip()
    assertEquals(CameraRecordingStatus.Idle, vm.uiState.value.recordingStatus)
  }

  @Test
  fun galleryImportViewModel_handlesCancellationErrorsAndAutoOpensValidVideo() =
    runTest(testDispatcher) {
      val processor = FakeVideoProcessor()
      val vm = GalleryImportViewModel(processor)

      vm.onPickerCancelled()
      assertEquals(GalleryImportStatus.Cancelled, vm.status.value)

      processor.failMetadataWith = IllegalArgumentException("Unsupported codec")
      vm.onMediaUriSelected("content://media/bad")
      advanceUntilIdle()
      assertTrue(vm.status.value is GalleryImportStatus.Error)

      processor.failMetadataWith = null
      var autoOpened: SelectedVideoSource? = null
      vm.onMediaUriSelected("file:///tmp/good.mp4") { autoOpened = it }
      advanceUntilIdle()
      assertTrue(vm.status.value is GalleryImportStatus.Selected)
      assertNotNull(autoOpened)
      assertEquals("good.mp4", autoOpened?.displayName)
    }

  @Test
  fun videoFilterCatalog_contains44UniqueFiltersWithRealColorMatrices() {
    val presets = VideoFilterCatalog.presets
    assertEquals(44, presets.size)
    assertEquals(44, presets.map { it.id }.toSet().size)
    assertEquals(44, presets.map { it.name }.toSet().size)

    val originalValues = VideoFilterCatalog.findById("original").toComposeColorMatrix().values
    presets.drop(1).forEach { preset ->
      assertFalse(
        "Filter ${preset.id} should differ visually from Original",
        originalValues.contentEquals(preset.toComposeColorMatrix().values),
      )
    }
  }

  @Test
  fun builtInStickersAndMusicCatalogs_meetCatalogSpecifications() {
    assertEquals(10, BuiltInStickerCatalog.stickers.size)
    assertEquals(10, BuiltInStickerCatalog.stickers.map { it.id }.toSet().size)
    assertTrue(BuiltInMusicCatalog.tracks.size >= 4)
  }

  @Test
  fun videoEditorViewModel_updatesAllToolsOverlaysAndExportLifecycle() =
    runTest(testDispatcher) {
      val draftRepo = FakeVideoDraftRepository()
      val processor = FakeVideoProcessor()
      val vm = VideoEditorViewModel(draftRepo, processor)

      val source = SelectedVideoSource("file:///tmp/clip.mp4", "clip.mp4", 10_000L, 1080, 1920, "video/mp4")
      vm.openNewSource("uid_123", source)
      advanceUntilIdle()
      assertNotNull(vm.uiState.value.draft)

      // Trim clamping enforces >= 500ms duration
      vm.updateTrimRange(9_800L, 9_900L)
      val specAfterTrim = vm.uiState.value.draft!!.editSpec
      assertTrue(specAfterTrim.trimEndMs - specAfterTrim.trimStartMs >= 500L)

      vm.setCropPreset(VideoCropPreset.SQUARE_1_1)
      vm.rotate90Degrees()
      vm.rotate90Degrees()
      vm.setPlaybackSpeed(1.5f)
      vm.selectFilter("cyber_cyan")
      vm.setVisualEffect(VideoVisualEffect.CHROMATIC_EDGE)
      vm.setTransition(VideoTransitionType.CHROME_DISSOLVE)
      vm.selectMusicTrack("obsidian_drive", "Obsidian Drive")
      vm.setOriginalVolume(0.4f)
      vm.setAddedMusicVolume(0.8f)

      val editSpec = vm.uiState.value.draft!!.editSpec
      assertEquals(VideoCropPreset.SQUARE_1_1, editSpec.cropPreset)
      assertEquals(180, editSpec.rotationDegrees)
      assertEquals(1.5f, editSpec.playbackSpeed)
      assertEquals("cyber_cyan", editSpec.selectedFilterId)
      assertEquals(VideoVisualEffect.CHROMATIC_EDGE, editSpec.visualEffect)
      assertEquals(VideoTransitionType.CHROME_DISSOLVE, editSpec.transitionType)
      assertEquals("obsidian_drive", editSpec.musicTrackId)
      assertEquals(0.4f, editSpec.originalVolume)
      assertEquals(0.8f, editSpec.addedMusicVolume)

      vm.resetFilter()
      assertEquals("original", vm.uiState.value.draft!!.editSpec.selectedFilterId)

      // Text overlays add / edit / move / resize / delete
      vm.addTextOverlay("ZORVEX STUDIO", TextOverlayPalette.options[1].toArgb().toLong())
      val addedText = vm.uiState.value.draft!!.editSpec.textOverlays.single()
      vm.updateTextOverlay(addedText.id, text = "UPDATED", xFraction = 0.7f, yFraction = 0.2f, scale = 1.4f)
      val updatedText = vm.uiState.value.draft!!.editSpec.textOverlays.single()
      assertEquals("UPDATED", updatedText.text)
      assertEquals(0.7f, updatedText.xFraction)
      assertEquals(1.4f, updatedText.scale)
      vm.deleteTextOverlay(addedText.id)
      assertTrue(vm.uiState.value.draft!!.editSpec.textOverlays.isEmpty())

      // Built-in sticker overlays add / move / resize / delete
      vm.addStickerOverlay("zx_prism")
      val addedSticker = vm.uiState.value.draft!!.editSpec.stickerOverlays.single()
      vm.updateStickerOverlay(addedSticker.id, xFraction = 0.25f, yFraction = 0.8f, scale = 1.6f)
      val updatedSticker = vm.uiState.value.draft!!.editSpec.stickerOverlays.single()
      assertEquals(0.25f, updatedSticker.xFraction)
      assertEquals(0.8f, updatedSticker.yFraction)
      assertEquals(1.6f, updatedSticker.scale)
      vm.deleteStickerOverlay(addedSticker.id)
      assertTrue(vm.uiState.value.draft!!.editSpec.stickerOverlays.isEmpty())

      // Export success + preview toggle + invalidation on new edit
      vm.startExport()
      assertTrue(vm.uiState.value.exportState is VideoExportState.Completed)
      vm.togglePreviewExported()
      assertTrue(vm.uiState.value.isPreviewingExported)

      // Changing an edit invalidates stale exported path cleanly
      vm.rotate90Degrees()
      assertFalse(vm.uiState.value.isPreviewingExported)
      assertEquals("", vm.uiState.value.draft!!.exportedOutputPath)
      assertEquals(VideoExportState.Idle, vm.uiState.value.exportState)

      // Export cancel & retry
      processor.completeImmediatelyOnExport = false
      vm.startExport()
      assertTrue(vm.uiState.value.exportState is VideoExportState.Exporting)
      vm.cancelExport()
      assertEquals(VideoExportState.Cancelled, vm.uiState.value.exportState)
    }

  @Test
  fun videoPublishValidator_validatesCaptionLimitHashtagsAndEditBounds() {
    assertEquals(500, VideoPublishValidator.remainingCaptionCharacters(""))
    assertEquals(490, VideoPublishValidator.remainingCaptionCharacters("1234567890"))
    val overLimit = "x".repeat(501)
    assertFalse(VideoPublishValidator.validateCaption(overLimit).isValid)

    val parsed = VideoPublishValidator.parseAndValidateHashtags("#Zorvex zorvex, #Cyber #2026 #Studio #Edit")
    assertTrue(parsed.validationResult.isValid)
    assertEquals(listOf("zorvex", "cyber", "2026", "studio", "edit"), parsed.hashtags)

    val sixTags = VideoPublishValidator.parseAndValidateHashtags("#a #b #c #d #e #f")
    assertTrue(sixTags.validationResult.isValid)

    val tooMany = VideoPublishValidator.parseAndValidateHashtags("#a #b #c #d #e #f #g")
    assertFalse(tooMany.validationResult.isValid)

    val invalidChars = VideoPublishValidator.parseAndValidateHashtags("#good #bad-tag")
    assertFalse(invalidChars.validationResult.isValid)

    assertFalse(
      VideoPublishValidator.validateVideoForPublish(
        sourceUri = "file:///tmp/a.mp4",
        durationMs = 4_000L,
        editSpec = VideoEditSpec(trimStartMs = 1_000L, trimEndMs = 1_200L),
        isMediaMissing = false,
      ).isValid,
    )
    assertFalse(
      VideoPublishValidator.validateVideoForPublish(
        sourceUri = "file:///tmp/a.mp4",
        durationMs = 4_000L,
        editSpec = VideoEditSpec(trimStartMs = 0L, trimEndMs = 4_000L),
        isMediaMissing = true,
      ).isValid,
    )
  }

  @Test
  fun videoPublishViewModel_preventsDuplicateSubmitPreservesAiToggleAndReportsPendingBackend() =
    runTest(testDispatcher) {
      val draftRepo = FakeVideoDraftRepository()
      val storage = SupabaseMediaStoragePlaceholder()
      val processor = FakeVideoProcessor()
      val vm = VideoPublishViewModel(draftRepo, storage, processor)

      val draft =
        VideoDraft(
          draftId = "draft_1",
          ownerUid = "uid_123",
          sourceUri = "file:///tmp/clip.mp4",
          sourceDisplayName = "clip.mp4",
          durationMs = 6_000L,
          width = 1080,
          height = 1920,
          mimeType = "video/mp4",
        )
      vm.loadDraft(draft)

      // AI disclosure defaults to false and stays false unless user switches it
      assertFalse(vm.uiState.value.isAiGenerated)

      vm.onTitleChanged("Neon Skyline")
      vm.onCaptionChanged("Night edit on ZORVEX")
      vm.onHashtagsInputChanged("#zorvex #neon")
      vm.onAudienceSelected(PublishAudience.FOLLOWERS)
      vm.onAllowCommentsChanged(false)
      vm.onAllowDuetRemixChanged(false)
      vm.onAiGeneratedChanged(true)

      vm.publishVideo()
      advanceUntilIdle()

      val finalState = vm.uiState.value.pipelineState
      assertTrue("Expected PendingBackend while Supabase is unconfigured, got $finalState", finalState is VideoPublishPipelineState.PendingBackend)
      assertEquals(PublishAudience.FOLLOWERS, vm.uiState.value.draft?.audience)
      assertTrue(vm.uiState.value.draft?.isAiGenerated == true)
    }

  @Test
  fun videoPublishViewModel_enforcesPrivateSignedUrlAndDuplicateTapGuard() =
    runTest(testDispatcher) {
      val draftRepo = FakeVideoDraftRepository()
      val trackingStorage = RecordingMediaStorageRepository()
      val processor = FakeVideoProcessor()
      val vm = VideoPublishViewModel(draftRepo, trackingStorage, processor)

      vm.loadDraft(
        VideoDraft(
          draftId = "draft_2",
          ownerUid = "uid_123",
          sourceUri = "file:///tmp/clip2.mp4",
          sourceDisplayName = "clip2.mp4",
          durationMs = 5_000L,
          width = 1080,
          height = 1920,
          mimeType = "video/mp4",
        ),
      )

      // Rapid double-tap should only trigger one upload pipeline
      vm.publishVideo()
      vm.publishVideo()
      advanceUntilIdle()

      assertEquals(1, trackingStorage.capturedRequests.size)
      assertEquals(MediaAccessPolicy.PRIVATE_SIGNED_URL, trackingStorage.capturedRequests.single().accessPolicy)
      assertTrue(vm.uiState.value.pipelineState is VideoPublishPipelineState.Published)
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ZorvexPart6RoomAndUiTest {

  @get:Rule val composeTestRule = createComposeRule()

  @Test
  fun roomDraftRepository_persistsReopensDetectsMissingFilesAndDeletesSafely() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val db = Room.inMemoryDatabaseBuilder(context, ZorvexDraftDatabase::class.java).allowMainThreadQueries().build()
    try {
      val repo = RoomVideoDraftRepository(context, db.videoDraftDao())
      val tempSource = File(context.cacheDir, "part6_room_source.mp4").apply {
        writeBytes(byteArrayOf(1, 2, 3, 4))
      }

      val draft =
        VideoDraft(
          draftId = "room_draft_1",
          ownerUid = "uid_alpha",
          sourceUri = tempSource.toURI().toString(),
          sourceDisplayName = "part6_room_source.mp4",
          durationMs = 8_000L,
          width = 1080,
          height = 1920,
          mimeType = "video/mp4",
          title = "Skyline Cut",
          caption = "Studio test caption",
          hashtags = listOf("zorvex", "studio"),
          audience = PublishAudience.PRIVATE,
          allowComments = false,
          allowDuetRemix = true,
          isAiGenerated = true,
          editSpec =
            VideoEditSpec(
              trimStartMs = 500L,
              trimEndMs = 7_500L,
              cropPreset = VideoCropPreset.PORTRAIT_4_5,
              rotationDegrees = 90,
              playbackSpeed = 1.25f,
              selectedFilterId = "neon_violet",
              visualEffect = VideoVisualEffect.VIGNETTE_DEPTH,
              transitionType = VideoTransitionType.FADE_IN_OUT,
              musicTrackId = "liquid_chrome",
              musicTrackTitle = "Liquid Chrome",
              originalVolume = 0.7f,
              addedMusicVolume = 0.5f,
              textOverlays = listOf(TextOverlayItem("t1", "BEYOND", 0xFF00F0FFL, 0.4f, 0.6f, 1.3f)),
              stickerOverlays = listOf(StickerOverlayItem("s1", "zx_prism", 0.6f, 0.3f, 1.1f)),
            ),
        )

      val saveRes = runBlocking { repo.saveDraft(draft) }
      assertTrue(saveRes.isSuccess)

      val loaded = runBlocking { repo.getDraftById("room_draft_1") }
      assertNotNull(loaded)
      assertFalse(loaded!!.isMediaMissing)
      assertEquals("neon_violet", loaded.editSpec.selectedFilterId)
      assertEquals(90, loaded.editSpec.rotationDegrees)
      assertEquals("BEYOND", loaded.editSpec.textOverlays.single().text)
      assertEquals("zx_prism", loaded.editSpec.stickerOverlays.single().stickerId)
      assertEquals(PublishAudience.PRIVATE, loaded.audience)
      assertTrue(loaded.isAiGenerated)

      // Deleting original file marks isMediaMissing = true cleanly without crash
      tempSource.delete()
      val reloadedMissing = runBlocking { repo.getDraftById("room_draft_1") }
      assertTrue(reloadedMissing!!.isMediaMissing)

      // Owner filtering isolates drafts per user
      val otherOwnerList = runBlocking { repo.observeDraftsForOwner("uid_beta").first() }
      assertTrue(otherOwnerList.isEmpty())

      runBlocking { repo.deleteDraft("room_draft_1") }
      assertNull(runBlocking { repo.getDraftById("room_draft_1") })
    } finally {
      db.close()
    }
  }

  @Test
  fun cameraStudioScreen_showsPermissionGateAndFallback() {
    composeTestRule.setContent {
      ZorvexTheme(themeMode = ZorvexThemeMode.DARK) {
        CameraStudioScreen(
          uiState = CameraStudioUiState(permissionStatus = CameraPermissionStatus.DENIED),
          onPermissionResult = { _, _ -> },
          onCapabilitiesResolved = { _, _, _, _ -> },
          onCameraProviderUnavailable = {},
          onSwitchCamera = {},
          onCycleFlash = {},
          onSelectResolution = {},
          onRecordingStarting = {},
          onRecordingProgress = {},
          onRecordingCompleted = {},
          onRecordingError = {},
          onDiscardClip = {},
          onOpenClipInEditor = {},
          onOpenGalleryFallback = {},
          onNavigateBack = {},
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("camera_permission_card").assertIsDisplayed()
    composeTestRule.onNodeWithTag("camera_fallback_gallery_button").assertIsDisplayed()
  }

  @Test
  fun cameraStudioScreen_handlesUnavailableHardwareWithoutCrashing() {
    composeTestRule.setContent {
      ZorvexTheme(themeMode = ZorvexThemeMode.DARK) {
        CameraStudioScreen(
          uiState =
            CameraStudioUiState(
              permissionStatus = CameraPermissionStatus.GRANTED,
              isCameraAvailable = false,
              hardwareUnavailableReason = "No front or rear camera was detected on this device.",
            ),
          onPermissionResult = { _, _ -> },
          onCapabilitiesResolved = { _, _, _, _ -> },
          onCameraProviderUnavailable = {},
          onSwitchCamera = {},
          onCycleFlash = {},
          onSelectResolution = {},
          onRecordingStarting = {},
          onRecordingProgress = {},
          onRecordingCompleted = {},
          onRecordingError = {},
          onDiscardClip = {},
          onOpenClipInEditor = {},
          onOpenGalleryFallback = {},
          onNavigateBack = {},
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("camera_unavailable_card").assertIsDisplayed()
  }

  @Test
  fun galleryImportScreen_rendersErrorStateGracefully() {
    composeTestRule.setContent {
      ZorvexTheme(themeMode = ZorvexThemeMode.DARK) {
        GalleryImportScreen(
          status = GalleryImportStatus.Error("Unsupported video stream"),
          onUriPicked = {},
          onPickerCancelled = {},
          onResetError = {},
          onContinueToEditor = {},
          onNavigateBack = {},
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("gallery_error_state").assertIsDisplayed()
    composeTestRule.onNodeWithText("Unsupported video stream").assertIsDisplayed()
  }

  @Test
  fun videoEditorScreen_switchesTabsSynchronizesTextOverlayAndSavesDraft() {
    val fakeRepo = FakeVideoDraftRepository()
    val fakeProcessor = FakeVideoProcessor()
    val vm = VideoEditorViewModel(fakeRepo, fakeProcessor)
    vm.openNewSource(
      "uid_123",
      SelectedVideoSource("file:///tmp/missing_in_test.mp4", "studio_clip.mp4", 9_000L, 1080, 1920, "video/mp4"),
    )
    Shadows.shadowOf(Looper.getMainLooper()).idle()

    composeTestRule.setContent {
      val state = vm.uiState.collectAsStateWithLifecycle().value
      ZorvexTheme(themeMode = ZorvexThemeMode.DARK) {
        VideoEditorScreen(
          uiState = state,
          onSelectToolTab = vm::selectToolTab,
          onTrimChanged = vm::updateTrimRange,
          onCropSelected = vm::setCropPreset,
          onRotate90 = vm::rotate90Degrees,
          onSpeedSelected = vm::setPlaybackSpeed,
          onSelectFilter = vm::selectFilter,
          onResetFilter = vm::resetFilter,
          onSelectVisualEffect = vm::setVisualEffect,
          onSelectTransition = vm::setTransition,
          onSelectMusic = vm::selectMusicTrack,
          onOriginalVolumeChanged = vm::setOriginalVolume,
          onAddedMusicVolumeChanged = vm::setAddedMusicVolume,
          onAddText = vm::addTextOverlay,
          onSelectText = vm::selectTextOverlay,
          onUpdateText = vm::updateTextOverlay,
          onDeleteText = vm::deleteTextOverlay,
          onAddSticker = vm::addStickerOverlay,
          onSelectSticker = vm::selectStickerOverlay,
          onUpdateSticker = vm::updateStickerOverlay,
          onDeleteSticker = vm::deleteStickerOverlay,
          onSaveDraft = vm::saveDraftLocally,
          onStartExport = vm::startExport,
          onCancelExport = vm::cancelExport,
          onTogglePreviewExported = vm::togglePreviewExported,
          onNextToPublish = {},
          onNavigateBack = {},
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("video_editor_screen").assertIsDisplayed()
    composeTestRule.onNodeWithTag("editor_preview_stage").assertIsDisplayed()

    // Verify switching tabs
    composeTestRule.onNodeWithTag("editor_tab_filters").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("editor_panel_filters").performScrollTo().assertIsDisplayed()

    // Switch to Overlays and add synchronized Text Overlay
    composeTestRule.onNodeWithTag("editor_tab_overlays").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("editor_text_overlay_input").performScrollTo().performTextInput("CYBER 2026")
    composeTestRule.onNodeWithTag("editor_add_text_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()

    val overlayId = vm.uiState.value.draft!!.editSpec.textOverlays.single().id
    composeTestRule.onNodeWithTag("editor_preview_stage").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("stage_text_$overlayId").assertIsDisplayed()

    // Save Draft locally from toolbar
    composeTestRule.onNodeWithTag("editor_save_draft_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("editor_draft_saved_banner").performScrollTo().assertIsDisplayed()
  }

  @Test
  fun videoPublishScreen_tracksCaptionLimitShowsAiBadgeOnlyOnToggleAndReportsPendingBackend() {
    val fakeRepo = FakeVideoDraftRepository()
    val storage = SupabaseMediaStoragePlaceholder()
    val processor = FakeVideoProcessor()
    val vm = VideoPublishViewModel(fakeRepo, storage, processor)

    val tempSource = SelectedVideoSource("file:///tmp/publish_clip.mp4", "publish_clip.mp4", 6_000L, 1080, 1920, "video/mp4")
    val draft =
      VideoDraft(
        draftId = "pub_draft_1",
        ownerUid = "uid_123",
        sourceUri = tempSource.uriString,
        sourceDisplayName = tempSource.displayName,
        durationMs = tempSource.durationMs,
        width = 1080,
        height = 1920,
        mimeType = "video/mp4",
      )
    vm.loadDraft(draft)

    composeTestRule.setContent {
      val publishState = vm.uiState.collectAsStateWithLifecycle().value
      ZorvexTheme(themeMode = ZorvexThemeMode.DARK) {
        VideoPublishScreen(
          uiState = publishState,
          onTitleChanged = vm::onTitleChanged,
          onCaptionChanged = vm::onCaptionChanged,
          onHashtagsInputChanged = vm::onHashtagsInputChanged,
          onAudienceSelected = vm::onAudienceSelected,
          onAllowCommentsChanged = vm::onAllowCommentsChanged,
          onAllowDuetRemixChanged = vm::onAllowDuetRemixChanged,
          onAiGeneratedChanged = vm::onAiGeneratedChanged,
          onSaveDraft = vm::saveDraftLocally,
          onPublishClick = vm::publishVideo,
          onCancelPipeline = vm::cancelActivePipeline,
          onNavigateBack = {},
        )
      }
    }
    composeTestRule.waitForIdle()

    // AI badge is NOT displayed initially
    composeTestRule.onNodeWithTag("publish_ai_preview_badge").assertDoesNotExist()

    // Entering caption decrements remaining counter cleanly
    composeTestRule.onNodeWithTag("publish_lazy_list").performScrollToNode(hasTestTag("publish_caption_field"))
    composeTestRule.onNodeWithTag("publish_caption_field").performTextInput("Hello ZORVEX")
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("488 of 500 characters remaining").assertIsDisplayed()

    // Toggle manual AI disclosure -> preview badge appears
    composeTestRule.onNodeWithTag("publish_lazy_list").performScrollToNode(hasTestTag("publish_ai_disclosure_switch"))
    composeTestRule.onNodeWithTag("publish_ai_disclosure_switch").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("publish_lazy_list").performScrollToNode(hasTestTag("publish_ai_preview_badge"))
    composeTestRule.onNodeWithTag("publish_ai_preview_badge").assertIsDisplayed()

    // Submit Publish -> transitions honestly to PendingBackend card without needing to scroll for Publish
    composeTestRule.onNodeWithTag("publish_submit_button").assertIsDisplayed().performClick()
    composeTestRule.waitUntil(timeoutMillis = 5_000L) {
      vm.uiState.value.pipelineState is VideoPublishPipelineState.PendingBackend
    }
    composeTestRule.onNodeWithTag("publish_lazy_list").performScrollToNode(hasTestTag("publish_pending_backend_card"))
    composeTestRule.onNodeWithTag("publish_pending_backend_card").assertIsDisplayed()
  }
}

private class FakeVideoDraftRepository : VideoDraftRepository {
  private val draftsFlow = MutableStateFlow<List<VideoDraft>>(emptyList())

  override fun observeDraftsForOwner(ownerUid: String): Flow<List<VideoDraft>> =
    draftsFlow.map { list -> list.filter { it.ownerUid == ownerUid } }

  override suspend fun getDraftById(draftId: String): VideoDraft? =
    draftsFlow.value.firstOrNull { it.draftId == draftId }

  override suspend fun saveDraft(draft: VideoDraft): Result<VideoDraft> {
    val current = draftsFlow.value.filterNot { it.draftId == draft.draftId }
    draftsFlow.value = listOf(draft) + current
    return Result.success(draft)
  }

  override suspend fun deleteDraft(draftId: String): Result<Unit> {
    draftsFlow.value = draftsFlow.value.filterNot { it.draftId == draftId }
    return Result.success(Unit)
  }

  override fun isMediaUriReadable(uriString: String): Boolean = uriString.isNotBlank()
}

private class FakeVideoProcessor : VideoProcessor {
  var failMetadataWith: Throwable? = null
  var completeImmediatelyOnExport: Boolean = true

  override suspend fun inspectVideoMetadata(uriString: String, fromCamera: Boolean): Result<SelectedVideoSource> {
    failMetadataWith?.let { return Result.failure(it) }
    val name = uriString.substringAfterLast('/').ifBlank { "clip.mp4" }
    return Result.success(
      SelectedVideoSource(
        uriString = uriString,
        displayName = name,
        durationMs = 8_000L,
        width = 1080,
        height = 1920,
        mimeType = "video/mp4",
        fromCamera = fromCamera,
      ),
    )
  }

  override suspend fun extractTimelineThumbnails(uriString: String, durationMs: Long, frameCount: Int): List<Bitmap> =
    emptyList()

  override fun startExport(
    sourceUri: String,
    durationMs: Long,
    sourceWidth: Int,
    sourceHeight: Int,
    editSpec: VideoEditSpec,
    onStateChanged: (VideoExportState) -> Unit,
  ) {
    if (completeImmediatelyOnExport) {
      onStateChanged(VideoExportState.Completed("/tmp/zorvex_exported.mp4", 204_800L))
    } else {
      onStateChanged(VideoExportState.Exporting(0.45f))
    }
  }

  override fun cancelExport() = Unit
}

private class RecordingMediaStorageRepository : MediaStorageRepository {
  val capturedRequests = mutableListOf<VideoUploadRequest>()

  override fun availability(): MediaStorageAvailability = MediaStorageAvailability.Ready

  override suspend fun uploadProfileMedia(userId: String, kind: MediaUploadKind, localUri: String): Result<String> =
    Result.success("https://example.com/mock")

  override fun uploadEditedVideo(request: VideoUploadRequest): Flow<UploadProgressEvent> = flow {
    capturedRequests.add(request)
    emit(UploadProgressEvent.Preparing)
    emit(UploadProgressEvent.Progress(0.5f, 50L, 100L))
    emit(UploadProgressEvent.Completed("private/videos/${request.uploadId}.mp4", request.accessPolicy))
  }

  override suspend fun cancelUpload(uploadId: String) = Unit
}
