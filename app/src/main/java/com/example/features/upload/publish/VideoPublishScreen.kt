package com.example.features.upload.publish

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.SmartDisplay
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import com.example.R
import com.example.core.ui.resolveAdaptiveMetrics
import com.example.core.validation.HashtagAnalytics
import com.example.core.validation.VideoPublishValidator
import com.example.domain.model.PublishAudience
import com.example.domain.model.VideoPublishPipelineState
import com.example.features.upload.editor.formatTimeMs
import com.example.ui.components.AiGeneratedGradientBadge
import com.example.ui.components.AtmosphericBackdrop
import com.example.ui.components.LiquidGlassSurface
import com.example.ui.components.SystemBatteryPill
import com.example.ui.components.ZorvexEmptyState
import com.example.ui.components.ZorvexErrorState
import com.example.ui.components.ZorvexGlassOutlinedButton
import com.example.ui.theme.ZorvexThemeTokens

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VideoPublishScreen(
  uiState: VideoPublishUiState,
  onTitleChanged: (String) -> Unit,
  onCaptionChanged: (String) -> Unit,
  onHashtagsInputChanged: (String) -> Unit,
  onAudienceSelected: (PublishAudience) -> Unit,
  onAllowCommentsChanged: (Boolean) -> Unit,
  onAllowDuetRemixChanged: (Boolean) -> Unit,
  onAiGeneratedChanged: (Boolean) -> Unit,
  onSaveDraft: () -> Unit,
  onPublishClick: () -> Unit,
  onCancelPipeline: () -> Unit,
  onNavigateBack: () -> Unit,
  onViewFeed: (() -> Unit)? = null,
  onLocationChanged: (String) -> Unit = {},
  onCoverImagePicked: (String) -> Unit = {},
  onVideoLanguageChanged: (String) -> Unit = {},
  onContentDisclosureChanged: (Boolean) -> Unit = {},
  onAutoCheckCopyrightChanged: (Boolean) -> Unit = {},
  onAllowVisualSearchChanged: (Boolean) -> Unit = {},
  onAllowHighQualityUploadChanged: (Boolean) -> Unit = {},
  onPostAsTemplateChanged: (Boolean) -> Unit = {},
  onAgeRestrictedChanged: (Boolean) -> Unit = {},
  onAppendHashtag: (String) -> Unit = {},
  onAppendMention: (String) -> Unit = {},
) {
  val colors = ZorvexThemeTokens.colors
  val context = LocalContext.current
  val coroutineScope = rememberCoroutineScope()
  BackHandler(enabled = !uiState.isPipelineActive) { onNavigateBack() }

  var showHashtagsSheet by remember { mutableStateOf(false) }
  var showMentionSheet by remember { mutableStateOf(false) }
  var showLocationSheet by remember { mutableStateOf(false) }
  var showMoreSheet by remember { mutableStateOf(false) }

  val coverPicker =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
      if (uri != null) {
        runCatching {
          context.contentResolver.takePersistableUriPermission(
            uri,
            Intent.FLAG_GRANT_READ_URI_PERMISSION,
          )
        }
        coroutineScope.launch {
          val resolved =
            withContext(Dispatchers.IO) {
              runCatching {
                val importDir = File(context.filesDir, "zorvex_imports").apply { mkdirs() }
                val mime = context.contentResolver.getType(uri).orEmpty()
                val ext =
                  when {
                    mime.contains("png", ignoreCase = true) -> "png"
                    mime.contains("webp", ignoreCase = true) -> "webp"
                    else -> "jpg"
                  }
                val target = File(importDir, "cover_${System.currentTimeMillis()}.$ext")
                val copied =
                  context.contentResolver.openInputStream(uri)?.use { input ->
                    target.outputStream().use { output -> input.copyTo(output) }
                    true
                  } ?: false
                if (copied && target.exists() && target.length() > 0L) {
                  Uri.fromFile(target).toString()
                } else {
                  runCatching { if (target.exists()) target.delete() }
                  uri.toString()
                }
              }.getOrElse { uri.toString() }
            }
          onCoverImagePicked(resolved)
        }
      }
    }

  val draft = uiState.draft
  if (draft == null) {
    AtmosphericBackdrop(modifier = Modifier.fillMaxSize().testTag("video_publish_screen")) {
      Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
        ZorvexEmptyState(
          title = "No Video Ready",
          subtitle = "Open a clip or photo in ZORVEX Editor before configuring publishing details.",
          icon = Icons.Filled.SmartDisplay,
        )
      }
    }
    return
  }

  AtmosphericBackdrop(modifier = Modifier.fillMaxSize().testTag("video_publish_screen")) {
    BoxWithConstraints(
      modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding(),
      contentAlignment = Alignment.TopCenter,
    ) {
      val metrics = resolveAdaptiveMetrics(maxWidth, maxHeight)

      Column(
        modifier = Modifier.fillMaxSize().widthIn(max = metrics.maxContentWidth),
      ) {
        LazyColumn(
          modifier =
            Modifier.weight(1f)
              .fillMaxWidth()
              .testTag("publish_lazy_list"),
          contentPadding =
            PaddingValues(
              start = metrics.horizontalPadding,
              end = metrics.horizontalPadding,
              top = 14.dp,
              bottom = 20.dp,
            ),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
        item(key = "publish_header") {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            IconButton(
              onClick = onNavigateBack,
              enabled = !uiState.isPipelineActive,
              modifier =
                Modifier.minimumInteractiveComponentSize()
                  .clip(CircleShape)
                  .background(colors.glassFill)
                  .border(1.dp, colors.hairlineBorder, CircleShape)
                  .testTag("publish_back_button"),
            ) {
              Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = stringResource(id = R.string.cd_navigate_back),
                tint = MaterialTheme.colorScheme.onSurface,
              )
            }
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = stringResource(id = R.string.studio_publish_title),
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
              )
              Text(
                text =
                  if (draft.isPhotoDraft) {
                    "Photo Post • ${draft.sourceDisplayName}"
                  } else {
                    "${draft.sourceDisplayName} • ${formatTimeMs(draft.durationMs)}"
                  },
                style = MaterialTheme.typography.bodySmall,
                color = colors.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
            SystemBatteryPill()
          }
        }

        // TikTok Top Hero: Title + Description + Cover Thumbnail
        item(key = "publish_metadata_fields") {
          LiquidGlassSurface(modifier = Modifier.fillMaxWidth().testTag("publish_preview_card")) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(14.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Top,
              ) {
                Column(
                  modifier = Modifier.weight(1f),
                  verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  OutlinedTextField(
                    value = uiState.title,
                    onValueChange = onTitleChanged,
                    label = { Text(stringResource(id = R.string.studio_publish_title_label)) },
                    isError = uiState.titleError != null,
                    supportingText = {
                      Text(
                        text =
                          uiState.titleError
                            ?: stringResource(id = R.string.studio_publish_title_words_counter, uiState.titleWordCount),
                        color = if (uiState.titleError != null) colors.crimsonGlow else colors.textMuted,
                        modifier = Modifier.testTag("publish_title_counter"),
                      )
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("publish_title_field"),
                  )

                  OutlinedTextField(
                    value = uiState.caption,
                    onValueChange = onCaptionChanged,
                    label = { Text(stringResource(id = R.string.studio_publish_caption_label)) },
                    isError = uiState.captionError != null,
                    supportingText = {
                      val text =
                        uiState.captionError
                          ?: "${uiState.remainingCaptionChars} of ${VideoPublishValidator.MAX_CAPTION_LENGTH} characters remaining"
                      Text(
                        text = text,
                        color = if (uiState.captionError != null) colors.crimsonGlow else colors.textMuted,
                        modifier = Modifier.testTag("publish_caption_counter"),
                      )
                    },
                    minLines = 3,
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth().testTag("publish_caption_field"),
                  )
                }

                // Cover thumbnail + Edit cover action
                Column(
                  horizontalAlignment = Alignment.CenterHorizontally,
                  verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  val previewModel = uiState.coverImageUri.ifBlank { draft.sourceUri }
                  Box(
                    modifier =
                      Modifier.size(width = 96.dp, height = 140.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                          Brush.linearGradient(listOf(colors.violetSoft, colors.cyanSoft)),
                        )
                        .border(1.dp, colors.hairlineBorder, RoundedCornerShape(14.dp))
                        .clickable {
                          coverPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                          )
                        }
                        .testTag("publish_edit_cover_button"),
                  ) {
                    AsyncImage(
                      model = previewModel,
                      contentDescription = stringResource(id = R.string.publish_edit_cover),
                      contentScale = ContentScale.Crop,
                      modifier = Modifier.fillMaxSize(),
                    )
                    Box(
                      modifier =
                        Modifier.align(Alignment.BottomCenter)
                          .fillMaxWidth()
                          .background(colors.obsidianBackdrop.copy(alpha = 0.72f))
                          .padding(vertical = 5.dp),
                      contentAlignment = Alignment.Center,
                    ) {
                      Text(
                        text = stringResource(id = R.string.publish_edit_cover),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                      )
                    }
                  }
                  if (uiState.isAiGenerated) {
                    AiGeneratedGradientBadge(
                      modifier = Modifier.testTag("publish_ai_preview_badge"),
                    )
                  }
                }
              }

              // Quick # Hashtags & @ Mention buttons
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Box(
                  modifier =
                    Modifier.minimumInteractiveComponentSize()
                      .clip(RoundedCornerShape(10.dp))
                      .background(colors.glassFill)
                      .border(1.dp, colors.hairlineBorder, RoundedCornerShape(10.dp))
                      .clickable { showHashtagsSheet = true }
                      .padding(horizontal = 12.dp, vertical = 8.dp)
                      .testTag("publish_open_hashtags_sheet"),
                ) {
                  Text(
                    text = stringResource(id = R.string.publish_hashtags_chip),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                  )
                }
                Box(
                  modifier =
                    Modifier.minimumInteractiveComponentSize()
                      .clip(RoundedCornerShape(10.dp))
                      .background(colors.glassFill)
                      .border(1.dp, colors.hairlineBorder, RoundedCornerShape(10.dp))
                      .clickable { showMentionSheet = true }
                      .padding(horizontal = 12.dp, vertical = 8.dp)
                      .testTag("publish_open_mention_sheet"),
                ) {
                  Text(
                    text = stringResource(id = R.string.publish_mention_chip),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                  )
                }
              }

              OutlinedTextField(
                value = uiState.hashtagsInput,
                onValueChange = onHashtagsInputChanged,
                label = { Text(stringResource(id = R.string.studio_publish_hashtags_label)) },
                isError = uiState.hashtagError != null,
                supportingText = {
                  Text(
                    text =
                      uiState.hashtagError
                        ?: "${uiState.parsedHashtags.size}/${VideoPublishValidator.MAX_HASHTAGS} hashtags",
                    color = if (uiState.hashtagError != null) colors.crimsonGlow else colors.textMuted,
                  )
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("publish_hashtags_field"),
              )

              if (uiState.parsedHashtags.isNotEmpty()) {
                FlowRow(
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                  verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  uiState.parsedHashtags.forEach { tag ->
                    val stat =
                      remember(tag, uiState.hashtagStats) {
                        HashtagAnalytics.lookupTag(tag, uiState.hashtagStats)
                      }
                    Box(
                      modifier =
                        Modifier.minimumInteractiveComponentSize()
                          .clip(RoundedCornerShape(100.dp))
                          .background(colors.cyanSoft)
                          .border(1.dp, colors.cyanGlow.copy(alpha = 0.45f), RoundedCornerShape(100.dp))
                          .clickable { onAppendHashtag(tag) }
                          .padding(horizontal = 10.dp, vertical = 5.dp),
                    ) {
                      Text(
                        text =
                          "#${stat.tag} • ${HashtagAnalytics.formatCompactCount(stat.videoCount)} • ${HashtagAnalytics.formatCompactCount(stat.creatorCount)} creators",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.cyanGlow,
                      )
                    }
                  }
                }
              }
            }
          }
        }

        // TikTok Location + Visibility + Link + AI Label + More Settings Card
        item(key = "publish_controls_card") {
          LiquidGlassSurface(modifier = Modifier.fillMaxWidth()) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(14.dp),
              verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              PublishNavRow(
                icon = Icons.Filled.LocationOn,
                title = stringResource(id = R.string.publish_location_label),
                value = uiState.locationName.ifBlank { "Add location" },
                onClick = { showLocationSheet = true },
                testTag = "publish_location_row",
              )

              Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                PUBLISH_LOCATION_SUGGESTIONS.forEach { city ->
                  val selected = uiState.locationName.equals(city, ignoreCase = true)
                  Box(
                    modifier =
                      Modifier.minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (selected) colors.cyanSoft else colors.glassFill)
                        .border(
                          1.dp,
                          if (selected) colors.cyanGlow else colors.hairlineBorder,
                          RoundedCornerShape(10.dp),
                        )
                        .clickable { onLocationChanged(if (selected) "" else city) }
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                  ) {
                    Text(
                      text = city,
                      style = MaterialTheme.typography.labelMedium,
                      color = if (selected) colors.cyanGlow else MaterialTheme.colorScheme.onSurface,
                    )
                  }
                }
              }

              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Icon(imageVector = Icons.Filled.Public, contentDescription = null, tint = colors.cyanGlow)
                Text(
                  text =
                    if (uiState.audience == PublishAudience.PUBLIC) {
                      stringResource(id = R.string.publish_visibility_everyone)
                    } else {
                      "${uiState.audience.label} can view this post"
                    },
                  style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                  color = MaterialTheme.colorScheme.onSurface,
                )
              }
              Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PublishAudience.entries.forEach { aud ->
                  val selected = aud == uiState.audience
                  Box(
                    modifier =
                      Modifier.weight(1f)
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(100.dp))
                        .background(if (selected) colors.cyanSoft else colors.glassFill)
                        .border(1.dp, if (selected) colors.cyanGlow else colors.hairlineBorder, RoundedCornerShape(100.dp))
                        .clickable { onAudienceSelected(aud) }
                        .padding(vertical = 10.dp)
                        .testTag("publish_audience_${aud.wireValue}"),
                    contentAlignment = Alignment.Center,
                  ) {
                    Text(
                      text = aud.label,
                      style = MaterialTheme.typography.labelLarge,
                      color = if (selected) colors.cyanGlow else MaterialTheme.colorScheme.onSurface,
                    )
                  }
                }
              }

              PublishNavRow(
                icon = Icons.Filled.Link,
                title = stringResource(id = R.string.publish_link_label),
                value = draft.editSpec.musicTrackTitle.ifBlank { "Original Sound" },
                onClick = {},
                testTag = "publish_sound_link_row",
              )

              PublishSwitchRow(
                title = stringResource(id = R.string.studio_publish_ai_label),
                subtitle = stringResource(id = R.string.studio_publish_ai_desc),
                checked = uiState.isAiGenerated,
                onCheckedChange = onAiGeneratedChanged,
                tag = "publish_ai_disclosure_switch",
              )

              PublishNavRow(
                icon = Icons.Filled.MoreHoriz,
                title = stringResource(id = R.string.publish_more_label),
                value = "${uiState.videoLanguage} • Advanced",
                onClick = { showMoreSheet = true },
                testTag = "publish_more_settings_row",
              )
            }
          }
        }

        if (uiState.draftNotice != null) {
          item(key = "publish_draft_notice") {
            LiquidGlassSurface(modifier = Modifier.fillMaxWidth().testTag("publish_draft_saved_banner")) {
              Text(
                text = uiState.draftNotice,
                style = MaterialTheme.typography.bodySmall,
                color = colors.statusSuccess,
                modifier = Modifier.padding(14.dp),
              )
            }
          }
        }

        item(key = "publish_pipeline_status") {
          when (val state = uiState.pipelineState) {
            VideoPublishPipelineState.Idle -> Unit
            VideoPublishPipelineState.Validating -> {
              PipelineProgressCard(
                title = "Validating clip, caption, and hashtags…",
                progress = null,
                onCancel = onCancelPipeline,
              )
            }
            is VideoPublishPipelineState.Exporting -> {
              PipelineProgressCard(
                title = "Processing edited media… ${(state.progressFraction * 100).toInt()}%",
                progress = state.progressFraction,
                onCancel = onCancelPipeline,
              )
            }
            VideoPublishPipelineState.PreparingUpload -> {
              PipelineProgressCard(
                title = "Preparing private-signed upload contract…",
                progress = null,
                onCancel = onCancelPipeline,
              )
            }
            is VideoPublishPipelineState.Uploading -> {
              PipelineProgressCard(
                title = "Uploading clip… ${(state.progressFraction * 100).toInt()}%",
                progress = state.progressFraction,
                onCancel = onCancelPipeline,
              )
            }
            is VideoPublishPipelineState.PendingBackend -> {
              LiquidGlassSurface(modifier = Modifier.fillMaxWidth().testTag("publish_pending_backend_card")) {
                Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                  Text(
                    text = "PUBLISHED TO FEED • CDN STANDBY",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = colors.cyanGlow,
                  )
                  Text(
                    text = state.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                  if (onViewFeed != null) {
                    ZorvexGlassOutlinedButton(
                      text = "View in Home Feed",
                      onClick = onViewFeed,
                      accentColor = colors.cyanGlow,
                      modifier = Modifier.fillMaxWidth().testTag("publish_view_in_feed_button"),
                    )
                  }
                }
              }
            }
            is VideoPublishPipelineState.Published -> {
              LiquidGlassSurface(modifier = Modifier.fillMaxWidth().testTag("publish_success_card")) {
                Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                  Text(
                    text = "Published (${state.remotePostId})",
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.statusSuccess,
                  )
                  if (onViewFeed != null) {
                    ZorvexGlassOutlinedButton(
                      text = "View in Home Feed",
                      onClick = onViewFeed,
                      accentColor = colors.statusSuccess,
                      modifier = Modifier.fillMaxWidth().testTag("publish_view_in_feed_button"),
                    )
                  }
                }
              }
            }
            is VideoPublishPipelineState.Failed -> {
              ZorvexErrorState(
                message = state.message,
                onRetry = if (state.retryable) onPublishClick else null,
                modifier = Modifier.testTag("publish_error_card"),
              )
            }
          }
        }
        }

        // Sticky TikTok-style Bottom Bar: Drafts + Publish (always visible)
        Row(
          modifier =
            Modifier.fillMaxWidth()
              .background(colors.obsidianBackdrop.copy(alpha = 0.88f))
              .border(0.5.dp, colors.hairlineBorder)
              .padding(horizontal = metrics.horizontalPadding, vertical = 12.dp),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          OutlinedButton(
            onClick = onSaveDraft,
            enabled = !uiState.isSavingDraft && !uiState.isPipelineActive,
            shape = RoundedCornerShape(100.dp),
            modifier =
              Modifier.weight(1f)
                .minimumInteractiveComponentSize()
                .testTag("publish_save_draft_button"),
          ) {
            Icon(imageVector = Icons.Filled.Bookmark, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(stringResource(id = R.string.publish_drafts_button))
          }
          Button(
            onClick = onPublishClick,
            enabled = !uiState.isPipelineActive,
            shape = RoundedCornerShape(100.dp),
            colors =
              ButtonDefaults.buttonColors(
                containerColor = colors.crimsonGlow,
                contentColor = colors.chromeLight,
              ),
            modifier =
              Modifier.weight(1.35f)
                .minimumInteractiveComponentSize()
                .testTag("publish_submit_button"),
          ) {
            if (uiState.isPipelineActive) {
              CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
            } else {
              Icon(imageVector = Icons.Filled.ArrowUpward, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text(stringResource(id = R.string.studio_publish_action), fontWeight = FontWeight.Bold)
            }
          }
        }
      }
    }

    if (showHashtagsSheet) {
      HashtagsAnalyticsSheet(
        selectedTags = uiState.parsedHashtags,
        hashtagStats = uiState.hashtagStats,
        onToggleHashtag = onAppendHashtag,
        onAddCustomHashtag = onAppendHashtag,
        onDismiss = { showHashtagsSheet = false },
      )
    }

    if (showMentionSheet) {
      MentionPickerSheet(
        suggestedMentions = uiState.suggestedMentions,
        onSelectMention = onAppendMention,
        onDismiss = { showMentionSheet = false },
      )
    }

    if (showLocationSheet) {
      LocationPickerSheet(
        currentLocation = uiState.locationName,
        onSelectLocation = onLocationChanged,
        onDismiss = { showLocationSheet = false },
      )
    }

    if (showMoreSheet) {
      MorePublishSettingsSheet(
        uiState = uiState,
        onAllowCommentsChanged = onAllowCommentsChanged,
        onAllowDuetRemixChanged = onAllowDuetRemixChanged,
        onVideoLanguageChanged = onVideoLanguageChanged,
        onContentDisclosureChanged = onContentDisclosureChanged,
        onAiGeneratedChanged = onAiGeneratedChanged,
        onAutoCheckCopyrightChanged = onAutoCheckCopyrightChanged,
        onAllowVisualSearchChanged = onAllowVisualSearchChanged,
        onAllowHighQualityUploadChanged = onAllowHighQualityUploadChanged,
        onPostAsTemplateChanged = onPostAsTemplateChanged,
        onAgeRestrictedChanged = onAgeRestrictedChanged,
        onDismiss = { showMoreSheet = false },
      )
    }
  }
}

