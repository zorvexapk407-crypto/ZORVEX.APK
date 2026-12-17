package com.example

import android.graphics.Bitmap
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.preferences.InMemoryUserPreferencesRepository
import com.example.data.local.preferences.ZorvexUserPreferences
import com.example.data.remote.SupabaseMediaStoragePlaceholder
import com.example.data.social.InMemorySocialRepository
import com.example.domain.model.AuthAccountSnapshot
import com.example.domain.model.FollowerListVisibility
import com.example.domain.model.PrivateUserAccount
import com.example.domain.model.ProfileVisibility
import com.example.domain.model.PublicUserProfile
import com.example.domain.model.PublishAudience
import com.example.domain.model.SelectedVideoSource
import com.example.domain.model.UserSessionState
import com.example.domain.model.VideoDraft
import com.example.domain.model.VideoEditSpec
import com.example.domain.model.VideoExportState
import com.example.domain.model.VideoPublishPipelineState
import com.example.domain.repository.ProfileUpdateRequest
import com.example.domain.repository.PublishVideoPostInput
import com.example.domain.repository.UserProfileRepository
import com.example.domain.repository.VideoDraftRepository
import com.example.features.home.FeedStreamTab
import com.example.features.home.HomeFeedViewModel
import com.example.features.home.HomeRouteScreen
import com.example.features.inbox.InboxRouteScreen
import com.example.features.inbox.InboxViewModel
import com.example.features.profile.CreatorSocialViewModel
import com.example.features.profile.FollowListMode
import com.example.features.profile.FollowListScreen
import com.example.features.profile.FollowListUiState
import com.example.features.settings.SettingsRouteScreen
import com.example.features.upload.editor.VideoProcessor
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
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
class ZorvexPart7UnitTest {

  private val testDispatcher = StandardTestDispatcher()

  private val viewer =
    PublicUserProfile(
      documentId = "uid_viewer",
      uid = "uid_viewer",
      displayName = "Nova Viewer",
      username = "novaviewer",
      followerListVisibility = FollowerListVisibility.PUBLIC.wireValue,
    )

  private val creator =
    PublicUserProfile(
      documentId = "uid_creator",
      uid = "uid_creator",
      displayName = "Aiden Pulse",
      username = "aidenpulse",
      followerListVisibility = FollowerListVisibility.FOLLOWERS.wireValue,
    )

