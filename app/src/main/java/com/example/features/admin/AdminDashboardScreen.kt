package com.example.features.admin

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.SmartDisplay
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.ui.resolveAdaptiveMetrics
import com.example.domain.model.AccountAppealRecord
import com.example.domain.model.AdminAdCampaignRecord
import com.example.domain.model.AdminAdFormat
import com.example.domain.model.AdminBroadcastType
import com.example.domain.model.ModerationReportRecord
import com.example.domain.model.PublicUserProfile
import com.example.domain.model.VerificationRequestRecord
import com.example.domain.model.VideoPostRecord
import com.example.ui.components.AdRunnerOverlay
import com.example.ui.components.AtmosphericBackdrop
import com.example.ui.components.LiquidGlassSurface
import com.example.ui.components.SystemBatteryPill
import com.example.ui.components.ZorvexAvatar
import com.example.ui.components.ZorvexEmptyState
import com.example.ui.components.ZorvexMetallicVerifiedBadge
import com.example.ui.theme.ZorvexThemeTokens

@Composable
fun AdminDashboardScreen(
  uiState: AdminDashboardUiState,
  ownerEmail: String,
  onSelectTab: (AdminTab) -> Unit,
  onReviewVerification: (VerificationRequestRecord, Boolean) -> Unit,
  onReviewAppeal: (AccountAppealRecord, Boolean) -> Unit,
  onToggleUserVerified: (PublicUserProfile) -> Unit,
  onToggleUserSuspended: (PublicUserProfile) -> Unit,
  onDismissNotice: () -> Unit,
  onNavigateBack: () -> Unit,
  onResolveReport: (ModerationReportRecord, dismiss: Boolean, deletePost: Boolean, suspendUser: Boolean) -> Unit = { _, _, _, _ -> },
  onDeletePost: (VideoPostRecord) -> Unit = {},
  onPublishBroadcast: (AdminBroadcastType, String, String, String, String, Long, String) -> Unit = { _, _, _, _, _, _, _ -> },
  onDeactivateBroadcast: (String) -> Unit = {},
  onPublishAd: (String, String, AdminAdFormat, String, String, String, Int) -> Unit = { _, _, _, _, _, _, _ -> },
  onToggleAdActive: (String, Boolean) -> Unit = { _, _ -> },
  onDeleteAd: (String) -> Unit = {},
  onRecordAdImpression: (String) -> Unit = {},
) {
  val colors = ZorvexThemeTokens.colors
  var previewingAd by remember { mutableStateOf<AdminAdCampaignRecord?>(null) }
  BackHandler { onNavigateBack() }

  val pendingVerifications = uiState.verificationRequests.count { it.status == "pending" }
  val pendingReports = uiState.reports.count { it.status == "pending" }
  val pendingAppeals = uiState.appeals.count { it.status == "pending" }
  val verifiedUsers = uiState.users.count { it.verified }

  AtmosphericBackdrop(modifier = Modifier.fillMaxSize().testTag("admin_dashboard_screen")) {
    Scaffold(
      containerColor = Color.Transparent,
      contentWindowInsets = WindowInsets.safeDrawing,
    ) { innerPadding ->
      BoxWithConstraints(
        modifier = Modifier.fillMaxSize().padding(innerPadding),
        contentAlignment = Alignment.TopCenter,
      ) {
        val metrics = resolveAdaptiveMetrics(maxWidth, maxHeight)

        LazyColumn(
          modifier = Modifier.fillMaxSize().widthIn(max = metrics.maxContentWidth).testTag("admin_lazy_list"),
          contentPadding = PaddingValues(horizontal = metrics.horizontalPadding, vertical = 16.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          item(key = "admin_header") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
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
                        .testTag("admin_back_button"),
                  ) {
                    Icon(
                      imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                      contentDescription = stringResource(id = R.string.cd_navigate_back),
                      tint = MaterialTheme.colorScheme.onSurface,
                    )
                  }
                  Column {
                    Text(
                      text = stringResource(id = R.string.admin_dashboard_title),
                      style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                      color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                      text = ownerEmail,
                      style = MaterialTheme.typography.labelSmall,
                      color = colors.cyanGlow,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }
                }
                SystemBatteryPill()
              }

              // Metrics strip
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                AdminMetricCard(
                  label = "Badges",
                  value = pendingVerifications.toString(),
                  accent = colors.cyanGlow,
                  modifier = Modifier.weight(1f),
                )
                AdminMetricCard(
                  label = "Reports",
                  value = pendingReports.toString(),
                  accent = colors.crimsonGlow,
                  modifier = Modifier.weight(1f),
                )
                AdminMetricCard(
                  label = "Appeals",
                  value = pendingAppeals.toString(),
                  accent = colors.violetGlow,
                  modifier = Modifier.weight(1f),
                )
                AdminMetricCard(
                  label = "Verified",
                  value = "$verifiedUsers/${uiState.users.size}",
                  accent = colors.statusSuccess,
                  modifier = Modifier.weight(1f),
                )
              }

              // Scrollable 7-Tab Bar
              LazyRow(
                modifier = Modifier.fillMaxWidth().testTag("admin_tabs_row"),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                item {
                  AdminTabPill(
                    label = "Verifications",
                    selected = uiState.selectedTab == AdminTab.VERIFICATIONS,
                    onClick = { onSelectTab(AdminTab.VERIFICATIONS) },
                    modifier = Modifier.testTag("admin_tab_verifications"),
                  )
                }
                item {
                  AdminTabPill(
                    label = "${stringResource(id = R.string.admin_tab_reports)} ($pendingReports)",
                    selected = uiState.selectedTab == AdminTab.REPORTS,
                    onClick = { onSelectTab(AdminTab.REPORTS) },
                    modifier = Modifier.testTag("admin_tab_reports"),
                  )
                }
                item {
                  AdminTabPill(
                    label = "Appeals",
                    selected = uiState.selectedTab == AdminTab.APPEALS,
                    onClick = { onSelectTab(AdminTab.APPEALS) },
                    modifier = Modifier.testTag("admin_tab_appeals"),
                  )
                }
                item {
                  AdminTabPill(
                    label = "${stringResource(id = R.string.admin_tab_videos)} (${uiState.posts.size})",
                    selected = uiState.selectedTab == AdminTab.VIDEOS,
                    onClick = { onSelectTab(AdminTab.VIDEOS) },
                    modifier = Modifier.testTag("admin_tab_videos"),
                  )
                }
                item {
                  AdminTabPill(
                    label = "Users",
                    selected = uiState.selectedTab == AdminTab.USERS,
                    onClick = { onSelectTab(AdminTab.USERS) },
                    modifier = Modifier.testTag("admin_tab_users"),
                  )
                }
                item {
                  AdminTabPill(
                    label = "${stringResource(id = R.string.admin_tab_alerts_tasks)} (${uiState.broadcasts.count { it.active }})",
                    selected = uiState.selectedTab == AdminTab.NOTIFICATIONS_TASKS,
                    onClick = { onSelectTab(AdminTab.NOTIFICATIONS_TASKS) },
                    modifier = Modifier.testTag("admin_tab_alerts_tasks"),
                  )
                }
                item {
                  AdminTabPill(
                    label = "${stringResource(id = R.string.admin_tab_ads)} (${uiState.adCampaigns.count { it.active }})",
                    selected = uiState.selectedTab == AdminTab.AD_CAMPAIGNS,
                    onClick = { onSelectTab(AdminTab.AD_CAMPAIGNS) },
                    modifier = Modifier.testTag("admin_tab_ads"),
                  )
                }
              }
            }
          }

          if (!uiState.noticeMessage.isNullOrBlank()) {
            item(key = "admin_notice") {
              LiquidGlassSurface(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                Row(
                  modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Text(
                    text = uiState.noticeMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.cyanGlow,
                    modifier = Modifier.weight(1f),
                  )
                  TextButton(onClick = onDismissNotice) {
                    Text("Dismiss")
                  }
                }
              }
            }
          }

          when (uiState.selectedTab) {
            AdminTab.VERIFICATIONS -> {
              if (uiState.verificationRequests.isEmpty()) {
                item(key = "empty_verifications") {
                  ZorvexEmptyState(
                    title = "No Verification Requests",
                    subtitle = "Creator verification submissions appear here for owner review.",
                    icon = Icons.Filled.Verified,
                  )
                }
              } else {
                items(
                  items = uiState.verificationRequests,
                  key = { it.requestId.ifBlank { "${it.uid}_${it.status}" } },
                ) { request ->
                  VerificationRequestCard(
                    request = request,
                    enabled = !uiState.isProcessingAction,
                    onApprove = { onReviewVerification(request, true) },
                    onReject = { onReviewVerification(request, false) },
                  )
                }
              }
            }

            AdminTab.REPORTS -> {
              if (uiState.reports.isEmpty()) {
                item(key = "empty_reports") {
                  ZorvexEmptyState(
                    title = "No Moderation Reports",
                    subtitle = "User-submitted video and account violation reports appear here.",
                    icon = Icons.Filled.Flag,
                  )
                }
              } else {
                items(
                  items = uiState.reports,
                  key = { it.reportId.ifBlank { "${it.reporterUid}_${it.targetPostId}_${it.targetUserUid}" } },
                ) { report ->
                  ModerationReportCard(
                    report = report,
                    enabled = !uiState.isProcessingAction,
                    onDeletePost = { onResolveReport(report, false, report.targetPostId.isNotBlank(), false) },
                    onBanAccount = { onResolveReport(report, false, report.targetPostId.isNotBlank(), true) },
                    onDismiss = { onResolveReport(report, true, false, false) },
                  )
                }
              }
            }

            AdminTab.APPEALS -> {
              if (uiState.appeals.isEmpty()) {
                item(key = "empty_appeals") {
                  ZorvexEmptyState(
                    title = "No Account Appeals",
                    subtitle = "Suspended account appeals submitted by users appear here.",
                    icon = Icons.Filled.Gavel,
                  )
                }
              } else {
                items(
                  items = uiState.appeals,
                  key = { it.appealId.ifBlank { "${it.uid}_${it.status}" } },
                ) { appeal ->
                  AppealReviewCard(
                    appeal = appeal,
                    enabled = !uiState.isProcessingAction,
                    onApprove = { onReviewAppeal(appeal, true) },
                    onReject = { onReviewAppeal(appeal, false) },
                  )
                }
              }
            }

            AdminTab.VIDEOS -> {
              if (uiState.posts.isEmpty()) {
                item(key = "empty_videos") {
                  ZorvexEmptyState(
                    title = "No Published Posts",
                    subtitle = "Published ZORVEX videos and photos appear here for moderation.",
                    icon = Icons.Filled.SmartDisplay,
                  )
                }
              } else {
                items(
                  items = uiState.posts,
                  key = { it.postId },
                ) { post ->
                  AdminPostModerationCard(
                    post = post,
                    enabled = !uiState.isProcessingAction,
                    onDeletePost = { onDeletePost(post) },
                  )
                }
              }
            }

            AdminTab.USERS -> {
              if (uiState.users.isEmpty()) {
                item(key = "empty_users") {
                  ZorvexEmptyState(
                    title = "No Registered Users",
                    subtitle = "User profiles synced to Firestore appear here.",
                    icon = Icons.Filled.Group,
                  )
                }
              } else {
                items(
                  items = uiState.users,
                  key = { it.uid.ifBlank { it.username } },
                ) { user ->
                  AdminUserModerationCard(
                    user = user,
                    enabled = !uiState.isProcessingAction,
                    onToggleVerified = { onToggleUserVerified(user) },
                    onToggleSuspended = { onToggleUserSuspended(user) },
                  )
                }
              }
            }
            AdminTab.NOTIFICATIONS_TASKS -> {
              adminNotificationsAndTasksItems(
                broadcasts = uiState.broadcasts,
                isProcessing = uiState.isProcessingAction,
                onPublishBroadcast = onPublishBroadcast,
                onDeactivateBroadcast = onDeactivateBroadcast,
              )
            }

            AdminTab.AD_CAMPAIGNS -> {
              adminAdsManagerItems(
                campaigns = uiState.adCampaigns,
                isProcessing = uiState.isProcessingAction,
                onPublishAd = onPublishAd,
                onToggleAdActive = onToggleAdActive,
                onDeleteAd = onDeleteAd,
                onPreviewAd = { ad -> previewingAd = ad },
              )
            }
          }

          item(key = "admin_bottom_spacer") { Spacer(modifier = Modifier.height(24.dp)) }
        }
      }
    }

    previewingAd?.let { activeAd ->
      AdRunnerOverlay(
        campaign = activeAd,
        onImpression = onRecordAdImpression,
        onDismiss = { previewingAd = null },
      )
    }
  }
}

