package com.example.features.upload.camera

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.BuiltInMusicCatalog
import com.example.domain.model.CameraFlashMode
import com.example.domain.model.SelectedVideoSource
import com.example.features.upload.editor.VideoFilterCatalog
import com.example.ui.components.LiquidGlassSurface
import com.example.ui.theme.ZorvexThemeTokens
import java.io.File

@Composable
fun CameraRightControlRail(
  uiState: CameraStudioUiState,
  onSwitchCamera: () -> Unit,
  onCycleFlash: () -> Unit,
  onCycleTimer: () -> Unit,
  onToggleFilters: () -> Unit,
  onToggleMore: () -> Unit,
  onOpenResolutionSheet: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = ZorvexThemeTokens.colors
  Column(
    modifier =
      modifier
        .clip(RoundedCornerShape(24.dp))
        .background(colors.obsidianBackdrop.copy(alpha = 0.44f))
        .border(1.dp, colors.hairlineBorder.copy(alpha = 0.6f), RoundedCornerShape(24.dp))
        .padding(vertical = 8.dp, horizontal = 4.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    if (uiState.hasFrontCamera && uiState.hasBackCamera) {
      RailActionButton(
        icon = Icons.Filled.Cameraswitch,
        label = "Flip",
        contentDescription = stringResource(id = R.string.studio_camera_flip_cd),
        active = false,
        onClick = onSwitchCamera,
        tag = "camera_flip_button",
      )
    }
    if (uiState.flashSupported) {
      RailActionButton(
        icon = if (uiState.flashMode == CameraFlashMode.TORCH) Icons.Filled.FlashOn else Icons.Filled.FlashOff,
        label = if (uiState.flashMode == CameraFlashMode.TORCH) "On" else "Flash",
        contentDescription = stringResource(id = R.string.studio_camera_flash_cd),
        active = uiState.flashMode == CameraFlashMode.TORCH,
        onClick = onCycleFlash,
        tag = "camera_flash_button",
      )
    }
    RailActionButton(
      icon = Icons.Filled.Timer,
      label = if (uiState.timerSeconds > 0) "${uiState.timerSeconds}s" else stringResource(id = R.string.camera_timer_label),
      contentDescription = stringResource(id = R.string.camera_timer_label),
      active = uiState.timerSeconds > 0,
      onClick = onCycleTimer,
      tag = "camera_timer_button",
    )
    RailActionButton(
      icon = Icons.Filled.AutoAwesome,
      label = "${VideoFilterCatalog.presets.size}",
      contentDescription = stringResource(id = R.string.camera_filters_label),
      active = uiState.showFiltersTray || uiState.selectedFilterId != "original",
      onClick = onToggleFilters,
      tag = "camera_filters_rail_button",
    )
    if (uiState.showMoreTools) {
      RailActionButton(
        icon = Icons.Filled.HighQuality,
        label =
          uiState.supportedResolutions
            .firstOrNull { it.id == uiState.selectedResolutionId }
            ?.label
            ?.take(6) ?: "HD",
        contentDescription = "Select camera resolution",
        active = uiState.selectedResolutionId == "uhd_8k" || uiState.selectedResolutionId == "uhd",
        onClick = onOpenResolutionSheet,
        tag = "camera_resolution_rail_button",
      )
    }
    IconButton(
      onClick = onToggleMore,
      modifier = Modifier.minimumInteractiveComponentSize().testTag("camera_more_rail_button"),
    ) {
      Icon(
        imageVector = if (uiState.showMoreTools) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
        contentDescription = "More camera tools",
        tint = Color.White,
      )
    }
  }
}

@Composable
private fun RailActionButton(
  icon: ImageVector,
  label: String,
  contentDescription: String,
  active: Boolean,
  onClick: () -> Unit,
  tag: String,
) {
  val colors = ZorvexThemeTokens.colors
  Column(
    modifier =
      Modifier.minimumInteractiveComponentSize()
        .clip(RoundedCornerShape(14.dp))
        .clickable(onClick = onClick)
        .padding(horizontal = 6.dp, vertical = 4.dp)
        .testTag(tag),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(2.dp),
  ) {
    Icon(
      imageVector = icon,
      contentDescription = contentDescription,
      tint = if (active) colors.cyanGlow else Color.White,
      modifier = Modifier.size(22.dp),
    )
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall,
      color = if (active) colors.cyanGlow else Color.White,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

@Composable
fun CameraFilterCarouselTray(
  selectedFilterId: String,
  onSelectFilter: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = ZorvexThemeTokens.colors
  LiquidGlassSurface(
    shape = RoundedCornerShape(18.dp),
    modifier = modifier.fillMaxWidth().testTag("camera_filter_tray"),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = "ZORVEX Filters (${VideoFilterCatalog.presets.size})",
          style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
          color = Color.White,
        )
        Text(
          text = VideoFilterCatalog.findById(selectedFilterId).name,
          style = MaterialTheme.typography.labelMedium,
          color = colors.cyanGlow,
        )
      }
      LazyRow(
        contentPadding = PaddingValues(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        items(VideoFilterCatalog.presets, key = { it.id }) { preset ->
          val selected = preset.id == selectedFilterId
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier =
              Modifier.width(68.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(if (selected) colors.cyanSoft else colors.glassFill.copy(alpha = 0.45f))
                .border(
                  1.dp,
                  if (selected) colors.cyanGlow else colors.hairlineBorder,
                  RoundedCornerShape(12.dp),
                )
                .clickable { onSelectFilter(preset.id) }
                .padding(6.dp)
                .testTag("camera_tray_filter_${preset.id}"),
          ) {
            Box(
              modifier =
                Modifier.size(44.dp)
                  .clip(CircleShape)
                  .background(
                    Brush.linearGradient(
                      listOf(
                        Color(
                          red = (0.35f * preset.redScale).coerceIn(0f, 1f),
                          green = (0.45f * preset.greenScale).coerceIn(0f, 1f),
                          blue = (0.85f * preset.blueScale).coerceIn(0f, 1f),
                        ),
                        Color(
                          red = (0.85f * preset.redScale).coerceIn(0f, 1f),
                          green = (0.28f * preset.greenScale).coerceIn(0f, 1f),
                          blue = (0.52f * preset.blueScale).coerceIn(0f, 1f),
                        ),
                      ),
                    ),
                  ),
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
              text = preset.name,
              style = MaterialTheme.typography.labelSmall,
              color = if (selected) colors.cyanGlow else Color.White,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CameraSoundPickerSheet(
  selectedTrackId: String,
  onSelectTrack: (String, String) -> Unit,
  onDismiss: () -> Unit,
) {
  val colors = ZorvexThemeTokens.colors
  ModalBottomSheet(
    onDismissRequest = onDismiss,
    containerColor = MaterialTheme.colorScheme.surface,
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 24.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Text(
        text = stringResource(id = R.string.camera_add_sound),
        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
      )
      LazyColumn(
        modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        items(BuiltInMusicCatalog.tracks, key = { it.id }) { track ->
          val selected = track.id == selectedTrackId
          Row(
            modifier =
              Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(if (selected) colors.cyanSoft.copy(alpha = 0.35f) else colors.glassFill)
                .border(
                  1.dp,
                  if (selected) colors.cyanGlow else colors.hairlineBorder,
                  RoundedCornerShape(14.dp),
                )
                .clickable { onSelectTrack(track.id, track.title) }
                .padding(horizontal = 14.dp, vertical = 12.dp)
                .testTag("camera_sound_${track.id}"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Icon(
              imageVector = Icons.Filled.MusicNote,
              contentDescription = null,
              tint = if (selected) colors.cyanGlow else colors.violetGlow,
            )
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = track.title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Text(
                text = track.mood,
                style = MaterialTheme.typography.labelSmall,
                color = colors.textMuted,
              )
            }
          }
        }
      }
    }
  }
}

@Composable
fun TextStoryComposerDialog(
  onDismiss: () -> Unit,
  onCreateTextCard: (SelectedVideoSource) -> Unit,
) {
  val context = androidx.compose.ui.platform.LocalContext.current
  val colors = ZorvexThemeTokens.colors
  var storyText by remember { mutableStateOf("") }
  var paletteIndex by remember { mutableIntStateOf(0) }
  val palettes =
    remember {
      listOf(
        0xFF0A1633.toInt() to 0xFF6B2CF5.toInt(),
        0xFF1F0933.toInt() to 0xFFFF2E63.toInt(),
        0xFF062C30.toInt() to 0xFF00E5FF.toInt(),
        0xFF1A1A2E.toInt() to 0xFFE94560.toInt(),
      )
    }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(stringResource(id = R.string.camera_text_story_title)) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(
          value = storyText,
          onValueChange = { storyText = it.take(180) },
          label = { Text(stringResource(id = R.string.camera_text_story_hint)) },
          minLines = 3,
          maxLines = 5,
          modifier = Modifier.fillMaxWidth().testTag("camera_text_story_input"),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          palettes.forEachIndexed { index, pair ->
            Box(
              modifier =
                Modifier.minimumInteractiveComponentSize()
                  .size(34.dp)
                  .clip(CircleShape)
                  .background(Brush.linearGradient(listOf(Color(pair.first), Color(pair.second))))
                  .border(
                    if (paletteIndex == index) 2.5.dp else 1.dp,
                    if (paletteIndex == index) colors.cyanGlow else colors.hairlineBorder,
                    CircleShape,
                  )
                  .semantics { contentDescription = "Story background palette ${index + 1}" }
                  .clickable { paletteIndex = index },
            )
          }
        }
      }
    },
    confirmButton = {
      TextButton(
        enabled = storyText.isNotBlank(),
        onClick = {
          val source =
            renderTextStoryBitmapToSource(
              context = context,
              text = storyText.trim(),
              startColor = palettes[paletteIndex].first,
              endColor = palettes[paletteIndex].second,
            )
          if (source != null) {
            onCreateTextCard(source)
          }
        },
        modifier = Modifier.testTag("camera_text_story_confirm"),
      ) {
        Text(stringResource(id = R.string.camera_text_story_create), color = colors.cyanGlow)
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text(stringResource(id = R.string.profile_cancel_action))
      }
    },
  )
}

private fun renderTextStoryBitmapToSource(
  context: Context,
  text: String,
  startColor: Int,
  endColor: Int,
): SelectedVideoSource? {
  return runCatching {
    val width = 1080
    val height = 1920
    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val bgPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader =
          LinearGradient(
            0f,
            0f,
            width.toFloat(),
            height.toFloat(),
            startColor,
            endColor,
            Shader.TileMode.CLAMP,
          )
      }
    canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

    val textPaint =
      TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE
        textSize = 68f
        isFakeBoldText = true
      }
    val textWidth = width - 160
    val layout =
      StaticLayout.Builder.obtain(text, 0, text.length, textPaint, textWidth)
        .setAlignment(Layout.Alignment.ALIGN_CENTER)
        .setLineSpacing(14f, 1.0f)
        .build()
    canvas.save()
    canvas.translate(80f, ((height - layout.height) / 2f).coerceAtLeast(160f))
    layout.draw(canvas)
    canvas.restore()

    val dir = File(context.filesDir, "zorvex_captures").apply { mkdirs() }
    val outFile = File(dir, "zorvex_text_${System.currentTimeMillis()}.png")
    outFile.outputStream().use { out -> bitmap.compress(Bitmap.CompressFormat.PNG, 96, out) }
    bitmap.recycle()

    SelectedVideoSource(
      uriString = Uri.fromFile(outFile).toString(),
      displayName = outFile.name,
      durationMs = 5_000L,
      width = width,
      height = height,
      mimeType = "image/png",
      fromCamera = true,
    )
  }.getOrNull()
}