  private val privateCreator =
    PublicUserProfile(
      documentId = "uid_private",
      uid = "uid_private",
      displayName = "Ghost Orbit",
      username = "ghostorbit",
      profileVisibility = ProfileVisibility.PRIVATE.wireValue,
      followerListVisibility = FollowerListVisibility.PRIVATE.wireValue,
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
  fun preferencesRepository_persistsThemeNotificationsAndLanguage() =
    runTest(testDispatcher) {
      val prefsRepo = InMemoryUserPreferencesRepository()

      prefsRepo.setThemeMode(ZorvexThemeMode.LIGHT)
      prefsRepo.setNotificationPreference(likes = false, messages = true, follows = false)
      prefsRepo.setAppLanguage("Español")

      val latest = prefsRepo.observePreferences().first()
      assertEquals(ZorvexThemeMode.LIGHT, latest.themeMode)
      assertFalse(latest.notifyLikes)
      assertTrue(latest.notifyComments)
      assertFalse(latest.notifyFollows)
      assertTrue(latest.notifyMessages)
      assertEquals("Español", latest.appLanguage)
    }

  @Test
  fun videoPublishViewModel_publishesPostToSocialRepositoryAndAppearsInHomeFeed() =
    runTest(testDispatcher) {
      val socialRepo = InMemorySocialRepository(initialCreators = listOf(viewer, creator))
      val draftRepo =
        object : VideoDraftRepository {
          private val state = MutableStateFlow<List<VideoDraft>>(emptyList())

          override fun observeDraftsForOwner(ownerUid: String): Flow<List<VideoDraft>> =
            state.map { list -> list.filter { it.ownerUid == ownerUid } }

          override suspend fun getDraftById(draftId: String): VideoDraft? =
            state.value.firstOrNull { it.draftId == draftId }

          override suspend fun saveDraft(draft: VideoDraft): Result<VideoDraft> {
            state.value = listOf(draft)
            return Result.success(draft)
          }

          override suspend fun deleteDraft(draftId: String): Result<Unit> = Result.success(Unit)

          override fun isMediaUriReadable(uriString: String): Boolean = uriString.isNotBlank()
        }

      val stubProcessor =
        object : VideoProcessor {
          override suspend fun inspectVideoMetadata(uriString: String, fromCamera: Boolean): Result<SelectedVideoSource> =
            Result.success(SelectedVideoSource(uriString, "clip.mp4", 8_000L, 1080, 1920, "video/mp4", fromCamera))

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
            onStateChanged(VideoExportState.Completed("/tmp/stage7_clip_exported.mp4", 100_000L))
          }

          override fun cancelExport() = Unit
        }

      val publishVm =
        VideoPublishViewModel(
          videoDraftRepository = draftRepo,
          mediaStorageRepository = SupabaseMediaStoragePlaceholder(),
          videoProcessor = stubProcessor,
          socialRepository = socialRepo,
          creatorProfileProvider = { creator },
        )

      val homeVm =
        HomeFeedViewModel(
          initialPosts = emptyList(),
          socialRepository = socialRepo,
          viewerProfileProvider = { viewer },
        )

      val draft =
        VideoDraft(
          draftId = "draft_stage7_01",
          ownerUid = creator.uid,
          sourceUri = "file:///tmp/stage7_clip.mp4",
          sourceDisplayName = "stage7_clip.mp4",
          exportedOutputPath = "/tmp/stage7_clip_exported.mp4",
          durationMs = 8_000L,
          width = 1080,
          height = 1920,
          mimeType = "video/mp4",
          title = "Hologram Night",
          caption = "Live from Stage 07 studio",
          hashtags = listOf("zorvex", "neon"),
          audience = PublishAudience.PUBLIC,
        )

      publishVm.loadDraft(draft)
      publishVm.publishVideo()
      advanceUntilIdle()

      assertTrue(publishVm.uiState.value.pipelineState is VideoPublishPipelineState.PendingBackend)
      val publishedPost = homeVm.uiState.value.posts.firstOrNull { it.ownerUid == creator.uid }
      assertEquals("Hologram Night", publishedPost?.title)
      assertEquals("file:///tmp/stage7_clip_exported.mp4", publishedPost?.videoUri)

      // Viewer follows creator -> Following feed includes creator's post
      homeVm.toggleFollowCreator(creator.username)
      advanceUntilIdle()
      homeVm.selectTab(FeedStreamTab.FOLLOWING)
      assertEquals(1, homeVm.uiState.value.visiblePosts.size)
      assertEquals(creator.username, homeVm.uiState.value.visiblePosts.first().creatorUsername)
    }

  @Test
  fun homeFeedViewModel_supportsLikesSavesSharesCommentsRepliesAndDelete() =
    runTest(testDispatcher) {
      val socialRepo = InMemorySocialRepository(initialCreators = listOf(viewer, creator))
      val publishRes =
        socialRepo.publishVideoPost(
          PublishVideoPostInput(
            postId = "post_comments_01",
            ownerProfile = creator,
            title = "Synth Grid",
            caption = "Testing comments",
            hashtags = listOf("synth"),
            audience = PublishAudience.PUBLIC,
            videoUri = "file:///tmp/synth.mp4",
            durationMs = 8_000L,
            allowComments = true,
            allowDuetRemix = true,
            aiGenerated = false,
          ),
        )
      assertTrue(publishRes.isSuccess)

      val homeVm =
        HomeFeedViewModel(
          initialPosts = emptyList(),
          socialRepository = socialRepo,
          viewerProfileProvider = { viewer },
        )
      advanceUntilIdle()

      homeVm.toggleLike("post_comments_01")
      homeVm.toggleSave("post_comments_01")
      homeVm.recordShare("post_comments_01")
      advanceUntilIdle()

      val postAfterEngage = homeVm.uiState.value.posts.first { it.id == "post_comments_01" }
      assertTrue(postAfterEngage.isLiked)
      assertTrue(postAfterEngage.isSaved)
      assertEquals(1, postAfterEngage.likeCount)
      assertEquals(1, postAfterEngage.saveCount)
      assertEquals(1, postAfterEngage.shareCount)

      homeVm.openComments("post_comments_01")
      advanceUntilIdle()
      homeVm.onCommentDraftChanged("Awesome neon cut!")
      homeVm.submitComment()
      advanceUntilIdle()

      assertEquals(1, homeVm.uiState.value.activePostComments.size)
      val parentComment = homeVm.uiState.value.activePostComments.first()
      assertEquals("Awesome neon cut!", parentComment.text)

      homeVm.setReplyTarget(parentComment)
      homeVm.onCommentDraftChanged("Agreed!")
      homeVm.submitComment()
      advanceUntilIdle()

      assertEquals(2, homeVm.uiState.value.activePostComments.size)
      val reply = homeVm.uiState.value.activePostComments.last()
      assertEquals(parentComment.commentId, reply.replyToCommentId)
      assertEquals(parentComment.authorUsername, reply.replyToUsername)

      homeVm.deleteComment(reply.commentId)
      advanceUntilIdle()
      assertEquals(1, homeVm.uiState.value.activePostComments.size)
    }

