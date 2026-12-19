package com.example.navigation

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.app.AppContainer
import com.example.core.ui.ZorvexWidthClass
import com.example.core.ui.resolveAdaptiveMetrics
import com.example.data.demo.toDemoFeedPost
import com.example.data.local.preferences.ZorvexUserPreferences
import com.example.domain.model.PublicUserProfile
import com.example.domain.model.UserSessionState
import com.example.features.auth.AuthRouteScreen
import com.example.features.auth.AuthViewModel
import com.example.features.discover.DiscoverScreen
import com.example.features.discover.DiscoverViewModel
import com.example.features.home.FeedStreamTab
import com.example.features.home.HomeFeedViewModel
import com.example.features.home.HomeRouteScreen
import com.example.features.inbox.InboxRouteScreen
import com.example.features.inbox.InboxViewModel
import com.example.features.profile.CreatorProfileScreen
import com.example.features.profile.CreatorSocialViewModel
import com.example.features.profile.FollowListMode
import com.example.features.profile.FollowListScreen
import com.example.features.profile.ProfileEditorScreen
import com.example.features.profile.ProfileLoadState
import com.example.features.profile.ProfileRouteScreen
import com.example.features.profile.ProfileViewModel
import com.example.features.settings.SettingsRouteScreen
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.example.data.auth.CredentialManagerHelper
import com.example.domain.model.isOwnerAdminEmail
import com.example.features.admin.AdminDashboardScreen
import com.example.features.admin.AdminTab
import com.example.features.admin.AdminViewModel
import com.example.features.auth.SuspendedAccountAppealScreen
import com.example.features.upload.UploadDestinationContract
import com.example.features.upload.UploadRouteScreen
import com.example.features.upload.camera.CameraStudioScreen
import com.example.features.upload.camera.CameraStudioViewModel
import com.example.features.upload.editor.VideoEditorScreen
import com.example.features.upload.editor.VideoEditorViewModel
import com.example.features.upload.gallery.GalleryImportScreen
import com.example.features.upload.gallery.GalleryImportViewModel
import com.example.features.upload.publish.VideoPublishScreen
import com.example.features.upload.publish.VideoPublishViewModel
import com.example.features.welcome.WelcomeScreen
import com.example.features.welcome.WelcomeViewModel
import com.example.ui.components.VerifiedCelebrationOverlay
import com.example.ui.components.ZorvexGlassBottomBar
import com.example.ui.components.ZorvexNavigationRail
import kotlinx.coroutines.launch

/**
 * Root Navigation Compose host for ZORVEX.
 * Enforces session-gated routing, preserves main-tab state, prevents duplicate tab destinations,
 * and supports adaptive bottom-bar / navigation-rail chrome + Android system back navigation.
 */
