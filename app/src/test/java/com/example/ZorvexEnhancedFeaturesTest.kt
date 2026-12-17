package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToNode
import com.example.core.validation.HashtagAnalytics
import com.example.data.social.InMemorySocialRepository
import com.example.domain.model.AuthAccountSnapshot
import com.example.domain.model.PrivateUserAccount
import com.example.domain.model.PublicUserProfile
import com.example.domain.model.PublishAudience
import com.example.domain.model.RelationshipStatusKind
import com.example.domain.model.SelectedVideoSource
import com.example.domain.model.UserSessionState
import com.example.domain.model.VideoDraft
import com.example.domain.model.VideoEditSpec
import com.example.domain.model.VideoPostRecord
import com.example.domain.repository.VideoDraftRepository
import com.example.features.auth.AuthFormState
import com.example.features.auth.AuthScreenContent
import com.example.features.profile.CountryThemeRegistry
import com.example.features.profile.HolographicProfileCard
import com.example.features.profile.countryFlagEmoji
import com.example.features.settings.SettingsRouteScreen
import com.example.features.upload.editor.EditorToolTab
import com.example.features.upload.editor.VideoEditorViewModel
import com.example.features.upload.editor.VideoProcessor
import com.example.ui.theme.ZorvexTheme
import com.example.ui.theme.ZorvexThemeMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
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
class ZorvexEnhancedFeaturesUnitTest {

  private val dispatcher = StandardTestDispatcher()

  @Before
  fun setUp() {
    Dispatchers.setMain(dispatcher)
  }

  @After
  fun tearDown() {
    Dispatchers.resetMain()
  }

  @Test
  fun hashtagAnalytics_formatsCountsAndIncludesRoxanaTrendingTag() {
    val stats = HashtagAnalytics.computeStats(emptyList())
    val roxana = stats.firstOrNull { it.tag == "roxana" }
    assertTrue("Expected #roxana in hashtag stats", roxana != null)
    assertEquals("100.0K", HashtagAnalytics.formatCompactCount(100_000L))
    assertEquals("1.2M", HashtagAnalytics.formatCompactCount(1_200_000L))
  }

  @Test
  fun countryRegistry_exposesAllIsoCountriesWithFlags() {
    assertTrue(CountryThemeRegistry.supportedCountries.size > 200)
    assertEquals("🇵🇰", countryFlagEmoji("PK"))
    assertEquals("🇺🇸", countryFlagEmoji("US"))
    assertTrue(CountryThemeRegistry.findByCode("JP")?.flagEmoji == "🇯🇵")
  }

  @Test
  fun photoDraft_isDetectedAndDefaultsEditorToFiltersTab() =
    runTest(dispatcher) {
      val draftRepo = SimpleDraftRepo()
      val editorVm = VideoEditorViewModel(draftRepo, NoopProcessor())
      val photoSource =
        SelectedVideoSource(
          uriString = "file:///tmp/frame.jpg",
          displayName = "frame.jpg",
          durationMs = 5_000L,
          width = 1080,
          height = 1920,
          mimeType = "image/jpeg",
        )
      assertTrue(
        VideoDraft(
          draftId = "p1",
          ownerUid = "u1",
          sourceUri = photoSource.uriString,
          sourceDisplayName = "frame.jpg",
          durationMs = 5_000L,
          width = 1080,
          height = 1920,
          mimeType = "image/jpeg",
        ).isPhotoDraft,
      )
      editorVm.openNewSource("u1", photoSource, initialFilterId = "cyber_cyan")
      advanceUntilIdle()
      assertEquals(EditorToolTab.FILTERS, editorVm.uiState.value.activeToolTab)
      assertEquals("cyber_cyan", editorVm.uiState.value.draft?.editSpec?.selectedFilterId)
    }

