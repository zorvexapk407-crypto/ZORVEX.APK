package com.example

import android.content.Context
import android.graphics.Bitmap
import androidx.test.core.app.ApplicationProvider
import com.example.data.social.InMemorySocialRepository
import com.example.domain.model.CameraResolutionOption
import com.example.domain.model.ConversationThreadRecord
import com.example.domain.model.FollowEdgeRecord
import com.example.domain.model.PublicUserProfile
import com.example.domain.model.PublishAudience
import com.example.domain.model.PublishPipelineStage
import com.example.domain.model.SelectedVideoSource
import com.example.domain.model.VideoDraft
import com.example.domain.model.VideoEditSpec
import com.example.domain.model.VideoExportState
import com.example.domain.model.VideoPostRecord
import com.example.domain.model.VideoPublishPipelineState
import com.example.domain.model.VideoReactionKind
import com.example.domain.repository.MediaAccessPolicy
import com.example.domain.repository.MediaStorageAvailability
import com.example.domain.repository.MediaStorageRepository
import com.example.domain.repository.MediaUploadKind
import com.example.domain.repository.SocialRepository
import com.example.domain.repository.UploadProgressEvent
import com.example.domain.repository.VideoDraftRepository
import com.example.domain.repository.VideoUploadRequest
import com.example.features.home.HomeFeedViewModel
import com.example.features.inbox.InboxViewModel
import com.example.features.upload.camera.CameraStudioViewModel
import com.example.features.upload.editor.EditorToolTab
import com.example.features.upload.editor.Media3VideoProcessor
import com.example.features.upload.editor.VideoEditorViewModel
import com.example.features.upload.editor.VideoProcessor
import com.example.features.upload.gallery.GalleryImportStatus
import com.example.features.upload.gallery.GalleryImportViewModel
import com.example.features.upload.publish.VideoPublishViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import android.os.Looper
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.demo.DemoSocialCatalog
import com.example.domain.repository.PublishVideoPostInput
import com.example.features.home.FeedStreamTab
import com.example.features.home.HomeRouteScreen
import com.example.ui.theme.ZorvexTheme
import com.example.ui.theme.ZorvexThemeMode
import org.junit.Rule
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

@OptIn(ExperimentalCoroutinesApi::class)
class ZorvexBugFixRegressionUnitTest {

  private val testDispatcher = StandardTestDispatcher()

  private val viewer =
    PublicUserProfile(
      documentId = "u_viewer",
      uid = "u_viewer",
      displayName = "Viewer",
      username = "viewer_pro",
    )

  private val peer =
    PublicUserProfile(
      documentId = "u_peer",
      uid = "u_peer",
      displayName = "Peer Creator",
      username = "peer_creator",
    )

  @Before
  fun setUp() {
    Dispatchers.setMain(testDispatcher)
  }

  @After
  fun tearDown() {
    Dispatchers.resetMain()
  }

  @Test
  fun videoEditorViewModel_openDraftSelectsFiltersTabForPhotoDraftAndClearsStaleExport() =
    runTest(testDispatcher) {
      val draftRepo =
        object : VideoDraftRepository {
          override fun observeDraftsForOwner(ownerUid: String): Flow<List<VideoDraft>> = flowOf(emptyList())
          override suspend fun getDraftById(draftId: String): VideoDraft? = null
          override suspend fun saveDraft(draft: VideoDraft): Result<VideoDraft> = Result.success(draft)
          override suspend fun deleteDraft(draftId: String): Result<Unit> = Result.success(Unit)
          override fun isMediaUriReadable(uriString: String): Boolean = true
        }
      val processor = FakeRegressionProcessor()
      val vm = VideoEditorViewModel(draftRepo, processor)

      val photoDraft =
        VideoDraft(
          draftId = "photo_draft_1",
          ownerUid = viewer.uid,
          sourceUri = "file:///tmp/photo.jpg",
          sourceDisplayName = "photo.jpg",
          exportedOutputPath = "/tmp/old_photo.jpg",
          durationMs = 5_000L,
          width = 1080,
          height = 1350,
          mimeType = "image/jpeg",
        )
      vm.openDraft(photoDraft)
      advanceUntilIdle()

      assertEquals(EditorToolTab.FILTERS, vm.uiState.value.activeToolTab)
      vm.selectFilter("cyber_cyan")
      assertEquals("", vm.uiState.value.draft?.exportedOutputPath)
    }

