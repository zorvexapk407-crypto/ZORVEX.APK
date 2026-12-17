package com.example.features.settings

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.ui.resolveAdaptiveMetrics
import com.example.data.auth.CredentialManagerHelper
import com.example.data.local.preferences.ZorvexUserPreferences
import com.example.domain.model.UserSessionState
import com.example.ui.components.AtmosphericBackdrop
import com.example.ui.components.LiquidGlassSurface
import com.example.ui.components.ZorvexGlassOutlinedButton
import com.example.ui.components.ZorvexSectionHeading
import com.example.ui.theme.ZorvexThemeMode
import com.example.ui.theme.ZorvexThemeTokens

import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.example.domain.model.VerificationRequestRecord
import com.example.domain.model.isOwnerAdminEmail
import com.example.features.profile.countryFlagEmoji
import com.example.ui.components.SystemBatteryPill
import com.example.ui.components.ZorvexAvatar
import com.example.ui.components.ZorvexMetallicVerifiedBadge
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private enum class SettingsDialogKind {
  SECURITY,
  NOTIFICATIONS,
  LANGUAGE,
  HELP,
  REQUEST_VERIFICATION,
}

@Composable
fun SettingsRouteScreen(
  sessionState: UserSessionState.Authenticated,
  currentThemeMode: ZorvexThemeMode,
  onSelectThemeMode: (ZorvexThemeMode) -> Unit,
  onSignOut: (suspend () -> Unit) -> Unit,
  onNavigateBack: () -> Unit,
  preferences: ZorvexUserPreferences = ZorvexUserPreferences(themeMode = currentThemeMode),
  onUpdateNotifications: (likes: Boolean?, comments: Boolean?, follows: Boolean?, messages: Boolean?) -> Unit =
    { _, _, _, _ -> },
  onSelectLanguage: (String) -> Unit = {},
  onOpenPrivacyEditor: () -> Unit = {},
  myVerificationRequests: List<VerificationRequestRecord> = emptyList(),
  onSubmitVerificationRequest: (category: String, reason: String) -> Unit = { _, _ -> },
  onOpenAdminDashboard: (() -> Unit)? = null,
  onOpenAdminAlertsAndAds: (() -> Unit)? = null,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val colors = ZorvexThemeTokens.colors
  var statusNotice by remember { mutableStateOf<String?>(null) }
  var activeDialog by remember { mutableStateOf<SettingsDialogKind?>(null) }
  var isClearingCache by remember { mutableStateOf(false) }

  BackHandler(enabled = activeDialog == null) { onNavigateBack() }

  val themeLabel =
    when (currentThemeMode) {
      ZorvexThemeMode.DARK -> stringResource(id = R.string.settings_theme_dark)
      ZorvexThemeMode.LIGHT -> stringResource(id = R.string.settings_theme_light)
      ZorvexThemeMode.SYSTEM -> stringResource(id = R.string.settings_theme_system)
    }

  val activeNotificationsSummary =
    buildList {
      if (preferences.notifyLikes) add("Likes")
      if (preferences.notifyComments) add("Comments")
      if (preferences.notifyFollows) add("Follows")
      if (preferences.notifyMessages) add("Messages")
    }.ifEmpty { listOf("Muted") }.joinToString(", ")

  AtmosphericBackdrop(modifier = Modifier.fillMaxSize().testTag("settings_route_screen")) {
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
          modifier = Modifier.fillMaxSize().widthIn(max = metrics.maxContentWidth).testTag("settings_lazy_list"),
          contentPadding =
            PaddingValues(
              horizontal = metrics.horizontalPadding,
              vertical = 16.dp,
            ),
          verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
          item(key = "settings_header") {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  IconButton(
                    onClick = onNavigateBack,
                    modifier =
                      Modifier.minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .background(colors.glassFill)
                        .border(1.dp, colors.hairlineBorder, CircleShape)
                        .testTag("settings_back_button"),
                  ) {
                    Icon(
                      imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                      contentDescription = stringResource(id = R.string.cd_navigate_back),
                      tint = MaterialTheme.colorScheme.onSurface,
                    )
                  }
                  Text(
                    text = stringResource(id = R.string.settings_title),
                    style = MaterialTheme.typography.displayMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                  )
                }
                SystemBatteryPill()
              }
              Text(
                text = stringResource(id = R.string.settings_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }

          item(key = "settings_profile_summary") {
            SettingsProfileSummaryCard(
              profile = sessionState.profile,
              email = sessionState.privateAccount?.email ?: sessionState.account.email,
              onEditProfile = onOpenPrivacyEditor,
            )
          }

          if (statusNotice != null) {
            item(key = "settings_notice") {
              LiquidGlassSurface(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                Text(
                  text = statusNotice.orEmpty(),
                  style = MaterialTheme.typography.bodySmall,
                  color = colors.cyanGlow,
                  modifier = Modifier.padding(14.dp),
                )
              }
            }
          }

          item(key = "section_account") {
            ZorvexSectionHeading(title = stringResource(id = R.string.settings_section_account))
          }

          item(key = "item_account") {
            val title = stringResource(id = R.string.settings_item_account)
            SettingsEntryRow(
              icon = Icons.Filled.Person,
              title = title,
              subtitle =
                stringResource(
                  id = R.string.settings_item_account_desc,
                  sessionState.profile.username,
                  sessionState.privateAccount?.email ?: sessionState.account.email,
                ),
              accent = colors.cyanGlow,
              onClick = { statusNotice = "@${sessionState.profile.username} • UID ${sessionState.profile.uid}" },
              testTag = "settings_item_account",
            )
          }

          item(key = "item_request_verification") {
            val latestReq = myVerificationRequests.firstOrNull()
            val subtitleText =
              when {
                sessionState.profile.verified -> "Verified creator badge is active on your profile"
                latestReq?.status == "pending" -> "Verification request pending owner review (${latestReq.category})"
                latestReq?.status == "rejected" -> "Last request declined — tap to submit updated review"
                else -> stringResource(id = R.string.settings_request_verification_desc)
              }
            SettingsEntryRow(
              icon = Icons.Filled.Verified,
              title = stringResource(id = R.string.settings_request_verification),
              subtitle = subtitleText,
              accent = colors.cyanGlow,
              onClick = {
                if (sessionState.profile.verified) {
                  statusNotice = "Your ZORVEX account already displays the Verified Crest."
                } else if (latestReq?.status == "pending") {
                  statusNotice = "Verification request for @${sessionState.profile.username} is pending review."
                } else {
                  activeDialog = SettingsDialogKind.REQUEST_VERIFICATION
                }
              },
              testTag = "settings_item_request_verification",
            )
          }

          item(key = "section_security") {
            ZorvexSectionHeading(title = stringResource(id = R.string.settings_section_security))
          }

          item(key = "item_privacy") {
            SettingsEntryRow(
              icon = Icons.Filled.Lock,
              title = stringResource(id = R.string.settings_item_privacy),
              subtitle =
                "Profile: ${sessionState.profile.profileVisibility} • Followers: ${sessionState.profile.followerListVisibility}",
              accent = colors.violetGlow,
              onClick = {
                onOpenPrivacyEditor()
                statusNotice =
                  "Privacy: Profile ${sessionState.profile.profileVisibility}, Followers ${sessionState.profile.followerListVisibility}."
              },
              testTag = "settings_item_privacy",
            )
          }

          item(key = "item_security") {
            SettingsEntryRow(
              icon = Icons.Filled.Security,
              title = stringResource(id = R.string.settings_item_security),
              subtitle = stringResource(id = R.string.settings_item_security_desc),
              accent = colors.statusSuccess,
              onClick = { activeDialog = SettingsDialogKind.SECURITY },
              testTag = "settings_item_security",
            )
          }

          item(key = "section_preferences") {
            ZorvexSectionHeading(title = stringResource(id = R.string.settings_section_preferences))
          }

          item(key = "item_appearance") {
            LiquidGlassSurface(shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
              Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                  Icon(
                    imageVector = Icons.Filled.DarkMode,
                    contentDescription = null,
                    tint = colors.violetGlow,
                  )
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      text = stringResource(id = R.string.settings_item_appearance),
                      style = MaterialTheme.typography.titleSmall,
                      color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                      text = stringResource(id = R.string.settings_item_appearance_desc, themeLabel),
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                }
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  ThemeOptionChip(
                    label = stringResource(id = R.string.settings_theme_dark),
                    selected = currentThemeMode == ZorvexThemeMode.DARK,
                    onClick = { onSelectThemeMode(ZorvexThemeMode.DARK) },
                    modifier = Modifier.weight(1f).testTag("theme_mode_dark"),
                  )
                  ThemeOptionChip(
                    label = stringResource(id = R.string.settings_theme_light),
                    selected = currentThemeMode == ZorvexThemeMode.LIGHT,
                    onClick = { onSelectThemeMode(ZorvexThemeMode.LIGHT) },
                    modifier = Modifier.weight(1f).testTag("theme_mode_light"),
                  )
                  ThemeOptionChip(
                    label = stringResource(id = R.string.settings_theme_system),
                    selected = currentThemeMode == ZorvexThemeMode.SYSTEM,
                    onClick = { onSelectThemeMode(ZorvexThemeMode.SYSTEM) },
                    modifier = Modifier.weight(1f).testTag("theme_mode_system"),
                  )
                }
              }
            }
          }

          item(key = "item_notifications") {
            SettingsEntryRow(
              icon = Icons.Filled.Notifications,
              title = stringResource(id = R.string.settings_item_notifications),
              subtitle = stringResource(id = R.string.settings_item_notifications_desc, activeNotificationsSummary),
              accent = colors.cyanGlow,
              onClick = { activeDialog = SettingsDialogKind.NOTIFICATIONS },
              testTag = "settings_item_notifications",
            )
          }

          item(key = "item_language") {
            SettingsEntryRow(
              icon = Icons.Filled.Language,
              title = stringResource(id = R.string.settings_item_language),
              subtitle = stringResource(id = R.string.settings_item_language_desc, preferences.appLanguage),
              accent = colors.violetGlow,
              onClick = { activeDialog = SettingsDialogKind.LANGUAGE },
              testTag = "settings_item_language",
            )
          }

          item(key = "item_clear_cache") {
            SettingsEntryRow(
              icon = Icons.Filled.CleaningServices,
              title = stringResource(id = R.string.settings_clear_cache),
              subtitle = stringResource(id = R.string.settings_clear_cache_desc),
              accent = colors.cyanGlow,
              onClick = {
                if (!isClearingCache) {
                  isClearingCache = true
                  scope.launch {
                    val freedKb =
                      withContext(Dispatchers.IO) { clearAppCacheDirectory(context.cacheDir) } / 1024L
                    statusNotice = "Cleared ${freedKb} KB of local preview & thumbnail cache."
                    isClearingCache = false
                  }
                }
              },
              testTag = "settings_item_clear_cache",
            )
          }

          val openAdmin = onOpenAdminDashboard
          val canAccessAdminConsole =
            (isOwnerAdminEmail(sessionState.account.email) ||
              sessionState.privateAccount?.role.equals("admin", ignoreCase = true)) &&
              openAdmin != null
          if (canAccessAdminConsole && openAdmin != null) {
            item(key = "section_admin") {
              ZorvexSectionHeading(title = "ZORVEX Owner Controls")
            }
            item(key = "item_admin_dashboard") {
              SettingsEntryRow(
                icon = Icons.Filled.AdminPanelSettings,
                title = stringResource(id = R.string.settings_admin_dashboard),
                subtitle = stringResource(id = R.string.settings_admin_dashboard_desc),
                accent = colors.crimsonGlow,
                onClick = openAdmin,
                testTag = "settings_admin_dashboard_button",
              )
            }
            if (onOpenAdminAlertsAndAds != null) {
              item(key = "item_admin_alerts_ads") {
                SettingsEntryRow(
                  icon = Icons.Filled.Campaign,
                  title = stringResource(id = R.string.settings_admin_alerts_ads),
                  subtitle = stringResource(id = R.string.settings_admin_alerts_ads_desc),
                  accent = colors.cyanGlow,
                  onClick = onOpenAdminAlertsAndAds,
                  testTag = "settings_admin_alerts_ads_button",
                )
              }
            }
          }

          item(key = "section_support") {
            ZorvexSectionHeading(title = stringResource(id = R.string.settings_section_support))
          }

          item(key = "item_help") {
            SettingsEntryRow(
              icon = Icons.AutoMirrored.Filled.HelpOutline,
              title = stringResource(id = R.string.settings_item_help),
              subtitle = stringResource(id = R.string.settings_item_help_desc),
              accent = colors.cyanGlow,
              onClick = { activeDialog = SettingsDialogKind.HELP },
              testTag = "settings_item_help",
            )
          }

          item(key = "item_about") {
            val desc = stringResource(id = R.string.settings_item_about_desc)
            SettingsEntryRow(
              icon = Icons.Filled.Info,
              title = stringResource(id = R.string.settings_item_about),
              subtitle = desc,
              accent = colors.violetGlow,
              onClick = { statusNotice = "ZORVEX • Beyond Social Platform (Firestore + Media3 + CameraX + DataStore)" },
              testTag = "settings_item_about",
            )
          }

          item(key = "item_logout") {
            Spacer(modifier = Modifier.height(6.dp))
            ZorvexGlassOutlinedButton(
              text = stringResource(id = R.string.settings_logout_action),
              icon = Icons.AutoMirrored.Filled.Logout,
              onClick = {
                onSignOut { CredentialManagerHelper.clearCredentialStateSafely(context) }
              },
              accentColor = colors.crimsonGlow,
              modifier = Modifier.fillMaxWidth().testTag("sign_out_button"),
            )
          }
        }
      }
    }

    when (activeDialog) {
      SettingsDialogKind.SECURITY -> {
        AlertDialog(
          onDismissRequest = { activeDialog = null },
          title = { Text("Security & Session") },
          text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Text(
                text = "Provider: Google Credential Manager",
                style = MaterialTheme.typography.bodyMedium,
              )
              Text(
                text = "Email Verified: ${sessionState.account.isEmailVerified}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              Text(
                text = "Private PII isolated under /users/${sessionState.account.uid}/private/account with owner-only rules & App Check.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              Text(
                text = "Storage policy: Zero broad storage permissions. Android Photo Picker is used for images and video imports.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          },
          confirmButton = {
            TextButton(onClick = { activeDialog = null }) {
              Text(stringResource(id = R.string.home_comments_close))
            }
          },
          modifier = Modifier.testTag("settings_security_dialog"),
        )
      }

      SettingsDialogKind.NOTIFICATIONS -> {
        AlertDialog(
          onDismissRequest = { activeDialog = null },
          title = { Text(stringResource(id = R.string.settings_item_notifications)) },
          text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
              NotificationToggleRow(
                label = "Likes & Reactions",
                checked = preferences.notifyLikes,
                onCheckedChange = { onUpdateNotifications(it, null, null, null) },
                tag = "settings_notify_likes_switch",
              )
              NotificationToggleRow(
                label = "Comments & Replies",
                checked = preferences.notifyComments,
                onCheckedChange = { onUpdateNotifications(null, it, null, null) },
                tag = "settings_notify_comments_switch",
              )
              NotificationToggleRow(
                label = "New Followers",
                checked = preferences.notifyFollows,
                onCheckedChange = { onUpdateNotifications(null, null, it, null) },
                tag = "settings_notify_follows_switch",
              )
              NotificationToggleRow(
                label = "Direct Messages",
                checked = preferences.notifyMessages,
                onCheckedChange = { onUpdateNotifications(null, null, null, it) },
                tag = "settings_notify_messages_switch",
              )
            }
          },
          confirmButton = {
            TextButton(onClick = { activeDialog = null }) {
              Text(stringResource(id = R.string.home_comments_close))
            }
          },
          modifier = Modifier.testTag("settings_notifications_dialog"),
        )
      }

      SettingsDialogKind.LANGUAGE -> {
        AlertDialog(
          onDismissRequest = { activeDialog = null },
          title = { Text(stringResource(id = R.string.settings_item_language)) },
          text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
              ZorvexUserPreferences.supportedLanguages.forEach { lang ->
                val selected = lang == preferences.appLanguage
                Row(
                  modifier =
                    Modifier.fillMaxWidth()
                      .minimumInteractiveComponentSize()
                      .clip(RoundedCornerShape(12.dp))
                      .background(if (selected) colors.cyanSoft.copy(alpha = 0.35f) else Color.Transparent)
                      .clickable {
                        onSelectLanguage(lang)
                        statusNotice = "Display language preference saved: $lang"
                        activeDialog = null
                      }
                      .padding(horizontal = 12.dp, vertical = 10.dp)
                      .testTag("settings_lang_${lang.lowercase().replace(" ", "_")}"),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Text(
                    text = lang,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (selected) colors.cyanGlow else MaterialTheme.colorScheme.onSurface,
                  )
                  if (selected) {
                    Icon(
                      imageVector = Icons.Filled.Check,
                      contentDescription = null,
                      tint = colors.cyanGlow,
                      modifier = Modifier.size(18.dp),
                    )
                  }
                }
              }
            }
          },
          confirmButton = {
            TextButton(onClick = { activeDialog = null }) {
              Text(stringResource(id = R.string.home_comments_close))
            }
          },
          modifier = Modifier.testTag("settings_language_dialog"),
        )
      }

      SettingsDialogKind.HELP -> {
        AlertDialog(
          onDismissRequest = { activeDialog = null },
          title = { Text("ZORVEX Studio & Help Guide") },
          text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Text(
                text = "• Studio: Record clips with CameraX or import via Android Photo Picker, apply 24 filters, overlays, and export with Media3.",
                style = MaterialTheme.typography.bodySmall,
              )
              Text(
                text = "• Publishing: Metadata publishes directly to Firestore posts feed and your Profile Videos tab; external CDN file sync activates in Part 8 when Supabase Storage keys are added.",
                style = MaterialTheme.typography.bodySmall,
              )
              Text(
                text = "• Privacy: Edit Profile Visibility, Follower List Visibility, Saved & Liked access anytime under Privacy & Visibility.",
                style = MaterialTheme.typography.bodySmall,
              )
            }
          },
          confirmButton = {
            TextButton(onClick = { activeDialog = null }) {
              Text(stringResource(id = R.string.home_comments_close))
            }
          },
          modifier = Modifier.testTag("settings_help_dialog"),
        )
      }

      SettingsDialogKind.REQUEST_VERIFICATION -> {
        RequestVerificationDialog(
          onDismiss = { activeDialog = null },
          onSubmit = { category, reason ->
            onSubmitVerificationRequest(category, reason)
            statusNotice = "Verification request submitted for ZORVEX review."
            activeDialog = null
          },
        )
      }

      null -> Unit
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RequestVerificationDialog(
  onDismiss: () -> Unit,
  onSubmit: (category: String, reason: String) -> Unit,
) {
  val categories = remember { listOf("Creator", "Artist", "Journalist", "Developer", "Brand") }
  var selectedCategory by remember { mutableStateOf("Creator") }
  var reasonText by remember { mutableStateOf("") }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(stringResource(id = R.string.settings_request_verification)) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text = "Select category & describe your public presence:",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          categories.forEach { cat ->
            FilterChip(
              selected = selectedCategory == cat,
              onClick = { selectedCategory = cat },
              label = { Text(cat) },
            )
          }
        }
        OutlinedTextField(
          value = reasonText,
          onValueChange = { reasonText = it.take(300) },
          label = { Text("Why should @you be verified?") },
          minLines = 2,
          maxLines = 4,
          modifier = Modifier.fillMaxWidth().testTag("verification_reason_input"),
        )
      }
    },
    confirmButton = {
      Button(
        onClick = { onSubmit(selectedCategory, reasonText.trim()) },
        enabled = reasonText.trim().length >= 5,
        modifier = Modifier.testTag("verification_submit_button"),
      ) {
        Text("Submit")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text(stringResource(id = R.string.home_comments_close))
      }
    },
    modifier = Modifier.testTag("settings_verification_dialog"),
  )
}

