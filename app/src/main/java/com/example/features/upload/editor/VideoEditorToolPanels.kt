package com.example.features.upload.editor

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.core.media.VoiceAudioPlayer
import com.example.core.media.VoiceAudioRecorder
import com.example.domain.model.BuiltInMusicCatalog
import com.example.domain.model.BuiltInStickerCatalog
import com.example.domain.model.TextOverlayPalette
import com.example.domain.model.VideoCropPreset
import com.example.domain.model.VideoEditSpec
import com.example.domain.model.VideoTransitionType
import com.example.domain.model.VideoVisualEffect
import com.example.ui.components.ZorvexGlassOutlinedButton
import com.example.ui.theme.ZorvexThemeTokens
import java.util.Locale

@Composable
fun TrimToolPanel(
  durationMs: Long,
  editSpec: VideoEditSpec,
  thumbnails: List<Bitmap>,
  onTrimChanged: (Long, Long) -> Unit,
) {
  val colors = ZorvexThemeTokens.colors
  val safeDuration = durationMs.coerceAtLeast(1000L)
  val startMs = editSpec.trimStartMs.coerceIn(0L, safeDuration)
  val endMs = (if (editSpec.trimEndMs > 0L) editSpec.trimEndMs else safeDuration).coerceIn(startMs, safeDuration)

  Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.testTag("editor_panel_trim")) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Text(
        text = "Start: ${formatTimeMs(startMs)}",
        style = MaterialTheme.typography.labelMedium,
        color = colors.cyanGlow,
      )
      Text(
        text = "Clip: ${formatTimeMs((endMs - startMs).coerceAtLeast(0L))}",
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurface,
      )
      Text(
        text = "End: ${formatTimeMs(endMs)}",
        style = MaterialTheme.typography.labelMedium,
        color = colors.crimsonGlow,
      )
    }

    // Timeline Thumbnail Strip
    Row(
      modifier =
        Modifier.fillMaxWidth()
          .height(52.dp)
          .clip(RoundedCornerShape(12.dp))
          .background(colors.glassFill)
          .border(1.dp, colors.cyanGlow.copy(alpha = 0.45f), RoundedCornerShape(12.dp)),
    ) {
      if (thumbnails.isEmpty()) {
        Box(modifier = Modifier.fillMaxWidth().height(52.dp), contentAlignment = Alignment.Center) {
          Text(
            text = "Timeline Track (${formatTimeMs(safeDuration)})",
            style = MaterialTheme.typography.labelSmall,
            color = colors.textMuted,
          )
        }
      } else {
        thumbnails.forEach { bmp ->
          Image(
            bitmap = bmp.asImageBitmap(),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.weight(1f).height(52.dp),
          )
        }
      }
    }

    RangeSlider(
      value = startMs.toFloat()..endMs.toFloat(),
      onValueChange = { range -> onTrimChanged(range.start.toLong(), range.endInclusive.toLong()) },
      valueRange = 0f..safeDuration.toFloat(),
      modifier = Modifier.fillMaxWidth().testTag("editor_trim_slider"),
    )
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TransformToolPanel(
  editSpec: VideoEditSpec,
  onCropSelected: (VideoCropPreset) -> Unit,
  onRotate90: () -> Unit,
  onSpeedSelected: (Float) -> Unit,
) {
  val colors = ZorvexThemeTokens.colors
  val speedOptions = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f)

  Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.testTag("editor_panel_transform")) {
    Text(text = "Aspect Crop", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      VideoCropPreset.entries.forEach { preset ->
        EditorToolChip(
          label = preset.label,
          selected = editSpec.cropPreset == preset,
          onClick = { onCropSelected(preset) },
          tag = "crop_${preset.name.lowercase(Locale.US)}",
        )
      }
    }

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = "Rotation: ${editSpec.rotationDegrees}°",
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurface,
      )
      ZorvexGlassOutlinedButton(
        text = "Rotate 90°",
        icon = Icons.AutoMirrored.Filled.RotateRight,
        onClick = onRotate90,
        accentColor = colors.cyanGlow,
        modifier = Modifier.testTag("editor_rotate_button"),
      )
    }

    Text(text = "Playback Speed", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      speedOptions.forEach { spd ->
        EditorToolChip(
          label = "${spd}x",
          selected = kotlin.math.abs(editSpec.playbackSpeed - spd) < 0.01f,
          onClick = { onSpeedSelected(spd) },
          tag = "speed_${spd.toString().replace('.', '_')}",
        )
      }
    }
  }
}