@Composable
private fun ModerationReportCard(
  report: ModerationReportRecord,
  enabled: Boolean,
  onDeletePost: () -> Unit,
  onBanAccount: () -> Unit,
  onDismiss: () -> Unit,
) {
  val colors = ZorvexThemeTokens.colors
  LiquidGlassSurface(
    shape = RoundedCornerShape(18.dp),
    modifier = Modifier.fillMaxWidth().testTag("admin_report_${report.reportId}"),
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
            text = "${report.targetType.uppercase()} • @${report.targetUsername.ifBlank { "unknown" }}",
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
          )
          Text(
            text = "Reason: ${report.reason} • By @${report.reporterUsername}",
            style = MaterialTheme.typography.labelSmall,
            color = colors.crimsonGlow,
          )
        }
        StatusBadgeChip(status = report.status)
      }

      if (report.details.isNotBlank()) {
        Text(
          text = report.details,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      if (report.status == "pending") {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          if (report.targetPostId.isNotBlank()) {
            OutlinedButton(
              onClick = onDeletePost,
              enabled = enabled,
              modifier = Modifier.weight(1f).minimumInteractiveComponentSize(),
            ) {
              Text("Delete Post", style = MaterialTheme.typography.labelSmall, color = colors.crimsonGlow)
            }
          }
          Button(
            onClick = onBanAccount,
            enabled = enabled,
            colors = ButtonDefaults.buttonColors(containerColor = colors.crimsonGlow, contentColor = colors.chromeLight),
            modifier = Modifier.weight(1f).minimumInteractiveComponentSize(),
          ) {
            Text("Ban User", style = MaterialTheme.typography.labelSmall)
          }
          OutlinedButton(
            onClick = onDismiss,
            enabled = enabled,
            modifier = Modifier.weight(1f).minimumInteractiveComponentSize(),
          ) {
            Text("Dismiss", style = MaterialTheme.typography.labelSmall)
          }
        }
      }
    }
  }
}

