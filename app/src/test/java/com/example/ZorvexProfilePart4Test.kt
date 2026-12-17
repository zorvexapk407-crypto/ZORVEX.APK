package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ApplicationProvider
import com.example.app.DefaultAppContainer
import com.example.app.ZorvexApp
import com.example.data.remote.SupabaseMediaStoragePlaceholder
import com.example.domain.model.AuthAccountSnapshot
import com.example.domain.model.CollectionVisibility
import com.example.domain.model.FollowerListVisibility
import com.example.domain.model.PrivateUserAccount
import com.example.domain.model.ProfileVisibility
import com.example.domain.model.PublicUserProfile
import com.example.domain.model.UserSessionState
import com.example.domain.repository.MediaStorageAvailability
import com.example.domain.repository.MediaUploadKind
import com.example.features.auth.UsernameAvailabilityState
import com.example.features.profile.ProfileEditorScreen
import com.example.features.profile.ProfileLevelCalculator
import com.example.features.profile.ProfileLoadState
import com.example.features.profile.ProfileRouteScreen
import com.example.features.profile.ProfileScreenUiState
import com.example.features.profile.ProfileTab
import com.example.features.profile.ProfileViewModel
import com.example.navigation.ZorvexDestination
import com.example.ui.theme.ZorvexTheme
import com.example.ui.theme.ZorvexThemeMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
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
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
class ZorvexProfilePart4UnitTest {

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
  fun levelCalculator_evaluatesAuthoritativeThresholdsCorrectly() {
    val lvl1 = ProfileLevelCalculator.evaluate(followersCount = 0L, likesCount = 0L)
    assertEquals(1, lvl1.currentLevel)
    assertEquals(2, lvl1.nextLevel)
    assertEquals(100L, lvl1.nextFollowersTarget)
    assertEquals(1_000L, lvl1.nextLikesTarget)

    // Reaching only followers (not likes) keeps user at Level 1
    val partial = ProfileLevelCalculator.evaluate(followersCount = 250L, likesCount = 999L)
    assertEquals(1, partial.currentLevel)

    // Reaching both 100 followers and 1,000 likes unlocks Level 2
    val lvl2 = ProfileLevelCalculator.evaluate(followersCount = 100L, likesCount = 1_000L)
    assertEquals(2, lvl2.currentLevel)
    assertEquals(3, lvl2.nextLevel)
  }

  @Test
  fun mediaStoragePlaceholder_honestlyReportsNotConfiguredWithoutFakingUpload() =
    runTest(testDispatcher) {
      val storage = SupabaseMediaStoragePlaceholder()
      assertEquals(MediaStorageAvailability.NotConfigured, storage.availability())

      val result = storage.uploadProfileMedia("uid_123", MediaUploadKind.PROFILE_AVATAR, "content://mock/1.jpg")
      assertTrue(result.isFailure)
    }