@Composable
fun FilterToolPanel(
  selectedFilterId: String,
  thumbnail: Bitmap?,
  onSelectFilter: (String) -> Unit,
  onResetFilter: () -> Unit,
) {
  val colors = ZorvexThemeTokens.colors
  Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.testTag("editor_panel_filters")) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = "${VideoFilterCatalog.presets.size} Visual Filters",
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurface,
      )
      ZorvexGlassOutlinedButton(
        text = "Reset",
        icon = Icons.Filled.Refresh,
        onClick = onResetFilter,
        accentColor = colors.crimsonGlow,
        modifier = Modifier.testTag("editor_filter_reset_button"),
      )
    }

    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.testTag("editor_filter_list")) {
      items(VideoFilterCatalog.presets, key = { it.id }) { preset ->
        val selected = preset.id == selectedFilterId
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          modifier =
            Modifier.width(76.dp)
              .clip(RoundedCornerShape(14.dp))
              .background(if (selected) colors.cyanSoft else colors.glassFill.copy(alpha = 0.6f))
              .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) colors.cyanGlow else colors.hairlineBorder,
                shape = RoundedCornerShape(14.dp),
              )
              .clickable { onSelectFilter(preset.id) }
              .padding(6.dp)
              .testTag("filter_item_${preset.id}"),
        ) {
          Box(
            modifier =
              Modifier.size(56.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(
                  Brush.linearGradient(
                    listOf(colors.cyanGlow, colors.violetGlow, colors.crimsonGlow),
                  ),
                ),
            contentAlignment = Alignment.Center,
          ) {
            if (thumbnail != null) {
              Image(
                bitmap = thumbnail.asImageBitmap(),
                contentDescription = preset.name,
                contentScale = ContentScale.Crop,
                colorFilter = ColorFilter.colorMatrix(preset.toComposeColorMatrix()),
                modifier = Modifier.size(56.dp),
              )
            } else {
              Box(
                modifier =
                  Modifier.size(56.dp)
                    .background(
                      Brush.linearGradient(
                        listOf(
                          colors.cyanGlow.copy(alpha = (0.65f * preset.blueScale).coerceIn(0.2f, 1f)),
                          colors.crimsonGlow.copy(alpha = (0.65f * preset.redScale).coerceIn(0.2f, 1f)),
                        ),
                      ),
                    ),
              )
            }
          }
          Spacer(modifier = Modifier.height(4.dp))
          Text(
            text = preset.name,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) colors.cyanGlow else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EffectsAndTransitionToolPanel(
  editSpec: VideoEditSpec,
  onSelectVisualEffect: (VideoVisualEffect) -> Unit,
  onSelectTransition: (VideoTransitionType) -> Unit,
) {
  Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.testTag("editor_panel_effects")) {
    Text(text = "Visual Effects", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      VideoVisualEffect.entries.forEach { fx ->
        EditorToolChip(
          label = fx.label,
          selected = editSpec.visualEffect == fx,
          onClick = { onSelectVisualEffect(fx) },
          tag = "effect_${fx.name.lowercase(Locale.US)}",
        )
      }
    }

    Text(text = "Clip Transition", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      VideoTransitionType.entries.forEach { tr ->
        EditorToolChip(
          label = tr.label,
          selected = editSpec.transitionType == tr,
          onClick = { onSelectTransition(tr) },
          tag = "transition_${tr.name.lowercase(Locale.US)}",
        )
      }
    }
  }
}

@Composable
fun OverlaysToolPanel(
  editSpec: VideoEditSpec,
  selectedTextId: String?,
  selectedStickerId: String?,
  onAddText: (String, Long) -> Unit,
  onSelectText: (String) -> Unit,
  onUpdateText: (String, String?, Long?, Float?, Float?, Float?) -> Unit,
  onDeleteText: (String) -> Unit,
  onAddSticker: (String) -> Unit,
  onSelectSticker: (String) -> Unit,
  onUpdateSticker: (String, Float?, Float?, Float?) -> Unit,
  onDeleteSticker: (String) -> Unit,
) {
  val colors = ZorvexThemeTokens.colors
  var draftText by remember { mutableStateOf("") }
  var selectedColorArgb by remember { mutableLongStateOf(TextOverlayPalette.options.first().toArgb().toLong()) }

  val activeText = editSpec.textOverlays.firstOrNull { it.id == selectedTextId } ?: editSpec.textOverlays.lastOrNull()
  val activeSticker = editSpec.stickerOverlays.firstOrNull { it.id == selectedStickerId } ?: editSpec.stickerOverlays.lastOrNull()

  Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.testTag("editor_panel_overlays")) {
    Text(text = "Text Overlays", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      OutlinedTextField(
        value = draftText,
        onValueChange = { draftText = it },
        label = { Text("Overlay text") },
        singleLine = true,
        modifier = Modifier.weight(1f).testTag("editor_text_overlay_input"),
      )
      IconButton(
        onClick = {
          if (draftText.isNotBlank()) {
            onAddText(draftText, selectedColorArgb)
            draftText = ""
          }
        },
        modifier =
          Modifier.minimumInteractiveComponentSize()
            .clip(CircleShape)
            .background(colors.cyanGlow)
            .testTag("editor_add_text_button"),
      ) {
        Icon(imageVector = Icons.Filled.Add, contentDescription = "Add text", tint = colors.obsidianBackdrop)
      }
    }

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      TextOverlayPalette.options.forEachIndexed { index, swatch ->
        val swatchArgb = swatch.toArgb().toLong()
        val active = activeText?.colorArgb == swatchArgb || (activeText == null && selectedColorArgb == swatchArgb)
        Box(
          modifier =
            Modifier.minimumInteractiveComponentSize()
              .size(30.dp)
              .clip(CircleShape)
              .background(swatch)
              .border(if (active) 2.5.dp else 1.dp, if (active) colors.cyanGlow else colors.hairlineBorder, CircleShape)
              .semantics { contentDescription = "Text color option ${index + 1}" }
              .clickable {
                selectedColorArgb = swatchArgb
                activeText?.let { onUpdateText(it.id, null, swatchArgb, null, null, null) }
              }
              .testTag("text_color_swatch_$index"),
        )
      }
    }

    if (activeText != null) {
      Column(
        modifier =
          Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(colors.glassFill)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "Active Text: \"${activeText.text}\"",
            style = MaterialTheme.typography.labelMedium,
            color = colors.cyanGlow,
          )
          IconButton(
            onClick = { onDeleteText(activeText.id) },
            modifier = Modifier.testTag("editor_delete_text_button"),
          ) {
            Icon(imageVector = Icons.Filled.Delete, contentDescription = "Delete text", tint = colors.crimsonGlow)
          }
        }
        Text(text = "Horizontal Position", style = MaterialTheme.typography.labelSmall, color = colors.textMuted)
        Slider(
          value = activeText.xFraction,
          onValueChange = { onUpdateText(activeText.id, null, null, it, null, null) },
          valueRange = 0.1f..0.9f,
        )
        Text(text = "Vertical Position", style = MaterialTheme.typography.labelSmall, color = colors.textMuted)
        Slider(
          value = activeText.yFraction,
          onValueChange = { onUpdateText(activeText.id, null, null, null, it, null) },
          valueRange = 0.1f..0.9f,
        )
        Text(text = "Size (${String.format(Locale.US, "%.1fx", activeText.scale)})", style = MaterialTheme.typography.labelSmall, color = colors.textMuted)
        Slider(
          value = activeText.scale,
          onValueChange = { onUpdateText(activeText.id, null, null, null, null, it) },
          valueRange = 0.6f..2.2f,
        )
      }
    }

    Text(text = "Built-in ZORVEX Stickers", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      items(BuiltInStickerCatalog.stickers, key = { it.id }) { sticker ->
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          modifier =
            Modifier.clip(RoundedCornerShape(12.dp))
              .background(colors.glassFill)
              .border(1.dp, sticker.accentColor.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
              .clickable { onAddSticker(sticker.id) }
              .padding(horizontal = 12.dp, vertical = 8.dp)
              .testTag("sticker_add_${sticker.id}"),
        ) {
          Text(text = sticker.glyph, style = MaterialTheme.typography.titleMedium, color = sticker.accentColor)
          Text(text = sticker.label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
      }
    }

    if (activeSticker != null) {
      val stickerMeta = BuiltInStickerCatalog.findById(activeSticker.stickerId)
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = "Sticker: ${stickerMeta?.label ?: activeSticker.stickerId}",
          style = MaterialTheme.typography.labelMedium,
          color = colors.violetGlow,
        )
        IconButton(
          onClick = { onDeleteSticker(activeSticker.id) },
          modifier = Modifier.testTag("editor_delete_sticker_button"),
        ) {
          Icon(imageVector = Icons.Filled.Delete, contentDescription = "Delete sticker", tint = colors.crimsonGlow)
        }
      }
      Slider(
        value = activeSticker.yFraction,
        onValueChange = { onUpdateSticker(activeSticker.id, null, it, null) },
        valueRange = 0.1f..0.9f,
      )
      Slider(
        value = activeSticker.scale,
        onValueChange = { onUpdateSticker(activeSticker.id, null, null, it) },
        valueRange = 0.6f..2.2f,
      )
    }
  }
}

