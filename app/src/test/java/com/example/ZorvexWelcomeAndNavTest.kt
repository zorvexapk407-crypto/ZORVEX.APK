package com.example

import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ApplicationProvider
import com.example.app.DefaultAppContainer
import com.example.app.ZorvexApp
import com.example.domain.model.PrivateUserAccount
import com.example.domain.model.PublicUserProfile
import com.example.navigation.ZorvexDestination
import com.example.ui.theme.ZorvexTheme
import com.example.ui.theme.ZorvexThemeMode
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ZorvexWelcomeLaunchTest {

  @get:Rule val composeTestRule = createAndroidComposeRule<MainActivity>()

  @Test
  fun mainActivity_launchesWelcomeScreenWithWordmarkTaglineAndLoader() {
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("welcome_screen").assertIsDisplayed()
    composeTestRule.onNodeWithTag("zorvex_wordmark").assertIsDisplayed()
    composeTestRule.onNodeWithTag("zorvex_tagline").assertIsDisplayed()
    composeTestRule.onNodeWithText("BEYOND SOCIAL. BEYOND ORDINARY.").assertIsDisplayed()
    composeTestRule.onNodeWithTag("prism_loading_indicator").assertIsDisplayed()
    composeTestRule.onNodeWithTag("stage_header_pill").assertIsDisplayed()
  }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ZorvexNavigationFoundationTest {

  @get:Rule val composeTestRule = createComposeRule()

  @Test
  fun navHost_enforcesAuthGatingAndNavigatesAllFiveTabsAndSettingsLogout() {
    val context = ApplicationProvider.getApplicationContext<android.content.Context>()
    val fakeAuth = FakeAuthRepository()
    val fakeProfile = FakeUserProfileRepository()
    val testContainer =
      DefaultAppContainer(
        context = context,
        authRepositoryOverride = fakeAuth,
        userProfileRepositoryOverride = fakeProfile,
      )
    lateinit var navController: NavHostController
    var backPressedDispatcher: androidx.activity.OnBackPressedDispatcher? = null

    composeTestRule.setContent {
      navController = rememberNavController()
      backPressedDispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
      ZorvexApp(appContainer = testContainer, navController = navController)
    }
    composeTestRule.waitForIdle()

    assertEquals(
      ZorvexDestination.Welcome.route,
      navController.currentBackStackEntry?.destination?.route,
    )

    // Unauthenticated user navigating to Auth sees Login/Register + Google Sign-In
    composeTestRule.runOnUiThread { navController.navigate(ZorvexDestination.Auth.route) }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("auth_screen").assertIsDisplayed()
    composeTestRule.onNodeWithTag("google_sign_in_button").assertIsDisplayed()

    // Unauthenticated user attempting protected Home route is gated to Auth
    composeTestRule.runOnUiThread { navController.navigate(ZorvexDestination.Home.route) }
    composeTestRule.waitForIdle()
    assertEquals(
      ZorvexDestination.Auth.route,
      navController.currentBackStackEntry?.destination?.route,
    )

    // Authenticate session and verify Home feed + 5-tab bottom bar render
    runBlocking { fakeAuth.signInWithGoogleIdToken("test_token") }
    fakeProfile.seedAuthenticatedProfile(
      profile =
        PublicUserProfile(
          documentId = "uid_123",
          uid = "uid_123",
          displayName = "Nova",
          username = "nova_creator",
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

    assertEquals(
      ZorvexDestination.Home.route,
      navController.currentBackStackEntry?.destination?.route,
    )
    composeTestRule.onNodeWithTag("home_route_screen").assertIsDisplayed()
    composeTestRule.onNodeWithTag("zorvex_bottom_bar").assertIsDisplayed()
    composeTestRule.onNodeWithTag("home_tab_for_you").assertIsDisplayed()
    composeTestRule.onNodeWithTag("home_tab_following").assertIsDisplayed()
    composeTestRule.onNodeWithTag("home_trending_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("feed_action_like").assertIsDisplayed()

    // Duplicate click on Home keeps single destination on Home
    composeTestRule.onNodeWithTag("nav_tab_home").performClick()
    composeTestRule.waitForIdle()
    assertEquals(ZorvexDestination.Home.route, navController.currentBackStackEntry?.destination?.route)

    // Navigate to Discover, filter search, clear search, and verify system Back returns to Home
    composeTestRule.onNodeWithTag("nav_tab_discover").performClick()
    composeTestRule.waitForIdle()
    assertEquals(ZorvexDestination.Discover.route, navController.currentBackStackEntry?.destination?.route)
    composeTestRule.onNodeWithTag("discover_route_screen").assertIsDisplayed()
    composeTestRule.onNodeWithTag("discover_search_field").performTextInput("Lyra")
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("discover_search_clear").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.runOnUiThread { backPressedDispatcher?.onBackPressed() }
    composeTestRule.waitForIdle()
    assertEquals(ZorvexDestination.Home.route, navController.currentBackStackEntry?.destination?.route)

    // Clicking + opens Camera Studio directly, with Drafts Hub accessible from Camera Studio
    composeTestRule.onNodeWithTag("nav_tab_upload").performClick()
    composeTestRule.waitForIdle()
    assertEquals(ZorvexDestination.CameraStudio.route, navController.currentBackStackEntry?.destination?.route)
    composeTestRule.onNodeWithTag("camera_studio_screen").assertIsDisplayed()
    composeTestRule.onNodeWithTag("camera_drafts_hub_button").performClick()
    composeTestRule.waitForIdle()
    assertEquals(ZorvexDestination.Upload.route, navController.currentBackStackEntry?.destination?.route)
    composeTestRule.onNodeWithTag("upload_route_screen").assertIsDisplayed()
    composeTestRule.onNodeWithTag("upload_camera_card").assertIsDisplayed()
    composeTestRule.onNodeWithTag("upload_lazy_list").performScrollToNode(hasTestTag("upload_gallery_card"))
    composeTestRule.onNodeWithTag("upload_gallery_card").assertIsDisplayed()
    composeTestRule.onNodeWithTag("upload_lazy_list").performScrollToNode(hasTestTag("upload_editor_card"))
    composeTestRule.onNodeWithTag("upload_editor_card").assertIsDisplayed()
    composeTestRule.onNodeWithTag("upload_lazy_list").performScrollToNode(hasTestTag("upload_drafts_empty_state"))
    composeTestRule.onNodeWithTag("upload_drafts_empty_state").assertIsDisplayed()
    composeTestRule.runOnUiThread { backPressedDispatcher?.onBackPressed() }
    composeTestRule.waitForIdle()
    assertEquals(ZorvexDestination.CameraStudio.route, navController.currentBackStackEntry?.destination?.route)
    composeTestRule.runOnUiThread { backPressedDispatcher?.onBackPressed() }
    composeTestRule.waitForIdle()
    assertEquals(ZorvexDestination.Home.route, navController.currentBackStackEntry?.destination?.route)

    // Navigate to Inbox and verify conversation list & search
    composeTestRule.onNodeWithTag("nav_tab_inbox").performClick()
    composeTestRule.waitForIdle()
    assertEquals(ZorvexDestination.Inbox.route, navController.currentBackStackEntry?.destination?.route)
    composeTestRule.onNodeWithTag("inbox_route_screen").assertIsDisplayed()
    composeTestRule.onNodeWithTag("inbox_search_field").assertIsDisplayed()
    composeTestRule.onNodeWithTag("inbox_lazy_list").performScrollToNode(hasTestTag("inbox_conversation_conv_1"))
    composeTestRule.onNodeWithTag("inbox_conversation_conv_1").assertIsDisplayed()

    // Navigate to Profile and verify authenticated creator identity & tabs
    composeTestRule.onNodeWithTag("nav_tab_profile").performClick()
    composeTestRule.waitForIdle()
    assertEquals(ZorvexDestination.Profile.route, navController.currentBackStackEntry?.destination?.route)
    composeTestRule.onNodeWithTag("profile_route_screen").assertIsDisplayed()
    composeTestRule.onNodeWithText("@nova_creator").assertIsDisplayed()
    composeTestRule.onNodeWithTag("profile_lazy_list").performScrollToNode(hasTestTag("profile_tab_videos"))
    composeTestRule.onNodeWithTag("profile_tab_videos").assertIsDisplayed()
    composeTestRule.onNodeWithTag("profile_tab_saved").assertIsDisplayed()
    composeTestRule.onNodeWithTag("profile_tab_liked").assertIsDisplayed()

    // Open Settings from Profile, toggle Light/Dark theme, test Back to Profile, then Logout
    composeTestRule.onNodeWithTag("profile_lazy_list").performScrollToNode(hasTestTag("profile_settings_button"))
    composeTestRule.onNodeWithTag("profile_settings_button").performClick()
    composeTestRule.waitForIdle()
    assertEquals(ZorvexDestination.Settings.route, navController.currentBackStackEntry?.destination?.route)
    composeTestRule.onNodeWithTag("settings_route_screen").assertIsDisplayed()
    composeTestRule.onNodeWithTag("settings_lazy_list").performScrollToNode(hasTestTag("theme_mode_light"))
    composeTestRule.onNodeWithTag("theme_mode_light").performClick()
    composeTestRule.waitForIdle()
    assertEquals(ZorvexThemeMode.LIGHT, testContainer.themeController.themeMode.value)
    composeTestRule.onNodeWithTag("theme_mode_dark").performClick()
    composeTestRule.waitForIdle()
    assertEquals(ZorvexThemeMode.DARK, testContainer.themeController.themeMode.value)

    composeTestRule.onNodeWithTag("settings_lazy_list").performScrollToNode(hasTestTag("settings_back_button"))
    composeTestRule.onNodeWithTag("settings_back_button").performClick()
    composeTestRule.waitForIdle()
    assertEquals(ZorvexDestination.Profile.route, navController.currentBackStackEntry?.destination?.route)

    composeTestRule.onNodeWithTag("profile_lazy_list").performScrollToNode(hasTestTag("profile_settings_button"))
    composeTestRule.onNodeWithTag("profile_settings_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("settings_lazy_list").performScrollToNode(hasTestTag("sign_out_button"))
    composeTestRule.onNodeWithTag("sign_out_button").performClick()
    composeTestRule.waitUntil(timeoutMillis = 5_000L) {
      navController.currentBackStackEntry?.destination?.route == ZorvexDestination.Auth.route
    }
    assertEquals(ZorvexDestination.Auth.route, navController.currentBackStackEntry?.destination?.route)
  }

  @Test
  fun zorvexTheme_rendersBothDarkAndLightPalettesCleanly() {
    var darkBackgroundLum = -1f
    var lightBackgroundLum = -1f

    composeTestRule.setContent {
      ZorvexTheme(themeMode = ZorvexThemeMode.DARK) {
        darkBackgroundLum = MaterialTheme.colorScheme.background.luminance()
        Text("Dark")
      }
      ZorvexTheme(themeMode = ZorvexThemeMode.LIGHT) {
        lightBackgroundLum = MaterialTheme.colorScheme.background.luminance()
        Text("Light")
      }
    }
    composeTestRule.waitForIdle()

    assertTrue("Dark background should have low luminance", darkBackgroundLum < 0.1f)
    assertTrue("Light background should have high luminance", lightBackgroundLum > 0.7f)
  }
}
