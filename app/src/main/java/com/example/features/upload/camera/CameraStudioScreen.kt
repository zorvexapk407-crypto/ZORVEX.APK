package com.example.features.upload.camera

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.FallbackStrategy
import androidx.camera.video.FileOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CollectionsBookmark
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.domain.model.CameraFacing
import com.example.domain.model.CameraFlashMode
import com.example.domain.model.CameraResolutionOption
import com.example.domain.model.SelectedVideoSource
import com.example.features.upload.editor.VideoFilterCatalog
import com.example.ui.components.AtmosphericBackdrop
import com.example.ui.components.LiquidGlassSurface
import com.example.ui.components.SystemBatteryPill
import com.example.ui.components.ZorvexGlassButton
import com.example.ui.components.ZorvexGlassOutlinedButton
import com.example.ui.theme.ZorvexThemeTokens
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale
import java.util.concurrent.TimeUnit

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CameraStudioScreen(
  uiState: CameraStudioUiState,
  onPermissionResult: (Boolean, Boolean) -> Unit,
  onCapabilitiesResolved: (Boolean, Boolean, Boolean, List<CameraResolutionOption>) -> Unit,
  onCameraProviderUnavailable: (String) -> Unit,
  onSwitchCamera: () -> Unit,
  onCycleFlash: () -> Unit,
  onSelectResolution: (String) -> Unit,
  onRecordingStarting: () -> Unit,
  onRecordingProgress: (Long) -> Unit,
  onRecordingCompleted: (SelectedVideoSource) -> Unit,
  onRecordingError: (String) -> Unit,
  onDiscardClip: () -> Unit,
  onOpenClipInEditor: (SelectedVideoSource) -> Unit,
  onOpenGalleryFallback: () -> Unit,
  onNavigateBack: () -> Unit,
  onSelectCaptureMode: (CameraCaptureMode) -> Unit = {},
  onSelectBottomTab: (CameraStudioBottomTab) -> Unit = {},
  onCycleTimer: () -> Unit = {},
  onSelectFilter: (String) -> Unit = {},
  onSelectMusicTrack: (String, String) -> Unit = { _, _ -> },
  onToggleFiltersTray: () -> Unit = {},
  onSetShowSoundSheet: (Boolean) -> Unit = {},
  onToggleMoreTools: () -> Unit = {},
  onSetShowTextStoryDialog: (Boolean) -> Unit = {},
  onSetCountdownRemaining: (Int) -> Unit = {},
  onQuickMediaPicked: ((String) -> Unit)? = null,
  onOpenDraftsHub: (() -> Unit)? = null,
) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val colors = ZorvexThemeTokens.colors
  val scope = rememberCoroutineScope()

  var activeRecording by remember { mutableStateOf<Recording?>(null) }
  var boundCamera by remember { mutableStateOf<Camera?>(null) }
  var boundVideoCapture by remember { mutableStateOf<VideoCapture<Recorder>?>(null) }
  var boundImageCapture by remember { mutableStateOf<ImageCapture?>(null) }
  var cameraProviderRef by remember { mutableStateOf<ProcessCameraProvider?>(null) }
  var previewViewRef by remember { mutableStateOf<PreviewView?>(null) }
  var lastClipFile by remember { mutableStateOf<File?>(null) }
  var lastBoundConfig by remember { mutableStateOf<CameraBindConfig?>(null) }
  var showResolutionSheet by remember { mutableStateOf(false) }

  BackHandler {
    activeRecording?.stop()
    activeRecording = null
    cameraProviderRef?.unbindAll()
    onNavigateBack()
  }

  val permissionLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { results ->
      val cam = results[Manifest.permission.CAMERA] == true
      val mic = results[Manifest.permission.RECORD_AUDIO] == true
      onPermissionResult(cam, mic)
    }

  val quickGalleryLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
      if (uri != null) {
        runCatching {
          context.contentResolver.takePersistableUriPermission(
            uri,
            Intent.FLAG_GRANT_READ_URI_PERMISSION,
          )
        }
        if (onQuickMediaPicked != null) {
          onQuickMediaPicked(uri.toString())
        } else {
          onOpenGalleryFallback()
        }
      }
    }

  // Sync current permission state on entry
  LaunchedEffect(Unit) {
    val camGranted =
      ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
        PackageManager.PERMISSION_GRANTED
    val micGranted =
      ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
        PackageManager.PERMISSION_GRANTED
    if (camGranted && micGranted) {
      onPermissionResult(true, true)
    }
  }

  // Auto-stop recording when max mode duration reached (15s, 60s, 10m)
  LaunchedEffect(uiState.recordingStatus, uiState.captureMode) {
    val rec = uiState.recordingStatus as? CameraRecordingStatus.Recording ?: return@LaunchedEffect
    val limit = uiState.captureMode.maxDurationMs ?: return@LaunchedEffect
    if (rec.elapsedMs >= limit) {
      activeRecording?.stop()
      activeRecording = null
    }
  }

  DisposableEffect(lifecycleOwner) {
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_STOP || event == Lifecycle.Event.ON_PAUSE) {
        activeRecording?.stop()
        activeRecording = null
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose {
      lifecycleOwner.lifecycle.removeObserver(observer)
      activeRecording?.stop()
      activeRecording = null
      lastBoundConfig = null
      runCatching { cameraProviderRef?.unbindAll() }
    }
  }

  LaunchedEffect(uiState.flashMode, boundCamera, uiState.flashSupported) {
    val cam = boundCamera ?: return@LaunchedEffect
    if (uiState.flashSupported && cam.cameraInfo.hasFlashUnit()) {
      cam.cameraControl.enableTorch(uiState.flashMode == CameraFlashMode.TORCH)
    }
  }

  val isPhotoCaptureMode = uiState.captureMode == CameraCaptureMode.PHOTO
  LaunchedEffect(
    uiState.permissionStatus,
    uiState.facing,
    uiState.selectedResolutionId,
    isPhotoCaptureMode,
    previewViewRef,
  ) {
    if (uiState.permissionStatus != CameraPermissionStatus.GRANTED) return@LaunchedEffect
    if (activeRecording != null || uiState.recordingStatus is CameraRecordingStatus.Recording) {
      return@LaunchedEffect
    }
    val previewView = previewViewRef ?: return@LaunchedEffect
    val desiredConfig = CameraBindConfig(uiState.facing, uiState.selectedResolutionId, isPhotoCaptureMode, previewView)
    if (lastBoundConfig == desiredConfig) {
      return@LaunchedEffect
    }

    val providerFuture =
      runCatching { ProcessCameraProvider.getInstance(context) }.getOrElse { err ->
        onCameraProviderUnavailable(err.localizedMessage ?: "CameraX is unavailable on this device.")
        return@LaunchedEffect
      }

    providerFuture.addListener(
      {
        try {
          val provider = providerFuture.get()
          cameraProviderRef = provider

          val hasBack = runCatching { provider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA) }.getOrDefault(false)
          val hasFront = runCatching { provider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA) }.getOrDefault(false)
          if (!hasBack && !hasFront) {
            onCapabilitiesResolved(false, false, false, emptyList())
            return@addListener
          }

          val selector =
            when {
              uiState.facing == CameraFacing.FRONT && hasFront -> CameraSelector.DEFAULT_FRONT_CAMERA
              hasBack -> CameraSelector.DEFAULT_BACK_CAMERA
              else -> CameraSelector.DEFAULT_FRONT_CAMERA
            }

          val cameraInfo = provider.getCameraInfo(selector)
          val flashSupported = cameraInfo.hasFlashUnit()
          val qualityCapabilities = Recorder.getVideoCapabilities(cameraInfo)
          val supportedQualities =
            qualityCapabilities.getSupportedQualities(androidx.camera.core.DynamicRange.SDR)
          val uhd8kLabel = context.getString(R.string.camera_res_8k)
          val mappedResolutions =
            buildList {
              if (supportedQualities.isNotEmpty()) {
                add(CameraResolutionOption(id = "uhd_8k", label = uhd8kLabel))
              }
              supportedQualities.forEach { quality ->
                add(CameraResolutionOption(id = qualityToId(quality), label = qualityToLabel(quality)))
              }
            }

          onCapabilitiesResolved(hasBack, hasFront, flashSupported, mappedResolutions)

          val chosenQuality =
            if (uiState.selectedResolutionId == "uhd_8k") {
              supportedQualities.firstOrNull() ?: Quality.FHD
            } else {
              supportedQualities.firstOrNull { qualityToId(it) == uiState.selectedResolutionId }
                ?: supportedQualities.firstOrNull { it == Quality.FHD }
                ?: supportedQualities.firstOrNull { it == Quality.HD }
                ?: supportedQualities.firstOrNull()
                ?: Quality.SD
            }

          val preview =
            Preview.Builder().build().also {
              it.surfaceProvider = previewView.surfaceProvider
            }

          provider.unbindAll()
          if (isPhotoCaptureMode) {
            val imageCapture = ImageCapture.Builder().build()
            val camera = provider.bindToLifecycle(lifecycleOwner, selector, preview, imageCapture)
            lastBoundConfig = desiredConfig
            boundCamera = camera
            boundImageCapture = imageCapture
            boundVideoCapture = null
          } else {
            val qualitySelector =
              QualitySelector.from(chosenQuality, FallbackStrategy.lowerQualityOrHigherThan(Quality.SD))
            val recorder =
              Recorder.Builder()
                .setQualitySelector(qualitySelector)
                .build()
            val videoCapture = VideoCapture.withOutput(recorder)
            val camera = provider.bindToLifecycle(lifecycleOwner, selector, preview, videoCapture)
            lastBoundConfig = desiredConfig
            boundCamera = camera
            boundVideoCapture = videoCapture
            boundImageCapture = null
          }
        } catch (t: Throwable) {
          onCameraProviderUnavailable(t.localizedMessage ?: "Unable to bind CameraX preview.")
        }
      },
      ContextCompat.getMainExecutor(context),
    )
  }

  val activeFilter = remember(uiState.selectedFilterId) { VideoFilterCatalog.findById(uiState.selectedFilterId) }

  AtmosphericBackdrop(modifier = Modifier.fillMaxSize().testTag("camera_studio_screen")) {
    when {
      uiState.permissionStatus != CameraPermissionStatus.GRANTED -> {
        CameraPermissionGate(
          denied = uiState.permissionStatus == CameraPermissionStatus.DENIED,
          onRequestPermissions = {
            permissionLauncher.launch(
              arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO),
            )
          },
          onOpenGallery = {
            if (onQuickMediaPicked != null) {
              quickGalleryLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo),
              )
            } else {
              onOpenGalleryFallback()
            }
          },
          onOpenDrafts = onOpenDraftsHub,
          onBack = onNavigateBack,
        )
      }

      !uiState.isCameraAvailable -> {
        CameraUnavailableCard(
          reason = uiState.hardwareUnavailableReason ?: stringResource(id = R.string.studio_camera_unavailable),
          onOpenGallery = onOpenGalleryFallback,
          onBack = onNavigateBack,
        )
      }

      else -> {
        Box(modifier = Modifier.fillMaxSize()) {
          AndroidView(
            factory = { ctx ->
              PreviewView(ctx).apply {
                scaleType = PreviewView.ScaleType.FILL_CENTER
                implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                previewViewRef = this
              }
            },
            modifier = Modifier.fillMaxSize().testTag("camera_preview_view"),
          )

          // Live Filter atmosphere tint over camera preview
          if (activeFilter.id != "original") {
            Box(
              modifier =
                Modifier.fillMaxSize()
                  .background(
                    Brush.verticalGradient(
                      listOf(
                        Color(
                          red = (0.30f * activeFilter.redScale).coerceIn(0f, 1f),
                          green = (0.24f * activeFilter.greenScale).coerceIn(0f, 1f),
                          blue = (0.36f * activeFilter.blueScale).coerceIn(0f, 1f),
                          alpha = 0.24f,
                        ),
                        Color.Transparent,
                      ),
                    ),
                  ),
            )
          }

          // Top TikTok-style Bar: Close (X), Add Sound Pill, Battery
          Row(
            modifier = Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            IconButton(
              onClick = {
                activeRecording?.stop()
                cameraProviderRef?.unbindAll()
                onNavigateBack()
              },
              modifier =
                Modifier.minimumInteractiveComponentSize()
                  .clip(CircleShape)
                  .background(colors.obsidianBackdrop.copy(alpha = 0.48f))
                  .testTag("camera_back_button"),
            ) {
              Icon(
                imageVector = Icons.Filled.Close,
                contentDescription = stringResource(id = R.string.cd_navigate_back),
                tint = Color.White,
              )
            }

            Row(
              modifier =
                Modifier.minimumInteractiveComponentSize()
                  .clip(RoundedCornerShape(100.dp))
                  .background(colors.obsidianBackdrop.copy(alpha = 0.56f))
                  .border(1.dp, colors.hairlineBorder, RoundedCornerShape(100.dp))
                  .clickable { onSetShowSoundSheet(true) }
                  .padding(horizontal = 14.dp, vertical = 8.dp)
                  .testTag("camera_add_sound_button"),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Icon(
                imageVector = Icons.Filled.MusicNote,
                contentDescription = null,
                tint = if (uiState.selectedMusicTitle.isNotBlank()) colors.cyanGlow else Color.White,
                modifier = Modifier.size(16.dp),
              )
              Text(
                text = uiState.selectedMusicTitle.ifBlank { stringResource(id = R.string.camera_add_sound) },
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }

            SystemBatteryPill()
          }

          // Recording / Status indicator pill
          val statusText =
            when (val s = uiState.recordingStatus) {
              is CameraRecordingStatus.Recording -> "REC • ${formatElapsed(s.elapsedMs)}"
              CameraRecordingStatus.Starting -> "INITIALIZING…"
              is CameraRecordingStatus.Recorded -> "READY • ${formatElapsed(s.clip.durationMs)}"
              is CameraRecordingStatus.Error -> "ERROR"
              CameraRecordingStatus.Idle ->
                if (activeFilter.id != "original") activeFilter.name else uiState.captureMode.label
            }
          Box(
            modifier =
              Modifier.align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 64.dp)
                .clip(RoundedCornerShape(100.dp))
                .background(colors.obsidianBackdrop.copy(alpha = 0.55f))
                .border(
                  1.dp,
                  if (uiState.recordingStatus is CameraRecordingStatus.Recording) colors.crimsonGlow else colors.cyanGlow.copy(alpha = 0.5f),
                  RoundedCornerShape(100.dp),
                )
                .padding(horizontal = 12.dp, vertical = 5.dp)
                .testTag("camera_status_pill"),
          ) {
            Text(
              text = statusText,
              style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
              color = if (uiState.recordingStatus is CameraRecordingStatus.Recording) colors.crimsonGlow else colors.cyanGlow,
            )
          }

          // Right vertical tool rail (Flip, Flash, Timer, Filters 44, Resolution, More)
          CameraRightControlRail(
            uiState = uiState,
            onSwitchCamera = onSwitchCamera,
            onCycleFlash = onCycleFlash,
            onCycleTimer = onCycleTimer,
            onToggleFilters = onToggleFiltersTray,
            onToggleMore = onToggleMoreTools,
            onOpenResolutionSheet = { showResolutionSheet = true },
            modifier =
              Modifier.align(Alignment.TopEnd)
                .statusBarsPadding()
                .padding(top = 64.dp, end = 12.dp),
          )

          // Countdown timer number overlay
          if (uiState.countdownRemainingSec > 0) {
            Text(
              text = uiState.countdownRemainingSec.toString(),
              style = MaterialTheme.typography.displayLarge.copy(fontSize = 84.sp, fontWeight = FontWeight.Black),
              color = colors.cyanGlow,
              modifier = Modifier.align(Alignment.Center),
            )
          }

          // Bottom TikTok Capture Cluster
          Column(
            modifier =
              Modifier.align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            if (uiState.recordingStatus is CameraRecordingStatus.Error) {
              LiquidGlassSurface(modifier = Modifier.fillMaxWidth()) {
                Text(
                  text = uiState.recordingStatus.message,
                  style = MaterialTheme.typography.bodySmall,
                  color = colors.crimsonGlow,
                  modifier = Modifier.padding(10.dp),
                )
              }
            }

            if (uiState.showFiltersTray) {
              CameraFilterCarouselTray(
                selectedFilterId = uiState.selectedFilterId,
                onSelectFilter = onSelectFilter,
              )
            }

            // Capture mode selector strip: 10m | 60s | 15s | PHOTO | TEXT
            Row(
              modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
              horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              CameraCaptureMode.entries.forEach { mode ->
                val selected = mode == uiState.captureMode
                Box(
                  modifier =
                    Modifier.minimumInteractiveComponentSize()
                      .clip(RoundedCornerShape(100.dp))
                      .background(if (selected) Color.White else Color.Transparent)
                      .clickable { onSelectCaptureMode(mode) }
                      .padding(horizontal = 12.dp, vertical = 6.dp)
                      .testTag("camera_mode_${mode.name.lowercase(Locale.US)}"),
                  contentAlignment = Alignment.Center,
                ) {
                  Text(
                    text = mode.label,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = if (selected) Color.Black else Color.White.copy(alpha = 0.85f),
                  )
                }
              }
            }

            when (val status = uiState.recordingStatus) {
              is CameraRecordingStatus.Recorded -> {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                  ZorvexGlassOutlinedButton(
                    text = stringResource(id = R.string.studio_camera_retake_action),
                    icon = Icons.Filled.Close,
                    onClick = {
                      lastClipFile?.delete()
                      lastClipFile = null
                      onDiscardClip()
                    },
                    accentColor = colors.crimsonGlow,
                    modifier = Modifier.weight(1f).testTag("camera_discard_button"),
                  )
                  ZorvexGlassButton(
                    text = stringResource(id = R.string.studio_camera_preview_action),
                    icon = Icons.Filled.Check,
                    onClick = { onOpenClipInEditor(status.clip) },
                    accentColor = colors.cyanGlow,
                    modifier = Modifier.weight(1f).testTag("camera_preview_editor_button"),
                  )
                }
              }

              else -> {
                val isRecording = status is CameraRecordingStatus.Recording
                val isPhotoMode = uiState.captureMode == CameraCaptureMode.PHOTO
                val launchShutterAction: () -> Unit = {
                  if (uiState.captureMode == CameraCaptureMode.TEXT) {
                    onSetShowTextStoryDialog(true)
                  } else if (isPhotoMode) {
                    val ic = boundImageCapture
                    if (ic != null) {
                      capturePhotoToFile(
                        context = context,
                        imageCapture = ic,
                        onCaptured = { source -> onOpenClipInEditor(source) },
                        onError = onRecordingError,
                      )
                    } else {
                      onRecordingError("Photo capture lens is initializing. Try again.")
                    }
                  } else {
                    val vc = boundVideoCapture
                    if (isRecording) {
                      activeRecording?.stop()
                      activeRecording = null
                    } else if (vc != null) {
                      startCameraXRecording(
                        context = context,
                        videoCapture = vc,
                        onFileCreated = { lastClipFile = it },
                        onStarting = onRecordingStarting,
                        onProgress = onRecordingProgress,
                        onCompleted = {
                          activeRecording = null
                          onRecordingCompleted(it)
                        },
                        onError = {
                          activeRecording = null
                          onRecordingError(it)
                        },
                      )?.also { activeRecording = it }
                    }
                  }
                }

                // Quick filter bubbles left + Shutter center + Zero-permission Gallery Pick right (matching 0efd37ba.jpg)
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  VideoFilterCatalog.presets.drop(1).take(2).forEach { quickPreset ->
                    val selected = uiState.selectedFilterId == quickPreset.id
                    Box(
                      modifier =
                        Modifier.minimumInteractiveComponentSize()
                          .size(46.dp)
                          .clip(CircleShape)
                          .background(
                            Brush.linearGradient(
                              listOf(
                                Color(
                                  red = (0.4f * quickPreset.redScale).coerceIn(0f, 1f),
                                  green = (0.5f * quickPreset.greenScale).coerceIn(0f, 1f),
                                  blue = (0.9f * quickPreset.blueScale).coerceIn(0f, 1f),
                                ),
                                Color(
                                  red = (0.9f * quickPreset.redScale).coerceIn(0f, 1f),
                                  green = (0.3f * quickPreset.greenScale).coerceIn(0f, 1f),
                                  blue = (0.6f * quickPreset.blueScale).coerceIn(0f, 1f),
                                ),
                              ),
                            ),
                          )
                          .border(
                            if (selected) 2.5.dp else 1.5.dp,
                            if (selected) colors.cyanGlow else Color.White.copy(alpha = 0.8f),
                            CircleShape,
                          )
                          .clickable { onSelectFilter(quickPreset.id) }
                          .testTag("camera_quick_filter_${quickPreset.id}"),
                      contentAlignment = Alignment.Center,
                    ) {
                      Text(
                        text = quickPreset.name.take(4),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                        color = Color.White,
                      )
                    }
                  }

                  // Center Shutter Button
                  Button(
                    onClick = {
                      if (!isRecording && uiState.timerSeconds > 0 && uiState.countdownRemainingSec == 0) {
                        scope.launch {
                          for (sec in uiState.timerSeconds downTo 1) {
                            onSetCountdownRemaining(sec)
                            delay(1_000L)
                          }
                          onSetCountdownRemaining(0)
                          launchShutterAction()
                        }
                      } else {
                        launchShutterAction()
                      }
                    },
                    colors =
                      ButtonDefaults.buttonColors(
                        containerColor =
                          when {
                            isRecording -> colors.crimsonGlow
                            isPhotoMode -> Color.White
                            else -> colors.cyanGlow
                          },
                        contentColor = colors.obsidianBackdrop,
                      ),
                    shape = CircleShape,
                    modifier =
                      Modifier.size(76.dp)
                        .border(3.dp, Color.White, CircleShape)
                        .testTag("camera_record_button"),
                  ) {
                    Icon(
                      imageVector =
                        when {
                          isRecording -> Icons.Filled.Stop
                          isPhotoMode -> Icons.Filled.CameraAlt
                          else -> Icons.Filled.Videocam
                        },
                      contentDescription =
                        stringResource(
                          id = if (isRecording) R.string.studio_camera_record_stop else R.string.studio_camera_record_start,
                        ),
                      modifier = Modifier.size(30.dp),
                    )
                  }

                  // Zero-permission Photo & Video Gallery Picker Button (directly opens Editor)
                  Box(
                    modifier =
                      Modifier.minimumInteractiveComponentSize()
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(colors.violetGlow.copy(alpha = 0.88f))
                        .border(2.dp, Color.White, CircleShape)
                        .clickable {
                          quickGalleryLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo),
                          )
                        }
                        .testTag("camera_gallery_quick_button"),
                    contentAlignment = Alignment.Center,
                  ) {
                    Icon(
                      imageVector = Icons.Filled.PhotoLibrary,
                      contentDescription = stringResource(id = R.string.studio_gallery_pick_media),
                      tint = Color.White,
                      modifier = Modifier.size(22.dp),
                    )
                  }

                  val fourthFilter = VideoFilterCatalog.presets[3]
                  Box(
                    modifier =
                      Modifier.minimumInteractiveComponentSize()
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(colors.glassFill.copy(alpha = 0.72f))
                        .border(1.5.dp, Color.White.copy(alpha = 0.8f), CircleShape)
                        .clickable { onToggleFiltersTray() }
                        .testTag("camera_quick_more_filters"),
                    contentAlignment = Alignment.Center,
                  ) {
                    Text(
                      text = "+${VideoFilterCatalog.presets.size}",
                      style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                      color = Color.White,
                    )
                  }
                }

                // Bottom row: Drafts Hub + CAMERA / CREATE tabs
                Row(
                  modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  if (onOpenDraftsHub != null) {
                    Row(
                      modifier =
                        Modifier.minimumInteractiveComponentSize()
                          .clip(RoundedCornerShape(12.dp))
                          .background(colors.obsidianBackdrop.copy(alpha = 0.58f))
                          .border(1.dp, colors.hairlineBorder, RoundedCornerShape(12.dp))
                          .clickable(onClick = onOpenDraftsHub)
                          .padding(horizontal = 10.dp, vertical = 6.dp)
                          .testTag("camera_drafts_hub_button"),
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                      Icon(
                        imageVector = Icons.Filled.CollectionsBookmark,
                        contentDescription = stringResource(id = R.string.camera_drafts_label),
                        tint = colors.cyanGlow,
                        modifier = Modifier.size(16.dp),
                      )
                      Text(
                        text = stringResource(id = R.string.camera_drafts_label),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = Color.White,
                      )
                    }
                  } else {
                    Spacer(modifier = Modifier.size(48.dp))
                  }

                  Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                    CameraStudioBottomTab.entries.forEach { tab ->
                      val selected = tab == uiState.bottomTab
                      Text(
                        text =
                          if (tab == CameraStudioBottomTab.CAMERA) stringResource(id = R.string.camera_tab_camera)
                          else stringResource(id = R.string.camera_tab_create),
                        style =
                          MaterialTheme.typography.labelLarge.copy(
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                          ),
                        color = if (selected) Color.White else Color.White.copy(alpha = 0.58f),
                        modifier =
                          Modifier.minimumInteractiveComponentSize()
                            .clickable {
                              onSelectBottomTab(tab)
                              if (tab == CameraStudioBottomTab.CREATE && onOpenDraftsHub != null) {
                                onOpenDraftsHub()
                              }
                            }
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                            .testTag("camera_bottom_tab_${tab.name.lowercase(Locale.US)}"),
                      )
                    }
                  }

                  Spacer(modifier = Modifier.size(48.dp))
                }
              }
            }
          }
        }
      }
    }

    if (uiState.showSoundSheet) {
      CameraSoundPickerSheet(
        selectedTrackId = uiState.selectedMusicTrackId,
        onSelectTrack = onSelectMusicTrack,
        onDismiss = { onSetShowSoundSheet(false) },
      )
    }

    if (uiState.showTextStoryDialog) {
      TextStoryComposerDialog(
        onDismiss = { onSetShowTextStoryDialog(false) },
        onCreateTextCard = { source ->
          onSetShowTextStoryDialog(false)
          onOpenClipInEditor(source)
        },
      )
    }

    if (showResolutionSheet && uiState.supportedResolutions.isNotEmpty()) {
      ModalBottomSheet(onDismissRequest = { showResolutionSheet = false }) {
        Column(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 24.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Text(
            text = "Camera Resolution",
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
          )
          uiState.supportedResolutions.forEach { res ->
            val selected = res.id == uiState.selectedResolutionId
            Row(
              modifier =
                Modifier.fillMaxWidth()
                  .clip(RoundedCornerShape(14.dp))
                  .background(if (selected) colors.cyanSoft else colors.glassFill)
                  .border(1.dp, if (selected) colors.cyanGlow else colors.hairlineBorder, RoundedCornerShape(14.dp))
                  .clickable {
                    onSelectResolution(res.id)
                    showResolutionSheet = false
                  }
                  .padding(horizontal = 14.dp, vertical = 12.dp)
                  .testTag("camera_res_${res.id}"),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(text = res.label, style = MaterialTheme.typography.titleSmall)
              if (selected) {
                Icon(imageVector = Icons.Filled.Check, contentDescription = null, tint = colors.cyanGlow)
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun CameraPermissionGate(
  denied: Boolean,
  onRequestPermissions: () -> Unit,
  onOpenGallery: () -> Unit,
  onOpenDrafts: (() -> Unit)?,
  onBack: () -> Unit,
) {
  val colors = ZorvexThemeTokens.colors
  Column(
    modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(24.dp),
    verticalArrangement = Arrangement.Center,
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    LiquidGlassSurface(modifier = Modifier.fillMaxWidth().testTag("camera_permission_card")) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Icon(
          imageVector = Icons.Filled.Videocam,
          contentDescription = null,
          tint = if (denied) colors.crimsonGlow else colors.cyanGlow,
          modifier = Modifier.size(44.dp),
        )
        Text(
          text = stringResource(id = R.string.studio_camera_perm_title),
          style = MaterialTheme.typography.headlineMedium,
          color = MaterialTheme.colorScheme.onSurface,
          textAlign = TextAlign.Center,
        )
        Text(
          text =
            if (denied) {
              stringResource(id = R.string.studio_camera_perm_denied)
            } else {
              stringResource(id = R.string.studio_camera_perm_desc)
            },
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(4.dp))
        ZorvexGlassButton(
          text = stringResource(id = R.string.studio_camera_perm_grant),
          icon = Icons.Filled.Videocam,
          onClick = onRequestPermissions,
          modifier = Modifier.fillMaxWidth().testTag("camera_request_permissions_button"),
        )
        ZorvexGlassOutlinedButton(
          text = stringResource(id = R.string.studio_gallery_pick_media),
          icon = Icons.Filled.PhotoLibrary,
          onClick = onOpenGallery,
          accentColor = colors.violetGlow,
          modifier = Modifier.fillMaxWidth().testTag("camera_fallback_gallery_button"),
        )
        if (onOpenDrafts != null) {
          ZorvexGlassOutlinedButton(
            text = stringResource(id = R.string.camera_drafts_label),
            icon = Icons.Filled.CollectionsBookmark,
            onClick = onOpenDrafts,
            accentColor = colors.cyanGlow,
            modifier = Modifier.fillMaxWidth().testTag("camera_drafts_hub_button"),
          )
        }
        ZorvexGlassOutlinedButton(
          text = stringResource(id = R.string.stub_back_action),
          onClick = onBack,
          modifier = Modifier.fillMaxWidth().testTag("camera_permission_back_button"),
        )
      }
    }
  }
}

@Composable
private fun CameraUnavailableCard(
  reason: String,
  onOpenGallery: () -> Unit,
  onBack: () -> Unit,
) {
  val colors = ZorvexThemeTokens.colors
  Column(
    modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(24.dp),
    verticalArrangement = Arrangement.Center,
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    LiquidGlassSurface(modifier = Modifier.fillMaxWidth().testTag("camera_unavailable_card")) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Text(
          text = reason,
          style = MaterialTheme.typography.bodyLarge,
          color = colors.crimsonGlow,
          textAlign = TextAlign.Center,
        )
        ZorvexGlassButton(
          text = stringResource(id = R.string.upload_gallery_title),
          icon = Icons.Filled.PhotoLibrary,
          onClick = onOpenGallery,
          modifier = Modifier.fillMaxWidth(),
        )
        ZorvexGlassOutlinedButton(
          text = stringResource(id = R.string.stub_back_action),
          onClick = onBack,
          modifier = Modifier.fillMaxWidth(),
        )
      }
    }
  }
}

private fun capturePhotoToFile(
  context: Context,
  imageCapture: ImageCapture,
  onCaptured: (SelectedVideoSource) -> Unit,
  onError: (String) -> Unit,
) {
  val dir = File(context.filesDir, "zorvex_captures").apply { mkdirs() }
  val photoFile = File(dir, "zorvex_photo_${System.currentTimeMillis()}.jpg")
  val outputOptions = ImageCapture.OutputFileOptions.Builder(photoFile).build()
  imageCapture.takePicture(
    outputOptions,
    ContextCompat.getMainExecutor(context),
    object : ImageCapture.OnImageSavedCallback {
      override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        runCatching { BitmapFactory.decodeFile(photoFile.absolutePath, opts) }
        val resolvedUri =
          if (photoFile.exists() && photoFile.length() > 0L) {
            Uri.fromFile(photoFile).toString()
          } else {
            outputFileResults.savedUri?.toString() ?: Uri.fromFile(photoFile).toString()
          }
        onCaptured(
          SelectedVideoSource(
            uriString = resolvedUri,
            displayName = photoFile.name,
            durationMs = 5_000L,
            width = opts.outWidth.coerceAtLeast(720),
            height = opts.outHeight.coerceAtLeast(1280),
            mimeType = "image/jpeg",
            fromCamera = true,
          ),
        )
      }

      override fun onError(exception: ImageCaptureException) {
        photoFile.delete()
        onError(exception.localizedMessage ?: "Failed to capture photo.")
      }
    },
  )
}

private fun startCameraXRecording(
  context: Context,
  videoCapture: VideoCapture<Recorder>,
  onFileCreated: (File) -> Unit,
  onStarting: () -> Unit,
  onProgress: (Long) -> Unit,
  onCompleted: (SelectedVideoSource) -> Unit,
  onError: (String) -> Unit,
): Recording? {
  return try {
    onStarting()
    val clipDir = File(context.filesDir, "zorvex_captures").apply { mkdirs() }
    val outputFile = File(clipDir, "zorvex_cam_${System.currentTimeMillis()}.mp4")
    onFileCreated(outputFile)
    val outputOptions = FileOutputOptions.Builder(outputFile).build()
    val hasMicPermission =
      ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
        PackageManager.PERMISSION_GRANTED

    var pendingRecording = videoCapture.output.prepareRecording(context, outputOptions)
    if (hasMicPermission) {
      pendingRecording = pendingRecording.withAudioEnabled()
    }

    pendingRecording.start(ContextCompat.getMainExecutor(context)) { event ->
      when (event) {
        is VideoRecordEvent.Start -> onProgress(0L)
        is VideoRecordEvent.Status -> {
          val elapsedMs = TimeUnit.NANOSECONDS.toMillis(event.recordingStats.recordedDurationNanos)
          onProgress(elapsedMs)
        }
        is VideoRecordEvent.Finalize -> {
          if (event.hasError() && (!outputFile.exists() || outputFile.length() == 0L)) {
            outputFile.delete()
            onError("Recording interrupted (code ${event.error}). Please retry.")
          } else {
            var width = 1080
            var height = 1920
            var measuredDurationMs =
              TimeUnit.NANOSECONDS.toMillis(event.recordingStats.recordedDurationNanos)
            val retriever = MediaMetadataRetriever()
            try {
              retriever.setDataSource(outputFile.absolutePath)
              width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: width
              height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: height
              val metaDur = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
              if (metaDur > 0L) measuredDurationMs = metaDur
            } catch (_: Throwable) {
              // Fall back to stats duration
            } finally {
              runCatching { retriever.release() }
            }
            val resolvedUri =
              if (outputFile.exists() && outputFile.length() > 0L) {
                Uri.fromFile(outputFile).toString()
              } else {
                event.outputResults.outputUri.toString()
              }
            onCompleted(
              SelectedVideoSource(
                uriString = resolvedUri,
                displayName = outputFile.name,
                durationMs = measuredDurationMs.coerceAtLeast(500L),
                width = width.coerceAtLeast(1),
                height = height.coerceAtLeast(1),
                mimeType = "video/mp4",
                fromCamera = true,
              ),
            )
          }
        }
      }
    }
  } catch (t: Throwable) {
    onError(t.localizedMessage ?: "Failed to start CameraX video recording.")
    null
  }
}

private data class CameraBindConfig(
  val facing: CameraFacing,
  val resolutionId: String,
  val isPhotoMode: Boolean,
  val previewView: PreviewView,
)

private fun qualityToId(quality: Quality): String =
  when (quality) {
    Quality.UHD -> "uhd"
    Quality.FHD -> "fhd"
    Quality.HD -> "hd"
    Quality.SD -> "sd"
    else -> quality.toString().lowercase(Locale.US)
  }

private fun qualityToLabel(quality: Quality): String =
  when (quality) {
    Quality.UHD -> "4K UHD"
    Quality.FHD -> "1080p"
    Quality.HD -> "720p"
    Quality.SD -> "480p"
    else -> "Auto"
  }

private fun formatElapsed(ms: Long): String {
  val totalSec = (ms / 1000L).coerceAtLeast(0L)
  val min = totalSec / 60L
  val sec = totalSec % 60L
  return String.format(Locale.US, "%02d:%02d", min, sec)
}