  @Test
  fun galleryImportViewModel_invokesOnErrorCallbackWhenMetadataFails() =
    runTest(testDispatcher) {
      val processor = FakeRegressionProcessor().apply { failMetadata = IllegalStateException("Corrupt video stream") }
      val vm = GalleryImportViewModel(processor)
      var callbackError: String? = null

      vm.onMediaUriSelected(
        uriString = "content://media/corrupt",
        onError = { err -> callbackError = err },
      )
      advanceUntilIdle()

      assertTrue(vm.status.value is GalleryImportStatus.Error)
      assertEquals("Corrupt video stream", callbackError)
    }

  @Test
  fun inboxViewModel_keepsOpenedThreadReadAcrossSnapshotsAndRevertsFailedGroupRename() =
    runTest(testDispatcher) {
      val threadsFlow =
        MutableStateFlow(
          listOf(
            ConversationThreadRecord(
              convId = "conv_live_1",
              participantUids = listOf(viewer.uid, peer.uid),
              participantNames = listOf(viewer.displayName, peer.displayName),
              participantUsernames = listOf(viewer.username, peer.username),
              isGroup = true,
              groupName = "Alpha Squad",
              adminUid = viewer.uid,
              lastMessage = "First ping",
              lastSenderUid = peer.uid,
            ),
          ),
        )
      val baseRepo = InMemorySocialRepository(initialCreators = listOf(viewer, peer))
      val repo =
        object : SocialRepository by baseRepo {
          override fun observeConversations(viewerUid: String): Flow<List<ConversationThreadRecord>> = threadsFlow
          override suspend fun renameGroupConversation(convId: String, newGroupName: String): Result<Unit> =
            Result.failure(IllegalStateException("Network unavailable for rename."))
        }

      val vm = InboxViewModel(socialRepository = repo, viewerProfileProvider = { viewer })
      advanceUntilIdle()

      val initial = vm.uiState.value.conversations.first { it.id == "conv_live_1" }
      assertEquals(1, initial.unreadCount)

      vm.openConversationPreview(initial)
      vm.dismissConversationPreview()
      advanceUntilIdle()
      assertEquals(0, vm.uiState.value.conversations.first { it.id == "conv_live_1" }.unreadCount)

      // Re-emitting the same snapshot message must NOT restore unread badge
      threadsFlow.value = threadsFlow.value.map { it.copy() }
      advanceUntilIdle()
      assertEquals(0, vm.uiState.value.conversations.first { it.id == "conv_live_1" }.unreadCount)

      // Failed rename reverts group name and sets notice
      vm.openConversationPreview(vm.uiState.value.conversations.first { it.id == "conv_live_1" })
      vm.renameActiveGroup("Beta Squad")
      advanceUntilIdle()
      assertEquals("Alpha Squad", vm.uiState.value.selectedConversation?.groupName)
      assertTrue(vm.uiState.value.transientNotice?.contains("Network unavailable") == true)

      // New peer message in closed thread marks unread again
      vm.dismissConversationPreview()
      threadsFlow.value = threadsFlow.value.map { it.copy(lastMessage = "New incoming drop") }
      advanceUntilIdle()
      assertEquals(1, vm.uiState.value.conversations.first { it.id == "conv_live_1" }.unreadCount)
    }