@Composable
private fun AdminPostModerationCard(
  post: VideoPostRecord,
  enabled: Boolean,
  onDeletePost: () -> Unit,
) {
  val colors = ZorvexThemeTokens.colors
  LiquidGlassSurface(
    shape = RoundedCornerShape(18.dp),
    modifier = Modifier.fillMaxWidth().testTag("admin_post_${post.postId}"),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(14.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
        Text(
          text = post.title.ifBlank { post.caption.ifBlank { "Untitled ${post.mediaType}" } },
          style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
          color = MaterialTheme.colorScheme.onSurface,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = "@${post.creatorUsername} • ${post.mediaType.uppercase()} • ${post.likeCount} likes",
          style = MaterialTheme.typography.labelSmall,
          color = colors.textMuted,
        )
      }
      OutlinedButton(
        onClick = onDeletePost,
        enabled = enabled,
        modifier = Modifier.minimumInteractiveComponentSize().testTag("admin_delete_post_${post.postId}"),
      ) {
        Icon(imageVector = Icons.Filled.DeleteForever, contentDescription = null, tint = colors.crimsonGlow, modifier = Modifier.size(16.dp))
        Text(" Delete", style = MaterialTheme.typography.labelSmall, color = colors.crimsonGlow)
      }
    }
  }
}

