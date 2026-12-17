package com.example.features.upload.publish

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.validation.HashtagAnalytics
import com.example.core.validation.VideoPublishValidator
import com.example.domain.model.HashtagStatItem
import com.example.ui.theme.ZorvexThemeTokens

val PUBLISH_LOCATION_SUGGESTIONS: List<String> =
  listOf(
    "Islamabad View Point",
    "Rawalpindi",
    "Lahore",
    "Karachi",
    "Dubai",
    "London",
    "New York",
    "Tokyo",
  )

val PUBLISH_LANGUAGE_OPTIONS: List<String> =
  listOf("English", "Urdu", "Arabic", "Spanish", "French", "Hindi")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HashtagsAnalyticsSheet(
  selectedTags: List<String>,
  hashtagStats: List<HashtagStatItem>,
  onToggleHashtag: (String) -> Unit,
  onAddCustomHashtag: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  val colors = ZorvexThemeTokens.colors
  var customInput by remember { mutableStateOf("") }
  val filtered =
    remember(customInput, hashtagStats) {
      val q = customInput.trim().removePrefix("#").lowercase()
      if (q.isEmpty()) hashtagStats else hashtagStats.filter { it.tag.contains(q) }
    }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    containerColor = MaterialTheme.colorScheme.surface,
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .navigationBarsPadding()
          .padding(horizontal = 20.dp, vertical = 12.dp)
          .testTag("publish_hashtags_sheet"),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = "Trending Hashtags (${selectedTags.size}/${VideoPublishValidator.MAX_HASHTAGS})",
          style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
          color = MaterialTheme.colorScheme.onSurface,
        )
        TextButton(onClick = onDismiss) {
          Text(stringResource(id = R.string.home_comments_close), color = colors.cyanGlow)
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        OutlinedTextField(
          value = customInput,
          onValueChange = { customInput = it },
          label = { Text("Search or type #hashtag") },
          singleLine = true,
          modifier = Modifier.weight(1f),
        )
        Button(
          onClick = {
            val clean = customInput.trim().removePrefix("#")
            if (clean.isNotBlank()) {
              onAddCustomHashtag(clean)
              customInput = ""
            }
          },
          enabled = customInput.trim().removePrefix("#").isNotBlank(),
          colors = ButtonDefaults.buttonColors(containerColor = colors.cyanGlow, contentColor = colors.obsidianBackdrop),
          modifier = Modifier.minimumInteractiveComponentSize(),
        ) {
          Text("Add")
        }
      }

      LazyColumn(
        modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        items(filtered, key = { it.tag }) { item ->
          val isSelected = selectedTags.any { it.equals(item.tag, ignoreCase = true) }
          Row(
            modifier =
              Modifier.fillMaxWidth()
                .minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(14.dp))
                .background(if (isSelected) colors.cyanSoft.copy(alpha = 0.3f) else colors.glassFill)
                .border(
                  1.dp,
                  if (isSelected) colors.cyanGlow else colors.hairlineBorder,
                  RoundedCornerShape(14.dp),
                )
                .clickable { onToggleHashtag(item.tag) }
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              modifier = Modifier.weight(1f),
            ) {
              Icon(imageVector = Icons.Filled.Tag, contentDescription = null, tint = colors.violetGlow)
              Column {
                Text(
                  text = "#${item.tag}",
                  style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                  color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                  text =
                    "${HashtagAnalytics.formatCompactCount(item.videoCount)} videos • ${HashtagAnalytics.formatCompactCount(item.creatorCount)} creators",
                  style = MaterialTheme.typography.labelSmall,
                  color = colors.textMuted,
                )
              }
            }
            if (isSelected) {
              Icon(imageVector = Icons.Filled.Check, contentDescription = null, tint = colors.cyanGlow)
            }
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MentionPickerSheet(
  suggestedMentions: List<String>,
  onSelectMention: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  val colors = ZorvexThemeTokens.colors
  var query by remember { mutableStateOf("") }
  val filtered =
    remember(query, suggestedMentions) {
      val q = query.trim().removePrefix("@").lowercase()
      if (q.isEmpty()) suggestedMentions else suggestedMentions.filter { it.lowercase().contains(q) }
    }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    containerColor = MaterialTheme.colorScheme.surface,
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .navigationBarsPadding()
          .padding(horizontal = 20.dp, vertical = 12.dp)
          .testTag("publish_mention_sheet"),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = "Mention Creator",
          style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
          color = MaterialTheme.colorScheme.onSurface,
        )
        TextButton(onClick = onDismiss) {
          Text(stringResource(id = R.string.home_comments_close), color = colors.cyanGlow)
        }
      }
      OutlinedTextField(
        value = query,
        onValueChange = { query = it },
        label = { Text("Search @username") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
      )
      LazyColumn(
        modifier = Modifier.fillMaxWidth().heightIn(max = 260.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        items(filtered, key = { it }) { handle ->
          Row(
            modifier =
              Modifier.fillMaxWidth()
                .minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(12.dp))
                .background(colors.glassFill)
                .border(1.dp, colors.hairlineBorder, RoundedCornerShape(12.dp))
                .clickable {
                  onSelectMention(handle)
                  onDismiss()
                }
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(text = "@$handle", style = MaterialTheme.typography.bodyMedium, color = colors.cyanGlow)
            Text(text = "Insert", style = MaterialTheme.typography.labelMedium, color = colors.textMuted)
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun LocationPickerSheet(
  currentLocation: String,
  onSelectLocation: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  val colors = ZorvexThemeTokens.colors
  var custom by remember(currentLocation) { mutableStateOf(currentLocation) }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    containerColor = MaterialTheme.colorScheme.surface,
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .navigationBarsPadding()
          .padding(horizontal = 20.dp, vertical = 12.dp)
          .testTag("publish_location_sheet"),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = stringResource(id = R.string.publish_location_label),
          style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
          color = MaterialTheme.colorScheme.onSurface,
        )
        TextButton(onClick = { onSelectLocation(""); onDismiss() }) {
          Text("Clear", color = colors.crimsonGlow)
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        OutlinedTextField(
          value = custom,
          onValueChange = { custom = it },
          label = { Text("Custom city or landmark") },
          singleLine = true,
          modifier = Modifier.weight(1f),
        )
        Button(
          onClick = {
            onSelectLocation(custom.trim())
            onDismiss()
          },
          colors = ButtonDefaults.buttonColors(containerColor = colors.cyanGlow, contentColor = colors.obsidianBackdrop),
          modifier = Modifier.minimumInteractiveComponentSize(),
        ) {
          Text("Save")
        }
      }

      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        PUBLISH_LOCATION_SUGGESTIONS.forEach { city ->
          val selected = city.equals(currentLocation, ignoreCase = true)
          Row(
            modifier =
              Modifier.minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(100.dp))
                .background(if (selected) colors.cyanSoft else colors.glassFill)
                .border(
                  1.dp,
                  if (selected) colors.cyanGlow else colors.hairlineBorder,
                  RoundedCornerShape(100.dp),
                )
                .clickable {
                  onSelectLocation(city)
                  onDismiss()
                }
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Icon(imageVector = Icons.Filled.LocationOn, contentDescription = null, tint = colors.cyanGlow)
            Text(text = city, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
          }
        }
      }
      Spacer(modifier = Modifier.padding(bottom = 8.dp))
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MorePublishSettingsSheet(
  uiState: VideoPublishUiState,
  onAllowCommentsChanged: (Boolean) -> Unit,
  onAllowDuetRemixChanged: (Boolean) -> Unit,
  onVideoLanguageChanged: (String) -> Unit,
  onContentDisclosureChanged: (Boolean) -> Unit,
  onAiGeneratedChanged: (Boolean) -> Unit,
  onAutoCheckCopyrightChanged: (Boolean) -> Unit,
  onAllowVisualSearchChanged: (Boolean) -> Unit,
  onAllowHighQualityUploadChanged: (Boolean) -> Unit,
  onPostAsTemplateChanged: (Boolean) -> Unit,
  onAgeRestrictedChanged: (Boolean) -> Unit,
  onDismiss: () -> Unit,
) {
  val colors = ZorvexThemeTokens.colors
  ModalBottomSheet(
    onDismissRequest = onDismiss,
    containerColor = MaterialTheme.colorScheme.surface,
  ) {
    LazyColumn(
      modifier =
        Modifier.fillMaxWidth()
          .heightIn(max = 520.dp)
          .navigationBarsPadding()
          .padding(horizontal = 20.dp, vertical = 8.dp)
          .testTag("publish_more_settings_sheet"),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = stringResource(id = R.string.publish_more_sheet_title),
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
          )
          TextButton(onClick = onDismiss) {
            Text(stringResource(id = R.string.home_comments_close), color = colors.cyanGlow)
          }
        }
      }
      item {
        SheetSwitchRow("Allow comments", uiState.allowComments, onAllowCommentsChanged)
      }
      item {
        SheetSwitchRow("Allow reuse & duet", uiState.allowDuetRemix, onAllowDuetRemixChanged)
      }
      item {
        HorizontalDivider(color = colors.hairlineBorder)
        Column(
          modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Text(
            text = stringResource(id = R.string.publish_video_language_label),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
          )
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            PUBLISH_LANGUAGE_OPTIONS.forEach { lang ->
              val selected = uiState.videoLanguage.equals(lang, ignoreCase = true)
              Box(
                modifier =
                  Modifier.minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(100.dp))
                    .background(if (selected) colors.cyanSoft else colors.glassFill)
                    .border(
                      1.dp,
                      if (selected) colors.cyanGlow else colors.hairlineBorder,
                      RoundedCornerShape(100.dp),
                    )
                    .clickable { onVideoLanguageChanged(lang) }
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center,
              ) {
                Text(
                  text = lang,
                  style = MaterialTheme.typography.labelMedium,
                  color = if (selected) colors.cyanGlow else MaterialTheme.colorScheme.onSurface,
                )
              }
            }
          }
        }
      }
      item {
        SheetSwitchRow(
          stringResource(id = R.string.publish_content_disclosure_label),
          uiState.contentDisclosure,
          onContentDisclosureChanged,
        )
      }
      item {
        SheetSwitchRow(
          stringResource(id = R.string.studio_publish_ai_label),
          uiState.isAiGenerated,
          onAiGeneratedChanged,
        )
      }
      item {
        SheetSwitchRow(
          stringResource(id = R.string.publish_copyright_check_label),
          uiState.autoCheckCopyright,
          onAutoCheckCopyrightChanged,
        )
      }
      item {
        SheetSwitchRow(
          stringResource(id = R.string.publish_visual_search_label),
          uiState.allowVisualSearch,
          onAllowVisualSearchChanged,
        )
      }
      item {
        SheetSwitchRow(
          stringResource(id = R.string.publish_hq_upload_label),
          uiState.allowHighQualityUpload,
          onAllowHighQualityUploadChanged,
        )
      }
      item {
        SheetSwitchRow(
          stringResource(id = R.string.publish_template_label),
          uiState.postAsTemplate,
          onPostAsTemplateChanged,
        )
      }
      item {
        SheetSwitchRow(
          stringResource(id = R.string.publish_age_control_label),
          uiState.ageRestricted,
          onAgeRestrictedChanged,
        )
      }
      item { Spacer(modifier = Modifier.padding(bottom = 12.dp)) }
    }
  }
}

@Composable
private fun SheetSwitchRow(
  title: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
) {
  Row(
    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      text = title,
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurface,
      modifier = Modifier.weight(1f).padding(end = 12.dp),
    )
    Switch(checked = checked, onCheckedChange = onCheckedChange)
  }
}