  @Test
  fun homeFeedViewModel_rollsBackOptimisticUpdatesWhenRepositoryFails() =
    runTest(testDispatcher) {
      val baseRepo = InMemorySocialRepository(initialCreators = listOf(viewer, peer))
      val post =
        VideoPostRecord(
          postId = "post_rb_1",
          ownerUid = peer.uid,
          creatorDisplayName = peer.displayName,
          creatorUsername = peer.username,
          caption = "Rollback test",
          audience = PublishAudience.PUBLIC.wireValue,
          videoUri = "file:///tmp/rb.mp4",
          likeCount = 5L,
          saveCount = 2L,
        )
      val failingRepo =
        object : SocialRepository by baseRepo {
          override fun observePublicPosts(): Flow<List<VideoPostRecord>> = flowOf(listOf(post))
          override fun observeUserPosts(targetUid: String, viewerUid: String): Flow<List<VideoPostRecord>> = flowOf(emptyList())
          override fun observeLikedPostIds(viewerUid: String): Flow<Set<String>> = flowOf(emptySet())
          override fun observeLikedReactions(viewerUid: String): Flow<Map<String, VideoReactionKind>> = flowOf(emptyMap())
          override fun observeSavedPostIds(viewerUid: String): Flow<Set<String>> = flowOf(emptySet())
          override fun observeFollowingEdges(targetUid: String, viewerUid: String): Flow<List<FollowEdgeRecord>> = flowOf(emptyList())
          override suspend fun toggleLikePost(
            actor: PublicUserProfile,
            postId: String,
            postOwnerUid: String,
            isCurrentlyLiked: Boolean,
            isFirestorePost: Boolean,
          ): Result<Boolean> = Result.failure(IllegalStateException("Like sync error"))

          override suspend fun reactToPost(
            actor: PublicUserProfile,
            postId: String,
            postOwnerUid: String,
            reaction: VideoReactionKind,
            previousReaction: VideoReactionKind?,
            isFirestorePost: Boolean,
          ): Result<VideoReactionKind?> = Result.failure(IllegalStateException("Reaction sync error"))

          override suspend fun toggleSavePost(
            actorUid: String,
            postId: String,
            isCurrentlySaved: Boolean,
            isFirestorePost: Boolean,
          ): Result<Boolean> = Result.failure(IllegalStateException("Bookmark sync error"))

          override suspend fun toggleFollow(
            follower: PublicUserProfile,
            target: PublicUserProfile,
            currentlyFollowing: Boolean,
          ): Result<Boolean> = Result.failure(IllegalStateException("Follow sync error"))
        }

      val vm =
        HomeFeedViewModel(
          initialPosts = emptyList(),
          socialRepository = failingRepo,
          viewerProfileProvider = { viewer },
        )
      advanceUntilIdle()

      vm.toggleLike("post_rb_1")
      advanceUntilIdle()
      val afterLikeFail = vm.uiState.value.posts.first { it.id == "post_rb_1" }
      assertFalse(afterLikeFail.isLiked)
      assertEquals(5, afterLikeFail.likeCount)
      assertEquals("Like sync error", vm.uiState.value.transientNotice)

      vm.selectReaction("post_rb_1", VideoReactionKind.FIRE)
      advanceUntilIdle()
      val afterReactFail = vm.uiState.value.posts.first { it.id == "post_rb_1" }
      assertEquals(null, afterReactFail.activeReaction)
      assertEquals(5, afterReactFail.likeCount)

      vm.toggleSave("post_rb_1")
      advanceUntilIdle()
      val afterSaveFail = vm.uiState.value.posts.first { it.id == "post_rb_1" }
      assertFalse(afterSaveFail.isSaved)
      assertEquals(2, afterSaveFail.saveCount)

      vm.toggleFollowCreator(peer.username)
      advanceUntilIdle()
      val afterFollowFail = vm.uiState.value.posts.first { it.id == "post_rb_1" }
      assertFalse(afterFollowFail.isFollowingCreator)
    }