@Composable
private fun AdminMetricCard(
  label: String,
  value: String,
  accent: Color,
  modifier: Modifier = Modifier,
) {
  LiquidGlassSurface(shape = RoundedCornerShape(16.dp), modifier = modifier) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 12.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
      Text(
        text = value,
        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
        color = accent,
      )
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@Composable
private fun AdminTabPill(
  label: String,
  selected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = ZorvexThemeTokens.colors
  Box(
    modifier =
      modifier
        .minimumInteractiveComponentSize()
        .clip(RoundedCornerShape(14.dp))
        .background(if (selected) colors.cyanSoft.copy(alpha = 0.5f) else colors.glassFill)
        .border(
          width = 1.dp,
          color = if (selected) colors.cyanGlow else colors.hairlineBorder,
          shape = RoundedCornerShape(14.dp),
        )
        .clickable(onClick = onClick)
        .padding(horizontal = 10.dp, vertical = 10.dp),
    contentAlignment = Alignment.Center,
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
      color = if (selected) colors.cyanGlow else MaterialTheme.colorScheme.onSurfaceVariant,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

@Composable
private fun VerificationRequestCard(
  request: VerificationRequestRecord,
  enabled: Boolean,
  onApprove: () -> Unit,
  onReject: () -> Unit,
) {
  val colors = ZorvexThemeTokens.colors
  LiquidGlassSurface(
    shape = RoundedCornerShape(18.dp),
    modifier = Modifier.fillMaxWidth().testTag("admin_verification_${request.uid}"),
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
            text = "${request.displayName.ifBlank { request.username }} (@${request.username})",
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
          )
          Text(
            text = "Category: ${request.category} • UID ${request.uid.take(10)}",
            style = MaterialTheme.typography.labelSmall,
            color = colors.textMuted,
          )
        }
        StatusBadgeChip(status = request.status)
      }

      if (request.reason.isNotBlank()) {
        Text(
          text = request.reason,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      if (request.status == "pending") {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Button(
            onClick = onApprove,
            enabled = enabled,
            colors = ButtonDefaults.buttonColors(containerColor = colors.statusSuccess, contentColor = Color.Black),
            modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("admin_approve_ver_${request.uid}"),
          ) {
            Icon(imageVector = Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
            Text(" Approve", style = MaterialTheme.typography.labelMedium)
          }
          OutlinedButton(
            onClick = onReject,
            enabled = enabled,
            modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("admin_reject_ver_${request.uid}"),
          ) {
            Icon(imageVector = Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(16.dp))
            Text(" Decline", style = MaterialTheme.typography.labelMedium, color = colors.crimsonGlow)
          }
        }
      }
    }
  }
}

@Composable
private fun AppealReviewCard(
  appeal: AccountAppealRecord,
  enabled: Boolean,
  onApprove: () -> Unit,
  onReject: () -> Unit,
) {
  val colors = ZorvexThemeTokens.colors
  LiquidGlassSurface(
    shape = RoundedCornerShape(18.dp),
    modifier = Modifier.fillMaxWidth().testTag("admin_appeal_${appeal.uid}"),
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
            text = "@${appeal.username}",
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
          )
          Text(
            text = appeal.email.ifBlank { appeal.uid },
            style = MaterialTheme.typography.labelSmall,
            color = colors.textMuted,
          )
        }
        StatusBadgeChip(status = appeal.status)
      }

      Text(
        text = appeal.reason,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      if (appeal.status == "pending") {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Button(
            onClick = onApprove,
            enabled = enabled,
            colors = ButtonDefaults.buttonColors(containerColor = colors.cyanGlow, contentColor = Color.Black),
            modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("admin_approve_appeal_${appeal.uid}"),
          ) {
            Text("Reinstate", style = MaterialTheme.typography.labelMedium)
          }
          OutlinedButton(
            onClick = onReject,
            enabled = enabled,
            modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("admin_reject_appeal_${appeal.uid}"),
          ) {
            Text("Uphold Ban", style = MaterialTheme.typography.labelMedium, color = colors.crimsonGlow)
          }
        }
      }
    }
  }
}