@Composable
fun ZorvexNavHost(
  appContainer: AppContainer,
  modifier: Modifier = Modifier,
  navController: NavHostController = rememberNavController(),
) {
  val authViewModel: AuthViewModel =
    viewModel(
      factory =
        AuthViewModel.Factory(
          authRepository = appContainer.authRepository,
          userProfileRepository = appContainer.userProfileRepository,
        ),
    )
  val sessionState by authViewModel.sessionState.collectAsStateWithLifecycle()
  val themeMode by appContainer.themeController.themeMode.collectAsStateWithLifecycle()

  val userPreferences by
    appContainer.userPreferencesRepository
      .observePreferences()
      .collectAsStateWithLifecycle(initialValue = ZorvexUserPreferences(themeMode = themeMode))

  val navBackStackEntry by navController.currentBackStackEntryAsState()
  val currentRoute = navBackStackEntry?.destination?.route
  val mainTabRoutes = remember { ZorvexDestination.mainTabs.map { it.route }.toSet() }
  val protectedRoutes =
    remember {
      mainTabRoutes +
        ZorvexDestination.Settings.route +
        ZorvexDestination.ProfileEditor.route +
        ZorvexDestination.CameraStudio.route +
        ZorvexDestination.GalleryImport.route +
        ZorvexDestination.VideoEditor.route +
        ZorvexDestination.VideoPublish.route +
        ZorvexDestination.CreatorProfile.route +
        ZorvexDestination.FollowList.route +
        ZorvexDestination.AdminDashboard.route
    }

  var isInboxThreadOpen by remember { mutableStateOf(false) }
  var requestedAdminTab by remember { mutableStateOf(AdminTab.VERIFICATIONS) }

  val isSuspended =
    (sessionState as? UserSessionState.Authenticated)?.profile?.accountStatus?.equals("suspended", ignoreCase = true) == true
  val isAuthenticated = sessionState is UserSessionState.Authenticated
  LaunchedEffect(isAuthenticated, currentRoute) {
    if (!isAuthenticated || currentRoute != ZorvexDestination.Inbox.route) {
      isInboxThreadOpen = false
    }
  }
  val showMainNav =
    isAuthenticated &&
      !isSuspended &&
      currentRoute in mainTabRoutes &&
      !(currentRoute == ZorvexDestination.Inbox.route && isInboxThreadOpen)

  val onSelectMainTab: (ZorvexDestination) -> Unit = { destination ->
    if (destination == ZorvexDestination.Upload) {
      if (currentRoute != ZorvexDestination.CameraStudio.route) {
        navController.navigate(ZorvexDestination.CameraStudio.route) {
          launchSingleTop = true
        }
      }
    } else if (currentRoute != destination.route) {
      navController.navigate(destination.route) {
        popUpTo(ZorvexDestination.Home.route) {
          saveState = true
        }
        launchSingleTop = true
        restoreState = true
      }
    }
  }

  val navigateToSessionDestination: () -> Unit = {
    val targetRoute =
      if (sessionState is UserSessionState.Authenticated) {
        ZorvexDestination.Home.route
      } else {
        ZorvexDestination.Auth.route
      }
    navController.navigate(targetRoute) {
      popUpTo(ZorvexDestination.Welcome.route) { inclusive = true }
      launchSingleTop = true
    }
  }

  // Redirect protected routes back to Auth whenever session signs out or becomes unauthenticated
  LaunchedEffect(sessionState, currentRoute) {
    if (currentRoute in protectedRoutes &&
      sessionState !is UserSessionState.Authenticated &&
      sessionState !is UserSessionState.Restoring
    ) {
      navController.navigate(ZorvexDestination.Auth.route) {
        popUpTo(navController.graph.id) { inclusive = true }
        launchSingleTop = true
      }
    }
  }

  BoxWithConstraints(modifier = modifier.fillMaxSize()) {
    val metrics = resolveAdaptiveMetrics(maxWidth, maxHeight)
    val useNavigationRail = metrics.widthClass == ZorvexWidthClass.Expanded

    Scaffold(
      containerColor = Color.Transparent,
      contentWindowInsets = WindowInsets(0, 0, 0, 0),
      bottomBar = {
        if (showMainNav && !useNavigationRail) {
          ZorvexGlassBottomBar(
            currentRoute = currentRoute,
            onSelectDestination = onSelectMainTab,
          )
        }
      },
    ) { innerPadding ->
      val bottomBarPadding = if (showMainNav && !useNavigationRail) innerPadding.calculateBottomPadding() else 0.dp

      Row(modifier = Modifier.fillMaxSize()) {
        if (showMainNav && useNavigationRail) {
          ZorvexNavigationRail(
            currentRoute = currentRoute,
            onSelectDestination = onSelectMainTab,
          )
        }

        Box(modifier = Modifier.weight(1f).fillMaxSize()) {
          val scope = rememberCoroutineScope()
          val context = LocalContext.current
          val activeSession = sessionState as? UserSessionState.Authenticated
          if (activeSession != null && activeSession.profile.accountStatus.equals("suspended", ignoreCase = true)) {
            val appealsFlow =
              remember(activeSession.account.uid) {
                appContainer.socialRepository.observeMyAppeals(activeSession.account.uid)
              }
            val appeals by appealsFlow.collectAsStateWithLifecycle(initialValue = emptyList())
            var isSubmittingAppeal by remember { mutableStateOf(false) }
            var appealNotice by remember { mutableStateOf<String?>(null) }

            SuspendedAccountAppealScreen(
              username = activeSession.profile.username,
              email = activeSession.privateAccount?.email ?: activeSession.account.email,
              appeals = appeals,
              isSubmitting = isSubmittingAppeal,
              notice = appealNotice,
              onSubmitAppeal = { reason ->
                if (!isSubmittingAppeal) {
                  isSubmittingAppeal = true
                  appealNotice = null
                  scope.launch {
                    appContainer.socialRepository
                      .submitAccountAppeal(
                        uid = activeSession.account.uid,
                        username = activeSession.profile.username,
                        email = activeSession.privateAccount?.email ?: activeSession.account.email,
                        reason = reason,
                      )
                      .fold(
                        onSuccess = {
                          isSubmittingAppeal = false
                          appealNotice = "Appeal submitted. ZORVEX owner review is pending."
                        },
                        onFailure = { err ->
                          isSubmittingAppeal = false
                          appealNotice = err.message ?: "Unable to submit appeal."
                        },
                      )
                  }
                }
              },
              onSignOut = {
                authViewModel.signOut { CredentialManagerHelper.clearCredentialStateSafely(context) }
              },
            )
            return@Box
          }

          val liveProfileProvider: () -> PublicUserProfile? = remember {
            { (authViewModel.sessionState.value as? UserSessionState.Authenticated)?.profile }
          }
          val homeFeedViewModel: HomeFeedViewModel? =
            activeSession?.let {
              viewModel(
                key = "home_feed_${it.account.uid}",
                factory =
                  HomeFeedViewModel.Factory(
                    socialRepository = appContainer.socialRepository,
                    viewerProfileProvider = liveProfileProvider,
                  ),
              )
            }
          val discoverViewModel: DiscoverViewModel? =
            activeSession?.let {
              viewModel(
                key = "discover_${it.account.uid}",
                factory =
                  DiscoverViewModel.Factory(
                    socialRepository = appContainer.socialRepository,
                    viewerProfileProvider = liveProfileProvider,
                  ),
              )
            }
          val inboxViewModel: InboxViewModel? =
            activeSession?.let {
              viewModel(
                key = "inbox_${it.account.uid}",
                factory =
                  InboxViewModel.Factory(
                    socialRepository = appContainer.socialRepository,
                    viewerProfileProvider = liveProfileProvider,
                  ),
              )
            }
          val profileViewModel: ProfileViewModel? =
            activeSession?.let {
              viewModel(
                key = "profile_${it.account.uid}",
                factory =
                  ProfileViewModel.Factory(
                    userProfileRepository = appContainer.userProfileRepository,
                    mediaStorageRepository = appContainer.mediaStorageRepository,
                  ),
              )
            }
          val creatorSocialViewModel: CreatorSocialViewModel? =
            activeSession?.let {
              viewModel(
                key = "creator_social_${it.account.uid}",
                factory =
                  CreatorSocialViewModel.Factory(
                    userProfileRepository = appContainer.userProfileRepository,
                    socialRepository = appContainer.socialRepository,
                    viewerProfileProvider = liveProfileProvider,
                  ),
              )
            }
          val cameraStudioViewModel: CameraStudioViewModel? =
            activeSession?.let {
              viewModel(
                key = "camera_studio_${it.account.uid}",
                factory = CameraStudioViewModel.Factory(),
              )
            }
          val galleryImportViewModel: GalleryImportViewModel? =
            activeSession?.let {
              viewModel(
                key = "gallery_import_${it.account.uid}",
                factory = GalleryImportViewModel.Factory(videoProcessor = appContainer.videoProcessor),
              )
            }
          val videoEditorViewModel: VideoEditorViewModel? =
            activeSession?.let {
              viewModel(
                key = "video_editor_${it.account.uid}",
                factory =
                  VideoEditorViewModel.Factory(
                    videoDraftRepository = appContainer.videoDraftRepository,
                    videoProcessor = appContainer.videoProcessor,
                  ),
              )
            }
          val videoPublishViewModel: VideoPublishViewModel? =
            activeSession?.let {
              viewModel(
                key = "video_publish_${it.account.uid}",
                factory =
                  VideoPublishViewModel.Factory(
                    videoDraftRepository = appContainer.videoDraftRepository,
                    mediaStorageRepository = appContainer.mediaStorageRepository,
                    videoProcessor = appContainer.videoProcessor,
                    socialRepository = appContainer.socialRepository,
                    creatorProfileProvider = liveProfileProvider,
                  ),
              )
            }
          val publicCreatorsFlow =
            remember(activeSession?.account?.uid) {
              appContainer.socialRepository.observePublicCreators()
            }
          val publicCreators by publicCreatorsFlow.collectAsStateWithLifecycle(initialValue = emptyList())
          val activeAdminAdsFlow =
            remember(activeSession?.account?.uid) {
              appContainer.socialRepository.observeAdminAdCampaigns()
            }
          val allAdminAds by activeAdminAdsFlow.collectAsStateWithLifecycle(initialValue = emptyList())
          val activeAdminAds = remember(allAdminAds) { allAdminAds.filter { it.active } }

          val openCreatorProfile: (String) -> Unit = { targetUid ->
            val currentUid = activeSession?.account?.uid.orEmpty()
            if (targetUid.isNotBlank()) {
              if (targetUid == currentUid) {
                onSelectMainTab(ZorvexDestination.Profile)
              } else {
                creatorSocialViewModel?.openCreator(targetUid)
                navController.navigate(ZorvexDestination.CreatorProfile.route) {
                  launchSingleTop = true
                }
              }
            }
          }
          val openFollowList: (PublicUserProfile, FollowListMode) -> Unit = { targetProfile, mode ->
            creatorSocialViewModel?.openFollowList(targetProfile, mode)
            navController.navigate(ZorvexDestination.FollowList.route) {
              launchSingleTop = true
            }
          }
          val openMessageCreator: (PublicUserProfile) -> Unit = { targetProfile ->
            inboxViewModel?.openConversationWithCreator(targetProfile)
            onSelectMainTab(ZorvexDestination.Inbox)
          }

          NavHost(
            navController = navController,
            startDestination = ZorvexDestination.Welcome.route,
            modifier = Modifier.fillMaxSize().padding(top = innerPadding.calculateTopPadding()),
            enterTransition = { fadeIn(animationSpec = tween(220)) },
            exitTransition = { fadeOut(animationSpec = tween(180)) },
            popEnterTransition = { fadeIn(animationSpec = tween(220)) },
            popExitTransition = { fadeOut(animationSpec = tween(180)) },
          ) {
            composable(route = ZorvexDestination.Welcome.route) {
              val welcomeViewModel: WelcomeViewModel =
                viewModel(
                  factory =
                    WelcomeViewModel.Factory(
                      environment = appContainer.environment,
                      dispatchers = appContainer.dispatchers,
                      backendGateways = appContainer.backendGateways,
                    ),
                )
              WelcomeScreen(
                viewModel = welcomeViewModel,
                onContinue = navigateToSessionDestination,
              )
            }

            composable(route = ZorvexDestination.Auth.route) {
              LaunchedEffect(sessionState) {
                if (sessionState is UserSessionState.Authenticated) {
                  navController.navigate(ZorvexDestination.Home.route) {
                    popUpTo(ZorvexDestination.Auth.route) { inclusive = true }
                    launchSingleTop = true
                  }
                }
              }
              AuthRouteScreen(viewModel = authViewModel)
            }

            composable(route = ZorvexDestination.Home.route) {
              val session = activeSession ?: return@composable
              val vm = homeFeedViewModel ?: return@composable
              val homeUiState by vm.uiState.collectAsStateWithLifecycle()

              HomeRouteScreen(
                uiState = homeUiState,
                onSelectTab = vm::selectTab,
                onPageChanged = vm::setCurrentPage,
                onToggleLike = vm::toggleLike,
                onToggleRepost = vm::toggleRepost,
                onToggleSave = vm::toggleSave,
                onToggleFollow = vm::toggleFollowCreator,
                onOpenComments = vm::openComments,
                onCloseComments = vm::closeComments,
                onShareClick = vm::showTransientNotice,
                onDismissNotice = vm::dismissTransientNotice,
                onTrendingClick = { onSelectMainTab(ZorvexDestination.Discover) },
                onHashtagClick = { hashtag ->
                  discoverViewModel?.updateQuery(hashtag)
                  onSelectMainTab(ZorvexDestination.Discover)
                },
                bottomContentPadding = bottomBarPadding,
                viewerUid = session.account.uid,
                onCommentDraftChanged = vm::onCommentDraftChanged,
                onSubmitComment = vm::submitComment,
                onReplyToComment = vm::setReplyTarget,
                onClearReplyTarget = vm::clearReplyTarget,
                onDeleteComment = vm::deleteComment,
                onRecordShare = vm::recordShare,
                onRecordView = vm::recordView,
                onOpenCreatorProfile = openCreatorProfile,
                onSelectReaction = vm::selectReaction,
                onToggleCommentLike = vm::toggleCommentLike,
                onInsertCommentMention = vm::insertMentionInComment,
                onCommentVoiceRecorded = vm::onCommentVoiceRecorded,
                onClearCommentVoice = vm::clearCommentVoice,
                onCommentImagePicked = vm::onCommentImagePicked,
                onClearCommentImage = vm::clearCommentImage,
                onReportPost = { post, reason, details ->
                  scope.launch {
                    appContainer.socialRepository.submitModerationReport(
                      reporter = session.profile,
                      targetType = "post",
                      targetPostId = post.id,
                      targetUserUid = post.ownerUid.ifBlank { post.creatorUsername },
                      targetUsername = post.creatorUsername,
                      reason = reason,
                      details = details,
                    ).fold(
                      onSuccess = {
                        vm.showTransientNotice(context.getString(com.example.R.string.report_submitted_notice))
                      },
                      onFailure = { err ->
                        vm.showTransientNotice(err.message ?: "Unable to submit report.")
                      },
                    )
                  }
                },
                activeAds = activeAdminAds,
                onRecordAdImpression = { adId ->
                  scope.launch { appContainer.socialRepository.recordAdImpression(adId) }
                },
              )
            }

            composable(route = ZorvexDestination.Discover.route) {
              if (activeSession == null) return@composable
              val vm = discoverViewModel ?: return@composable
              val discoverUiState by vm.uiState.collectAsStateWithLifecycle()

              DiscoverScreen(
                uiState = discoverUiState,
                onQueryChange = vm::updateQuery,
                onSelectCategory = vm::selectCategory,
                onToggleFollowCreator = vm::toggleFollowCreator,
                bottomContentPadding = bottomBarPadding,
                onOpenCreatorProfile = openCreatorProfile,
              )
            }

            composable(route = ZorvexDestination.Upload.route) {
              val session = activeSession ?: return@composable
              val editorVm = videoEditorViewModel ?: return@composable
              val draftsFlow =
                remember(session.account.uid) {
                  appContainer.videoDraftRepository.observeDraftsForOwner(session.account.uid)
                }
              val drafts by draftsFlow.collectAsStateWithLifecycle(initialValue = emptyList())

              UploadRouteScreen(
                drafts = drafts,
                onOpenDestination = { contract ->
                  when (contract) {
                    UploadDestinationContract.CameraCapture -> {
                      navController.navigate(ZorvexDestination.CameraStudio.route) {
                        launchSingleTop = true
                      }
                    }
                    UploadDestinationContract.GalleryPicker -> {
                      navController.navigate(ZorvexDestination.GalleryImport.route) {
                        launchSingleTop = true
                      }
                    }
                    UploadDestinationContract.VideoEditor -> {
                      val target =
                        if (editorVm.uiState.value.draft != null) {
                          ZorvexDestination.VideoEditor.route
                        } else {
                          ZorvexDestination.GalleryImport.route
                        }
                      navController.navigate(target) { launchSingleTop = true }
                    }
                  }
                },
                onResumeDraft = { draft ->
                  editorVm.openDraft(draft)
                  navController.navigate(ZorvexDestination.VideoEditor.route) {
                    launchSingleTop = true
                  }
                },
                onDeleteDraft = { draftId ->
                  scope.launch { appContainer.videoDraftRepository.deleteDraft(draftId) }
                },
                bottomContentPadding = bottomBarPadding,
              )
            }

            composable(route = ZorvexDestination.CameraStudio.route) {
              val session = activeSession ?: return@composable
              val camVm = cameraStudioViewModel ?: return@composable
              val galleryVm = galleryImportViewModel
              val editorVm = videoEditorViewModel ?: return@composable
              val camUiState by camVm.uiState.collectAsStateWithLifecycle()

              CameraStudioScreen(
                uiState = camUiState,
                onPermissionResult = camVm::updatePermissionStatus,
                onCapabilitiesResolved = camVm::onHardwareCapabilitiesResolved,
                onCameraProviderUnavailable = camVm::onCameraProviderUnavailable,
                onSwitchCamera = camVm::switchCamera,
                onCycleFlash = camVm::cycleFlashMode,
                onSelectResolution = camVm::selectResolution,
                onRecordingStarting = camVm::onRecordingStarting,
                onRecordingProgress = camVm::onRecordingProgress,
                onRecordingCompleted = camVm::onRecordingCompleted,
                onRecordingError = camVm::onRecordingError,
                onDiscardClip = camVm::discardRecordedClip,
                onOpenClipInEditor = { clip ->
                  editorVm.openNewSource(
                    ownerUid = session.account.uid,
                    source = clip,
                    initialFilterId = camUiState.selectedFilterId,
                    initialMusicTrackId = camUiState.selectedMusicTrackId,
                    initialMusicTitle = camUiState.selectedMusicTitle,
                  )
                  camVm.discardRecordedClip()
                  navController.navigate(ZorvexDestination.VideoEditor.route) {
                    popUpTo(ZorvexDestination.CameraStudio.route) { inclusive = true }
                    launchSingleTop = true
                  }
                },
                onOpenGalleryFallback = {
                  navController.navigate(ZorvexDestination.GalleryImport.route) {
                    popUpTo(ZorvexDestination.CameraStudio.route) { inclusive = true }
                    launchSingleTop = true
                  }
                },
                onNavigateBack = { navController.popBackStack() },
                onSelectCaptureMode = camVm::selectCaptureMode,
                onSelectBottomTab = camVm::selectBottomTab,
                onCycleTimer = camVm::cycleTimer,
                onSelectFilter = camVm::selectFilter,
                onSelectMusicTrack = camVm::selectMusicTrack,
                onToggleFiltersTray = camVm::toggleFiltersTray,
                onSetShowSoundSheet = camVm::setShowSoundSheet,
                onToggleMoreTools = camVm::toggleMoreTools,
                onSetShowTextStoryDialog = camVm::setShowTextStoryDialog,
                onSetCountdownRemaining = camVm::setCountdownRemaining,
                onQuickMediaPicked = { uriString ->
                  galleryVm?.onMediaUriSelected(
                    uriString = uriString,
                    onError = { err -> camVm.onRecordingError(err) },
                  ) { media ->
                    editorVm.openNewSource(
                      ownerUid = session.account.uid,
                      source = media,
                      initialFilterId = camUiState.selectedFilterId,
                      initialMusicTrackId = camUiState.selectedMusicTrackId,
                      initialMusicTitle = camUiState.selectedMusicTitle,
                    )
                    navController.navigate(ZorvexDestination.VideoEditor.route) {
                      popUpTo(ZorvexDestination.CameraStudio.route) { inclusive = true }
                      launchSingleTop = true
                    }
                  }
                },
                onOpenDraftsHub = {
                  navController.navigate(ZorvexDestination.Upload.route) {
                    launchSingleTop = true
                  }
                },
              )
            }

            composable(route = ZorvexDestination.GalleryImport.route) {
              val session = activeSession ?: return@composable
              val galleryVm = galleryImportViewModel ?: return@composable
              val editorVm = videoEditorViewModel ?: return@composable
              val galleryStatus by galleryVm.status.collectAsStateWithLifecycle()

              GalleryImportScreen(
                status = galleryStatus,
                onUriPicked = { uriString ->
                  galleryVm.onMediaUriSelected(uriString) { video ->
                    editorVm.openNewSource(session.account.uid, video)
                    navController.navigate(ZorvexDestination.VideoEditor.route) {
                      launchSingleTop = true
                    }
                  }
                },
                onPickerCancelled = galleryVm::onPickerCancelled,
                onResetError = galleryVm::resetSelection,
                onContinueToEditor = { video ->
                  editorVm.openNewSource(session.account.uid, video)
                  navController.navigate(ZorvexDestination.VideoEditor.route) {
                    launchSingleTop = true
                  }
                },
                onNavigateBack = { navController.popBackStack() },
              )
            }

            composable(route = ZorvexDestination.VideoEditor.route) {
              val editorVm = videoEditorViewModel ?: return@composable
              val publishVm = videoPublishViewModel ?: return@composable
              val editorUiState by editorVm.uiState.collectAsStateWithLifecycle()

              VideoEditorScreen(
                uiState = editorUiState,
                onSelectToolTab = editorVm::selectToolTab,
                onTrimChanged = editorVm::updateTrimRange,
                onCropSelected = editorVm::setCropPreset,
                onRotate90 = editorVm::rotate90Degrees,
                onSpeedSelected = editorVm::setPlaybackSpeed,
                onSelectFilter = editorVm::selectFilter,
                onResetFilter = editorVm::resetFilter,
                onSelectVisualEffect = editorVm::setVisualEffect,
                onSelectTransition = editorVm::setTransition,
                onSelectMusic = editorVm::selectMusicTrack,
                onOriginalVolumeChanged = editorVm::setOriginalVolume,
                onAddedMusicVolumeChanged = editorVm::setAddedMusicVolume,
                onAddText = editorVm::addTextOverlay,
                onSelectText = editorVm::selectTextOverlay,
                onUpdateText = editorVm::updateTextOverlay,
                onDeleteText = editorVm::deleteTextOverlay,
                onAddSticker = editorVm::addStickerOverlay,
                onSelectSticker = editorVm::selectStickerOverlay,
                onUpdateSticker = editorVm::updateStickerOverlay,
                onDeleteSticker = editorVm::deleteStickerOverlay,
                onSaveDraft = editorVm::saveDraftLocally,
                onStartExport = editorVm::startExport,
                onCancelExport = editorVm::cancelExport,
                onTogglePreviewExported = editorVm::togglePreviewExported,
                onNextToPublish = {
                  editorUiState.draft?.let { currentDraft ->
                    publishVm.loadDraft(currentDraft)
                    navController.navigate(ZorvexDestination.VideoPublish.route) {
                      launchSingleTop = true
                    }
                  }
                },
                onNavigateBack = { navController.popBackStack() },
                onVoiceoverRecorded = editorVm::onVoiceoverRecorded,
                onClearVoiceover = editorVm::clearVoiceover,
                onVoiceoverVolumeChanged = editorVm::setVoiceoverVolume,
              )
            }

            composable(route = ZorvexDestination.VideoPublish.route) {
              val publishVm = videoPublishViewModel ?: return@composable
              val publishUiState by publishVm.uiState.collectAsStateWithLifecycle()

              VideoPublishScreen(
                uiState = publishUiState,
                onTitleChanged = publishVm::onTitleChanged,
                onCaptionChanged = publishVm::onCaptionChanged,
                onHashtagsInputChanged = publishVm::onHashtagsInputChanged,
                onAudienceSelected = publishVm::onAudienceSelected,
                onAllowCommentsChanged = publishVm::onAllowCommentsChanged,
                onAllowDuetRemixChanged = publishVm::onAllowDuetRemixChanged,
                onAiGeneratedChanged = publishVm::onAiGeneratedChanged,
                onSaveDraft = publishVm::saveDraftLocally,
                onPublishClick = publishVm::publishVideo,
                onCancelPipeline = publishVm::cancelActivePipeline,
                onNavigateBack = { navController.popBackStack() },
                onViewFeed = {
                  homeFeedViewModel?.selectTab(FeedStreamTab.FOR_YOU)
                  homeFeedViewModel?.setCurrentPage(0)
                  onSelectMainTab(ZorvexDestination.Home)
                },
                onLocationChanged = publishVm::onLocationChanged,
                onCoverImagePicked = publishVm::onCoverImagePicked,
                onVideoLanguageChanged = publishVm::onVideoLanguageChanged,
                onContentDisclosureChanged = publishVm::onContentDisclosureChanged,
                onAutoCheckCopyrightChanged = publishVm::onAutoCheckCopyrightChanged,
                onAllowVisualSearchChanged = publishVm::onAllowVisualSearchChanged,
                onAllowHighQualityUploadChanged = publishVm::onAllowHighQualityUploadChanged,
                onPostAsTemplateChanged = publishVm::onPostAsTemplateChanged,
                onAgeRestrictedChanged = publishVm::onAgeRestrictedChanged,
                onAppendHashtag = publishVm::appendHashtag,
                onAppendMention = publishVm::appendMention,
              )
            }

            composable(route = ZorvexDestination.Inbox.route) {
              val session = activeSession ?: return@composable
              val vm = inboxViewModel ?: return@composable
              val inboxUiState by vm.uiState.collectAsStateWithLifecycle()

              LaunchedEffect(inboxUiState.selectedConversation) {
                isInboxThreadOpen = inboxUiState.selectedConversation != null
              }

              InboxRouteScreen(
                uiState = inboxUiState,
                onQueryChange = vm::updateSearchQuery,
                onOpenConversation = vm::openConversationPreview,
                onDismissConversation = vm::dismissConversationPreview,
                bottomContentPadding = bottomBarPadding,
                viewerUid = session.account.uid,
                onSelectSection = vm::selectSection,
                onMessageDraftChanged = vm::onMessageDraftChanged,
                onSendMessage = vm::sendMessageInActiveThread,
                onMarkNotificationRead = vm::markNotificationRead,
                onMarkAllNotificationsRead = vm::markAllNotificationsRead,
                onOpenCreatorProfile = openCreatorProfile,
                chatWallpapers = userPreferences.chatWallpapers,
                mutedConversationIds = userPreferences.mutedConversationIds,
                onSelectNotificationFilter = vm::selectNotificationFilter,
                onCreateGroupChat = vm::createGroupChat,
                onRenameGroup = vm::renameActiveGroup,
                onSendRichMessage = vm::sendRichMessage,
                onSetWallpaper = { convId, wallpaperSpec ->
                  scope.launch { appContainer.userPreferencesRepository.setChatWallpaper(convId, wallpaperSpec) }
                },
                onToggleMuteConversation = { convId, muted ->
                  scope.launch { appContainer.userPreferencesRepository.toggleMuteConversation(convId, muted) }
                },
                inboxThemeId = userPreferences.inboxThemeId,
                inboxBubbleStyleId = userPreferences.inboxBubbleStyle,
                inboxReadReceipts = userPreferences.inboxReadReceipts,
                inboxShowActiveStatus = userPreferences.inboxShowActiveStatus,
                inboxSoundEffects = userPreferences.inboxSoundEffects,
                claimedTaskIds = userPreferences.claimedTaskIds,
                onSelectInboxTheme = { themeId ->
                  scope.launch { appContainer.userPreferencesRepository.setInboxThemeId(themeId) }
                },
                onSelectInboxBubbleStyle = { styleId ->
                  scope.launch { appContainer.userPreferencesRepository.setInboxBubbleStyle(styleId) }
                },
                onUpdateInboxProSettings = { readReceipts, activeStatus, soundEffects ->
                  scope.launch {
                    appContainer.userPreferencesRepository.updateInboxProSettings(
                      readReceipts = readReceipts,
                      showActiveStatus = activeStatus,
                      soundEffects = soundEffects,
                    )
                  }
                },
                onClaimAdminTask = { broadcastId ->
                  scope.launch { appContainer.userPreferencesRepository.markTaskClaimed(broadcastId) }
                },
              )
            }

            composable(route = ZorvexDestination.Profile.route) {
              val session = activeSession ?: return@composable
              val homeVm = homeFeedViewModel ?: return@composable
              val profVm = profileViewModel ?: return@composable
              val homeUiState by homeVm.uiState.collectAsStateWithLifecycle()
              val profileUiState by profVm.uiState.collectAsStateWithLifecycle()

              val ownPostsFlow =
                remember(session.account.uid) {
                  appContainer.socialRepository.observeUserPosts(session.account.uid, session.account.uid)
                }
              val ownFollowersFlow =
                remember(session.account.uid) {
                  appContainer.socialRepository.observeFollowerEdges(session.account.uid, session.account.uid)
                }
              val ownFollowingFlow =
                remember(session.account.uid) {
                  appContainer.socialRepository.observeFollowingEdges(session.account.uid, session.account.uid)
                }
              val ownPosts by ownPostsFlow.collectAsStateWithLifecycle(initialValue = emptyList())
              val ownFollowers by ownFollowersFlow.collectAsStateWithLifecycle(initialValue = emptyList())
              val ownFollowing by ownFollowingFlow.collectAsStateWithLifecycle(initialValue = emptyList())
              val ownVideoDemos =
                remember(ownPosts) {
                  ownPosts.map { it.toDemoFeedPost(isFollowingCreator = false) }
                }

              ProfileRouteScreen(
                sessionState = session,
                uiState = profileUiState,
                loadState = ProfileLoadState.Ready(session.profile),
                localSavedCount = homeUiState.savedPostsCount,
                localLikedCount = homeUiState.posts.count { it.isLiked },
                onSelectTab = profVm::selectTab,
                onEditProfile = {
                  profVm.startEditing(
                    profile = session.profile,
                    privateCountryCode = session.privateAccount?.countryCode.orEmpty(),
                  )
                  navController.navigate(ZorvexDestination.ProfileEditor.route) {
                    launchSingleTop = true
                  }
                },
                onOpenSettings = {
                  navController.navigate(ZorvexDestination.Settings.route) {
                    launchSingleTop = true
                  }
                },
                onDismissSaveMessage = profVm::clearSaveFeedback,
                bottomContentPadding = bottomBarPadding,
                videos = ownVideoDemos,
                savedPosts = homeUiState.savedPosts,
                likedPosts = homeUiState.likedPosts,
                liveFollowersCount = maxOf(session.profile.followersCount, ownFollowers.size.toLong()),
                liveFollowingCount = maxOf(session.profile.followingCount, ownFollowing.size.toLong()),
                liveLikesCount = maxOf(session.profile.likesCount, ownPosts.sumOf { it.likeCount }),
                onFollowersClick = { openFollowList(session.profile, FollowListMode.FOLLOWERS) },
                onFollowingClick = { openFollowList(session.profile, FollowListMode.FOLLOWING) },
                onOpenPost = { onSelectMainTab(ZorvexDestination.Home) },
                onPartnerClick = openCreatorProfile,
              )
            }

            composable(route = ZorvexDestination.ProfileEditor.route) {
              val session = activeSession ?: return@composable
              val profVm = profileViewModel ?: return@composable
              val profileUiState by profVm.uiState.collectAsStateWithLifecycle()

              ProfileEditorScreen(
                baseProfile = session.profile,
                editorState = profileUiState.editor,
                onDisplayNameChanged = profVm::onDisplayNameChanged,
                onUsernameChanged = profVm::onUsernameChanged,
                onCheckUsernameAvailability = {
                  profVm.checkUsernameAvailability(session.profile.username)
                },
                onBioChanged = profVm::onBioChanged,
                onCountryCodeChanged = profVm::onCountryCodeChanged,
                onProfileImageUrlChanged = profVm::onProfileImageUrlChanged,
                onCoverImageUrlChanged = profVm::onCoverImageUrlChanged,
                onProfileVisibilityChanged = profVm::onProfileVisibilityChanged,
                onFollowerListVisibilityChanged = profVm::onFollowerListVisibilityChanged,
                onSavedContentVisibilityChanged = profVm::onSavedContentVisibilityChanged,
                onLikedContentVisibilityChanged = profVm::onLikedContentVisibilityChanged,
                onSaveClick = {
                  profVm.saveProfile(
                    authenticatedUid = session.account.uid,
                    existingProfile = session.profile,
                    currentPrivateCountryCode = session.privateAccount?.countryCode.orEmpty(),
                    onSuccess = { navController.popBackStack() },
                  )
                },
                onCancelClick = {
                  profVm.clearSaveFeedback()
                  navController.popBackStack()
                },
                onRelationshipStatusChanged = profVm::onRelationshipStatusChanged,
                onRelationshipPartnerSelected = profVm::onRelationshipPartnerSelected,
                candidateCreators = publicCreators,
              )
            }

            composable(route = ZorvexDestination.Settings.route) {
              val session = activeSession ?: return@composable
              val myVerificationRequestsFlow =
                remember(session.account.uid) {
                  appContainer.socialRepository.observeMyVerificationRequests(session.account.uid)
                }
              val myVerificationRequests by
                myVerificationRequestsFlow.collectAsStateWithLifecycle(initialValue = emptyList())
              val isOwnerOrAdmin =
                isOwnerAdminEmail(session.account.email) ||
                  session.privateAccount?.role.equals("admin", ignoreCase = true)

              SettingsRouteScreen(
                sessionState = session,
                currentThemeMode = themeMode,
                onSelectThemeMode = { mode ->
                  appContainer.themeController.setThemeMode(mode)
                  scope.launch { appContainer.userPreferencesRepository.setThemeMode(mode) }
                },
                onSignOut = { clearCredentials -> authViewModel.signOut(clearCredentials) },
                onNavigateBack = { navController.popBackStack() },
                preferences = userPreferences,
                onUpdateNotifications = { likes, comments, follows, messages ->
                  scope.launch {
                    appContainer.userPreferencesRepository.setNotificationPreference(
                      likes = likes,
                      comments = comments,
                      follows = follows,
                      messages = messages,
                    )
                  }
                },
                onSelectLanguage = { language ->
                  scope.launch { appContainer.userPreferencesRepository.setAppLanguage(language) }
                },
                onOpenPrivacyEditor = {
                  profileViewModel?.startEditing(
                    profile = session.profile,
                    privateCountryCode = session.privateAccount?.countryCode.orEmpty(),
                  )
                  navController.navigate(ZorvexDestination.ProfileEditor.route) {
                    launchSingleTop = true
                  }
                },
                myVerificationRequests = myVerificationRequests,
                onSubmitVerificationRequest = { category, reason ->
                  scope.launch {
                    appContainer.socialRepository.submitVerificationRequest(
                      profile = session.profile,
                      category = category,
                      reason = reason,
                    )
                  }
                },
                onOpenAdminDashboard =
                  if (isOwnerOrAdmin) {
                    {
                      requestedAdminTab = AdminTab.VERIFICATIONS
                      navController.navigate(ZorvexDestination.AdminDashboard.route) {
                        launchSingleTop = true
                      }
                    }
                  } else {
                    null
                  },
                onOpenAdminAlertsAndAds =
                  if (isOwnerOrAdmin) {
                    {
                      requestedAdminTab = AdminTab.NOTIFICATIONS_TASKS
                      navController.navigate(ZorvexDestination.AdminDashboard.route) {
                        launchSingleTop = true
                      }
                    }
                  } else {
                    null
                  },
              )
            }

            composable(route = ZorvexDestination.AdminDashboard.route) {
              val session = activeSession ?: return@composable
              val isOwnerOrAdmin =
                isOwnerAdminEmail(session.account.email) ||
                  session.privateAccount?.role.equals("admin", ignoreCase = true)
              if (!isOwnerOrAdmin) {
                LaunchedEffect(Unit) { navController.popBackStack() }
                return@composable
              }
              val reviewerEmail = session.privateAccount?.email?.ifBlank { session.account.email } ?: session.account.email
              val adminVm: AdminViewModel =
                viewModel(
                  key = "admin_${session.account.uid}",
                  factory =
                    AdminViewModel.Factory(
                      socialRepository = appContainer.socialRepository,
                      reviewerEmail = reviewerEmail,
                      senderProfileProvider = liveProfileProvider,
                      initialTab = requestedAdminTab,
                    ),
                )
              LaunchedEffect(requestedAdminTab) {
                adminVm.selectTab(requestedAdminTab)
              }
              val adminUiState by adminVm.uiState.collectAsStateWithLifecycle()

              AdminDashboardScreen(
                uiState = adminUiState,
                ownerEmail = reviewerEmail,
                onSelectTab = adminVm::selectTab,
                onReviewVerification = { req, approved -> adminVm.reviewVerification(req, approved) },
                onReviewAppeal = { appeal, approved -> adminVm.reviewAppeal(appeal, approved) },
                onToggleUserVerified = adminVm::toggleUserVerified,
                onToggleUserSuspended = adminVm::toggleUserSuspended,
                onDismissNotice = adminVm::dismissNotice,
                onNavigateBack = { navController.popBackStack() },
                onResolveReport = { report, dismiss, deletePost, suspendUser ->
                  adminVm.resolveReport(report, dismiss, deletePost, suspendUser)
                },
                onDeletePost = adminVm::deletePost,
                onPublishBroadcast = adminVm::publishBroadcast,
                onDeactivateBroadcast = adminVm::deactivateBroadcast,
                onPublishAd = adminVm::publishAdCampaign,
                onToggleAdActive = adminVm::toggleAdActive,
                onDeleteAd = adminVm::deleteAdCampaign,
                onRecordAdImpression = { adId ->
                  scope.launch { appContainer.socialRepository.recordAdImpression(adId) }
                },
              )
            }

            composable(route = ZorvexDestination.CreatorProfile.route) {
              val session = activeSession ?: return@composable
              val creatorVm = creatorSocialViewModel ?: return@composable
              val creatorUiState by creatorVm.creatorState.collectAsStateWithLifecycle()

              CreatorProfileScreen(
                uiState = creatorUiState,
                viewerUid = session.account.uid,
                onSelectTab = creatorVm::selectCreatorTab,
                onToggleFollow = creatorVm::toggleFollowViewedCreator,
                onMessageCreator = openMessageCreator,
                onOpenFollowers = { target -> openFollowList(target, FollowListMode.FOLLOWERS) },
                onOpenFollowing = { target -> openFollowList(target, FollowListMode.FOLLOWING) },
                onOpenPost = { onSelectMainTab(ZorvexDestination.Home) },
                onNavigateBack = { navController.popBackStack() },
                onOpenCreatorProfile = openCreatorProfile,
                onReportCreator = { target, reason, details ->
                  scope.launch {
                    appContainer.socialRepository.submitModerationReport(
                      reporter = session.profile,
                      targetType = "user",
                      targetPostId = "",
                      targetUserUid = target.uid,
                      targetUsername = target.username,
                      reason = reason,
                      details = details,
                    )
                  }
                },
              )
            }

            composable(route = ZorvexDestination.FollowList.route) {
              val session = activeSession ?: return@composable
              val creatorVm = creatorSocialViewModel ?: return@composable
              val followUiState by creatorVm.followListState.collectAsStateWithLifecycle()

              FollowListScreen(
                uiState = followUiState,
                viewerUid = session.account.uid,
                onSelectMode = creatorVm::selectFollowListMode,
                onToggleFollowUser = creatorVm::toggleFollowEdgeUser,
                onOpenCreatorProfile = openCreatorProfile,
                onNavigateBack = { navController.popBackStack() },
              )
            }
          }

          if (
            activeSession != null &&
              activeSession.profile.verified &&
              activeSession.account.uid.isNotBlank() &&
              activeSession.account.uid !in userPreferences.verifiedRevealSeenUids
          ) {
            VerifiedCelebrationOverlay(
              visible = true,
              username = activeSession.profile.username,
              onDismiss = {
                scope.launch {
                  appContainer.userPreferencesRepository.markVerifiedRevealSeen(activeSession.account.uid)
                }
              },
            )
          }
        }
      }
    }
  }
}