  @Test
  fun videoPublishViewModel_reExportsWhenCachedLocalExportFileIsMissing() =
    runTest(testDispatcher) {
      val draftRepo =
        object : VideoDraftRepository {
          override fun observeDraftsForOwner(ownerUid: String): Flow<List<VideoDraft>> = flowOf(emptyList())
          override suspend fun getDraftById(draftId: String): VideoDraft? = null
          override suspend fun saveDraft(draft: VideoDraft): Result<VideoDraft> = Result.success(draft)
          override suspend fun deleteDraft(draftId: String): Result<Unit> = Result.success(Unit)
          override fun isMediaUriReadable(uriString: String): Boolean = true
        }
      val processor = FakeRegressionProcessor()
      val capturedUris = mutableListOf<String>()
      val storage =
        object : MediaStorageRepository {
          override fun availability(): MediaStorageAvailability = MediaStorageAvailability.Ready
          override suspend fun uploadProfileMedia(userId: String, kind: MediaUploadKind, localUri: String): Result<String> =
            Result.success("https://cdn.example/img")
          override fun uploadEditedVideo(request: VideoUploadRequest): Flow<UploadProgressEvent> = flow {
            capturedUris.add(request.localFilePath)
            emit(UploadProgressEvent.Completed("ok", MediaAccessPolicy.PRIVATE_SIGNED_URL))
          }
          override suspend fun cancelUpload(uploadId: String) = Unit
        }
      val vm = VideoPublishViewModel(draftRepo, storage, processor)

      val deletedPath = "/tmp/nonexistent_zorvex_export_${System.nanoTime()}.mp4"
      assertFalse(File(deletedPath).exists())
      vm.loadDraft(
        VideoDraft(
          draftId = "draft_reexport",
          ownerUid = viewer.uid,
          sourceUri = "file:///tmp/src.mp4",
          sourceDisplayName = "src.mp4",
          exportedOutputPath = deletedPath,
          durationMs = 5_000L,
          width = 1080,
          height = 1920,
          mimeType = "video/mp4",
        ),
      )

      vm.publishVideo()
      advanceUntilIdle()

      assertTrue("Processor should re-export when cached local file is missing", processor.exportCalls == 1)
      assertEquals("/tmp/fresh_reexported.mp4", capturedUris.single())
      assertTrue(vm.uiState.value.pipelineState is VideoPublishPipelineState.Published)
    }

