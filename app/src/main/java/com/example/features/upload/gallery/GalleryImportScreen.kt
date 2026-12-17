package com.example.features.upload.gallery

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.ui.resolveAdaptiveMetrics
import com.example.domain.model.SelectedVideoSource
import com.example.ui.components.AtmosphericBackdrop
import com.example.ui.components.LiquidGlassSurface
import com.example.ui.components.ZorvexEmptyState
import com.example.ui.components.ZorvexErrorState
import com.example.ui.components.ZorvexGlassButton
import com.example.ui.components.ZorvexLoadingState
import com.example.ui.theme.ZorvexThemeTokens
import java.util.Locale

@Composable
fun GalleryImportScreen(
  status: GalleryImportStatus,
  onUriPicked: (String) -> Unit,
  onPickerCancelled: () -> Unit,
  onResetError: () -> Unit,
  onContinueToEditor: (SelectedVideoSource) -> Unit,
  onNavigateBack: () -> Unit,
) {
  val context = LocalContext.current
  val colors = ZorvexThemeTokens.colors
  BackHandler { onNavigateBack() }

  val videoPickerLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
      if (uri == null) {
        onPickerCancelled()
      } else {
        // Attempt persistable read grant where supported by the picker/provider
        runCatching {
          context.contentResolver.takePersistableUriPermission(
            uri,
            Intent.FLAG_GRANT_READ_URI_PERMISSION,
          )
        }
        onUriPicked(uri.toString())
      }
    }

  AtmosphericBackdrop(modifier = Modifier.fillMaxSize().testTag("gallery_import_screen")) {
    BoxWithConstraints(
      modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding(),
      contentAlignment = Alignment.TopCenter,
    ) {
      val metrics = resolveAdaptiveMetrics(maxWidth, maxHeight)

      Column(
        modifier =
          Modifier.fillMaxSize()
            .widthIn(max = metrics.maxContentWidth)
            .padding(horizontal = metrics.horizontalPadding, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          IconButton(
            onClick = onNavigateBack,
            modifier =
              Modifier.minimumInteractiveComponentSize()
                .clip(CircleShape)
                .background(colors.glassFill)
                .border(1.dp, colors.hairlineBorder, CircleShape)
                .testTag("gallery_back_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.ArrowBack,
              contentDescription = stringResource(id = R.string.cd_navigate_back),
              tint = MaterialTheme.colorScheme.onSurface,
            )
          }
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = stringResource(id = R.string.studio_gallery_title),
              style = MaterialTheme.typography.headlineMedium,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
              text = stringResource(id = R.string.studio_gallery_subtitle),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }

        ZorvexGlassButton(
          text = stringResource(id = R.string.studio_gallery_pick_media),
          icon = Icons.Filled.PhotoLibrary,
          onClick = {
            videoPickerLauncher.launch(
              PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo),
            )
          },
          accentColor = colors.violetGlow,
          modifier = Modifier.fillMaxWidth().testTag("gallery_pick_video_button"),
        )

        when (status) {
          GalleryImportStatus.Idle -> {
            ZorvexEmptyState(
              title = stringResource(id = R.string.studio_gallery_empty_title),
              subtitle = stringResource(id = R.string.studio_gallery_empty_subtitle),
              icon = Icons.Filled.PhotoLibrary,
              modifier = Modifier.testTag("gallery_empty_state"),
            )
          }

          GalleryImportStatus.Cancelled -> {
            ZorvexEmptyState(
              title = "Selection Cancelled",
              subtitle = stringResource(id = R.string.studio_gallery_empty_subtitle),
              icon = Icons.Filled.PhotoLibrary,
              modifier = Modifier.testTag("gallery_cancelled_state"),
            )
          }

          GalleryImportStatus.Inspecting -> {
            ZorvexLoadingState(
              message = "Validating selected video stream & generating thumbnail…",
              modifier = Modifier.testTag("gallery_inspecting_state"),
            )
          }

          is GalleryImportStatus.Error -> {
            ZorvexErrorState(
              message = status.message,
              onRetry = onResetError,
              modifier = Modifier.testTag("gallery_error_state"),
            )
          }

          is GalleryImportStatus.Selected -> {
            LiquidGlassSurface(modifier = Modifier.fillMaxWidth().testTag("gallery_selected_card")) {
              Column(
                modifier = Modifier.fillMaxWidth().padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                if (status.thumbnail != null) {
                  Image(
                    bitmap = status.thumbnail.asImageBitmap(),
                    contentDescription = status.video.displayName,
                    contentScale = ContentScale.Crop,
                    modifier =
                      Modifier.fillMaxWidth()
                        .height(190.dp)
                        .clip(RoundedCornerShape(16.dp)),
                  )
                } else {
                  Box(
                    modifier =
                      Modifier.fillMaxWidth()
                        .height(140.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(colors.glassFill),
                    contentAlignment = Alignment.Center,
                  ) {
                    Icon(
                      imageVector = Icons.Filled.VideoFile,
                      contentDescription = null,
                      tint = colors.cyanGlow,
                      modifier = Modifier.size(48.dp),
                    )
                  }
                }
                Text(
                  text = status.video.displayName,
                  style = MaterialTheme.typography.titleMedium,
                  color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                  text =
                    "Duration: ${formatDuration(status.video.durationMs)} • ${status.video.width}x${status.video.height} • ${status.video.mimeType}",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(2.dp))
                ZorvexGlassButton(
                  text = stringResource(id = R.string.studio_gallery_continue_editor),
                  onClick = { onContinueToEditor(status.video) },
                  accentColor = colors.cyanGlow,
                  modifier = Modifier.fillMaxWidth().testTag("gallery_open_editor_button"),
                )
              }
            }
          }
        }
      }
    }
  }
}

private fun formatDuration(ms: Long): String {
  val totalSec = (ms / 1000L).coerceAtLeast(0L)
  val min = totalSec / 60L
  val sec = totalSec % 60L
  return String.format(Locale.US, "%d:%02d", min, sec)
}
