package com.example.app

import android.content.Context
import com.example.R
import com.example.core.common.DefaultDispatchersProvider
import com.example.core.common.DispatchersProvider
import com.example.core.config.AppEnvironment
import com.example.core.telemetry.CrashReporter
import com.example.core.telemetry.LogcatCrashReporter
import com.example.data.auth.FirebaseAuthRepository
import com.example.data.backend.FirebaseBackendAdapter
import com.example.data.backend.LocalFoundationGateway
import com.example.data.backend.SupabaseBackendAdapter
import com.example.data.firestore.FirestoreSocialRepository
import com.example.data.firestore.FirestoreUserProfileRepository
import com.example.data.local.drafts.RoomVideoDraftRepository
import com.example.data.local.drafts.ZorvexDraftDatabase
import com.example.data.local.preferences.DataStoreUserPreferencesRepository
import com.example.data.local.preferences.InMemoryUserPreferencesRepository
import com.example.data.local.preferences.UserPreferencesRepository
import com.example.data.remote.SupabaseMediaStoragePlaceholder
import com.example.data.social.InMemorySocialRepository
import com.example.domain.repository.AuthRepository
import com.example.domain.repository.BackendGateway
import com.example.domain.repository.MediaStorageRepository
import com.example.domain.repository.SocialRepository
import com.example.domain.repository.UserProfileRepository
import com.example.domain.repository.VideoDraftRepository
import com.example.features.upload.editor.Media3VideoProcessor
import com.example.features.upload.editor.VideoProcessor
import com.example.ui.theme.ThemeController
import com.example.ui.theme.ZorvexThemeMode
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

/**
 * Dependency container for ZORVEX Stage 07.
 * Isolates concrete Firebase, Room, DataStore, and Media3 instances behind domain interfaces.
 */
interface AppContainer {
  val environment: AppEnvironment
  val dispatchers: DispatchersProvider
  val crashReporter: CrashReporter
  val backendGateways: List<BackendGateway>
  val authRepository: AuthRepository
  val userProfileRepository: UserProfileRepository
  val socialRepository: SocialRepository
  val userPreferencesRepository: UserPreferencesRepository
  val mediaStorageRepository: MediaStorageRepository
  val videoDraftRepository: VideoDraftRepository
  val videoProcessor: VideoProcessor
  val themeController: ThemeController
}

class DefaultAppContainer(
  context: Context? = null,
  override val environment: AppEnvironment =
    AppEnvironment(stageNumber = 7, stageTitle = "COMPLETE SOCIAL PLATFORM", isExternalBackendEnabled = true),
  override val dispatchers: DispatchersProvider = DefaultDispatchersProvider(),
  override val crashReporter: CrashReporter = LogcatCrashReporter(),
  override val themeController: ThemeController = ThemeController(ZorvexThemeMode.DARK),
  private val authRepositoryOverride: AuthRepository? = null,
  private val userProfileRepositoryOverride: UserProfileRepository? = null,
  private val mediaStorageRepositoryOverride: MediaStorageRepository? = null,
  private val videoDraftRepositoryOverride: VideoDraftRepository? = null,
  private val videoProcessorOverride: VideoProcessor? = null,
  private val socialRepositoryOverride: SocialRepository? = null,
  private val userPreferencesRepositoryOverride: UserPreferencesRepository? = null,
) : AppContainer {

  private val appContext = context?.applicationContext

  private val firebaseAuth by lazy { Firebase.auth }

  private val firestoreDb: FirebaseFirestore by lazy {
    val ctx =
      checkNotNull(appContext) {
        "Application Context is required to initialize named FirebaseFirestore instance."
      }
    val databaseId = ctx.getString(R.string.firestore_database_id)
    FirebaseFirestore.getInstance(databaseId)
  }

  private val draftDatabase: ZorvexDraftDatabase by lazy {
    val ctx =
      checkNotNull(appContext) {
        "Application Context is required to initialize local Room draft database."
      }
    ZorvexDraftDatabase.getInstance(ctx)
  }

  override val backendGateways: List<BackendGateway> by lazy {
    listOf(
      LocalFoundationGateway(),
      FirebaseBackendAdapter(appContext),
      SupabaseBackendAdapter(),
    )
  }

  override val authRepository: AuthRepository by lazy {
    authRepositoryOverride ?: FirebaseAuthRepository(firebaseAuth, crashReporter)
  }

  override val userProfileRepository: UserProfileRepository by lazy {
    userProfileRepositoryOverride ?: FirestoreUserProfileRepository(firestoreDb, firebaseAuth)
  }

  override val socialRepository: SocialRepository by lazy {
    socialRepositoryOverride
      ?: run {
        val ctx = appContext
        val isMockedTest = authRepositoryOverride != null || userProfileRepositoryOverride != null
        if (isMockedTest || ctx == null || FirebaseApp.getApps(ctx).isEmpty()) {
          InMemorySocialRepository()
        } else {
          FirestoreSocialRepository(firestoreDb, firebaseAuth)
        }
      }
  }

  override val userPreferencesRepository: UserPreferencesRepository by lazy {
    userPreferencesRepositoryOverride
      ?: appContext?.let { DataStoreUserPreferencesRepository(it) }
      ?: InMemoryUserPreferencesRepository()
  }

  override val mediaStorageRepository: MediaStorageRepository by lazy {
    mediaStorageRepositoryOverride
      ?: appContext?.let { com.example.data.remote.CloudinaryMediaStorageRepository(it) }
      ?: SupabaseMediaStoragePlaceholder()
  }

  override val videoDraftRepository: VideoDraftRepository by lazy {
    videoDraftRepositoryOverride
      ?: RoomVideoDraftRepository(
        appContext = checkNotNull(appContext) { "Application Context is required." },
        draftDao = draftDatabase.videoDraftDao(),
      )
  }

  override val videoProcessor: VideoProcessor by lazy {
    videoProcessorOverride
      ?: Media3VideoProcessor(
        appContext = checkNotNull(appContext) { "Application Context is required." },
      )
  }
}