  @Test
  fun creatorSocialViewModel_enforcesFollowPrivacyAndDirectMessagesTriggerNotifications() =
    runTest(testDispatcher) {
      val socialRepo = InMemorySocialRepository(initialCreators = listOf(viewer, creator, privateCreator))
      val profilesMap = listOf(viewer, creator, privateCreator).associateBy { it.uid }
      val fakeProfileRepo =
        object : UserProfileRepository {
          override fun observePublicProfile(userId: String): Flow<PublicUserProfile?> =
            flow { emit(profilesMap[userId]) }

          override fun observePrivateAccount(userId: String): Flow<PrivateUserAccount?> =
            flow { emit(null) }

          override suspend fun isUsernameAvailable(rawUsername: String): Result<Boolean> =
            Result.success(true)

          override suspend fun createUserProfileAtomically(
            userId: String,
            email: String,
            displayName: String,
            rawUsername: String,
            bio: String,
            countryCode: String,
            profileImageUrl: String,
          ): Result<PublicUserProfile> = Result.success(viewer)

          override suspend fun updatePublicProfile(
            userId: String,
            displayName: String,
            bio: String,
            profileImageUrl: String,
          ): Result<Unit> = Result.success(Unit)

          override suspend fun updateFullProfile(
            userId: String,
            existingProfile: PublicUserProfile,
            currentPrivateCountryCode: String,
            request: ProfileUpdateRequest,
          ): Result<PublicUserProfile> = Result.success(existingProfile)
        }

      assertTrue(CreatorSocialViewModel.evaluateFollowListAccess(viewer, viewer.uid, false))
      assertFalse(CreatorSocialViewModel.evaluateFollowListAccess(creator, viewer.uid, false))
      assertTrue(CreatorSocialViewModel.evaluateFollowListAccess(creator, viewer.uid, true))
      assertFalse(CreatorSocialViewModel.evaluateFollowListAccess(privateCreator, viewer.uid, true))

      val creatorVm =
        CreatorSocialViewModel(
          userProfileRepository = fakeProfileRepo,
          socialRepository = socialRepo,
          viewerProfileProvider = { viewer },
        )

      // Initially viewer does NOT follow creator -> FOLLOWERS-only follow list is restricted
      creatorVm.openFollowList(creator, FollowListMode.FOLLOWERS)
      advanceUntilIdle()
      assertTrue(creatorVm.followListState.value.isRestricted)

      // Viewer opens creator profile & follows creator -> follow list becomes accessible
      creatorVm.openCreator(creator.uid)
      advanceUntilIdle()
      creatorVm.toggleFollowViewedCreator()
      advanceUntilIdle()
      assertTrue(creatorVm.creatorState.value.isFollowingCreator)

      creatorVm.openFollowList(creator, FollowListMode.FOLLOWERS)
      advanceUntilIdle()
      assertFalse(creatorVm.followListState.value.isRestricted)
      assertEquals(1, creatorVm.followListState.value.followers.size)

      // Direct Message sends thread message & creates notification for recipient
      val senderInbox = InboxViewModel(socialRepository = socialRepo, viewerProfileProvider = { viewer })
      val recipientInbox = InboxViewModel(socialRepository = socialRepo, viewerProfileProvider = { creator })
      advanceUntilIdle()

      senderInbox.openConversationWithCreator(creator)
      senderInbox.onMessageDraftChanged("Hey Aiden, love the synth track!")
      senderInbox.sendMessageInActiveThread()
      advanceUntilIdle()

      assertEquals(1, senderInbox.uiState.value.activeThreadMessages.size)
      assertTrue(recipientInbox.uiState.value.notifications.any { it.body == "Hey Aiden, love the synth track!" })

      val unreadBefore = recipientInbox.uiState.value.unreadNotificationsCount
      assertTrue(unreadBefore >= 2)
      recipientInbox.markAllNotificationsRead()
      advanceUntilIdle()
      assertEquals(0, recipientInbox.uiState.value.unreadNotificationsCount)
    }