  @Test
  fun profileViewModel_validatesEditsChecksUsernameEnforcesOwnershipAndPreservesProtectedFields() =
    runTest(testDispatcher) {
      val repo = FakeUserProfileRepository()
      repo.takenUsernames.add("taken_handle")
      val initialProfile =
        PublicUserProfile(
          documentId = "uid_123",
          uid = "uid_123",
          displayName = "Nova",
          username = "nova_creator",
          bio = "Original bio",
          countryCode = "US",
          profileImageUrl = "https://cdn.example.com/avatar.jpg",
          coverImageUrl = "https://cdn.example.com/cover.jpg",
          followersCount = 42L,
          followingCount = 18L,
          likesCount = 310L,
          verified = false,
        )
      repo.seedAuthenticatedProfile(
        profile = initialProfile,
        privateAccount = PrivateUserAccount(documentId = "account", uid = "uid_123", email = "nova@zorvex.app", countryCode = "US"),
      )

      val vm = ProfileViewModel(repo, SupabaseMediaStoragePlaceholder())
      vm.startEditing(initialProfile, "US")

      // Ownership rejection when non-owner tries to save
      vm.saveProfile(authenticatedUid = "intruder_999", existingProfile = initialProfile)
      assertNotNull(vm.uiState.value.editor.saveError)

      // Validation rejects insecure http:// URL and blank display name
      vm.onDisplayNameChanged("")
      vm.onProfileImageUrlChanged("http://insecure.example.com/a.jpg")
      vm.saveProfile(authenticatedUid = "uid_123", existingProfile = initialProfile)
      assertNotNull(vm.uiState.value.editor.displayNameError)
      assertNotNull(vm.uiState.value.editor.profileImageUrlError)

      // Check taken username vs available username
      vm.onDisplayNameChanged("Nova Prime")
      vm.onProfileImageUrlChanged("https://cdn.example.com/avatar2.jpg")
      vm.onUsernameChanged("taken_handle")
      vm.checkUsernameAvailability("nova_creator")
      advanceUntilIdle()
      assertEquals(UsernameAvailabilityState.TAKEN, vm.uiState.value.editor.usernameAvailability)
      assertNotNull(vm.uiState.value.editor.usernameError)

      // Cannot save taken handle
      vm.saveProfile(authenticatedUid = "uid_123", existingProfile = initialProfile)
      advanceUntilIdle()
      assertFalse(vm.uiState.value.editor.isSaving)
      assertNotNull(vm.uiState.value.editor.saveError)

      // Switch to available username + country + privacy and save successfully
      vm.onUsernameChanged("nova_prime")
      vm.checkUsernameAvailability("nova_creator")
      advanceUntilIdle()
      assertEquals(UsernameAvailabilityState.AVAILABLE, vm.uiState.value.editor.usernameAvailability)
      vm.onCountryCodeChanged("JP")
      vm.onProfileVisibilityChanged(ProfileVisibility.PRIVATE)
      vm.onFollowerListVisibilityChanged(FollowerListVisibility.FOLLOWERS)
      vm.onSavedContentVisibilityChanged(CollectionVisibility.PRIVATE)
      vm.onLikedContentVisibilityChanged(CollectionVisibility.PUBLIC)

      var callbackFired = false
      vm.saveProfile(authenticatedUid = "uid_123", existingProfile = initialProfile) {
        callbackFired = true
      }
      advanceUntilIdle()

      assertTrue(callbackFired)
      assertNull(vm.uiState.value.editor.saveError)
      val saved = repo.observePublicProfile("uid_123").first()!!
      assertEquals("Nova Prime", saved.displayName)
      assertEquals("nova_prime", saved.username)
      assertEquals("Original bio", saved.bio) // Unchanged field preserved
      assertEquals("JP", saved.countryCode)
      assertEquals("https://cdn.example.com/avatar2.jpg", saved.profileImageUrl)
      assertEquals("https://cdn.example.com/cover.jpg", saved.coverImageUrl) // Unchanged field preserved
      assertEquals(ProfileVisibility.PRIVATE, saved.resolvedProfileVisibility())
      assertEquals(FollowerListVisibility.FOLLOWERS, saved.resolvedFollowerListVisibility())
      assertEquals(CollectionVisibility.PRIVATE, saved.resolvedSavedContentVisibility())
      assertEquals(CollectionVisibility.PUBLIC, saved.resolvedLikedContentVisibility())
      // Protected backend fields NEVER altered by profile editor or country choice
      assertEquals(42L, saved.followersCount)
      assertEquals(18L, saved.followingCount)
      assertEquals(310L, saved.likesCount)
      assertFalse(saved.verified)
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ZorvexProfilePart4UiTest {

  @get:Rule val composeTestRule = createComposeRule()

  @Test
  fun profileScreen_hidesVerifiedBadgeWhenUnverifiedAndShowsThreeTabsAndLevelCard() {
    val unverifiedProfile =
      PublicUserProfile(
        documentId = "uid_123",
        uid = "uid_123",
        displayName = "Nova",
        username = "nova_creator",
        bio = "Liquid glass creator",
        countryCode = "US",
        followersCount = 24L,
        followingCount = 12L,
        likesCount = 180L,
        verified = false,
      )
    val session =
      UserSessionState.Authenticated(
        account = AuthAccountSnapshot("uid_123", "nova@zorvex.app", "Nova", "", true),
        profile = unverifiedProfile,
        privateAccount = PrivateUserAccount("account", "uid_123", "nova@zorvex.app", "US"),
      )

    composeTestRule.setContent {
      ZorvexTheme(themeMode = ZorvexThemeMode.DARK) {
        ProfileRouteScreen(
          sessionState = session,
          uiState = ProfileScreenUiState(activeTab = ProfileTab.VIDEOS),
          loadState = ProfileLoadState.Ready(unverifiedProfile),
          onSelectTab = {},
          onEditProfile = {},
          onOpenSettings = {},
        )
      }
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("holographic_profile_card").assertIsDisplayed()
    composeTestRule.onNodeWithText("Nova").assertIsDisplayed()
    composeTestRule.onNodeWithText("@nova_creator").assertIsDisplayed()
    composeTestRule.onNodeWithTag("profile_verified_badge").assertDoesNotExist()

    composeTestRule.onNodeWithTag("profile_lazy_list").performScrollToNode(hasTestTag("profile_level_card"))
    composeTestRule.onNodeWithTag("profile_level_card").assertIsDisplayed()
    composeTestRule.onNodeWithText("LEVEL 1 • Initiate").assertIsDisplayed()

    composeTestRule.onNodeWithTag("profile_lazy_list").performScrollToNode(hasTestTag("profile_tab_videos"))
    composeTestRule.onNodeWithTag("profile_tab_videos").assertIsDisplayed()
    composeTestRule.onNodeWithTag("profile_tab_saved").assertIsDisplayed()
    composeTestRule.onNodeWithTag("profile_tab_liked").assertIsDisplayed()
  }

  @Test
  fun profileScreen_showsCountryVerifiedBadgeOnlyWhenBackendVerifiedTrue() {
    val verifiedProfile =
      PublicUserProfile(
        documentId = "uid_999",
        uid = "uid_999",
        displayName = "Kairo",
        username = "kairo_verified",
        countryCode = "JP",
        followersCount = 1_500L,
        likesCount = 12_000L,
        verified = true,
      )
    val session =
      UserSessionState.Authenticated(
        account = AuthAccountSnapshot("uid_999", "kairo@zorvex.app", "Kairo", "", true),
        profile = verifiedProfile,
        privateAccount = PrivateUserAccount("account", "uid_999", "kairo@zorvex.app", "JP"),
      )

    composeTestRule.setContent {
      ZorvexTheme(themeMode = ZorvexThemeMode.DARK) {
        ProfileRouteScreen(
          sessionState = session,
          uiState = ProfileScreenUiState(),
          loadState = ProfileLoadState.Ready(verifiedProfile),
          onSelectTab = {},
          onEditProfile = {},
          onOpenSettings = {},
        )
      }
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("profile_verified_badge").assertIsDisplayed()
    composeTestRule.onNodeWithTag("profile_lazy_list").performScrollToNode(hasTestTag("profile_level_title"))
    composeTestRule.onNodeWithText("LEVEL 3 • Prism Creator").assertIsDisplayed()
  }

  @Test
  fun navHost_navigatesFromProfileToEditorUpdatesLivePreviewAndSaves() {
    val context = ApplicationProvider.getApplicationContext<android.content.Context>()
    val fakeAuth = FakeAuthRepository()
    val fakeProfile = FakeUserProfileRepository()
    val container =
      DefaultAppContainer(
        context = context,
        authRepositoryOverride = fakeAuth,
        userProfileRepositoryOverride = fakeProfile,
      )
    lateinit var navController: NavHostController

    composeTestRule.setContent {
      navController = rememberNavController()
      ZorvexApp(appContainer = container, navController = navController)
    }
    composeTestRule.waitForIdle()
    composeTestRule.runOnUiThread { navController.navigate(ZorvexDestination.Auth.route) }
    composeTestRule.waitForIdle()

    runBlocking { fakeAuth.signInWithGoogleIdToken("test_token") }
    fakeProfile.seedAuthenticatedProfile(
      profile =
        PublicUserProfile(
          documentId = "uid_123",
          uid = "uid_123",
          displayName = "Nova",
          username = "nova_creator",
          countryCode = "US",
        ),
      privateAccount =
        PrivateUserAccount(
          documentId = "account",
          uid = "uid_123",
          email = "nova@zorvex.app",
          countryCode = "US",
        ),
    )
    composeTestRule.waitForIdle()

    // Navigate to Profile tab
    composeTestRule.onNodeWithTag("nav_tab_profile").performClick()
    composeTestRule.waitForIdle()
    assertEquals(ZorvexDestination.Profile.route, navController.currentBackStackEntry?.destination?.route)

    // Tap Edit Profile -> opens ProfileEditor
    composeTestRule.onNodeWithTag("profile_lazy_list").performScrollToNode(hasTestTag("edit_profile_button"))
    composeTestRule.onNodeWithTag("edit_profile_button").performClick()
    composeTestRule.waitForIdle()
    assertEquals(ZorvexDestination.ProfileEditor.route, navController.currentBackStackEntry?.destination?.route)
    composeTestRule.onNodeWithTag("profile_editor_screen").assertIsDisplayed()

    // Edit display name and check Live Preview updates
    composeTestRule.onNodeWithTag("profile_editor_lazy_list")
      .performScrollToNode(hasTestTag("profile_editor_display_name_field"))
    composeTestRule.onNodeWithTag("profile_editor_display_name_field").performTextClearance()
    composeTestRule.onNodeWithTag("profile_editor_display_name_field").performTextInput("Nova Sterling")
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("profile_editor_lazy_list")
      .performScrollToNode(hasTestTag("profile_display_name"))
    composeTestRule.onNodeWithTag("profile_display_name").assertTextEquals("Nova Sterling")

    // Save changes -> returns to Profile with updated display name
    composeTestRule.onNodeWithTag("profile_editor_lazy_list")
      .performScrollToNode(hasTestTag("profile_editor_save_button"))
    composeTestRule.onNodeWithTag("profile_editor_save_button").performClick()
    composeTestRule.waitUntil(timeoutMillis = 5_000L) {
      navController.currentBackStackEntry?.destination?.route == ZorvexDestination.Profile.route
    }
    composeTestRule.onNodeWithTag("profile_route_screen").assertIsDisplayed()
    composeTestRule.onNodeWithTag("profile_lazy_list")
      .performScrollToNode(hasTestTag("profile_display_name"))
    composeTestRule.onNodeWithTag("profile_display_name").assertTextEquals("Nova Sterling")
  }
}
