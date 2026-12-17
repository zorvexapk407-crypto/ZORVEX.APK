package com.example

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.social.InMemorySocialRepository
import com.example.domain.model.AdminAdCampaignRecord
import com.example.domain.model.AdminAdFormat
import com.example.domain.model.AdminBroadcastRecord
import com.example.domain.model.AdminBroadcastType
import com.example.domain.model.MAX_AD_DURATION_SECONDS
import com.example.domain.model.NotificationKind
import com.example.domain.model.OWNER_ADMIN_EMAIL
import com.example.domain.model.PublicUserProfile
import com.example.features.admin.AdminDashboardScreen
import com.example.features.admin.AdminTab
import com.example.features.admin.AdminViewModel
import com.example.features.inbox.InboxBubbleStyle
import com.example.features.inbox.InboxRouteScreen
import com.example.features.inbox.InboxSectionTab
import com.example.features.inbox.InboxThemeStyle
import com.example.features.inbox.InboxViewModel
import com.example.ui.theme.ZorvexTheme
import com.example.ui.theme.ZorvexThemeMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ZorvexInboxProAndAdminAdsTest {

  @get:Rule
  val composeRule = createComposeRule()

  private val dispatcher = UnconfinedTestDispatcher()
  private val ownerProfile =
    PublicUserProfile(
      documentId = "uid_owner",
      uid = "uid_owner",
      displayName = "ZORVEX Owner",
      username = "zorvex_owner",
      verified = true,
    )
  private val creatorProfile =
    PublicUserProfile(
      documentId = "uid_creator_1",
      uid = "uid_creator_1",
      displayName = "Nova Pulse",
      username = "nova_pulse",
    )

  @Before
  fun setUp() {
    Dispatchers.setMain(dispatcher)
  }

  @After
  fun tearDown() {
    Dispatchers.resetMain()
  }

  @Test
  fun inboxRouteScreen_opensFullScreenChatAnd3DotsProfessionalSettingsWithThemes() {
    val repo = InMemorySocialRepository(initialCreators = listOf(ownerProfile, creatorProfile))
    val inboxVm = InboxViewModel(socialRepository = repo, viewerProfileProvider = { creatorProfile })

    composeRule.setContent {
      ZorvexTheme(themeMode = ZorvexThemeMode.DARK) {
        val uiState by inboxVm.uiState.collectAsStateWithLifecycle()
        var themeId by remember { mutableStateOf(InboxThemeStyle.OBSIDIAN_CYAN.id) }
        var bubbleId by remember { mutableStateOf(InboxBubbleStyle.GLASS.id) }
        var readReceipts by remember { mutableStateOf(true) }
        var activeStatus by remember { mutableStateOf(true) }
        var soundFx by remember { mutableStateOf(true) }

        InboxRouteScreen(
          uiState = uiState,
          onQueryChange = inboxVm::updateSearchQuery,
          onOpenConversation = inboxVm::openConversationPreview,
          onDismissConversation = inboxVm::dismissConversationPreview,
          viewerUid = creatorProfile.uid,
          onSelectSection = inboxVm::selectSection,
          onMessageDraftChanged = inboxVm::onMessageDraftChanged,
          onSendMessage = inboxVm::sendMessageInActiveThread,
          inboxThemeId = themeId,
          inboxBubbleStyleId = bubbleId,
          inboxReadReceipts = readReceipts,
          inboxShowActiveStatus = activeStatus,
          inboxSoundEffects = soundFx,
          onSelectInboxTheme = { themeId = it },
          onSelectInboxBubbleStyle = { bubbleId = it },
          onUpdateInboxProSettings = { r, a, s ->
            if (r != null) readReceipts = r
            if (a != null) activeStatus = a
            if (s != null) soundFx = s
          },
        )
      }
    }

    // Open Pro Settings from main Inbox 3-dots menu
    composeRule.onNodeWithTag("inbox_main_more_button").assertIsDisplayed().performClick()
    composeRule.onNodeWithTag("inbox_professional_settings_sheet").assertIsDisplayed()
    composeRule.onNodeWithTag("inbox_theme_royal_violet").performClick()
    composeRule.onNodeWithText("Active theme: Royal Violet").assertIsDisplayed()
    composeRule.onNodeWithText("Close").performClick()

    // Open full-screen conversation thread
    composeRule.onNodeWithTag("inbox_conversation_conv_1").performClick()
    composeRule.onNodeWithTag("inbox_thread_sheet").assertIsDisplayed()
    composeRule.onNodeWithTag("inbox_thread_header").assertIsDisplayed()
    composeRule.onNodeWithTag("inbox_audio_call_button").assertIsDisplayed()
    composeRule.onNodeWithTag("inbox_video_call_button").assertIsDisplayed()
    composeRule.onNodeWithTag("inbox_thread_options_button").assertIsDisplayed().performClick()

    // Open Pro Settings from full-screen chat header 3-dots button and switch theme/bubble style
    composeRule.onNodeWithTag("inbox_professional_settings_sheet").assertIsDisplayed()
    composeRule.onNodeWithTag("inbox_theme_crimson_pulse").performClick()
    composeRule.onNodeWithTag("inbox_bubble_style_modern").performClick()
    composeRule.onNodeWithText("Active theme: Crimson Pulse").assertIsDisplayed()
  }

  @Test
  fun inboxRouteScreen_displaysAdminBroadcastKeysAndAllowsTaskClaiming() =
    runTest(dispatcher) {
      val repo = InMemorySocialRepository(initialCreators = listOf(ownerProfile, creatorProfile))
      repo.publishAdminBroadcast(
        senderProfile = ownerProfile,
        record =
          AdminBroadcastRecord(
            type = AdminBroadcastType.USER_TASK.wireValue,
            title = "Creator Challenge",
            message = "Upload an 8K reel today to unlock your creator key.",
            accessKey = "ZORVEX-8K-PRO",
            taskActionLabel = "Claim Bonus",
            rewardPoints = 250L,
            createdByEmail = OWNER_ADMIN_EMAIL,
          ),
      )

      val inboxVm = InboxViewModel(socialRepository = repo, viewerProfileProvider = { creatorProfile })
      inboxVm.selectSection(InboxSectionTab.NOTIFICATIONS)

      composeRule.setContent {
        ZorvexTheme(themeMode = ZorvexThemeMode.DARK) {
          val uiState by inboxVm.uiState.collectAsStateWithLifecycle()
          var claimedIds by remember { mutableStateOf(emptySet<String>()) }
          InboxRouteScreen(
            uiState = uiState,
            onQueryChange = inboxVm::updateSearchQuery,
            onOpenConversation = inboxVm::openConversationPreview,
            onDismissConversation = inboxVm::dismissConversationPreview,
            viewerUid = creatorProfile.uid,
            onSelectSection = inboxVm::selectSection,
            claimedTaskIds = claimedIds,
            onClaimAdminTask = { id -> claimedIds = claimedIds + id },
          )
        }
      }

      val broadcastId = repo.observeAdminBroadcasts().first().first().broadcastId
      composeRule.onNodeWithTag("inbox_admin_broadcast_$broadcastId").performScrollTo().assertIsDisplayed()
      composeRule.onNodeWithText("ZORVEX-8K-PRO", substring = true).performScrollTo().assertIsDisplayed()
      composeRule.onNodeWithTag("inbox_claim_task_$broadcastId").performScrollTo().performClick()
      composeRule.onNodeWithText("Task Completed").performScrollTo().assertIsDisplayed()
    }

  @Test
  fun adminRepositoryAndViewModel_dispatchBroadcastsAndEnforceMaxTwoMinuteAdLimit() =
    runTest(dispatcher) {
      val repo = InMemorySocialRepository(initialCreators = listOf(ownerProfile, creatorProfile))
      val adminVm =
        AdminViewModel(
          socialRepository = repo,
          reviewerEmail = OWNER_ADMIN_EMAIL,
          senderProfileProvider = { ownerProfile },
        )

      // 1. Dispatch Key Drop targeted at creatorProfile
      adminVm.publishBroadcast(
        type = AdminBroadcastType.KEY_DROP,
        title = "VIP Studio Key",
        message = "Activate your creator pass in settings.",
        accessKey = "ZRX-9901",
        targetUsername = "@nova_pulse",
      )

      val broadcasts = repo.observeAdminBroadcasts().first()
      assertEquals(1, broadcasts.size)
      assertEquals("ZRX-9901", broadcasts.first().accessKey)

      val deliveredNotices = repo.observeNotifications(creatorProfile.uid).first()
      assertTrue(deliveredNotices.any { it.type == NotificationKind.SYSTEM.wireValue && it.title == "VIP Studio Key" })

      // 2. Repository rejects any ad longer than 120 seconds (2 minutes)
      val rejectedResult =
        repo.publishAdminAdCampaign(
          AdminAdCampaignRecord(
            title = "Oversized Ad",
            headline = "Should fail validation",
            adFormat = AdminAdFormat.VIDEO_REEL.wireValue,
            durationSeconds = 180,
            createdByEmail = OWNER_ADMIN_EMAIL,
          ),
        )
      assertTrue(rejectedResult.isFailure)

      // 3. ViewModel clamps >120s requests down to strict MAX_AD_DURATION_SECONDS (120) and supports all formats
      AdminAdFormat.entries.forEach { format ->
        adminVm.publishAdCampaign(
          title = "Promo ${format.label}",
          headline = "ZORVEX showcase ${format.label}",
          format = format,
          mediaUrl = "https://zorvex.app/media.mp4",
          ctaLabel = "Open",
          ctaUrl = "https://zorvex.app",
          durationSeconds = 240,
        )
      }

      val ads = repo.observeAdminAdCampaigns().first()
      assertEquals(AdminAdFormat.entries.size, ads.size)
      assertTrue(ads.all { it.durationSeconds in 5..MAX_AD_DURATION_SECONDS })
      assertTrue(ads.all { it.durationSeconds == 120 })
    }

  @Test
  fun adminDashboardScreen_allowsPublishingBroadcastsAndTwoMinuteAds() {
    val repo = InMemorySocialRepository(initialCreators = listOf(ownerProfile, creatorProfile))
    val adminVm =
      AdminViewModel(
        socialRepository = repo,
        reviewerEmail = OWNER_ADMIN_EMAIL,
        senderProfileProvider = { ownerProfile },
        initialTab = AdminTab.NOTIFICATIONS_TASKS,
      )

    composeRule.setContent {
      ZorvexTheme(themeMode = ZorvexThemeMode.DARK) {
        val state by adminVm.uiState.collectAsStateWithLifecycle()
        AdminDashboardScreen(
          uiState = state,
          ownerEmail = OWNER_ADMIN_EMAIL,
          onSelectTab = adminVm::selectTab,
          onReviewVerification = { _, _ -> },
          onReviewAppeal = { _, _ -> },
          onToggleUserVerified = {},
          onToggleUserSuspended = {},
          onDismissNotice = adminVm::dismissNotice,
          onNavigateBack = {},
          onPublishBroadcast = adminVm::publishBroadcast,
          onDeactivateBroadcast = adminVm::deactivateBroadcast,
          onPublishAd = adminVm::publishAdCampaign,
          onToggleAdActive = adminVm::toggleAdActive,
          onDeleteAd = adminVm::deleteAdCampaign,
        )
      }
    }

    composeRule.onNodeWithTag("admin_tabs_row").performScrollToIndex(5)
    composeRule.onNodeWithTag("admin_tab_alerts_tasks").assertIsDisplayed().performClick()
    composeRule.onNodeWithTag("admin_broadcast_composer").performScrollTo().assertIsDisplayed()

    composeRule.onNodeWithTag("admin_broadcast_title_input").performScrollTo().performTextInput("System Maintenance")
    composeRule.onNodeWithTag("admin_broadcast_message_input").performScrollTo().performTextInput("Zero downtime upgrade complete.")
    composeRule.onNodeWithTag("admin_publish_broadcast_button").performScrollTo().performClick()
    composeRule.onNodeWithTag("admin_lazy_list").performScrollToNode(hasText("System Maintenance"))
    composeRule.onNodeWithText("System Maintenance").assertIsDisplayed()

    // Switch back to header and open Ads Manager to test strict 2-minute (120s) preset
    composeRule.onNodeWithTag("admin_lazy_list").performScrollToIndex(0)
    composeRule.onNodeWithTag("admin_tabs_row").performScrollToIndex(6)
    composeRule.onNodeWithTag("admin_tab_ads").assertIsDisplayed().performClick()
    composeRule.onNodeWithTag("admin_lazy_list").performScrollToIndex(1)
    composeRule.onNodeWithTag("admin_ad_composer").assertIsDisplayed()
    composeRule.onNodeWithTag("admin_ad_format_interstitial").performScrollTo().performClick()
    composeRule.onNodeWithTag("admin_ad_preset_120s").performScrollTo().performClick()
    composeRule.onNodeWithTag("admin_ad_duration_label").performScrollTo().assertTextContains("02:00 (120s)", substring = true)
    composeRule.onNodeWithTag("admin_ad_title_input").performScrollTo().performTextInput("ZORVEX Creators Launch")
    composeRule.onNodeWithTag("admin_ad_headline_input").performScrollTo().performTextInput("Unlock Neon Filters & 8K Capture")
    composeRule.onNodeWithTag("admin_publish_ad_button").performScrollTo().performClick()
    composeRule.onNodeWithTag("admin_lazy_list").performScrollToNode(hasText("ZORVEX Creators Launch"))
    composeRule.onNodeWithText("ZORVEX Creators Launch").assertIsDisplayed()
  }
}