  @Test
  fun homeFeedViewModel_supportsForYouFollowingFollowersAndStickyUnfollow() =
    runTest(testDispatcher) {
      val repo = InMemorySocialRepository(initialCreators = listOf(viewer, peer))
      repo.publishVideoPost(
        PublishVideoPostInput(
          postId = "peer_post_1",
          ownerProfile = peer,
          title = "Peer Drop",
          caption = "Reel from peer follower",
          hashtags = listOf("zorvex"),
          audience = PublishAudience.PUBLIC,
          videoUri = "file:///tmp/peer.mp4",
          durationMs = 5_000L,
          allowComments = true,
          allowDuetRemix = true,
          aiGenerated = false,
        ),
      )
      repo.publishVideoPost(
        PublishVideoPostInput(
          postId = "own_post_1",
          ownerProfile = viewer,
          title = "Own Drop",
          caption = "Viewer own reel",
          hashtags = listOf("studio"),
          audience = PublishAudience.PUBLIC,
          videoUri = "file:///tmp/own.mp4",
          durationMs = 4_000L,
          allowComments = true,
          allowDuetRemix = true,
          aiGenerated = false,
        ),
      )
      // Peer follows viewer -> peer_post_1 must appear in FOLLOWERS tab
      repo.toggleFollow(follower = peer, target = viewer, currentlyFollowing = false)

      val vm =
        HomeFeedViewModel(
          initialPosts = DemoSocialCatalog.initialFeedPosts,
          socialRepository = repo,
          viewerProfileProvider = { viewer },
        )
      advanceUntilIdle()

      // For You includes Firestore + catalog posts
      assertTrue(vm.uiState.value.visiblePosts.any { it.id == "peer_post_1" })
      assertTrue(vm.uiState.value.visiblePosts.any { it.id == "own_post_1" })

      // Self-follow is ignored
      vm.toggleFollowCreator(viewer.username)
      advanceUntilIdle()
      assertFalse(vm.uiState.value.posts.first { it.id == "own_post_1" }.isFollowingCreator)

      // Unfollowing pre-followed catalog creator (lyrasolis) sticks and removes from FOLLOWING
      vm.selectTab(FeedStreamTab.FOLLOWING)
      assertTrue(vm.uiState.value.visiblePosts.any { it.creatorUsername == "lyrasolis" })
      assertFalse(vm.uiState.value.visiblePosts.any { it.creatorUsername == "kairovance" })

      vm.toggleFollowCreator("lyrasolis")
      advanceUntilIdle()
      assertFalse(vm.uiState.value.visiblePosts.any { it.creatorUsername == "lyrasolis" })

      // Follow peer -> peer appears in FOLLOWING and followers count updates
      vm.toggleFollowCreator(peer.username)
      advanceUntilIdle()
      assertTrue(vm.uiState.value.visiblePosts.any { it.id == "peer_post_1" })

      // Switch to FOLLOWERS -> shows peer who follows viewer
      vm.selectTab(FeedStreamTab.FOLLOWERS)
      assertTrue(vm.uiState.value.visiblePosts.any { it.id == "peer_post_1" })
      assertFalse(vm.uiState.value.visiblePosts.any { it.id == "own_post_1" })
    }

  @Test
  fun cameraStudioViewModel_prefersFhdOverUhd8kAsDefaultResolution() {
    val vm = CameraStudioViewModel()
    vm.onHardwareCapabilitiesResolved(
      hasBack = true,
      hasFront = true,
      flashSupported = true,
      supportedResolutions =
        listOf(
          CameraResolutionOption("uhd_8k", "8K UHD (4320p)"),
          CameraResolutionOption("uhd", "4K UHD (2160p)"),
          CameraResolutionOption("fhd", "1080p HD"),
          CameraResolutionOption("hd", "720p HD"),
        ),
    )
    assertEquals("fhd", vm.uiState.value.selectedResolutionId)
  }