  @Test
  fun creatorSocialViewModel_handlesPrivateProfilePermissionDeniedWithoutCrashing() =
    runTest(testDispatcher) {
      val socialRepo = InMemorySocialRepository(initialCreators = listOf(viewer, privateCreator))
      val failingProfileRepo =
        object : UserProfileRepository {
          override fun observePublicProfile(userId: String): Flow<PublicUserProfile?> =
            flow { throw IllegalStateException("PERMISSION_DENIED: Missing or insufficient permissions.") }

          override fun observePrivateAccount(userId: String): Flow<PrivateUserAccount?> =
            flow { emit(null) }

          override suspend fun isUsernameAvailable(rawUsername: String): Result<Boolean> =
            Result.success(true)

          override suspend fun createUserProfileAtomically(
            userId: String,
            email: String,
            displayName: String,
            rawUsername: String,
            bio: String,
            countryCode: String,
            profileImageUrl: String,
          ): Result<PublicUserProfile> = Result.success(viewer)

          override suspend fun updatePublicProfile(
            userId: String,
            displayName: String,
            bio: String,
            profileImageUrl: String,
          ): Result<Unit> = Result.success(Unit)

          override suspend fun updateFullProfile(
            userId: String,
            existingProfile: PublicUserProfile,
            currentPrivateCountryCode: String,
            request: ProfileUpdateRequest,
          ): Result<PublicUserProfile> = Result.success(existingProfile)
        }

      val creatorVm =
        CreatorSocialViewModel(
          userProfileRepository = failingProfileRepo,
          socialRepository = socialRepo,
          viewerProfileProvider = { viewer },
        )

      creatorVm.openCreator(privateCreator.uid)
      advanceUntilIdle()
      assertFalse(creatorVm.creatorState.value.isLoading)
      assertEquals("This creator profile is private or unavailable.", creatorVm.creatorState.value.errorMessage)

      creatorVm.openFollowList(privateCreator, FollowListMode.FOLLOWERS)
      advanceUntilIdle()
      assertTrue(creatorVm.followListState.value.isRestricted)
    }