  @Test
  fun moderationReports_canBeSubmittedResolvedWithPostDeleteAndUserSuspend() =
    runTest(dispatcher) {
      val targetUser = PublicUserProfile(uid = "creator_1", username = "lyra", displayName = "Lyra")
      val targetPost =
        VideoPostRecord(
          postId = "post_1",
          ownerUid = "creator_1",
          creatorDisplayName = "Lyra",
          creatorUsername = "lyra",
          title = "Test Video",
          audience = PublishAudience.PUBLIC.wireValue,
        )
      val repo =
        InMemorySocialRepository(
          initialCreators = listOf(targetUser),
          initialPosts = listOf(targetPost),
        )
      val reporter = PublicUserProfile(uid = "reporter_1", username = "aria", displayName = "Aria")

      val reportRes =
        repo.submitModerationReport(
          reporter = reporter,
          targetType = "post",
          targetPostId = targetPost.postId,
          targetUserUid = targetPost.ownerUid,
          targetUsername = targetPost.creatorUsername,
          reason = "Spam or scam",
          details = "Test report",
        )
      assertTrue(reportRes.isSuccess)
      val report = repo.observeModerationReportsForAdmin().first().first()
      assertEquals("pending", report.status)

      val resolveRes =
        repo.resolveModerationReport(
          report = report,
          dismiss = false,
          deleteTargetPost = true,
          suspendTargetUser = true,
          reviewerEmail = "zorvexapk407@gmail.com",
          resolutionNote = "Removed policy violation",
        )
      assertTrue(resolveRes.isSuccess)
      val afterPosts = repo.observePublicPosts().first()
      assertFalse(afterPosts.any { it.postId == targetPost.postId })
      val updatedReport = repo.observeModerationReportsForAdmin().first().first()
      assertEquals("resolved", updatedReport.status)
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ZorvexEnhancedProfileUiTest {

  @get:Rule val composeTestRule = createComposeRule()

  @Test
  fun holographicProfileCard_displaysAnimatedRelationshipPillAndCountryFlag() {
    val profile =
      PublicUserProfile(
        uid = "u_1",
        displayName = "Zayan",
        username = "zayan_fx",
        countryCode = "PK",
        relationshipStatus = RelationshipStatusKind.COUPLE.wireValue,
        relationshipPartnerUid = "u_2",
        relationshipPartnerName = "Lyra",
        relationshipPartnerUsername = "lyra_studio",
      )
    composeTestRule.setContent {
      ZorvexTheme(themeMode = ZorvexThemeMode.DARK) {
        HolographicProfileCard(
          profile = profile,
          countryLabel = "Pakistan",
          countryOption = CountryThemeRegistry.findByCode("PK"),
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("profile_relationship_pill").assertIsDisplayed()
    composeTestRule.onNodeWithTag("profile_couple_self_avatar").assertIsDisplayed()
    composeTestRule.onNodeWithTag("profile_partner_avatar").assertIsDisplayed()
    composeTestRule.onNodeWithText("Couple", substring = true).assertIsDisplayed()
    assertTrue(composeTestRule.onAllNodesWithText("Lyra", substring = true).fetchSemanticsNodes().isNotEmpty())
    assertTrue(composeTestRule.onAllNodesWithText("Zayan", substring = true).fetchSemanticsNodes().isNotEmpty())
    composeTestRule.onNodeWithText("🇵🇰").assertIsDisplayed()
  }

  @Test
  fun authScreen_rendersGmailOnlyLoginWithoutPasswordInputs() {
    composeTestRule.setContent {
      ZorvexTheme(themeMode = ZorvexThemeMode.DARK) {
        AuthScreenContent(
          formState = AuthFormState(),
          sessionState = UserSessionState.Unauthenticated,
          sessionError = null,
          onDisplayNameChanged = {},
          onUsernameChanged = {},
          onBioChanged = {},
          onCountryCodeChanged = {},
          onGoogleSignInClick = {},
          onCheckUsername = {},
          onCompleteRegistration = {},
          onSignOut = {},
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("auth_card").assertIsDisplayed()
    composeTestRule.onNodeWithTag("google_sign_in_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("auth_email_input").assertDoesNotExist()
    composeTestRule.onNodeWithTag("auth_password_input").assertDoesNotExist()
    composeTestRule.onNodeWithTag("auth_tab_login").assertDoesNotExist()
  }

  @Test
  fun settingsScreen_rendersProfileSummaryCardAndOrganizedSections() {
    val profile =
      PublicUserProfile(
        uid = "u_99",
        displayName = "Aria",
        username = "aria_studio",
        countryCode = "PK",
        verified = true,
      )
    val account =
      AuthAccountSnapshot(
        uid = "u_99",
        email = "aria@gmail.com",
        displayName = "Aria",
        photoUrl = "",
        isEmailVerified = true,
      )
    val session =
      UserSessionState.Authenticated(
        account = account,
        profile = profile,
        privateAccount = PrivateUserAccount(uid = "u_99", email = "aria@gmail.com"),
      )

    composeTestRule.setContent {
      ZorvexTheme(themeMode = ZorvexThemeMode.DARK) {
        SettingsRouteScreen(
          sessionState = session,
          currentThemeMode = ZorvexThemeMode.DARK,
          onSelectThemeMode = {},
          onSignOut = {},
          onNavigateBack = {},
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("settings_profile_summary_card").assertIsDisplayed()
    composeTestRule.onNodeWithTag("settings_edit_profile_button").assertIsDisplayed()
    composeTestRule.onNodeWithText("Profile & Verification").assertIsDisplayed()
    composeTestRule.onNodeWithTag("settings_lazy_list").performScrollToNode(hasText("Privacy & Security"))
    composeTestRule.onNodeWithText("Privacy & Security").assertIsDisplayed()
  }
}

private class SimpleDraftRepo : VideoDraftRepository {
  private val flow = MutableStateFlow<List<VideoDraft>>(emptyList())
  override fun observeDraftsForOwner(ownerUid: String): Flow<List<VideoDraft>> =
    flow.map { list -> list.filter { it.ownerUid == ownerUid } }
  override suspend fun getDraftById(draftId: String): VideoDraft? = flow.value.firstOrNull { it.draftId == draftId }
  override suspend fun saveDraft(draft: VideoDraft): Result<VideoDraft> {
    flow.value = listOf(draft) + flow.value.filterNot { it.draftId == draft.draftId }
    return Result.success(draft)
  }
  override suspend fun deleteDraft(draftId: String): Result<Unit> = Result.success(Unit)
  override fun isMediaUriReadable(uriString: String): Boolean = true
}

private class NoopProcessor : VideoProcessor {
  override suspend fun inspectVideoMetadata(uriString: String, fromCamera: Boolean) =
    Result.success(SelectedVideoSource(uriString, "clip.mp4", 5_000L, 1080, 1920, "video/mp4", fromCamera))
  override suspend fun extractTimelineThumbnails(uriString: String, durationMs: Long, frameCount: Int) =
    emptyList<android.graphics.Bitmap>()
  override fun startExport(
    sourceUri: String,
    durationMs: Long,
    sourceWidth: Int,
    sourceHeight: Int,
    editSpec: VideoEditSpec,
    onStateChanged: (com.example.domain.model.VideoExportState) -> Unit,
  ) = Unit
  override fun cancelExport() = Unit
}