@Composable
private fun AdminUserModerationCard(
  user: PublicUserProfile,
  enabled: Boolean,
  onToggleVerified: () -> Unit,
  onToggleSuspended: () -> Unit,
) {
  val colors = ZorvexThemeTokens.colors
  val isSuspended = user.accountStatus.equals("suspended", ignoreCase = true)

  LiquidGlassSurface(
    shape = RoundedCornerShape(18.dp),
    modifier = Modifier.fillMaxWidth().testTag("admin_user_${user.uid}"),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        ZorvexAvatar(
          displayName = user.displayName.ifBlank { user.username },
          username = user.username,
          imageUrl = user.profileImageUrl,
          size = 42.dp,
        )
        Column(modifier = Modifier.weight(1f)) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
          ) {
            Text(
              text = user.displayName.ifBlank { user.username },
              style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
              color = MaterialTheme.colorScheme.onSurface,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            if (user.verified) {
              ZorvexMetallicVerifiedBadge(size = 16.dp, showRibbons = false)
            }
          }
          Text(
            text = "@${user.username} • ${user.followersCount} followers • ${user.accountStatus}",
            style = MaterialTheme.typography.labelSmall,
            color = if (isSuspended) colors.crimsonGlow else colors.textMuted,
          )
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        OutlinedButton(
          onClick = onToggleVerified,
          enabled = enabled,
          modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("admin_toggle_verify_${user.uid}"),
        ) {
          Icon(
            imageVector = Icons.Filled.AdminPanelSettings,
            contentDescription = null,
            tint = colors.cyanGlow,
            modifier = Modifier.size(16.dp),
          )
          Text(
            text = if (user.verified) " Revoke Badge" else " Verify User",
            style = MaterialTheme.typography.labelMedium,
            color = colors.cyanGlow,
          )
        }
        OutlinedButton(
          onClick = onToggleSuspended,
          enabled = enabled,
          modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("admin_toggle_suspend_${user.uid}"),
        ) {
          Icon(
            imageVector = Icons.Filled.Block,
            contentDescription = null,
            tint = if (isSuspended) colors.statusSuccess else colors.crimsonGlow,
            modifier = Modifier.size(16.dp),
          )
          Text(
            text = if (isSuspended) " Activate" else " Suspend",
            style = MaterialTheme.typography.labelMedium,
            color = if (isSuspended) colors.statusSuccess else colors.crimsonGlow,
          )
        }
      }
    }
  }
}

@Composable
private fun StatusBadgeChip(status: String) {
  val colors = ZorvexThemeTokens.colors
  val tint =
    when (status.lowercase()) {
      "approved", "active" -> colors.statusSuccess
      "rejected", "suspended" -> colors.crimsonGlow
      else -> colors.cyanGlow
    }
  Box(
    modifier =
      Modifier.clip(RoundedCornerShape(100.dp))
        .background(tint.copy(alpha = 0.16f))
        .border(1.dp, tint.copy(alpha = 0.55f), RoundedCornerShape(100.dp))
        .padding(horizontal = 10.dp, vertical = 4.dp),
  ) {
    Text(
      text = status.uppercase(),
      style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
      color = tint,
    )
  }
}
