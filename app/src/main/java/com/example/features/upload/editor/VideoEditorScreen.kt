package com.example.features.upload.editor

import android.net.Uri
import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SmartDisplay
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.example.R
import com.example.domain.model.BuiltInStickerCatalog
import com.example.domain.model.VideoCropPreset
import com.example.domain.model.VideoExportState
import com.example.domain.model.VideoVisualEffect
import com.example.ui.components.AtmosphericBackdrop
import com.example.ui.components.LiquidGlassSurface
import com.example.ui.components.SystemBatteryPill
import com.example.ui.components.ZorvexEmptyState
import com.example.ui.components.ZorvexErrorState
import com.example.ui.components.ZorvexGlassButton
import com.example.ui.components.ZorvexGlassOutlinedButton
import com.example.ui.theme.ZorvexThemeTokens
import kotlinx.coroutines.delay
import java.io.File

@OptIn(UnstableApi::class)
@Composable
fun VideoEditorScreen(
  uiState: VideoEditorUiState,
  onSelectToolTab: (EditorToolTab) -> Unit,
  onTrimChanged: (Long, Long) -> Unit,
  onCropSelected: (VideoCropPreset) -> Unit,
  onRotate90: () -> Unit,
  onSpeedSelected: (Float) -> Unit,
  onSelectFilter: (String) -> Unit,
  onResetFilter: () -> Unit,
  onSelectVisualEffect: (VideoVisualEffect) -> Unit,
  onSelectTransition: (com.example.domain.model.VideoTransitionType) -> Unit,
  onSelectMusic: (String, String) -> Unit,
  onOriginalVolumeChanged: (Float) -> Unit,
  onAddedMusicVolumeChanged: (Float) -> Unit,
  onAddText: (String, Long) -> Unit,
  onSelectText: (String) -> Unit,
  onUpdateText: (String, String?, Long?, Float?, Float?, Float?) -> Unit,
  onDeleteText: (String) -> Unit,
  onAddSticker: (String) -> Unit,
  onSelectSticker: (String) -> Unit,
  onUpdateSticker: (String, Float?, Float?, Float?) -> Unit,
  onDeleteSticker: (String) -> Unit,
  onSaveDraft: () -> Unit,
  onStartExport: () -> Unit,
  onCancelExport: () -> Unit,
  onTogglePreviewExported: () -> Unit,
  onNextToPublish: () -> Unit,
  onNavigateBack: () -> Unit,
  onVoiceoverRecorded: (String) -> Unit = {},
  onClearVoiceover: () -> Unit = {},
  onVoiceoverVolumeChanged: (Float) -> Unit = {},
) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val colors = ZorvexThemeTokens.colors
  val draft = uiState.draft

  BackHandler { onNavigateBack() }

  if (draft == null) {
    AtmosphericBackdrop(modifier = Modifier.fillMaxSize().testTag("video_editor_screen")) {
      Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
        ZorvexEmptyState(
          title = "No Video Loaded",
          subtitle = "Record a clip or pick a video from Gallery Import to open the editor.",
          icon = Icons.Filled.SmartDisplay,
        )
      }
    }
    return
  }

  val activePlaybackUri =
    if (uiState.isPreviewingExported && draft.exportedOutputPath.isNotBlank()) {
      Uri.fromFile(File(draft.exportedOutputPath)).toString()
    } else {
      draft.sourceUri
    }

  var isPlaying by remember(activePlaybackUri, draft.isPhotoDraft) { mutableStateOf(false) }
  var isPlayerLoading by remember(activePlaybackUri, draft.isPhotoDraft) { mutableStateOf(!draft.isPhotoDraft) }
  var playerError by remember(activePlaybackUri, draft.isPhotoDraft) { mutableStateOf<String?>(null) }
  var playbackPositionMs by remember(activePlaybackUri, draft.isPhotoDraft) { mutableLongStateOf(draft.editSpec.trimStartMs) }

  val exoPlayer = remember(activePlaybackUri, draft.isPhotoDraft) {
    if (draft.isPhotoDraft) {
      null
    } else {
      runCatching {
        ExoPlayer.Builder(context).build().apply {
          setMediaItem(MediaItem.fromUri(Uri.parse(activePlaybackUri)))
          repeatMode = Player.REPEAT_MODE_ONE
          prepare()
        }
      }.getOrNull()
    }
  }

  // Sync speed & volume with ExoPlayer cleanly
  LaunchedEffect(exoPlayer, draft.editSpec.playbackSpeed, draft.editSpec.originalVolume) {
    exoPlayer?.let { player ->
      player.playbackParameters = PlaybackParameters(draft.editSpec.playbackSpeed)
      player.volume = draft.editSpec.originalVolume
    }
  }

  // Track player position & errors
  DisposableEffect(exoPlayer) {
    val player = exoPlayer
    if (player == null) {
      isPlayerLoading = false
      onDispose {}
    } else {
      val listener =
        object : Player.Listener {
          override fun onPlaybackStateChanged(playbackState: Int) {
            isPlayerLoading = playbackState == Player.STATE_BUFFERING
          }

          override fun onIsPlayingChanged(playing: Boolean) {
            isPlaying = playing
          }

          override fun onPlayerError(error: PlaybackException) {
            isPlayerLoading = false
            playerError = error.localizedMessage ?: "Preview decoder error."
          }
        }
      player.addListener(listener)

      val lifecycleObserver = LifecycleEventObserver { _, event ->
        if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) {
          player.pause()
        }
      }
      lifecycleOwner.lifecycle.addObserver(lifecycleObserver)

      onDispose {
        lifecycleOwner.lifecycle.removeObserver(lifecycleObserver)
        player.removeListener(listener)
        player.release()
      }
    }
  }

  LaunchedEffect(exoPlayer, isPlaying, draft.editSpec.trimStartMs, draft.editSpec.trimEndMs) {
    val player = exoPlayer ?: return@LaunchedEffect
    while (true) {
      playbackPositionMs = player.currentPosition.coerceAtLeast(0L)
      val trimEnd = draft.editSpec.trimEndMs
      if (isPlaying && trimEnd > draft.editSpec.trimStartMs && playbackPositionMs >= trimEnd && !uiState.isPreviewingExported) {
        player.seekTo(draft.editSpec.trimStartMs)
      }
      delay(200L)
    }
  }

  val activeFilter = remember(draft.editSpec.selectedFilterId) { VideoFilterCatalog.findById(draft.editSpec.selectedFilterId) }
  val scrollState = rememberScrollState()

  AtmosphericBackdrop(modifier = Modifier.fillMaxSize().testTag("video_editor_screen")) {
    Column(
      modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding(),
    ) {
      // Top Studio Toolbar (compact so nothing overflows on phone width)
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          modifier = Modifier.weight(1f),
        ) {
          IconButton(
            onClick = onNavigateBack,
            modifier =
              Modifier.minimumInteractiveComponentSize()
                .clip(CircleShape)
                .background(colors.glassFill)
                .border(1.dp, colors.hairlineBorder, CircleShape)
                .testTag("editor_back_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.ArrowBack,
              contentDescription = stringResource(id = R.string.cd_navigate_back),
              tint = MaterialTheme.colorScheme.onSurface,
            )
          }
          Text(
            text = stringResource(id = R.string.studio_editor_title),
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
          SystemBatteryPill()
          ZorvexGlassOutlinedButton(
            text = stringResource(id = R.string.studio_editor_export),
            icon = Icons.Filled.FileDownload,
            onClick = onStartExport,
            enabled = !draft.isMediaMissing && uiState.exportState !is VideoExportState.Exporting,
            accentColor = colors.crimsonGlow,
            modifier = Modifier.testTag("editor_export_button"),
          )
        }
      }

      Column(
        modifier = Modifier.weight(1f).verticalScroll(scrollState).padding(horizontal = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        if (uiState.errorMessage != null) {
          ZorvexErrorState(message = uiState.errorMessage, modifier = Modifier.testTag("editor_error_banner"))
        }

        if (uiState.draftSaveNotice != null) {
          LiquidGlassSurface(modifier = Modifier.fillMaxWidth().testTag("editor_draft_saved_banner")) {
            Text(
              text = uiState.draftSaveNotice,
              style = MaterialTheme.typography.bodySmall,
              color = colors.statusSuccess,
              modifier = Modifier.padding(12.dp),
            )
          }
        }

        // Video Preview Canvas with Crop, Rotation, Filter Tint, FX & Synchronized Text/Stickers
        val stageAspect =
          when (draft.editSpec.cropPreset) {
            VideoCropPreset.ORIGINAL ->
              if (draft.width > 0 && draft.height > 0) {
                (draft.width.toFloat() / draft.height.toFloat()).coerceIn(0.55f, 1.78f)
              } else {
                9f / 14f
              }
            VideoCropPreset.VERTICAL_9_16 -> 9f / 16f
            VideoCropPreset.PORTRAIT_4_5 -> 4f / 5f
            VideoCropPreset.SQUARE_1_1 -> 1f
            VideoCropPreset.CINEMA_16_9 -> 16f / 9f
          }

        LiquidGlassSurface(
          shape = RoundedCornerShape(22.dp),
          modifier = Modifier.fillMaxWidth().testTag("editor_preview_stage"),
        ) {
          Box(
            modifier =
              Modifier.fillMaxWidth()
                .padding(10.dp),
            contentAlignment = Alignment.Center,
          ) {
            BoxWithConstraints(
              modifier =
                Modifier.fillMaxWidth()
                  .aspectRatio(stageAspect.coerceIn(0.55f, 1.78f))
                  .clip(RoundedCornerShape(16.dp))
                  .background(colors.obsidianBackdrop),
            ) {
              val stageWidth = maxWidth
              val stageHeight = maxHeight

              if (draft.isPhotoDraft && !draft.isMediaMissing) {
                AsyncImage(
                  model = Uri.parse(activePlaybackUri),
                  contentDescription = draft.sourceDisplayName,
                  contentScale = ContentScale.Crop,
                  colorFilter = ColorFilter.colorMatrix(activeFilter.toComposeColorMatrix()),
                  modifier =
                    Modifier.fillMaxSize()
                      .graphicsLayer {
                        rotationZ = draft.editSpec.rotationDegrees.toFloat()
                      }
                      .testTag("editor_photo_preview"),
                )
              } else if (exoPlayer != null && playerError == null && !draft.isMediaMissing) {
                AndroidView(
                  factory = { ctx ->
                    PlayerView(ctx).apply {
                      useController = false
                      layoutParams =
                        ViewGroup.LayoutParams(
                          ViewGroup.LayoutParams.MATCH_PARENT,
                          ViewGroup.LayoutParams.MATCH_PARENT,
                        )
                      player = exoPlayer
                    }
                  },
                  update = { view -> view.player = exoPlayer },
                  modifier =
                    Modifier.fillMaxSize()
                      .graphicsLayer {
                        rotationZ = draft.editSpec.rotationDegrees.toFloat()
                      },
                )
              } else {
                Column(
                  modifier = Modifier.fillMaxSize().padding(16.dp),
                  horizontalAlignment = Alignment.CenterHorizontally,
                  verticalArrangement = Arrangement.Center,
                ) {
                  Icon(
                    imageVector = Icons.Filled.SmartDisplay,
                    contentDescription = null,
                    tint = colors.cyanGlow,
                    modifier = Modifier.size(44.dp),
                  )
                  Spacer(modifier = Modifier.height(8.dp))
                  Text(
                    text = playerError ?: draft.sourceDisplayName,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }

              // TikTok-style top Sound pill & quick right-side tool shortcuts over stage
              Row(
                modifier =
                  Modifier.align(Alignment.TopCenter)
                    .padding(top = 10.dp)
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(100.dp))
                    .background(colors.obsidianBackdrop.copy(alpha = 0.65f))
                    .border(1.dp, colors.hairlineBorder, RoundedCornerShape(100.dp))
                    .clickable { onSelectToolTab(EditorToolTab.AUDIO) }
                    .padding(horizontal = 12.dp, vertical = 6.dp)
                    .testTag("editor_sound_pill"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Icon(
                  imageVector = Icons.Filled.MusicNote,
                  contentDescription = null,
                  tint = colors.cyanGlow,
                  modifier = Modifier.size(15.dp),
                )
                Text(
                  text = draft.editSpec.musicTrackTitle.ifBlank { stringResource(id = R.string.camera_add_sound) },
                  style = MaterialTheme.typography.labelMedium,
                  color = Color.White,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }

              Column(
                modifier =
                  Modifier.align(Alignment.CenterEnd)
                    .padding(end = 8.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(colors.obsidianBackdrop.copy(alpha = 0.50f))
                    .padding(vertical = 6.dp, horizontal = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                IconButton(
                  onClick = { onSelectToolTab(EditorToolTab.TRIM) },
                  modifier = Modifier.minimumInteractiveComponentSize(),
                ) {
                  Icon(imageVector = Icons.Filled.ContentCut, contentDescription = "Trim", tint = Color.White)
                }
                IconButton(
                  onClick = { onSelectToolTab(EditorToolTab.OVERLAYS) },
                  modifier = Modifier.minimumInteractiveComponentSize(),
                ) {
                  Icon(imageVector = Icons.Filled.TextFields, contentDescription = "Text", tint = Color.White)
                }
                IconButton(
                  onClick = { onSelectToolTab(EditorToolTab.FILTERS) },
                  modifier = Modifier.minimumInteractiveComponentSize(),
                ) {
                  Icon(
                    imageVector = Icons.Filled.AutoAwesome,
                    contentDescription = "Filters",
                    tint = if (activeFilter.id != "original") colors.cyanGlow else Color.White,
                  )
                }
                IconButton(
                  onClick = { onSelectToolTab(EditorToolTab.AUDIO) },
                  modifier = Modifier.minimumInteractiveComponentSize(),
                ) {
                  Icon(imageVector = Icons.Filled.MusicNote, contentDescription = "Audio", tint = Color.White)
                }
              }

              // Visual Filter atmospheric color cast overlay (in addition to Media3 OpenGL export)
              if (activeFilter.id != "original") {
                Box(
                  modifier =
                    Modifier.fillMaxSize()
                      .background(
                        Brush.verticalGradient(
                          listOf(
                            Color(
                              red = (0.28f * activeFilter.redScale).coerceIn(0f, 1f),
                              green = (0.22f * activeFilter.greenScale).coerceIn(0f, 1f),
                              blue = (0.34f * activeFilter.blueScale).coerceIn(0f, 1f),
                              alpha = 0.24f,
                            ),
                            Color.Transparent,
                          ),
                        ),
                      ),
                )
              }

              // Visual Effect Overlay
              when (draft.editSpec.visualEffect) {
                VideoVisualEffect.PULSE_GLOW -> {
                  Box(
                    modifier =
                      Modifier.fillMaxSize()
                        .border(3.dp, colors.cyanGlow.copy(alpha = 0.55f), RoundedCornerShape(16.dp)),
                  )
                }
                VideoVisualEffect.VIGNETTE_DEPTH -> {
                  Canvas(modifier = Modifier.fillMaxSize()) {
                    drawRect(
                      brush =
                        Brush.radialGradient(
                          colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.58f)),
                          radius = size.maxDimension * 0.72f,
                        ),
                    )
                  }
                }
                VideoVisualEffect.CHROMATIC_EDGE -> {
                  Box(
                    modifier =
                      Modifier.fillMaxSize()
                        .border(
                          width = 4.dp,
                          brush = Brush.linearGradient(listOf(colors.cyanGlow, colors.crimsonGlow)),
                          shape = RoundedCornerShape(16.dp),
                        ),
                  )
                }
                VideoVisualEffect.NEON_SHIMMER -> {
                  Box(
                    modifier =
                      Modifier.fillMaxSize()
                        .background(
                          Brush.linearGradient(
                            listOf(colors.violetGlow.copy(alpha = 0.16f), Color.Transparent, colors.cyanGlow.copy(alpha = 0.16f)),
                          ),
                        ),
                  )
                }
                VideoVisualEffect.LETTERBOX_CINEMA -> {
                  Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
                    Box(modifier = Modifier.fillMaxWidth().height(22.dp).background(Color.Black))
                    Box(modifier = Modifier.fillMaxWidth().height(22.dp).background(Color.Black))
                  }
                }
                VideoVisualEffect.NONE -> Unit
              }

              // Synchronized Sticker Overlays
              draft.editSpec.stickerOverlays.forEach { stickerItem ->
                val stickerMeta = BuiltInStickerCatalog.findById(stickerItem.stickerId) ?: return@forEach
                Box(
                  modifier =
                    Modifier.align(Alignment.TopStart)
                      .padding(
                        start = (stageWidth * stickerItem.xFraction - 36.dp).coerceAtLeast(8.dp),
                        top = (stageHeight * stickerItem.yFraction - 18.dp).coerceAtLeast(8.dp),
                      )
                      .graphicsLayer { scaleX = stickerItem.scale; scaleY = stickerItem.scale }
                      .minimumInteractiveComponentSize()
                      .clip(RoundedCornerShape(12.dp))
                      .background(colors.glassFill.copy(alpha = 0.78f))
                      .border(1.dp, stickerMeta.accentColor, RoundedCornerShape(12.dp))
                      .clickable { onSelectSticker(stickerItem.id) }
                      .padding(horizontal = 10.dp, vertical = 6.dp)
                      .testTag("stage_sticker_${stickerItem.id}"),
                ) {
                  Text(
                    text = stickerMeta.glyph,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = stickerMeta.accentColor,
                  )
                }
              }

              // Synchronized Text Overlays
              draft.editSpec.textOverlays.forEach { textItem ->
                Box(
                  modifier =
                    Modifier.align(Alignment.TopStart)
                      .padding(
                        start = (stageWidth * textItem.xFraction - 48.dp).coerceAtLeast(8.dp),
                        top = (stageHeight * textItem.yFraction - 16.dp).coerceAtLeast(8.dp),
                      )
                      .graphicsLayer { scaleX = textItem.scale; scaleY = textItem.scale }
                      .minimumInteractiveComponentSize()
                      .clip(RoundedCornerShape(10.dp))
                      .background(colors.obsidianBackdrop.copy(alpha = 0.55f))
                      .clickable { onSelectText(textItem.id) }
                      .padding(horizontal = 10.dp, vertical = 5.dp)
                      .testTag("stage_text_${textItem.id}"),
                ) {
                  Text(
                    text = textItem.text,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = Color(textItem.colorArgb),
                  )
                }
              }

              if (isPlayerLoading) {
                CircularProgressIndicator(
                  color = colors.cyanGlow,
                  modifier = Modifier.align(Alignment.Center),
                )
              }

              // Play/Pause Floating Button
              IconButton(
                onClick = {
                  exoPlayer?.let { p ->
                    if (p.isPlaying) p.pause() else p.play()
                  }
                },
                modifier =
                  Modifier.align(Alignment.BottomEnd)
                    .padding(10.dp)
                    .minimumInteractiveComponentSize()
                    .clip(CircleShape)
                    .background(colors.glassFill.copy(alpha = 0.85f))
                    .border(1.dp, colors.cyanGlow.copy(alpha = 0.6f), CircleShape)
                    .testTag("editor_play_pause_button"),
              ) {
                Icon(
                  imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                  contentDescription = if (isPlaying) "Pause" else "Play",
                  tint = colors.cyanGlow,
                )
              }
            }
          }
        }

        // Playback Scrub Row
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Text(
            text = formatTimeMs(playbackPositionMs),
            style = MaterialTheme.typography.labelSmall,
            color = colors.cyanGlow,
          )
          Slider(
            value = playbackPositionMs.toFloat().coerceIn(0f, draft.durationMs.coerceAtLeast(1L).toFloat()),
            onValueChange = { pos ->
              playbackPositionMs = pos.toLong()
              exoPlayer?.seekTo(playbackPositionMs)
            },
            valueRange = 0f..draft.durationMs.coerceAtLeast(1L).toFloat(),
            modifier = Modifier.weight(1f).testTag("editor_playback_scrubber"),
          )
          Text(
            text = formatTimeMs(draft.durationMs),
            style = MaterialTheme.typography.labelSmall,
            color = colors.textMuted,
          )
        }

        // Export Progress / Completion / Retry Banner
        when (val export = uiState.exportState) {
          VideoExportState.Idle -> Unit
          is VideoExportState.Exporting -> {
            LiquidGlassSurface(modifier = Modifier.fillMaxWidth().testTag("editor_export_progress_card")) {
              Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                  Text(
                    text =
                      if (draft.isPhotoDraft) "Exporting photo… ${(export.progressFraction * 100).toInt()}%"
                      else "Exporting Media3 MP4… ${(export.progressFraction * 100).toInt()}%",
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.cyanGlow,
                  )
                  ZorvexGlassOutlinedButton(
                    text = stringResource(id = R.string.studio_editor_export_cancel),
                    onClick = onCancelExport,
                    accentColor = colors.crimsonGlow,
                    modifier = Modifier.testTag("editor_export_cancel_button"),
                  )
                }
                LinearProgressIndicator(
                  progress = { export.progressFraction },
                  modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(100.dp)),
                  color = colors.cyanGlow,
                  strokeCap = StrokeCap.Round,
                )
              }
            }
          }
          is VideoExportState.Completed -> {
            LiquidGlassSurface(modifier = Modifier.fillMaxWidth().testTag("editor_export_completed_card")) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = "Exported Ready (${export.fileSizeBytes / 1024L} KB)",
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.statusSuccess,
                  )
                  Text(
                    text = "Original gallery file untouched.",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textMuted,
                  )
                }
                ZorvexGlassOutlinedButton(
                  text = if (uiState.isPreviewingExported) "Show Original" else "Preview Export",
                  onClick = onTogglePreviewExported,
                  accentColor = colors.cyanGlow,
                  modifier = Modifier.testTag("editor_preview_exported_button"),
                )
              }
            }
          }
          VideoExportState.Cancelled -> {
            LiquidGlassSurface(modifier = Modifier.fillMaxWidth().testTag("editor_export_cancelled_card")) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(text = "Export cancelled.", style = MaterialTheme.typography.bodySmall, color = colors.textMuted)
                ZorvexGlassOutlinedButton(
                  text = stringResource(id = R.string.studio_editor_export_retry),
                  onClick = onStartExport,
                )
              }
            }
          }
          is VideoExportState.Failed -> {
            ZorvexErrorState(
              message = export.message,
              onRetry = onStartExport,
              modifier = Modifier.testTag("editor_export_error_card"),
            )
          }
        }

        // Editor Tool Tabs
        Row(
          modifier =
            Modifier.fillMaxWidth()
              .clip(RoundedCornerShape(16.dp))
              .background(colors.glassFill)
              .border(1.dp, colors.hairlineBorder, RoundedCornerShape(16.dp))
              .padding(4.dp),
          horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          val tabs =
            listOf(
              EditorToolTab.TRIM to R.string.studio_editor_tab_trim,
              EditorToolTab.TRANSFORM to R.string.studio_editor_tab_transform,
              EditorToolTab.FILTERS to R.string.studio_editor_tab_filters,
              EditorToolTab.EFFECTS to R.string.studio_editor_tab_effects,
              EditorToolTab.OVERLAYS to R.string.studio_editor_tab_overlays,
              EditorToolTab.AUDIO to R.string.studio_editor_tab_audio,
            )
          tabs.forEach { (tab, titleRes) ->
            val selected = uiState.activeToolTab == tab
            Box(
              modifier =
                Modifier.weight(1f)
                  .minimumInteractiveComponentSize()
                  .clip(RoundedCornerShape(12.dp))
                  .background(if (selected) colors.violetSoft else Color.Transparent)
                  .clickable { onSelectToolTab(tab) }
                  .padding(vertical = 8.dp, horizontal = 2.dp)
                  .testTag("editor_tab_${tab.name.lowercase()}"),
              contentAlignment = Alignment.Center,
            ) {
              Text(
                text = stringResource(id = titleRes),
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium),
                color = if (selected) colors.cyanGlow else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        }

        // Active Tool Panel
        LiquidGlassSurface(modifier = Modifier.fillMaxWidth()) {
          Box(modifier = Modifier.fillMaxWidth().padding(14.dp)) {
            when (uiState.activeToolTab) {
              EditorToolTab.TRIM ->
                TrimToolPanel(
                  durationMs = draft.durationMs,
                  editSpec = draft.editSpec,
                  thumbnails = uiState.timelineThumbnails,
                  onTrimChanged = onTrimChanged,
                )
              EditorToolTab.TRANSFORM ->
                TransformToolPanel(
                  editSpec = draft.editSpec,
                  onCropSelected = onCropSelected,
                  onRotate90 = onRotate90,
                  onSpeedSelected = onSpeedSelected,
                )
              EditorToolTab.FILTERS ->
                FilterToolPanel(
                  selectedFilterId = draft.editSpec.selectedFilterId,
                  thumbnail = uiState.timelineThumbnails.firstOrNull(),
                  onSelectFilter = onSelectFilter,
                  onResetFilter = onResetFilter,
                )
              EditorToolTab.EFFECTS ->
                EffectsAndTransitionToolPanel(
                  editSpec = draft.editSpec,
                  onSelectVisualEffect = onSelectVisualEffect,
                  onSelectTransition = onSelectTransition,
                )
              EditorToolTab.OVERLAYS ->
                OverlaysToolPanel(
                  editSpec = draft.editSpec,
                  selectedTextId = uiState.selectedTextOverlayId,
                  selectedStickerId = uiState.selectedStickerOverlayId,
                  onAddText = onAddText,
                  onSelectText = onSelectText,
                  onUpdateText = onUpdateText,
                  onDeleteText = onDeleteText,
                  onAddSticker = onAddSticker,
                  onSelectSticker = onSelectSticker,
                  onUpdateSticker = onUpdateSticker,
                  onDeleteSticker = onDeleteSticker,
                )
              EditorToolTab.AUDIO ->
                AudioToolPanel(
                  editSpec = draft.editSpec,
                  onSelectMusic = onSelectMusic,
                  onOriginalVolumeChanged = onOriginalVolumeChanged,
                  onAddedMusicVolumeChanged = onAddedMusicVolumeChanged,
                  onVoiceoverRecorded = onVoiceoverRecorded,
                  onClearVoiceover = onClearVoiceover,
                  onVoiceoverVolumeChanged = onVoiceoverVolumeChanged,
                )
            }
          }
        }

        Spacer(modifier = Modifier.height(16.dp))
      }

      // Sticky Bottom Bar: Draft + Prominent Next Button (always visible on phone)
      Row(
        modifier =
          Modifier.fillMaxWidth()
            .background(colors.obsidianBackdrop.copy(alpha = 0.88f))
            .border(0.5.dp, colors.hairlineBorder)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        ZorvexGlassOutlinedButton(
          text = stringResource(id = R.string.studio_editor_save_draft),
          icon = Icons.Filled.Bookmark,
          onClick = onSaveDraft,
          enabled = !uiState.isSavingDraft && !draft.isMediaMissing,
          accentColor = colors.violetGlow,
          modifier = Modifier.weight(1f).testTag("editor_save_draft_button"),
        )
        ZorvexGlassButton(
          text = stringResource(id = R.string.studio_editor_next),
          icon = Icons.AutoMirrored.Filled.ArrowForward,
          onClick = onNextToPublish,
          enabled = !draft.isMediaMissing,
          accentColor = colors.cyanGlow,
          modifier = Modifier.weight(1.35f).testTag("editor_next_button"),
        )
      }
    }
  }
}
