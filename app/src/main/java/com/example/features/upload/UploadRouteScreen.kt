package com.example.features.upload

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FolderOff
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.ui.resolveAdaptiveMetrics
import com.example.domain.model.VideoDraft
import com.example.features.upload.editor.formatTimeMs
import com.example.ui.components.AtmosphericBackdrop
import com.example.ui.components.LiquidGlassSurface
import com.example.ui.components.ZorvexEmptyState
import com.example.ui.components.ZorvexGlassOutlinedButton
import com.example.ui.components.ZorvexSectionHeading
import com.example.ui.theme.ZorvexThemeTokens

@Composable
fun UploadRouteScreen(
  drafts: List<VideoDraft> = emptyList(),
  onOpenDestination: (UploadDestinationContract) -> Unit = {},
  onResumeDraft: (VideoDraft) -> Unit = {},
  onDeleteDraft: (String) -> Unit = {},
  bottomContentPadding: Dp = 0.dp,
) {
  val colors = ZorvexThemeTokens.colors
  var pendingDeleteDraft by remember { mutableStateOf<VideoDraft?>(null) }

  pendingDeleteDraft?.let { draftToDelete ->
    AlertDialog(
      onDismissRequest = { pendingDeleteDraft = null },
      title = { Text(stringResource(id = R.string.studio_draft_delete_title)) },
      text = { Text(stringResource(id = R.string.studio_draft_delete_desc)) },
      confirmButton = {
        TextButton(
          onClick = {
            onDeleteDraft(draftToDelete.draftId)
            pendingDeleteDraft = null
          },
          modifier = Modifier.testTag("draft_delete_confirm_button"),
        ) {
          Text(stringResource(id = R.string.studio_draft_delete_confirm), color = colors.crimsonGlow)
        }
      },
      dismissButton = {
        TextButton(onClick = { pendingDeleteDraft = null }) {
          Text(stringResource(id = R.string.profile_cancel_action))
        }
      },
    )
  }

  AtmosphericBackdrop(modifier = Modifier.fillMaxSize().testTag("upload_route_screen")) {
    BoxWithConstraints(
      modifier = Modifier.fillMaxSize().statusBarsPadding(),
      contentAlignment = Alignment.TopCenter,
    ) {
      val metrics = resolveAdaptiveMetrics(maxWidth, maxHeight)

      LazyColumn(
        modifier = Modifier.fillMaxSize().widthIn(max = metrics.maxContentWidth).testTag("upload_lazy_list"),
        contentPadding =
          PaddingValues(
            start = metrics.horizontalPadding,
            end = metrics.horizontalPadding,
            top = 18.dp,
            bottom = bottomContentPadding + 24.dp,
          ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        item(key = "upload_header") {
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
              modifier =
                Modifier.clip(RoundedCornerShape(100.dp))
                  .background(colors.crimsonSoft.copy(alpha = 0.35f))
                  .border(1.dp, colors.crimsonGlow.copy(alpha = 0.55f), RoundedCornerShape(100.dp))
                  .padding(horizontal = 12.dp, vertical = 5.dp),
            ) {
              Text(
                text = stringResource(id = R.string.upload_stage_badge),
                style = MaterialTheme.typography.labelSmall,
                color = colors.crimsonGlow,
              )
            }
            Text(
              text = stringResource(id = R.string.upload_title),
              style = MaterialTheme.typography.displayMedium,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
              text = stringResource(id = R.string.upload_subtitle),
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }

        item(key = "upload_camera") {
          UploadEntryCard(
            title = stringResource(id = R.string.upload_camera_title),
            description = stringResource(id = R.string.upload_camera_desc),
            icon = Icons.Filled.Videocam,
            accent = colors.cyanGlow,
            testTag = "upload_camera_card",
            onSelect = { onOpenDestination(UploadDestinationContract.CameraCapture) },
          )
        }

        item(key = "upload_gallery") {
          UploadEntryCard(
            title = stringResource(id = R.string.upload_gallery_title),
            description = stringResource(id = R.string.upload_gallery_desc),
            icon = Icons.Filled.PhotoLibrary,
            accent = colors.violetGlow,
            testTag = "upload_gallery_card",
            onSelect = { onOpenDestination(UploadDestinationContract.GalleryPicker) },
          )
        }

        item(key = "upload_editor") {
          UploadEntryCard(
            title = stringResource(id = R.string.upload_editor_title),
            description = stringResource(id = R.string.upload_editor_desc),
            icon = Icons.Filled.AutoFixHigh,
            accent = colors.crimsonGlow,
            testTag = "upload_editor_card",
            onSelect = { onOpenDestination(UploadDestinationContract.VideoEditor) },
          )
        }

        item(key = "upload_drafts_heading") {
          ZorvexSectionHeading(title = stringResource(id = R.string.studio_drafts_heading))
        }

        if (drafts.isEmpty()) {
          item(key = "upload_drafts_empty") {
            ZorvexEmptyState(
              title = "No Drafts Yet",
              subtitle = stringResource(id = R.string.studio_drafts_empty),
              icon = Icons.Filled.AutoFixHigh,
              modifier = Modifier.testTag("upload_drafts_empty_state"),
            )
          }
        } else {
          items(drafts, key = { it.draftId }) { draft ->
            DraftCard(
              draft = draft,
              onResume = { onResumeDraft(draft) },
              onDeleteClick = { pendingDeleteDraft = draft },
            )
          }
        }
      }
    }
  }
}

@Composable
private fun DraftCard(
  draft: VideoDraft,
  onResume: () -> Unit,
  onDeleteClick: () -> Unit,
) {
  val colors = ZorvexThemeTokens.colors
  LiquidGlassSurface(
    shape = RoundedCornerShape(18.dp),
    modifier = Modifier.fillMaxWidth().testTag("draft_card_${draft.draftId}"),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(14.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
          text = draft.title.ifBlank { draft.sourceDisplayName },
          style = MaterialTheme.typography.titleSmall,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
          text =
            "${formatTimeMs(draft.durationMs)} • Filter: ${draft.editSpec.selectedFilterId} • ${draft.audience.label}",
          style = MaterialTheme.typography.bodySmall,
          color = colors.textMuted,
        )
        if (draft.isMediaMissing) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Icon(
              imageVector = Icons.Filled.FolderOff,
              contentDescription = null,
              tint = colors.crimsonGlow,
              modifier = Modifier.size(14.dp),
            )
            Text(
              text = stringResource(id = R.string.studio_draft_missing_media),
              style = MaterialTheme.typography.labelSmall,
              color = colors.crimsonGlow,
            )
          }
        }
      }

      if (!draft.isMediaMissing) {
        ZorvexGlassOutlinedButton(
          text = "Resume",
          onClick = onResume,
          accentColor = colors.cyanGlow,
          modifier = Modifier.testTag("draft_resume_${draft.draftId}"),
        )
      }
      IconButton(
        onClick = onDeleteClick,
        modifier = Modifier.minimumInteractiveComponentSize().testTag("draft_delete_${draft.draftId}"),
      ) {
        Icon(
          imageVector = Icons.Filled.Delete,
          contentDescription = "Delete draft",
          tint = colors.crimsonGlow,
        )
      }
    }
  }
}

@Composable
private fun UploadEntryCard(
  title: String,
  description: String,
  icon: ImageVector,
  accent: Color,
  testTag: String,
  onSelect: () -> Unit,
) {
  LiquidGlassSurface(
    shape = RoundedCornerShape(22.dp),
    modifier =
      Modifier.fillMaxWidth()
        .minimumInteractiveComponentSize()
        .clickable(onClick = onSelect)
        .testTag(testTag),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(18.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Box(
        modifier =
          Modifier.size(52.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(accent.copy(alpha = 0.16f))
            .border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(16.dp)),
        contentAlignment = Alignment.Center,
      ) {
        Icon(imageVector = icon, contentDescription = null, tint = accent, modifier = Modifier.size(26.dp))
      }
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
          text = title,
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
          text = description,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(4.dp))
        ZorvexGlassOutlinedButton(
          text = stringResource(id = R.string.upload_open_action),
          onClick = onSelect,
          accentColor = accent,
        )
      }
    }
  }
}
