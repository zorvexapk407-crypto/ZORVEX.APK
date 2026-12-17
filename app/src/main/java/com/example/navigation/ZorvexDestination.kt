package com.example.navigation

/**
 * Central route registry for the ZORVEX platform.
 */
sealed interface ZorvexDestination {
  val route: String

  data object Welcome : ZorvexDestination {
    override val route: String = "welcome"
  }

  data object Auth : ZorvexDestination {
    override val route: String = "auth"
  }

  data object Home : ZorvexDestination {
    override val route: String = "home"
  }

  data object Discover : ZorvexDestination {
    override val route: String = "discover"
  }

  data object Upload : ZorvexDestination {
    override val route: String = "upload"
  }

  data object Inbox : ZorvexDestination {
    override val route: String = "inbox"
  }

  data object Profile : ZorvexDestination {
    override val route: String = "profile"
  }

  data object ProfileEditor : ZorvexDestination {
    override val route: String = "profile_editor"
  }

  data object CameraStudio : ZorvexDestination {
    override val route: String = "camera_studio"
  }

  data object GalleryImport : ZorvexDestination {
    override val route: String = "gallery_import"
  }

  data object VideoEditor : ZorvexDestination {
    override val route: String = "video_editor"
  }

  data object VideoPublish : ZorvexDestination {
    override val route: String = "video_publish"
  }

  data object Settings : ZorvexDestination {
    override val route: String = "settings"
  }

  data object CreatorProfile : ZorvexDestination {
    override val route: String = "creator_profile"
  }

  data object FollowList : ZorvexDestination {
    override val route: String = "follow_list"
  }

  data object AdminDashboard : ZorvexDestination {
    override val route: String = "admin_dashboard"
  }

  companion object {
    val mainTabs: List<ZorvexDestination> =
      listOf(Home, Discover, Upload, Inbox, Profile)

    val allDestinations: List<ZorvexDestination> =
      listOf(
        Welcome,
        Auth,
        Home,
        Discover,
        Upload,
        Inbox,
        Profile,
        ProfileEditor,
        CameraStudio,
        GalleryImport,
        VideoEditor,
        VideoPublish,
        Settings,
        CreatorProfile,
        FollowList,
        AdminDashboard,
      )
  }
}