  @Test
  fun videoPublishViewModel_failsWhenProfileUnavailablePreservesDurationAndCatchesStorageThrow() =
    runTest(testDispatcher) {
      val draftRepo =
        object : VideoDraftRepository {
          override fun observeDraftsForOwner(ownerUid: String): Flow<List<VideoDraft>> = flowOf(emptyList())
          override suspend fun getDraftById(draftId: String): VideoDraft? = null
          override suspend fun saveDraft(draft: VideoDraft): Result<VideoDraft> = Result.success(draft)
          override suspend fun deleteDraft(draftId: String): Result<Unit> = Result.success(Unit)
          override fun isMediaUriReadable(uriString: String): Boolean = true
        }
      val socialRepo = InMemorySocialRepository(initialCreators = listOf(viewer))
      val okStorage =
        object : MediaStorageRepository {
          override fun availability(): MediaStorageAvailability = MediaStorageAvailability.Ready
          override suspend fun uploadProfileMedia(userId: String, kind: MediaUploadKind, localUri: String): Result<String> =
            Result.success("https://cdn.example/img")
          override fun uploadEditedVideo(request: VideoUploadRequest): Flow<UploadProgressEvent> =
            flowOf(UploadProgressEvent.Completed("ok", MediaAccessPolicy.PRIVATE_SIGNED_URL))
          override suspend fun cancelUpload(uploadId: String) = Unit
        }
      val throwingStorage =
        object : MediaStorageRepository {
          override fun availability(): MediaStorageAvailability = MediaStorageAvailability.Ready
          override suspend fun uploadProfileMedia(userId: String, kind: MediaUploadKind, localUri: String): Result<String> =
            Result.success("https://cdn.example/img")
          override fun uploadEditedVideo(request: VideoUploadRequest): Flow<UploadProgressEvent> = flow {
            throw IllegalStateException("Simulated upload stream crash")
          }
          override suspend fun cancelUpload(uploadId: String) = Unit
        }

      // 1. Missing creator profile fails cleanly instead of stalling or publishing authorless post
      val noProfileVm =
        VideoPublishViewModel(
          videoDraftRepository = draftRepo,
          mediaStorageRepository = okStorage,
          videoProcessor = FakeRegressionProcessor(),
          socialRepository = socialRepo,
          creatorProfileProvider = { null },
        )
      noProfileVm.loadDraft(
        VideoDraft(
          draftId = "draft_no_profile",
          ownerUid = viewer.uid,
          sourceUri = "file:///tmp/src.mp4",
          sourceDisplayName = "src.mp4",
          durationMs = 8_500L,
          width = 1080,
          height = 1920,
          mimeType = "video/mp4",
        ),
      )
      noProfileVm.publishVideo()
      advanceUntilIdle()
      val noProfileState = noProfileVm.uiState.value.pipelineState
      assertTrue(noProfileState is VideoPublishPipelineState.Failed)
      assertEquals(PublishPipelineStage.UPLOAD, (noProfileState as VideoPublishPipelineState.Failed).stage)

      // 2. trimEndMs == 0L preserves full durationMs on Firestore post
      val validVm =
        VideoPublishViewModel(
          videoDraftRepository = draftRepo,
          mediaStorageRepository = okStorage,
          videoProcessor = FakeRegressionProcessor(),
          socialRepository = socialRepo,
          creatorProfileProvider = { viewer },
        )
      validVm.loadDraft(
        VideoDraft(
          draftId = "draft_zero_trim_end",
          ownerUid = viewer.uid,
          sourceUri = "file:///tmp/src.mp4",
          sourceDisplayName = "src.mp4",
          durationMs = 9_200L,
          width = 1080,
          height = 1920,
          mimeType = "video/mp4",
          editSpec = VideoEditSpec(trimStartMs = 0L, trimEndMs = 0L),
        ),
      )
      validVm.publishVideo()
      advanceUntilIdle()
      assertTrue(validVm.uiState.value.pipelineState is VideoPublishPipelineState.Published)
      val publishedPost = socialRepo.observePublicPosts().first().first { it.postId == "post_draft_zero_trim_end" }
      assertEquals(9_200L, publishedPost.durationMs)

      // 3. Throwing upload flow transitions cleanly to Failed and clears active state
      val crashVm =
        VideoPublishViewModel(
          videoDraftRepository = draftRepo,
          mediaStorageRepository = throwingStorage,
          videoProcessor = FakeRegressionProcessor(),
          socialRepository = socialRepo,
          creatorProfileProvider = { viewer },
        )
      crashVm.loadDraft(
        VideoDraft(
          draftId = "draft_stream_crash",
          ownerUid = viewer.uid,
          sourceUri = "file:///tmp/src.mp4",
          sourceDisplayName = "src.mp4",
          durationMs = 6_000L,
          width = 1080,
          height = 1920,
          mimeType = "video/mp4",
        ),
      )
      crashVm.publishVideo()
      advanceUntilIdle()
      val crashState = crashVm.uiState.value.pipelineState
      assertTrue("Expected Failed state when upload flow throws, got $crashState", crashState is VideoPublishPipelineState.Failed)
      assertFalse(crashVm.uiState.value.isPipelineActive)
    }