@Composable
fun AudioToolPanel(
  editSpec: VideoEditSpec,
  onSelectMusic: (String, String) -> Unit,
  onOriginalVolumeChanged: (Float) -> Unit,
  onAddedMusicVolumeChanged: (Float) -> Unit,
  onVoiceoverRecorded: (String) -> Unit = {},
  onClearVoiceover: () -> Unit = {},
  onVoiceoverVolumeChanged: (Float) -> Unit = {},
) {
  val context = LocalContext.current
  val colors = ZorvexThemeTokens.colors
  val voiceRecorder = remember(context) { VoiceAudioRecorder(context.applicationContext) }
  val voicePlayer = remember(context) { VoiceAudioPlayer(context.applicationContext) }
  var isRecordingVoiceover by remember { mutableStateOf(false) }
  var playingVoiceUri by remember { mutableStateOf<String?>(null) }
  var voiceoverError by remember { mutableStateOf<String?>(null) }

  DisposableEffect(Unit) {
    onDispose {
      voiceRecorder.stopAndDiscard()
      voicePlayer.stop()
    }
  }

  val startVoiceoverRecording: () -> Unit = {
    voiceoverError = null
    voicePlayer.stop()
    playingVoiceUri = null
    voiceRecorder.startRecording("zorvex_voiceovers").fold(
      onSuccess = { isRecordingVoiceover = true },
      onFailure = { err ->
        isRecordingVoiceover = false
        voiceoverError = err.localizedMessage ?: "Microphone unavailable on this device."
      },
    )
  }

  val micPermissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      if (granted) {
        startVoiceoverRecording()
      } else {
        voiceoverError = "Microphone permission is needed to record a voiceover."
      }
    }

  Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.testTag("editor_panel_audio")) {
    Text(text = "Soundtrack Selection", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      items(BuiltInMusicCatalog.tracks, key = { it.id }) { track ->
        val selected = track.id == editSpec.musicTrackId
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          modifier =
            Modifier.clip(RoundedCornerShape(14.dp))
              .background(if (selected) colors.violetSoft else colors.glassFill)
              .border(1.dp, if (selected) colors.cyanGlow else colors.hairlineBorder, RoundedCornerShape(14.dp))
              .clickable { onSelectMusic(track.id, track.title) }
              .padding(horizontal = 12.dp, vertical = 10.dp)
              .testTag("music_track_${track.id}"),
        ) {
          Icon(imageVector = Icons.Filled.MusicNote, contentDescription = null, tint = colors.cyanGlow, modifier = Modifier.size(16.dp))
          Column {
            Text(text = track.title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
            Text(text = track.mood, style = MaterialTheme.typography.labelSmall, color = colors.textMuted)
          }
        }
      }
    }

    Text(
      text = "Original Video Volume (${(editSpec.originalVolume * 100).toInt()}%)",
      style = MaterialTheme.typography.labelMedium,
      color = MaterialTheme.colorScheme.onSurface,
    )
    Slider(
      value = editSpec.originalVolume,
      onValueChange = onOriginalVolumeChanged,
      valueRange = 0f..1f,
      modifier = Modifier.testTag("editor_original_volume_slider"),
    )

    Text(
      text = "Added Music Volume (${(editSpec.addedMusicVolume * 100).toInt()}%)",
      style = MaterialTheme.typography.labelMedium,
      color = MaterialTheme.colorScheme.onSurface,
    )
    Slider(
      value = editSpec.addedMusicVolume,
      onValueChange = onAddedMusicVolumeChanged,
      valueRange = 0f..1f,
      modifier = Modifier.testTag("editor_music_volume_slider"),
    )

    Text(
      text = stringResource(id = R.string.studio_editor_voiceover_heading),
      style = MaterialTheme.typography.labelLarge,
      color = MaterialTheme.colorScheme.onSurface,
    )

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      ZorvexGlassOutlinedButton(
        text =
          if (isRecordingVoiceover) {
            stringResource(id = R.string.studio_editor_voiceover_stop)
          } else {
            stringResource(id = R.string.studio_editor_voiceover_record)
          },
        icon = if (isRecordingVoiceover) Icons.Filled.Stop else Icons.Filled.Mic,
        onClick = {
          if (isRecordingVoiceover) {
            isRecordingVoiceover = false
            voiceRecorder.stopRecording().fold(
              onSuccess = { clip -> onVoiceoverRecorded(clip.uriString) },
              onFailure = { err -> voiceoverError = err.localizedMessage ?: "Voiceover save failed." },
            )
          } else {
            val granted =
              ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
            if (granted) {
              startVoiceoverRecording()
            } else {
              micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
          }
        },
        accentColor = if (isRecordingVoiceover) colors.crimsonGlow else colors.cyanGlow,
        modifier = Modifier.weight(1f).testTag("editor_voiceover_record_button"),
      )

      if (editSpec.voiceoverUri.isNotBlank()) {
        val isPlayingVoice = playingVoiceUri == editSpec.voiceoverUri
        IconButton(
          onClick = {
            voicePlayer.togglePlay(editSpec.voiceoverUri, volume = editSpec.voiceoverVolume) { next ->
              playingVoiceUri = next
            }
          },
          modifier =
            Modifier.minimumInteractiveComponentSize()
              .clip(CircleShape)
              .background(colors.cyanSoft)
              .testTag("editor_voiceover_play_button"),
        ) {
          Icon(
            imageVector = if (isPlayingVoice) Icons.Filled.Pause else Icons.Filled.PlayArrow,
            contentDescription = "Preview voiceover",
            tint = colors.cyanGlow,
          )
        }
        IconButton(
          onClick = {
            voicePlayer.stop()
            playingVoiceUri = null
            onClearVoiceover()
          },
          modifier =
            Modifier.minimumInteractiveComponentSize()
              .clip(CircleShape)
              .background(colors.crimsonSoft)
              .testTag("editor_voiceover_clear_button"),
        ) {
          Icon(
            imageVector = Icons.Filled.Delete,
            contentDescription = stringResource(id = R.string.studio_editor_voiceover_clear),
            tint = colors.crimsonGlow,
          )
        }
      }
    }

    if (voiceoverError != null) {
      Text(
        text = voiceoverError!!,
        style = MaterialTheme.typography.labelSmall,
        color = colors.crimsonGlow,
      )
    }

    if (editSpec.voiceoverUri.isNotBlank()) {
      Text(
        text = "Voiceover Volume (${(editSpec.voiceoverVolume * 100).toInt()}%)",
        style = MaterialTheme.typography.labelMedium,
        color = colors.cyanGlow,
      )
      Slider(
        value = editSpec.voiceoverVolume,
        onValueChange = onVoiceoverVolumeChanged,
        valueRange = 0f..1f,
        modifier = Modifier.testTag("editor_voiceover_volume_slider"),
      )
    }
  }
}

@Composable
private fun EditorToolChip(
  label: String,
  selected: Boolean,
  onClick: () -> Unit,
  tag: String,
) {
  val colors = ZorvexThemeTokens.colors
  Box(
    modifier =
      Modifier.minimumInteractiveComponentSize()
        .clip(RoundedCornerShape(100.dp))
        .background(if (selected) colors.cyanSoft else colors.glassFill)
        .border(1.dp, if (selected) colors.cyanGlow else colors.hairlineBorder, RoundedCornerShape(100.dp))
        .clickable(onClick = onClick)
        .padding(horizontal = 14.dp, vertical = 8.dp)
        .testTag(tag),
    contentAlignment = Alignment.Center,
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelLarge.copy(fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium),
      color = if (selected) colors.cyanGlow else MaterialTheme.colorScheme.onSurface,
    )
  }
}

fun formatTimeMs(ms: Long): String {
  val totalSec = (ms / 1000L).coerceAtLeast(0L)
  val min = totalSec / 60L
  val sec = totalSec % 60L
  return String.format(Locale.US, "%d:%02d", min, sec)
}