private fun clearAppCacheDirectory(dir: File?): Long {
  if (dir == null || !dir.exists()) return 0L
  return runCatching {
    val totalBytes = dir.walkBottomUp().filter { it.isFile }.sumOf { it.length() }
    dir.listFiles()?.forEach { child -> child.deleteRecursively() }
    totalBytes
  }.getOrDefault(0L)
}

@Composable
private fun NotificationToggleRow(
  label: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  tag: String,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(text = label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
    Switch(
      checked = checked,
      onCheckedChange = onCheckedChange,
      modifier = Modifier.testTag(tag),
    )
  }
}

@Composable
private fun SettingsEntryRow(
  icon: ImageVector,
  title: String,
  subtitle: String,
  accent: Color,
  onClick: () -> Unit,
  testTag: String,
) {
  LiquidGlassSurface(
    shape = RoundedCornerShape(18.dp),
    modifier =
      Modifier.fillMaxWidth()
        .minimumInteractiveComponentSize()
        .clickable(onClick = onClick)
        .testTag(testTag),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = accent,
        modifier = Modifier.size(22.dp),
      )
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = title,
          style = MaterialTheme.typography.titleSmall,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
          text = subtitle,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      Icon(
        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

@Composable
private fun SettingsProfileSummaryCard(
  profile: com.example.domain.model.PublicUserProfile,
  email: String,
  onEditProfile: () -> Unit,
) {
  val colors = ZorvexThemeTokens.colors
  val flag = if (profile.countryCode.isNotBlank()) countryFlagEmoji(profile.countryCode) else ""
  LiquidGlassSurface(
    shape = RoundedCornerShape(22.dp),
    modifier =
      Modifier.fillMaxWidth()
        .border(
          width = 1.2.dp,
          brush =
            androidx.compose.ui.graphics.Brush.horizontalGradient(
              listOf(colors.cyanGlow.copy(alpha = 0.55f), colors.violetGlow.copy(alpha = 0.45f)),
            ),
          shape = RoundedCornerShape(22.dp),
        )
        .testTag("settings_profile_summary_card"),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Box(
        modifier =
          Modifier.size(56.dp)
            .clip(CircleShape)
            .border(1.5.dp, colors.cyanGlow.copy(alpha = 0.7f), CircleShape),
        contentAlignment = Alignment.Center,
      ) {
        ZorvexAvatar(
          displayName = profile.displayName,
          username = profile.username,
          imageUrl = profile.profileImageUrl,
          size = 52.dp,
        )
      }
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Text(
            text = profile.displayName.ifBlank { profile.username },
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          if (profile.verified) {
            ZorvexMetallicVerifiedBadge(size = 18.dp, showRibbons = false)
          }
          if (flag.isNotBlank()) {
            Text(text = flag, style = MaterialTheme.typography.bodyMedium)
          }
        }
        Text(
          text = "@${profile.username}",
          style = MaterialTheme.typography.labelMedium,
          color = colors.cyanGlow,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        if (email.isNotBlank()) {
          Text(
            text = email,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
      Row(
        modifier =
          Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(100.dp))
            .background(colors.cyanSoft.copy(alpha = 0.4f))
            .border(1.dp, colors.cyanGlow.copy(alpha = 0.65f), RoundedCornerShape(100.dp))
            .clickable(onClick = onEditProfile)
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .testTag("settings_edit_profile_button"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
      ) {
        Icon(
          imageVector = Icons.Filled.Edit,
          contentDescription = null,
          tint = colors.cyanGlow,
          modifier = Modifier.size(15.dp),
        )
        Text(
          text = stringResource(id = R.string.settings_profile_edit_pill),
          style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
          color = colors.cyanGlow,
        )
      }
    }
  }
}

@Composable
private fun ThemeOptionChip(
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
        .clip(RoundedCornerShape(12.dp))
        .background(if (selected) colors.cyanSoft.copy(alpha = 0.45f) else Color.Transparent)
        .border(
          width = 1.dp,
          color = if (selected) colors.cyanGlow else colors.hairlineBorder,
          shape = RoundedCornerShape(12.dp),
        )
        .clickable(onClick = onClick)
        .padding(horizontal = 8.dp, vertical = 8.dp),
    contentAlignment = Alignment.Center,
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelMedium,
      color = if (selected) colors.cyanGlow else MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
}