  @Test
  fun homeFeedViewModel_ordersPendingTimestampPostFirstInForYou() =
    runTest(testDispatcher) {
      val repo =
        InMemorySocialRepository(
          initialCreators = listOf(viewer),
          initialPosts =
            listOf(
              VideoPostRecord(
                postId = "pending_new_post",
                ownerUid = viewer.uid,
                creatorUsername = viewer.username,
                creatorDisplayName = viewer.displayName,
                title = "Fresh Upload",
                caption = "Just posted",
                videoUri = "file:///tmp/fresh.mp4",
                durationMs = 5_000L,
                audience = PublishAudience.PUBLIC.wireValue,
                createdAt = null,
              ),
            ),
        )
      val vm =
        HomeFeedViewModel(
          initialPosts = DemoSocialCatalog.initialFeedPosts,
          socialRepository = repo,
          viewerProfileProvider = { viewer },
        )
      advanceUntilIdle()

      assertEquals("pending_new_post", vm.uiState.value.visiblePosts.firstOrNull()?.id)
    }

  private class FakeRegressionProcessor : VideoProcessor {
    var failMetadata: Throwable? = null
    var exportCalls = 0

    override suspend fun inspectVideoMetadata(uriString: String, fromCamera: Boolean): Result<SelectedVideoSource> {
      failMetadata?.let { return Result.failure(it) }
      return Result.success(SelectedVideoSource(uriString, "clip.mp4", 6_000L, 1080, 1920, "video/mp4", fromCamera))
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
      exportCalls++
      onStateChanged(VideoExportState.Completed("/tmp/fresh_reexported.mp4", 12_345L))
    }

    override fun cancelExport() = Unit
  }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ZorvexBugFixRobolectricTest {

  @get:Rule
  val composeRule = createComposeRule()

  @Test
  fun media3VideoProcessor_emitsFailedStateWhenPhotoSourceIsMissing() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val processor = Media3VideoProcessor(context)
    val states = mutableListOf<VideoExportState>()
    val latch = CountDownLatch(1)

    processor.startExport(
      sourceUri = "file:///tmp/does_not_exist_${System.nanoTime()}.jpg",
      durationMs = 5_000L,
      sourceWidth = 1080,
      sourceHeight = 1350,
      editSpec = VideoEditSpec(),
    ) { state ->
      states.add(state)
      if (state is VideoExportState.Failed || state is VideoExportState.Completed) {
        latch.countDown()
      }
    }
    Shadows.shadowOf(Looper.getMainLooper()).idle()
    latch.await(2, TimeUnit.SECONDS)

    assertNotNull(states.lastOrNull())
    assertTrue("Expected Failed state for missing image, got $states", states.last() is VideoExportState.Failed)
  }

  @Test
  fun media3VideoProcessor_emitsFailedStateWhenVideoSourceIsMissing() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val processor = Media3VideoProcessor(context)
    val states = mutableListOf<VideoExportState>()
    val latch = CountDownLatch(1)

    processor.startExport(
      sourceUri = "file:///tmp/missing_clip_${System.nanoTime()}.mp4",
      durationMs = 6_000L,
      sourceWidth = 1080,
      sourceHeight = 1920,
      editSpec = VideoEditSpec(),
    ) { state ->
      states.add(state)
      if (state is VideoExportState.Failed || state is VideoExportState.Completed) {
        latch.countDown()
      }
    }
    Shadows.shadowOf(Looper.getMainLooper()).idle()
    latch.await(2, TimeUnit.SECONDS)

