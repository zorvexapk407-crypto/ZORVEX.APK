package com.example.features.admin

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdsClick
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.model.AdminAdCampaignRecord
import com.example.domain.model.AdminAdFormat
import com.example.domain.model.AdminBroadcastRecord
import com.example.domain.model.AdminBroadcastType
import com.example.domain.model.MAX_AD_DURATION_SECONDS
import com.example.domain.model.MIN_AD_DURATION_SECONDS
import com.example.ui.components.LiquidGlassSurface
import com.example.ui.components.ZorvexEmptyState
import com.example.ui.components.ZorvexGlassOutlinedButton
import com.example.ui.theme.ZorvexThemeTokens
import java.util.Locale
import kotlin.math.roundToInt

fun LazyListScope.adminNotificationsAndTasksItems(
  broadcasts: List<AdminBroadcastRecord>,
  isProcessing: Boolean,
  onPublishBroadcast: (
    type: AdminBroadcastType,
    title: String,
    message: String,
    accessKey: String,
    taskActionLabel: String,
    rewardPoints: Long,
    targetUsername: String,
  ) -> Unit,
  onDeactivateBroadcast: (String) -> Unit,
) {
  item(key = "admin_broadcast_composer") {
    AdminBroadcastComposerCard(
      enabled = !isProcessing,
      onPublish = onPublishBroadcast,
    )
  }

  if (broadcasts.isEmpty()) {
    item(key = "admin_broadcasts_empty") {
      ZorvexEmptyState(
        title = "No Broadcasts Sent Yet",
        subtitle = "Send an App Notice, Access Key, or User Task above to push directly to users' Inbox.",
        icon = Icons.Filled.Campaign,
      )
    }
  } else {
    items(
      items = broadcasts,
      key = { "admin_bc_${it.broadcastId}" },
    ) { item ->
      AdminBroadcastHistoryCard(
        item = item,
        enabled = !isProcessing,
        onDeactivate = { onDeactivateBroadcast(item.broadcastId) },
      )
    }
  }
}

