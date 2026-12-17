package com.example

import com.example.core.validation.ValidationResult
import com.example.core.validation.VideoPublishValidator
import com.example.data.social.InMemorySocialRepository
import com.example.domain.model.MessageMediaType
import com.example.domain.model.NotificationKind
import com.example.domain.model.PublicUserProfile
import com.example.domain.model.VideoReactionKind
import com.example.domain.model.isOwnerAdminEmail
import com.example.features.home.HomeFeedViewModel
import com.example.features.inbox.InboxNotificationFilter
import com.example.features.inbox.InboxViewModel
import com.example.features.profile.LevelSymbolKind
import com.example.features.profile.ProfileLevelCalculator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ZorvexUpgradesTest {

  private val dispatcher = UnconfinedTestDispatcher()

  @Before
  fun setUp() {
    Dispatchers.setMain(dispatcher)
  }

  @After
  fun tearDown() {
    Dispatchers.resetMain()
  }

  @Test
  fun profileLevelCalculator_supportsLevels1Through10WithDistinctSymbols() {
    val tiers = ProfileLevelCalculator.tiers
    assertEquals(10, tiers.size)
    assertEquals((1..10).toList(), tiers.map { it.level })
    assertEquals(10, tiers.map { it.symbolKind }.distinct().size)

    val lv1 = ProfileLevelCalculator.evaluate(followersCount = 12L, likesCount = 50L)
    assertEquals(1, lv1.currentLevel)
    assertEquals("Initiate", lv1.currentTitle)
    assertEquals(LevelSymbolKind.SPARK, lv1.symbolKind)

    val lv10 = ProfileLevelCalculator.evaluate(followersCount = 6_000_000L, likesCount = 60_000_000L)
    assertEquals(10, lv10.currentLevel)
    assertEquals("Sovereign Infinity", lv10.currentTitle)
    assertEquals(LevelSymbolKind.SOVEREIGN_INFINITY, lv10.symbolKind)
  }

  @Test
  fun videoPublishValidator_enforcesMaxFiveTitleWords() {
    assertEquals(5, VideoPublishValidator.MAX_TITLE_WORDS)
    assertEquals(0, VideoPublishValidator.countWords("   "))
    assertEquals(5, VideoPublishValidator.countWords("One two three four five"))
    assertEquals(0, VideoPublishValidator.remainingTitleWords("One two three four five"))
    assertEquals(ValidationResult.Valid, VideoPublishValidator.validateTitle("Neon skyline drone ride"))

    val invalid = VideoPublishValidator.validateTitle("One two three four five six")
    assertTrue(invalid is ValidationResult.Invalid)
  }

  @Test
  fun homeFeedViewModel_supportsSixReactionsAndRichCommentsWithMentionsAndLikes() =
    runTest(dispatcher) {
      val viewer = PublicUserProfile(documentId = "u_me", uid = "u_me", displayName = "Zorvex User", username = "zorvex_me")
      val vm = HomeFeedViewModel(viewerProfileProvider = { viewer })
      val firstPost = vm.uiState.value.posts.first()

      assertEquals(6, VideoReactionKind.entries.size)
      vm.selectReaction(firstPost.id, VideoReactionKind.FIRE)
      val updated = vm.uiState.value.posts.first { it.id == firstPost.id }
      assertTrue(updated.isLiked)
      assertEquals(VideoReactionKind.FIRE, updated.activeReaction)

      vm.openComments(firstPost.id)
      vm.insertMentionInComment("nova_pulse")
      vm.onCommentVoiceRecorded("file:///tmp/voice_note.m4a", 3400L)
      vm.onCommentImagePicked("content://media/picker/comment_photo.jpg")
      vm.submitComment()

      val comments = vm.uiState.value.activePostComments
      assertEquals(1, comments.size)
      val posted = comments.first()
      assertEquals("file:///tmp/voice_note.m4a", posted.voiceUri)
      assertEquals(3400L, posted.voiceDurationMs)
      assertEquals("content://media/picker/comment_photo.jpg", posted.imageUri)
      assertTrue(posted.mentions.contains("nova_pulse"))

      vm.toggleCommentLike(posted.commentId)
      assertEquals(1L, vm.uiState.value.activePostComments.first().likeCount)
    }

  @Test
  fun inboxViewModel_supportsFiltersGroupChatRenameAndRichMessages() =
    runTest(dispatcher) {
      val viewer = PublicUserProfile(documentId = "u_me", uid = "u_me", displayName = "Me", username = "me")
      val friend = PublicUserProfile(documentId = "u_fr", uid = "u_fr", displayName = "Aria", username = "aria_v", verified = true)
      val repo = InMemorySocialRepository(initialCreators = listOf(viewer, friend))
      val vm = InboxViewModel(socialRepository = repo, viewerProfileProvider = { viewer })

      vm.selectNotificationFilter(InboxNotificationFilter.LIKES)
      assertTrue(vm.uiState.value.filteredNotifications.all { it.type.equals(NotificationKind.LIKE.wireValue, ignoreCase = true) })

      vm.createGroupChat("Neon Squad", listOf(friend))
      val group = vm.uiState.value.selectedConversation!!
      assertTrue(group.isGroup)
      assertEquals("Neon Squad", group.groupName)

      vm.renameActiveGroup("Prism Squad")
      assertEquals("Prism Squad", vm.uiState.value.selectedConversation?.groupName)

      vm.sendRichMessage(
        text = "Voice check",
        messageType = MessageMediaType.VOICE,
        attachmentUri = "file:///tmp/msg.m4a",
        voiceDurationMs = 2100L,
      )
      vm.sendRichMessage(
        text = "Script.pdf",
        messageType = MessageMediaType.DOCUMENT,
        attachmentUri = "content://docs/script.pdf",
        attachmentName = "Script.pdf",
      )
      vm.sendRichMessage(
        text = "Video Call • 01:12",
        messageType = MessageMediaType.CALL,
      )

      val msgs = vm.uiState.value.activeThreadMessages
      assertTrue(msgs.any { it.messageType == MessageMediaType.VOICE.wireValue && it.voiceDurationMs == 2100L })
      assertTrue(msgs.any { it.messageType == MessageMediaType.DOCUMENT.wireValue && it.attachmentName == "Script.pdf" })
      assertTrue(msgs.any { it.messageType == MessageMediaType.CALL.wireValue })
    }

  @Test
  fun ownerAdminVerificationAndAppealWorkflowsUpdateUserProfileState() =
    runTest(dispatcher) {
      assertTrue(isOwnerAdminEmail("zorvexapk407@gmail.com"))
      assertTrue(isOwnerAdminEmail("  ZORVEXAPK407@GMAIL.COM "))
      assertFalse(isOwnerAdminEmail("creator@example.com"))

      val creator =
        PublicUserProfile(
          documentId = "u_100",
          uid = "u_100",
          displayName = "Creator Zero",
          username = "creator_zero",
          verified = false,
          accountStatus = "active",
        )
      val repo = InMemorySocialRepository(initialCreators = listOf(creator))

      val reqResult = repo.submitVerificationRequest(creator, "Creator", "Daily 8K editing tutorials")
      assertTrue(reqResult.isSuccess)
      val request = reqResult.getOrThrow()

      val approveVer = repo.reviewVerificationRequest(request, approved = true, reviewerEmail = "zorvexapk407@gmail.com", reviewNote = "Approved")
      assertTrue(approveVer.isSuccess)
      val updatedCreator = repo.observePublicCreators().first().first { it.uid == "u_100" }
      assertTrue(updatedCreator.verified)

      repo.moderateUserAccount(targetUid = "u_100", accountStatus = "suspended", reviewerEmail = "zorvexapk407@gmail.com")
      assertEquals("suspended", repo.observePublicCreators().first().first { it.uid == "u_100" }.accountStatus)

      val appeal = repo.submitAccountAppeal("u_100", "creator_zero", "zero@example.com", "Mistaken flag review").getOrThrow()
      repo.reviewAccountAppeal(appeal, approved = true, reviewerEmail = "zorvexapk407@gmail.com", decisionNote = "Reinstated")
      assertEquals("active", repo.observePublicCreators().first().first { it.uid == "u_100" }.accountStatus)
    }
}