    assertTrue("Expected Failed state for missing video, got $states", states.lastOrNull() is VideoExportState.Failed)
  }

  @Test
  fun media3VideoProcessor_sniffsExtensionlessImageAndCompletesExport() =
    kotlinx.coroutines.test.runTest {
      val context = ApplicationProvider.getApplicationContext<Context>()
      val processor = Media3VideoProcessor(context)
      val tempPhoto = File(context.cacheDir, "extensionless_photo_${System.nanoTime()}")
      tempPhoto.outputStream().use { out ->
        val bmp = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888)
        bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
        bmp.recycle()
      }

      val inspected = processor.inspectVideoMetadata(android.net.Uri.fromFile(tempPhoto).toString(), fromCamera = false)
      assertTrue("Expected extensionless PNG to inspect cleanly: $inspected", inspected.isSuccess)
      val meta = inspected.getOrThrow()
      assertTrue("Expected image MIME sniffed, got ${meta.mimeType}", meta.mimeType.startsWith("image/"))
      assertEquals(5_000L, meta.durationMs)

      val latch = CountDownLatch(1)
      val exportStates = mutableListOf<VideoExportState>()
      processor.startExport(
        sourceUri = meta.uriString,
        durationMs = meta.durationMs,
        sourceWidth = meta.width,
        sourceHeight = meta.height,
        editSpec = VideoEditSpec(),
      ) { state ->
        exportStates.add(state)
        if (state is VideoExportState.Completed || state is VideoExportState.Failed) {
          latch.countDown()
        }
      }
      Shadows.shadowOf(Looper.getMainLooper()).idle()
      latch.await(3, TimeUnit.SECONDS)
      Shadows.shadowOf(Looper.getMainLooper()).idle()

      val terminal = exportStates.lastOrNull()
      assertTrue("Expected Completed export for photo, got $exportStates", terminal is VideoExportState.Completed)
      val exportedFile = File((terminal as VideoExportState.Completed).outputPath)
      assertTrue(exportedFile.exists() && exportedFile.length() > 0L)
      tempPhoto.delete()
      exportedFile.delete()
    }

  @Test
  fun homeRouteScreen_displaysForYouFollowingFollowersOnCompactWidth() {
    val homeVm = HomeFeedViewModel()
    composeRule.setContent {
      ZorvexTheme(themeMode = ZorvexThemeMode.DARK) {
        val state by homeVm.uiState.collectAsStateWithLifecycle()
        Box(modifier = Modifier.width(360.dp).fillMaxHeight()) {
          HomeRouteScreen(
            uiState = state,
            onSelectTab = homeVm::selectTab,
            onPageChanged = homeVm::setCurrentPage,
            onToggleLike = homeVm::toggleLike,
            onToggleRepost = homeVm::toggleRepost,
            onToggleSave = homeVm::toggleSave,
            onToggleFollow = homeVm::toggleFollowCreator,
            onOpenComments = homeVm::openComments,
            onCloseComments = homeVm::closeComments,
            onShareClick = homeVm::showTransientNotice,
            onDismissNotice = homeVm::dismissTransientNotice,
            onTrendingClick = {},
            onHashtagClick = {},
          )
        }
      }
    }

    composeRule.onNodeWithTag("home_feed_radio_group").assertIsDisplayed()
    composeRule.onNodeWithTag("home_tab_for_you").assertIsDisplayed()
    composeRule.onNodeWithTag("home_tab_following").assertIsDisplayed()
    composeRule.onNodeWithTag("home_trending_button").assertIsDisplayed()

    // Switch to Following radio option and verify already-followed creator post displays
    composeRule.onNodeWithTag("home_tab_following").performClick()
    composeRule.waitForIdle()
    assertEquals(FeedStreamTab.FOLLOWING, homeVm.uiState.value.activeTab)
    composeRule.onNodeWithText("Lyra Solis").assertIsDisplayed()

    // Switch back to For You, follow Kairo Vance, and confirm Kairo Vance appears in Following
    composeRule.onNodeWithTag("home_tab_for_you").performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("feed_follow_demo_post_1").performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("home_tab_following").performClick()
    composeRule.waitForIdle()
    assertEquals(FeedStreamTab.FOLLOWING, homeVm.uiState.value.activeTab)
    composeRule.onNodeWithText("Kairo Vance").assertIsDisplayed()
  }
}