fun LazyListScope.adminAdsManagerItems(
  campaigns: List<AdminAdCampaignRecord>,
  isProcessing: Boolean,
  onPublishAd: (
    title: String,
    headline: String,
    format: AdminAdFormat,
    mediaUrl: String,
    ctaLabel: String,
    ctaUrl: String,
    durationSeconds: Int,
  ) -> Unit,
  onToggleAdActive: (String, Boolean) -> Unit,
  onDeleteAd: (String) -> Unit,
  onPreviewAd: (AdminAdCampaignRecord) -> Unit,
) {
  item(key = "admin_ad_composer") {
    AdminAdComposerCard(
      enabled = !isProcessing,
      onPublishAd = onPublishAd,
    )
  }

  if (campaigns.isEmpty()) {
    item(key = "admin_ads_empty") {
      ZorvexEmptyState(
        title = "No Ad Campaigns Yet",
        subtitle = "Launch Video Reel, Interstitial, Banner, Rewarded, or Sponsored Card ads (max 2 minutes).",
        icon = Icons.Filled.AdsClick,
      )
    }
  } else {
    items(
      items = campaigns,
      key = { "admin_ad_${it.adId}" },
    ) { campaign ->
      AdminAdCampaignCard(
        campaign = campaign,
        enabled = !isProcessing,
        onToggleActive = { active -> onToggleAdActive(campaign.adId, active) },
        onDelete = { onDeleteAd(campaign.adId) },
        onPreview = { onPreviewAd(campaign) },
      )
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AdminBroadcastComposerCard(
  enabled: Boolean,
  onPublish: (
    type: AdminBroadcastType,
    title: String,
    message: String,
    accessKey: String,
    taskActionLabel: String,
    rewardPoints: Long,
    targetUsername: String,
  ) -> Unit,
) {
  val colors = ZorvexThemeTokens.colors
  var selectedType by remember { mutableStateOf(AdminBroadcastType.ANNOUNCEMENT) }
  var title by remember { mutableStateOf("") }
  var message by remember { mutableStateOf("") }
  var accessKey by remember { mutableStateOf("") }
  var taskActionLabel by remember { mutableStateOf("Complete Task") }
  var rewardPointsText by remember { mutableStateOf("100") }
  var targetUsername by remember { mutableStateOf("") }

  LiquidGlassSurface(
    shape = RoundedCornerShape(20.dp),
    modifier = Modifier.fillMaxWidth().testTag("admin_broadcast_composer"),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Icon(imageVector = Icons.Filled.Campaign, contentDescription = null, tint = colors.cyanGlow)
        Column {
          Text(
            text = "Dispatch App Notices, Keys & Tasks",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
          )
          Text(
            text = "Delivered directly to user Inbox notifications & interactive task cards.",
            style = MaterialTheme.typography.labelSmall,
            color = colors.textMuted,
          )
        }
      }

      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        AdminBroadcastType.entries.forEach { type ->
          FilterChip(
            selected = selectedType == type,
            onClick = { selectedType = type },
            label = { Text(type.label) },
            colors =
              FilterChipDefaults.filterChipColors(
                selectedContainerColor = colors.cyanSoft,
                selectedLabelColor = colors.cyanGlow,
              ),
            modifier = Modifier.testTag("admin_broadcast_type_${type.wireValue}"),
          )
        }
      }

      OutlinedTextField(
        value = title,
        onValueChange = { title = it.take(80) },
        label = { Text("Notice / Task Title") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("admin_broadcast_title_input"),
      )

      OutlinedTextField(
        value = message,
        onValueChange = { message = it.take(400) },
        label = { Text("Message / Instructions for Users") },
        minLines = 2,
        maxLines = 4,
        modifier = Modifier.fillMaxWidth().testTag("admin_broadcast_message_input"),
      )

      OutlinedTextField(
        value = targetUsername,
        onValueChange = { targetUsername = it.take(25) },
        label = { Text("Target @username (leave blank for ALL users)") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("admin_broadcast_target_input"),
      )

      if (selectedType == AdminBroadcastType.KEY_DROP || selectedType == AdminBroadcastType.USER_TASK) {
        OutlinedTextField(
          value = accessKey,
          onValueChange = { accessKey = it.take(64) },
          label = { Text("Access / Reward Key Code (optional)") },
          leadingIcon = { Icon(Icons.Filled.Key, contentDescription = null) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("admin_broadcast_key_input"),
        )
      }

      if (selectedType == AdminBroadcastType.USER_TASK) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          OutlinedTextField(
            value = taskActionLabel,
            onValueChange = { taskActionLabel = it.take(48) },
            label = { Text("Task Button") },
            singleLine = true,
            modifier = Modifier.weight(1.4f),
          )
          OutlinedTextField(
            value = rewardPointsText,
            onValueChange = { rewardPointsText = it.filter { ch -> ch.isDigit() }.take(6) },
            label = { Text("Pts Reward") },
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
        }
      }

      Button(
        onClick = {
          onPublish(
            selectedType,
            title,
            message,
            accessKey,
            if (selectedType == AdminBroadcastType.USER_TASK) taskActionLabel else "",
            if (selectedType == AdminBroadcastType.USER_TASK) rewardPointsText.toLongOrNull() ?: 0L else 0L,
            targetUsername,
          )
          title = ""
          message = ""
          accessKey = ""
        },
        enabled = enabled && (title.isNotBlank() || message.isNotBlank()),
        colors = ButtonDefaults.buttonColors(containerColor = colors.cyanGlow, contentColor = Color.Black),
        modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("admin_publish_broadcast_button"),
      ) {
        Icon(imageVector = Icons.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text("Send ${selectedType.label} to Users", fontWeight = FontWeight.Bold)
      }
    }
  }
}

@Composable
private fun AdminBroadcastHistoryCard(
  item: AdminBroadcastRecord,
  enabled: Boolean,
  onDeactivate: () -> Unit,
) {
  val colors = ZorvexThemeTokens.colors
  val type = AdminBroadcastType.fromWire(item.type)
  LiquidGlassSurface(
    shape = RoundedCornerShape(18.dp),
    modifier = Modifier.fillMaxWidth().testTag("admin_broadcast_item_${item.broadcastId}"),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          modifier = Modifier.weight(1f),
        ) {
          Icon(
            imageVector = if (type == AdminBroadcastType.USER_TASK) Icons.Filled.TaskAlt else Icons.Filled.Campaign,
            contentDescription = null,
            tint = colors.cyanGlow,
            modifier = Modifier.size(18.dp),
          )
          Text(
            text = item.title,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        Text(
          text = if (item.active) "LIVE" else "ARCHIVED",
          style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
          color = if (item.active) colors.statusSuccess else colors.textMuted,
        )
      }
      Text(
        text = item.message,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text =
            buildString {
              append(type.label)
              append(if (item.targetUsername.isBlank()) " • All Users" else " • @${item.targetUsername}")
              if (item.accessKey.isNotBlank()) append(" • Key: ${item.accessKey}")
              if (item.rewardPoints > 0L) append(" • +${item.rewardPoints} pts")
            },
          style = MaterialTheme.typography.labelSmall,
          color = colors.violetGlow,
          modifier = Modifier.weight(1f),
        )
        if (item.active) {
          OutlinedButton(
            onClick = onDeactivate,
            enabled = enabled,
            modifier = Modifier.minimumInteractiveComponentSize(),
          ) {
            Text("Archive", style = MaterialTheme.typography.labelSmall, color = colors.crimsonGlow)
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AdminAdComposerCard(
  enabled: Boolean,
  onPublishAd: (
    title: String,
    headline: String,
    format: AdminAdFormat,
    mediaUrl: String,
    ctaLabel: String,
    ctaUrl: String,
    durationSeconds: Int,
  ) -> Unit,
) {
  val colors = ZorvexThemeTokens.colors
  var selectedFormat by remember { mutableStateOf(AdminAdFormat.VIDEO_REEL) }
  var title by remember { mutableStateOf("") }
  var headline by remember { mutableStateOf("") }
  var mediaUrl by remember { mutableStateOf("") }
  var ctaLabel by remember { mutableStateOf("Explore Now") }
  var ctaUrl by remember { mutableStateOf("https://zorvex.app") }
  var durationSeconds by remember { mutableIntStateOf(30) }

  val mediaPickerLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
      if (uri != null) {
        mediaUrl = uri.toString()
      }
    }

  val formattedDuration =
    String.format(Locale.US, "%02d:%02d", durationSeconds / 60, durationSeconds % 60)

  LiquidGlassSurface(
    shape = RoundedCornerShape(20.dp),
    modifier = Modifier.fillMaxWidth().testTag("admin_ad_composer"),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.weight(1f),
        ) {
          Icon(imageVector = Icons.Filled.AdsClick, contentDescription = null, tint = colors.violetGlow)
          Column {
            Text(
              text = "Multi-Format Ads Runner",
              style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
              color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
              text = "All ad formats • Strict max 2:00 (120s) timer",
              style = MaterialTheme.typography.labelSmall,
              color = colors.crimsonGlow,
            )
          }
        }
        Box(
          modifier =
            Modifier.clip(RoundedCornerShape(100.dp))
              .background(colors.crimsonSoft.copy(alpha = 0.45f))
              .border(1.dp, colors.crimsonGlow.copy(alpha = 0.65f), RoundedCornerShape(100.dp))
              .padding(horizontal = 10.dp, vertical = 4.dp),
        ) {
          Text(
            text = "MAX 2:00",
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = colors.crimsonGlow,
          )
        }
      }

      Text(
        text = "Ad Format",
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurface,
      )
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        AdminAdFormat.entries.forEach { format ->
          FilterChip(
            selected = selectedFormat == format,
            onClick = { selectedFormat = format },
            label = { Text(format.label) },
            colors =
              FilterChipDefaults.filterChipColors(
                selectedContainerColor = colors.violetSoft,
                selectedLabelColor = colors.cyanGlow,
              ),
            modifier = Modifier.testTag("admin_ad_format_${format.wireValue}"),
          )
        }
      }

      OutlinedTextField(
        value = title,
        onValueChange = { title = it.take(80) },
        label = { Text("Campaign Title") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("admin_ad_title_input"),
      )

      OutlinedTextField(
        value = headline,
        onValueChange = { headline = it.take(220) },
        label = { Text("Ad Headline / Promo Copy") },
        minLines = 2,
        maxLines = 3,
        modifier = Modifier.fillMaxWidth().testTag("admin_ad_headline_input"),
      )

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        OutlinedTextField(
          value = mediaUrl,
          onValueChange = { mediaUrl = it.take(500) },
          label = { Text("Video/Image URI or https:// URL") },
          singleLine = true,
          modifier = Modifier.weight(1f).testTag("admin_ad_media_input"),
        )
        ZorvexGlassOutlinedButton(
          text = "Pick",
          icon = Icons.Filled.PhotoLibrary,
          onClick = {
            mediaPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
          },
          accentColor = colors.cyanGlow,
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        OutlinedTextField(
          value = ctaLabel,
          onValueChange = { ctaLabel = it.take(36) },
          label = { Text("CTA Button") },
          singleLine = true,
          modifier = Modifier.weight(1f),
        )
        OutlinedTextField(
          value = ctaUrl,
          onValueChange = { ctaUrl = it.take(300) },
          label = { Text("Destination URL") },
          singleLine = true,
          modifier = Modifier.weight(1.3f),
        )
      }

      // Strict 2-Minute Max Timer Selector
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Icon(imageVector = Icons.Filled.Timer, contentDescription = null, tint = colors.cyanGlow, modifier = Modifier.size(18.dp))
          Text(
            text = "Ad Duration: $formattedDuration (${durationSeconds}s)",
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = colors.cyanGlow,
            modifier = Modifier.testTag("admin_ad_duration_label"),
          )
        }
        Text(
          text = "Limit: 02:00",
          style = MaterialTheme.typography.labelSmall,
          color = colors.textMuted,
        )
      }

      Slider(
        value = durationSeconds.toFloat(),
        onValueChange = { raw ->
          durationSeconds = raw.roundToInt().coerceIn(MIN_AD_DURATION_SECONDS, MAX_AD_DURATION_SECONDS)
        },
        valueRange = MIN_AD_DURATION_SECONDS.toFloat()..MAX_AD_DURATION_SECONDS.toFloat(),
        colors =
          SliderDefaults.colors(
            thumbColor = colors.cyanGlow,
            activeTrackColor = colors.cyanGlow,
          ),
        modifier = Modifier.fillMaxWidth().testTag("admin_ad_duration_slider"),
      )

      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        listOf(15, 30, 60, 90, MAX_AD_DURATION_SECONDS).forEach { preset ->
          FilterChip(
            selected = durationSeconds == preset,
            onClick = { durationSeconds = preset.coerceIn(MIN_AD_DURATION_SECONDS, MAX_AD_DURATION_SECONDS) },
            label = { Text(if (preset == MAX_AD_DURATION_SECONDS) "2m Max (120s)" else "${preset}s") },
            modifier = Modifier.testTag("admin_ad_preset_${preset}s"),
          )
        }
      }

      Button(
        onClick = {
          onPublishAd(title, headline, selectedFormat, mediaUrl, ctaLabel, ctaUrl, durationSeconds)
          title = ""
          headline = ""
          mediaUrl = ""
        },
        enabled = enabled && (title.isNotBlank() || headline.isNotBlank()),
        colors = ButtonDefaults.buttonColors(containerColor = colors.violetGlow, contentColor = Color.White),
        modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("admin_publish_ad_button"),
      ) {
        Icon(imageVector = Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text("Launch ${selectedFormat.label}", fontWeight = FontWeight.Bold)
      }
    }
  }
}

@Composable
private fun AdminAdCampaignCard(
  campaign: AdminAdCampaignRecord,
  enabled: Boolean,
  onToggleActive: (Boolean) -> Unit,
  onDelete: () -> Unit,
  onPreview: () -> Unit,
) {
  val colors = ZorvexThemeTokens.colors
  val format = AdminAdFormat.fromWire(campaign.adFormat)
  val secs = campaign.clampedDurationSeconds
  val durLabel = String.format(Locale.US, "%02d:%02d", secs / 60, secs % 60)

  LiquidGlassSurface(
    shape = RoundedCornerShape(18.dp),
    modifier = Modifier.fillMaxWidth().testTag("admin_ad_card_${campaign.adId}"),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = campaign.title,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = "${format.label} • $durLabel (${secs}s) • ${campaign.impressions} views",
            style = MaterialTheme.typography.labelSmall,
            color = colors.cyanGlow,
          )
        }
        Switch(
          checked = campaign.active,
          onCheckedChange = onToggleActive,
          enabled = enabled,
          modifier = Modifier.testTag("admin_ad_switch_${campaign.adId}"),
        )
      }

      Text(
        text = campaign.headline,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        OutlinedButton(
          onClick = onPreview,
          enabled = enabled,
          modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("admin_ad_preview_${campaign.adId}"),
        ) {
          Icon(imageVector = Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(4.dp))
          Text("Test Run", style = MaterialTheme.typography.labelSmall)
        }
        OutlinedButton(
          onClick = onDelete,
          enabled = enabled,
          modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("admin_ad_delete_${campaign.adId}"),
        ) {
          Icon(imageVector = Icons.Filled.DeleteOutline, contentDescription = null, tint = colors.crimsonGlow, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(4.dp))
          Text("Remove", style = MaterialTheme.typography.labelSmall, color = colors.crimsonGlow)
        }
      }
    }
  }
}