@Composable
private fun PublishNavRow(
  icon: ImageVector,
  title: String,
  value: String,
  onClick: () -> Unit,
  testTag: String,
) {
  val colors = ZorvexThemeTokens.colors
  Row(
    modifier =
      Modifier.fillMaxWidth()
        .minimumInteractiveComponentSize()
        .clip(RoundedCornerShape(12.dp))
        .clickable(onClick = onClick)
        .padding(vertical = 6.dp)
        .testTag(testTag),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
      modifier = Modifier.weight(1f),
    ) {
      Icon(imageVector = icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface)
      Text(
        text = title,
        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
        color = MaterialTheme.colorScheme.onSurface,
      )
    }
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      Text(
        text = value,
        style = MaterialTheme.typography.bodySmall,
        color = colors.textMuted,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Icon(
        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
        contentDescription = null,
        tint = colors.textMuted,
      )
    }
  }
}

@Composable
private fun PublishSwitchRow(
  title: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  tag: String,
  subtitle: String? = null,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
      Text(text = title, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
      if (subtitle != null) {
        Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = ZorvexThemeTokens.colors.textMuted)
      }
    }
    Switch(
      checked = checked,
      onCheckedChange = onCheckedChange,
      modifier = Modifier.testTag(tag),
    )
  }
}

@Composable
private fun PipelineProgressCard(
  title: String,
  progress: Float?,
  onCancel: () -> Unit,
) {
  val colors = ZorvexThemeTokens.colors
  LiquidGlassSurface(modifier = Modifier.fillMaxWidth().testTag("publish_progress_card")) {
    Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(text = title, style = MaterialTheme.typography.labelLarge, color = colors.cyanGlow, modifier = Modifier.weight(1f))
        ZorvexGlassOutlinedButton(text = "Cancel", onClick = onCancel, accentColor = colors.crimsonGlow)
      }
      if (progress != null) {
        LinearProgressIndicator(
          progress = { progress },
          modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(100.dp)),
          color = colors.cyanGlow,
          strokeCap = StrokeCap.Round,
        )
      } else {
        LinearProgressIndicator(
          modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(100.dp)),
          color = colors.cyanGlow,
        )
      }
    }
  }
}