  @Test
  fun videoPublishViewModel_surfacesFirestorePublishFailureInsteadOfMaskingIt() =
    runTest(testDispatcher) {
      val baseSocialRepo = InMemorySocialRepository(initialCreators = listOf(creator))
      val failingSocialRepo =
        object : com.example.domain.repository.SocialRepository by baseSocialRepo {
          override suspend fun publishVideoPost(input: PublishVideoPostInput): Result<com.example.domain.model.VideoPostRecord> =
            Result.failure(IllegalStateException("PERMISSION_DENIED: Firestore rules rejected post."))
        }
      val draftRepo =
        object : VideoDraftRepository {
          override fun observeDraftsForOwner(ownerUid: String): Flow<List<VideoDraft>> = flow { emit(emptyList()) }
          override suspend fun getDraftById(draftId: String): VideoDraft? = null
          override suspend fun saveDraft(draft: VideoDraft): Result<VideoDraft> = Result.success(draft)
          override suspend fun deleteDraft(draftId: String): Result<Unit> = Result.success(Unit)
          override fun isMediaUriReadable(uriString: String): Boolean = true
        }
      val stubProcessor =
        object : VideoProcessor {
          override suspend fun inspectVideoMetadata(uriString: String, fromCamera: Boolean): Result<SelectedVideoSource> =
            Result.success(SelectedVideoSource(uriString, "clip.mp4", 8_000L, 1080, 1920, "video/mp4", fromCamera))
          override suspend fun extractTimelineThumbnails(uriString: String, durationMs: Long, frameCount: Int): List<Bitmap> = emptyList()
          override fun startExport(
            sourceUri: String,
            durationMs: Long,
            sourceWidth: Int,
            sourceHeight: Int,
            editSpec: VideoEditSpec,
            onStateChanged: (VideoExportState) -> Unit,
          ) {
            onStateChanged(VideoExportState.Completed("/tmp/clip.mp4", 100_000L))
          }
          override fun cancelExport() = Unit
        }

      val publishVm =
        VideoPublishViewModel(
          videoDraftRepository = draftRepo,
          mediaStorageRepository = SupabaseMediaStoragePlaceholder(),
          videoProcessor = stubProcessor,
          socialRepository = failingSocialRepo,
          creatorProfileProvider = { creator },
        )

      publishVm.loadDraft(
        VideoDraft(
          draftId = "draft_fail_01",
          ownerUid = creator.uid,
          sourceUri = "file:///tmp/clip.mp4",
          sourceDisplayName = "clip.mp4",
          exportedOutputPath = "/tmp/clip.mp4",
          durationMs = 8_000L,
          width = 1080,
          height = 1920,
          mimeType = "video/mp4",
          title = "Fail Test",
          caption = "Verify failure surfaces cleanly",
          hashtags = listOf("zorvex"),
          audience = PublishAudience.PUBLIC,
        ),
      )
      publishVm.publishVideo()
      advanceUntilIdle()

      val state = publishVm.uiState.value.pipelineState
      assertTrue(state is VideoPublishPipelineState.Failed)
      assertTrue((state as VideoPublishPipelineState.Failed).message.contains("PERMISSION_DENIED"))
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ZorvexPart7UiTest {

  @get:Rule val composeRule = createComposeRule()

  private val viewer =
    PublicUserProfile(
      documentId = "ui_viewer",
      uid = "ui_viewer",
      displayName = "Aria Pulse",
      username = "ariapulse",
    )

  private val authenticatedSession =
    UserSessionState.Authenticated(
      account =
        AuthAccountSnapshot(
          uid = viewer.uid,
          email = "aria@zorvex.app",
          displayName = viewer.displayName,
          photoUrl = "",
          isEmailVerified = true,
        ),
      profile = viewer,
      privateAccount = null,
    )

  @Test
  fun homeRouteScreen_commentModalAllowsPostingLiveComment() {
    val homeVm = HomeFeedViewModel()
    composeRule.setContent {
      ZorvexTheme(themeMode = ZorvexThemeMode.DARK) {
        val state by homeVm.uiState.collectAsStateWithLifecycle()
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
          viewerUid = viewer.uid,
          onCommentDraftChanged = homeVm::onCommentDraftChanged,
          onSubmitComment = homeVm::submitComment,
          onReplyToComment = homeVm::setReplyTarget,
          onClearReplyTarget = homeVm::clearReplyTarget,
          onDeleteComment = homeVm::deleteComment,
        )
      }
    }

    composeRule.onNodeWithTag("feed_action_comment").performClick()
    composeRule.onNodeWithTag("home_comments_sheet").assertIsDisplayed()
    composeRule.onNodeWithTag("home_comment_input").performTextInput("Pure obsidian perfection")
    composeRule.onNodeWithTag("home_comment_send_button").performClick()
    composeRule.onNodeWithText("Pure obsidian perfection").assertIsDisplayed()
  }

  @Test
  fun inboxRouteScreen_switchesTabsMarksReadAndSendsDirectMessage() {
    val inboxVm = InboxViewModel()
    composeRule.setContent {
      ZorvexTheme(themeMode = ZorvexThemeMode.DARK) {
        val state by inboxVm.uiState.collectAsStateWithLifecycle()
        InboxRouteScreen(
          uiState = state,
          onQueryChange = inboxVm::updateSearchQuery,
          onOpenConversation = inboxVm::openConversationPreview,
          onDismissConversation = inboxVm::dismissConversationPreview,
          viewerUid = viewer.uid,
          onSelectSection = inboxVm::selectSection,
          onMessageDraftChanged = inboxVm::onMessageDraftChanged,
          onSendMessage = inboxVm::sendMessageInActiveThread,
          onMarkNotificationRead = inboxVm::markNotificationRead,
          onMarkAllNotificationsRead = inboxVm::markAllNotificationsRead,
        )
      }
    }

    composeRule.onNodeWithTag("inbox_tab_notifications").performClick()
    composeRule.onNodeWithTag("inbox_notifications_empty_state").assertIsDisplayed()

    composeRule.onNodeWithTag("inbox_tab_messages").performClick()
    composeRule.onNodeWithTag("inbox_conversation_conv_1").performClick()
    composeRule.onNodeWithTag("inbox_thread_sheet").assertIsDisplayed()
    composeRule.onNodeWithTag("inbox_message_input").performTextInput("Ready for Stage 07 collab")
    composeRule.onNodeWithTag("inbox_message_send_button").performClick()
    composeRule
      .onNode(hasText("Ready for Stage 07 collab") and hasAnyAncestor(hasTestTag("inbox_thread_sheet")))
      .assertIsDisplayed()
  }

  @Test
  fun followListScreen_rendersRestrictedAndTabStates() {
    composeRule.setContent {
      ZorvexTheme(themeMode = ZorvexThemeMode.DARK) {
        FollowListScreen(
          uiState =
            FollowListUiState(
              targetUid = "creator_1",
              targetUsername = "ciphercreator",
              activeMode = FollowListMode.FOLLOWERS,
              isRestricted = true,
              restrictedMessage = "@ciphercreator's followers and following lists are private.",
            ),
          viewerUid = viewer.uid,
          onSelectMode = {},
          onToggleFollowUser = { _, _, _ -> },
          onOpenCreatorProfile = {},
          onNavigateBack = {},
        )
      }
    }

    composeRule.onNodeWithTag("follow_list_tab_followers").assertIsDisplayed()
    composeRule.onNodeWithTag("follow_list_tab_following").assertIsDisplayed()
    composeRule.onNodeWithTag("follow_list_restricted_state").assertIsDisplayed()
  }

  @Test
  fun settingsRouteScreen_opensNotificationAndLanguageDialogsAndPersistsChanges() {
    val prefsState = MutableStateFlow(ZorvexUserPreferences())
    composeRule.setContent {
      ZorvexTheme(themeMode = ZorvexThemeMode.DARK) {
        val prefs by prefsState.collectAsStateWithLifecycle()
        SettingsRouteScreen(
          sessionState = authenticatedSession,
          currentThemeMode = prefs.themeMode,
          onSelectThemeMode = { mode -> prefsState.value = prefsState.value.copy(themeMode = mode) },
          onSignOut = {},
          onNavigateBack = {},
          preferences = prefs,
          onUpdateNotifications = { likes, comments, follows, messages ->
            prefsState.value =
              prefsState.value.copy(
                notifyLikes = likes ?: prefsState.value.notifyLikes,
                notifyComments = comments ?: prefsState.value.notifyComments,
                notifyFollows = follows ?: prefsState.value.notifyFollows,
                notifyMessages = messages ?: prefsState.value.notifyMessages,
              )
          },
          onSelectLanguage = { lang -> prefsState.value = prefsState.value.copy(appLanguage = lang) },
        )
      }
    }

    composeRule.onNodeWithTag("settings_lazy_list").performScrollToNode(hasTestTag("settings_item_notifications"))
    composeRule.onNodeWithTag("settings_item_notifications").performClick()
    composeRule.onNodeWithTag("settings_notifications_dialog").assertIsDisplayed()
    composeRule.onNodeWithTag("settings_notify_likes_switch").performClick()
    assertFalse(prefsState.value.notifyLikes)
    composeRule.onNodeWithText("Close").performClick()

    composeRule.onNodeWithTag("settings_lazy_list").performScrollToNode(hasTestTag("settings_item_language"))
    composeRule.onNodeWithTag("settings_item_language").performClick()
    composeRule.onNodeWithTag("settings_language_dialog").assertIsDisplayed()
    composeRule.onNodeWithTag("settings_lang_español").performClick()
    assertEquals("Español", prefsState.value.appLanguage)
  }
}
