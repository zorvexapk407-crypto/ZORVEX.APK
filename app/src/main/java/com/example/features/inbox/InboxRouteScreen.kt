package com.example.features.inbox

import android.Manifest
import android.content.pm.PackageManager
import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.MarkChatRead
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.example.R
import com.example.core.media.VoiceAudioPlayer
import com.example.core.media.VoiceAudioRecorder
import com.example.core.ui.resolveAdaptiveMetrics
import com.example.data.demo.DemoConversation
import com.example.domain.model.AdminBroadcastRecord
import com.example.domain.model.AdminBroadcastType
import com.example.domain.model.DirectMessageRecord
import com.example.domain.model.MessageMediaType
import com.example.domain.model.NotificationKind
import com.example.domain.model.PublicUserProfile
import com.example.domain.model.UserNotificationRecord
import com.example.ui.components.LiquidGlassSurface
import com.example.ui.components.SystemBatteryPill
import com.example.ui.components.ZorvexAvatar
import com.example.ui.components.ZorvexEmptyState
import com.example.ui.components.ZorvexGlassOutlinedButton
import com.example.ui.components.ZorvexMetallicVerifiedBadge
import com.example.ui.components.ZorvexSearchField
import com.example.ui.theme.ZorvexThemeTokens
import java.util.Locale

@Composable
fun InboxRouteScreen(
  uiState: InboxUiState,
  onQueryChange: (String) -> Unit,
  onOpenConversation: (DemoConversation) -> Unit,
  onDismissConversation: () -> Unit,
  bottomContentPadding: Dp = 0.dp,
  viewerUid: String = "",
  onSelectSection: (InboxSectionTab) -> Unit = {},
  onMessageDraftChanged: (String) -> Unit = {},
  onSendMessage: () -> Unit = {},
  onMarkNotificationRead: (String) -> Unit = {},
  onMarkAllNotificationsRead: () -> Unit = {},
  onOpenCreatorProfile: (String) -> Unit = {},
  chatWallpapers: Map<String, String> = emptyMap(),
  mutedConversationIds: Set<String> = emptySet(),
  onSelectNotificationFilter: (InboxNotificationFilter) -> Unit = {},
  onCreateGroupChat: (String, List<PublicUserProfile>) -> Unit = { _, _ -> },
  onRenameGroup: (String) -> Unit = {},
  onSendRichMessage: (String, MessageMediaType, String, String, Long) -> Unit = { _, _, _, _, _ -> },
  onSetWallpaper: (String, String) -> Unit = { _, _ -> },
  onToggleMuteConversation: (String, Boolean) -> Unit = { _, _ -> },
  inboxThemeId: String = InboxThemeStyle.OBSIDIAN_CYAN.id,
  inboxBubbleStyleId: String = InboxBubbleStyle.GLASS.id,
  inboxReadReceipts: Boolean = true,
  inboxShowActiveStatus: Boolean = true,
  inboxSoundEffects: Boolean = true,
  claimedTaskIds: Set<String> = emptySet(),
  onSelectInboxTheme: (String) -> Unit = {},
  onSelectInboxBubbleStyle: (String) -> Unit = {},
  onUpdateInboxProSettings: (readReceipts: Boolean?, activeStatus: Boolean?, soundEffects: Boolean?) -> Unit = { _, _, _ -> },
  onClaimAdminTask: (String) -> Unit = {},
) {
  val context = LocalContext.current
  val clipboard = LocalClipboardManager.current
  val colors = ZorvexThemeTokens.colors
  val activeTheme = InboxThemeStyle.fromId(inboxThemeId)
  val activeBubbleStyle = InboxBubbleStyle.fromId(inboxBubbleStyleId)
  var showCreateGroupDialog by remember { mutableStateOf(false) }
  var showProfessionalSettingsSheet by remember { mutableStateOf(false) }
  var activeCallIsVideo by remember { mutableStateOf<Boolean?>(null) }
  var copiedKeyFeedback by remember { mutableStateOf<String?>(null) }

  val selected = uiState.selectedConversation

  Box(
    modifier =
      Modifier.fillMaxSize()
        .background(Brush.verticalGradient(activeTheme.backdropColors))
        .testTag("inbox_route_screen"),
  ) {
    if (selected == null) {
      // Main Full-Screen Inbox List & Notifications Workspace
      BoxWithConstraints(
        modifier = Modifier.fillMaxSize().statusBarsPadding(),
        contentAlignment = Alignment.TopCenter,
      ) {
        val metrics = resolveAdaptiveMetrics(maxWidth, maxHeight)

        LazyColumn(
          modifier = Modifier.fillMaxSize().widthIn(max = metrics.maxContentWidth).testTag("inbox_lazy_list"),
          contentPadding =
            PaddingValues(
              start = metrics.horizontalPadding,
              end = metrics.horizontalPadding,
              top = 14.dp,
              bottom = bottomContentPadding + 24.dp,
            ),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          item(key = "inbox_header") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = stringResource(id = R.string.inbox_title),
                    style = MaterialTheme.typography.displayMedium.copy(fontWeight = FontWeight.Bold),
                    color = if (activeTheme.isLightStyle) Color(0xFF0F172A) else Color.White,
                  )
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier =
                      Modifier.clip(RoundedCornerShape(100.dp))
                        .clickable { showProfessionalSettingsSheet = true }
                        .padding(vertical = 2.dp),
                  ) {
                    Icon(
                      imageVector = Icons.Filled.Palette,
                      contentDescription = null,
                      tint = activeTheme.accentPrimary,
                      modifier = Modifier.size(13.dp),
                    )
                    Text(
                      text = "${activeTheme.displayName} • Pro Inbox",
                      style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                      color = activeTheme.accentPrimary,
                    )
                  }
                }
                Row(
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  SystemBatteryPill()
                  if (uiState.activeSection == InboxSectionTab.MESSAGES) {
                    IconButton(
                      onClick = { showCreateGroupDialog = true },
                      modifier =
                        Modifier.minimumInteractiveComponentSize()
                          .clip(CircleShape)
                          .background(activeTheme.accentPrimary.copy(alpha = 0.16f))
                          .border(1.dp, activeTheme.accentPrimary.copy(alpha = 0.5f), CircleShape)
                          .testTag("inbox_create_group_button"),
                    ) {
                      Icon(
                        imageVector = Icons.Filled.GroupAdd,
                        contentDescription = stringResource(id = R.string.inbox_create_group),
                        tint = activeTheme.accentPrimary,
                      )
                    }
                  } else if (uiState.unreadNotificationsCount > 0) {
                    ZorvexGlassOutlinedButton(
                      text = stringResource(id = R.string.inbox_mark_all_read),
                      onClick = onMarkAllNotificationsRead,
                      accentColor = activeTheme.accentPrimary,
                      modifier = Modifier.testTag("inbox_mark_all_read_button"),
                    )
                  }
                  IconButton(
                    onClick = { showProfessionalSettingsSheet = true },
                    modifier =
                      Modifier.minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .background(colors.glassFill.copy(alpha = 0.72f))
                        .border(1.dp, activeTheme.accentPrimary.copy(alpha = 0.45f), CircleShape)
                        .testTag("inbox_main_more_button"),
                  ) {
                    Icon(
                      imageVector = Icons.Filled.MoreVert,
                      contentDescription = stringResource(id = R.string.inbox_pro_settings_cd),
                      tint = activeTheme.accentPrimary,
                    )
                  }
                }
              }

              Row(
                modifier =
                  Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(colors.glassFill.copy(alpha = 0.72f))
                    .border(1.dp, activeTheme.accentPrimary.copy(alpha = 0.35f), RoundedCornerShape(18.dp))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                InboxTabButton(
                  label = stringResource(id = R.string.inbox_tab_messages),
                  badgeCount = uiState.unreadMessagesCount,
                  selected = uiState.activeSection == InboxSectionTab.MESSAGES,
                  accent = activeTheme.accentPrimary,
                  onClick = { onSelectSection(InboxSectionTab.MESSAGES) },
                  modifier = Modifier.weight(1f).testTag("inbox_tab_messages"),
                )
                InboxTabButton(
                  label = stringResource(id = R.string.inbox_tab_notifications),
                  badgeCount = uiState.unreadNotificationsCount + uiState.adminBroadcasts.size,
                  selected = uiState.activeSection == InboxSectionTab.NOTIFICATIONS,
                  accent = activeTheme.accentPrimary,
                  onClick = { onSelectSection(InboxSectionTab.NOTIFICATIONS) },
                  modifier = Modifier.weight(1f).testTag("inbox_tab_notifications"),
                )
              }

              if (uiState.activeSection == InboxSectionTab.NOTIFICATIONS) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  items(InboxNotificationFilter.entries, key = { it.name }) { filter ->
                    val selectedFilter = uiState.notificationFilter == filter
                    FilterChip(
                      selected = selectedFilter,
                      onClick = { onSelectNotificationFilter(filter) },
                      label = { Text(filter.label, style = MaterialTheme.typography.labelMedium) },
                      colors =
                        FilterChipDefaults.filterChipColors(
                          selectedContainerColor = activeTheme.accentSecondary.copy(alpha = 0.35f),
                          selectedLabelColor = activeTheme.accentPrimary,
                          containerColor = colors.glassFill.copy(alpha = 0.55f),
                        ),
                      modifier = Modifier.testTag("inbox_notif_filter_${filter.name.lowercase(Locale.US)}"),
                    )
                  }
                }
              }

              ZorvexSearchField(
                query = uiState.searchQuery,
                onQueryChange = onQueryChange,
                placeholder = stringResource(id = R.string.inbox_search_placeholder),
                fieldTag = "inbox_search_field",
                clearTag = "inbox_search_clear",
              )
            }
          }

          if (copiedKeyFeedback != null) {
            item(key = "copied_key_banner") {
              LiquidGlassSurface(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                Text(
                  text = copiedKeyFeedback.orEmpty(),
                  style = MaterialTheme.typography.labelMedium,
                  color = activeTheme.accentPrimary,
                  modifier = Modifier.padding(12.dp),
                )
              }
            }
          }

          if (uiState.activeSection == InboxSectionTab.MESSAGES) {
            if (uiState.adminBroadcasts.isNotEmpty()) {
              item(key = "inbox_admin_highlight_strip") {
                val latest = uiState.adminBroadcasts.first()
                AdminBroadcastHighlightStrip(
                  broadcast = latest,
                  accent = activeTheme.accentPrimary,
                  onViewAll = { onSelectSection(InboxSectionTab.NOTIFICATIONS) },
                )
              }
            }
            if (uiState.filteredConversations.isEmpty()) {
              item(key = "inbox_empty") {
                ZorvexEmptyState(
                  title = stringResource(id = R.string.inbox_empty_title),
                  subtitle = stringResource(id = R.string.inbox_empty_subtitle),
                  icon = Icons.Filled.MarkChatRead,
                )
              }
            } else {
              items(items = uiState.filteredConversations, key = { it.id }) { conversation ->
                ConversationCard(
                  conversation = conversation,
                  isPeerVerified = conversation.peerUid in uiState.verifiedUids,
                  isMuted = conversation.id in mutedConversationIds,
                  showActiveDot = inboxShowActiveStatus,
                  accent = activeTheme.accentPrimary,
                  onClick = { onOpenConversation(conversation) },
                )
              }
            }
          } else {
            if (uiState.adminBroadcasts.isNotEmpty()) {
              items(
                items = uiState.adminBroadcasts,
                key = { "bc_${it.broadcastId}" },
              ) { broadcast ->
                AdminBroadcastInboxCard(
                  broadcast = broadcast,
                  isTaskClaimed = broadcast.broadcastId in claimedTaskIds,
                  accent = activeTheme.accentPrimary,
                  onCopyKey = { key ->
                    clipboard.setText(AnnotatedString(key))
                    copiedKeyFeedback = "Copied access key: $key"
                  },
                  onClaimTask = {
                    onClaimAdminTask(broadcast.broadcastId)
                    copiedKeyFeedback = "Task completed! +${broadcast.rewardPoints} pts credited."
                  },
                )
              }
            }

            if (uiState.filteredNotifications.isEmpty() && uiState.adminBroadcasts.isEmpty()) {
              item(key = "inbox_notifications_empty") {
                ZorvexEmptyState(
                  title = stringResource(id = R.string.inbox_notifications_empty_title),
                  subtitle = stringResource(id = R.string.inbox_notifications_empty_subtitle),
                  icon = Icons.Filled.NotificationsNone,
                  modifier = Modifier.testTag("inbox_notifications_empty_state"),
                )
              }
            } else if (uiState.filteredNotifications.isNotEmpty()) {
              items(items = uiState.filteredNotifications, key = { it.notifId }) { notification ->
                NotificationCard(
                  notification = notification,
                  accentOverride = activeTheme.accentPrimary,
                  onClick = {
                    onMarkNotificationRead(notification.notifId)
                    if (notification.actorUid.isNotBlank()) {
                      onOpenCreatorProfile(notification.actorUid)
                    }
                  },
                )
              }
            }
          }
        }
      }
    } else {
      // TRUE FULL-SCREEN THEMED CHAT THREAD VIEW
      BackHandler { onDismissConversation() }

      val threadListState = rememberLazyListState()
      val voiceRecorder = remember(context) { VoiceAudioRecorder(context.applicationContext) }
      val voicePlayer = remember(context) { VoiceAudioPlayer(context.applicationContext) }
      var isRecordingVoice by remember { mutableStateOf(false) }
      var playingVoiceUri by remember { mutableStateOf<String?>(null) }
      var voiceError by remember { mutableStateOf<String?>(null) }

      DisposableEffect(selected.id) {
        onDispose {
          voiceRecorder.stopAndDiscard()
          voicePlayer.stop()
        }
      }

      val startVoiceCapture: () -> Unit = {
        voiceError = null
        voicePlayer.stop()
        playingVoiceUri = null
        voiceRecorder.startRecording("zorvex_inbox_voice").fold(
          onSuccess = { isRecordingVoice = true },
          onFailure = { err ->
            isRecordingVoice = false
            voiceError = err.localizedMessage ?: "Microphone unavailable."
          },
        )
      }

      val micLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
          if (granted) startVoiceCapture()
          else voiceError = "Microphone permission required for voice messages."
        }

      val galleryPickerLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
          if (uri != null) {
            onSendRichMessage(
              "Photo shared",
              MessageMediaType.IMAGE,
              uri.toString(),
              "photo.jpg",
              0L,
            )
          }
        }

      val docPickerLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
          if (uri != null) {
            val fileName =
              runCatching {
                context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                  if (c.moveToFirst()) c.getString(0) else null
                }
              }.getOrNull() ?: uri.lastPathSegment ?: "Document"
            onSendRichMessage(
              "Sent document: $fileName",
              MessageMediaType.DOCUMENT,
              uri.toString(),
              fileName,
              0L,
            )
          }
        }

      LaunchedEffect(selected.id, uiState.activeThreadMessages.size) {
        if (uiState.activeThreadMessages.isNotEmpty()) {
          threadListState.scrollToItem(uiState.activeThreadMessages.lastIndex)
        }
      }

      val wallpaperSpec = chatWallpapers[selected.id].orEmpty()

      Box(
        modifier =
          Modifier.fillMaxSize()
            .testTag("inbox_thread_sheet"),
      ) {
        ThreadWallpaperBackdrop(
          wallpaperSpec = wallpaperSpec,
          themeStyle = activeTheme,
        )

        Column(
          modifier =
            Modifier.fillMaxSize()
              .windowInsetsPadding(WindowInsets.safeDrawing)
              .imePadding(),
        ) {
          // Full-Screen Professional Header with Audio Call, Video Call & 3-Dots Settings
          Row(
            modifier =
              Modifier.fillMaxWidth()
                .background(
                  if (activeTheme.isLightStyle) Color.White.copy(alpha = 0.85f)
                  else activeTheme.backdropColors.first().copy(alpha = 0.88f),
                )
                .border(0.5.dp, activeTheme.accentPrimary.copy(alpha = 0.3f))
                .padding(horizontal = 8.dp, vertical = 10.dp)
                .testTag("inbox_thread_header"),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(
              modifier = Modifier.weight(1f),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              IconButton(
                onClick = onDismissConversation,
                modifier = Modifier.minimumInteractiveComponentSize().testTag("inbox_thread_back_button"),
              ) {
                Icon(
                  imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                  contentDescription = stringResource(id = R.string.cd_navigate_back),
                  tint = if (activeTheme.isLightStyle) Color(0xFF0F172A) else Color.White,
                )
              }

              Row(
                modifier =
                  Modifier.weight(1f)
                    .clickable(enabled = !selected.isGroup && selected.peerUid.isNotBlank()) {
                      onDismissConversation()
                      onOpenCreatorProfile(selected.peerUid)
                    },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Box {
                  if (selected.isGroup) {
                    Box(
                      modifier =
                        Modifier.size(40.dp)
                          .clip(CircleShape)
                          .background(activeTheme.accentSecondary.copy(alpha = 0.25f))
                          .border(1.dp, activeTheme.accentPrimary.copy(alpha = 0.6f), CircleShape),
                      contentAlignment = Alignment.Center,
                    ) {
                      Icon(
                        imageVector = Icons.Filled.Groups,
                        contentDescription = null,
                        tint = activeTheme.accentPrimary,
                        modifier = Modifier.size(20.dp),
                      )
                    }
                  } else {
                    ZorvexAvatar(
                      displayName = selected.senderName,
                      username = selected.senderUsername,
                      size = 40.dp,
                    )
                  }
                  if (inboxShowActiveStatus && !selected.isGroup) {
                    Box(
                      modifier =
                        Modifier.align(Alignment.BottomEnd)
                          .size(11.dp)
                          .clip(CircleShape)
                          .background(colors.statusSuccess)
                          .border(1.5.dp, Color.Black, CircleShape),
                    )
                  }
                }

                Column {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                  ) {
                    Text(
                      text = selected.senderName,
                      style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                      color = if (activeTheme.isLightStyle) Color(0xFF0F172A) else Color.White,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                    if (!selected.isGroup && selected.peerUid in uiState.verifiedUids) {
                      ZorvexMetallicVerifiedBadge(size = 16.dp, showRibbons = false)
                    }
                  }
                  Text(
                    text =
                      when {
                        selected.isGroup -> selected.senderUsername
                        inboxShowActiveStatus -> "@${selected.senderUsername} • Active now"
                        else -> "@${selected.senderUsername}"
                      },
                    style = MaterialTheme.typography.labelSmall,
                    color = activeTheme.accentPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
              }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
              IconButton(
                onClick = { activeCallIsVideo = false },
                modifier = Modifier.minimumInteractiveComponentSize().testTag("inbox_audio_call_button"),
              ) {
                Icon(
                  imageVector = Icons.Filled.Call,
                  contentDescription = stringResource(id = R.string.inbox_call_audio_cd),
                  tint = activeTheme.accentPrimary,
                )
              }
              IconButton(
                onClick = { activeCallIsVideo = true },
                modifier = Modifier.minimumInteractiveComponentSize().testTag("inbox_video_call_button"),
              ) {
                Icon(
                  imageVector = Icons.Filled.Videocam,
                  contentDescription = stringResource(id = R.string.inbox_call_video_cd),
                  tint = activeTheme.accentSecondary,
                )
              }
              IconButton(
                onClick = { showProfessionalSettingsSheet = true },
                modifier = Modifier.minimumInteractiveComponentSize().testTag("inbox_thread_options_button"),
              ) {
                Icon(
                  imageVector = Icons.Filled.MoreVert,
                  contentDescription = stringResource(id = R.string.inbox_pro_settings_cd),
                  tint = if (activeTheme.isLightStyle) Color(0xFF0F172A) else Color.White,
                )
              }
            }
          }

          // Full-Height Scrollable Chat History
          LazyColumn(
            state = threadListState,
            modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 14.dp),
            contentPadding = PaddingValues(vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            items(items = uiState.activeThreadMessages, key = { it.messageId }) { msg ->
              val isOwn = msg.senderUid == viewerUid || msg.senderUid == "local_user"
              RichMessageBubble(
                msg = msg,
                isOwn = isOwn,
                themeStyle = activeTheme,
                bubbleStyle = activeBubbleStyle,
                showReadReceipt = inboxReadReceipts && isOwn,
                isPlayingVoice = playingVoiceUri == msg.attachmentUri && msg.attachmentUri.isNotBlank(),
                onToggleVoice = { uri ->
                  voicePlayer.togglePlay(uri) { playing -> playingVoiceUri = playing }
                },
              )
            }
          }

          if (voiceError != null) {
            Text(
              text = voiceError!!,
              style = MaterialTheme.typography.labelSmall,
              color = colors.crimsonGlow,
              modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
          }

          // Rich Composer Bar pinned to bottom
          Row(
            modifier =
              Modifier.fillMaxWidth()
                .background(
                  if (activeTheme.isLightStyle) Color.White.copy(alpha = 0.90f)
                  else activeTheme.backdropColors.first().copy(alpha = 0.90f),
                )
                .border(0.5.dp, activeTheme.accentPrimary.copy(alpha = 0.25f))
                .padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            IconButton(
              onClick = {
                galleryPickerLauncher.launch(
                  PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo),
                )
              },
              modifier = Modifier.minimumInteractiveComponentSize().testTag("inbox_attach_gallery_button"),
            ) {
              Icon(
                imageVector = Icons.Filled.PhotoLibrary,
                contentDescription = stringResource(id = R.string.inbox_attach_gallery_cd),
                tint = activeTheme.accentPrimary,
              )
            }
            IconButton(
              onClick = { docPickerLauncher.launch(arrayOf("*/*")) },
              modifier = Modifier.minimumInteractiveComponentSize().testTag("inbox_attach_doc_button"),
            ) {
              Icon(
                imageVector = Icons.Filled.AttachFile,
                contentDescription = stringResource(id = R.string.inbox_attach_doc_cd),
                tint = activeTheme.accentSecondary,
              )
            }
            IconButton(
              onClick = {
                if (isRecordingVoice) {
                  isRecordingVoice = false
                  voiceRecorder.stopRecording().fold(
                    onSuccess = { clip ->
                      onSendRichMessage(
                        "Voice message",
                        MessageMediaType.VOICE,
                        clip.uriString,
                        clip.displayName,
                        clip.durationMs,
                      )
                    },
                    onFailure = { err -> voiceError = err.localizedMessage ?: "Voice capture failed." },
                  )
                } else {
                  val granted =
                    ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                      PackageManager.PERMISSION_GRANTED
                  if (granted) startVoiceCapture()
                  else micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                }
              },
              modifier =
                Modifier.minimumInteractiveComponentSize()
                  .clip(CircleShape)
                  .background(if (isRecordingVoice) colors.crimsonSoft else Color.Transparent)
                  .testTag("inbox_record_voice_button"),
            ) {
              Icon(
                imageVector = if (isRecordingVoice) Icons.Filled.Stop else Icons.Filled.Mic,
                contentDescription = stringResource(id = R.string.inbox_record_voice_cd),
                tint = if (isRecordingVoice) colors.crimsonGlow else activeTheme.accentPrimary,
              )
            }

            OutlinedTextField(
              value = uiState.messageDraftText,
              onValueChange = onMessageDraftChanged,
              placeholder = { Text(stringResource(id = R.string.inbox_message_input_hint)) },
              singleLine = true,
              modifier = Modifier.weight(1f).testTag("inbox_message_input"),
            )
            IconButton(
              onClick = onSendMessage,
              enabled = uiState.messageDraftText.isNotBlank() && !uiState.isSendingMessage,
              modifier =
                Modifier.minimumInteractiveComponentSize()
                  .clip(CircleShape)
                  .background(activeTheme.accentPrimary)
                  .testTag("inbox_message_send_button"),
            ) {
              Icon(
                imageVector = Icons.AutoMirrored.Filled.Send,
                contentDescription = stringResource(id = R.string.inbox_message_send),
                tint = if (activeTheme.isLightStyle) Color.White else Color.Black,
              )
            }
          }
        }
      }

      val callVideoMode = activeCallIsVideo
      if (callVideoMode != null) {
        InboxCallOverlay(
          peerName = selected.senderName,
          peerUsername = selected.senderUsername,
          isVideo = callVideoMode,
          isVerified = !selected.isGroup && selected.peerUid in uiState.verifiedUids,
          onEndCall = { durationSec, wasVideo ->
            activeCallIsVideo = null
            val kindLabel = if (wasVideo) "Video call" else "Audio call"
            val min = durationSec / 60L
            val sec = durationSec % 60L
            onSendRichMessage(
              "$kindLabel • ${String.format(Locale.US, "%02d:%02d", min, sec)}",
              MessageMediaType.CALL,
              "",
              kindLabel,
              durationSec * 1000L,
            )
          },
        )
      }
    }

    if (showCreateGroupDialog) {
      CreateGroupChatDialog(
        availableCreators = uiState.availableCreators,
        onDismiss = { showCreateGroupDialog = false },
        onCreate = { title, selectedMembers ->
          showCreateGroupDialog = false
          onCreateGroupChat(title, selectedMembers)
        },
      )
    }

    if (showProfessionalSettingsSheet) {
      InboxProfessionalSettingsSheet(
        activeThemeId = inboxThemeId,
        activeBubbleStyleId = inboxBubbleStyleId,
        readReceiptsEnabled = inboxReadReceipts,
        activeStatusEnabled = inboxShowActiveStatus,
        soundEffectsEnabled = inboxSoundEffects,
        activeConversation = selected,
        currentWallpaperSpec = selected?.let { chatWallpapers[it.id].orEmpty() }.orEmpty(),
        isConversationMuted = selected?.let { it.id in mutedConversationIds } ?: false,
        onSelectTheme = onSelectInboxTheme,
        onSelectBubbleStyle = onSelectInboxBubbleStyle,
        onToggleReadReceipts = { onUpdateInboxProSettings(it, null, null) },
        onToggleActiveStatus = { onUpdateInboxProSettings(null, it, null) },
        onToggleSoundEffects = { onUpdateInboxProSettings(null, null, it) },
        onRenameGroup = onRenameGroup,
        onToggleMuteConversation = { muted ->
          selected?.let { onToggleMuteConversation(it.id, muted) }
        },
        onSelectWallpaper = { spec ->
          selected?.let { onSetWallpaper(it.id, spec) }
        },
        onMarkAllNotificationsRead = onMarkAllNotificationsRead,
        onDismiss = { showProfessionalSettingsSheet = false },
      )
    }
  }
}

@Composable
private fun ThreadWallpaperBackdrop(
  wallpaperSpec: String,
  themeStyle: InboxThemeStyle,
) {
  val preset = InboxWallpaperPresets.firstOrNull { it.first == wallpaperSpec }
  when {
    preset != null -> {
      Box(
        modifier =
          Modifier.fillMaxSize()
            .background(Brush.linearGradient(preset.second)),
      )
    }
    wallpaperSpec.isNotBlank() && !wallpaperSpec.startsWith("preset:") -> {
      Box(modifier = Modifier.fillMaxSize()) {
        AsyncImage(
          model = wallpaperSpec,
          contentDescription = "Chat wallpaper",
          contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxSize().alpha(0.50f),
        )
        Box(
          modifier =
            Modifier.fillMaxSize()
              .background(themeStyle.backdropColors.first().copy(alpha = 0.42f)),
        )
      }
    }
    else -> {
      Box(
        modifier =
          Modifier.fillMaxSize()
            .background(Brush.verticalGradient(themeStyle.backdropColors)),
      )
    }
  }
}

@Composable
private fun RichMessageBubble(
  msg: DirectMessageRecord,
  isOwn: Boolean,
  themeStyle: InboxThemeStyle,
  bubbleStyle: InboxBubbleStyle,
  showReadReceipt: Boolean,
  isPlayingVoice: Boolean,
  onToggleVoice: (String) -> Unit,
) {
  val colors = ZorvexThemeTokens.colors
  val cornerRadius =
    when (bubbleStyle) {
      InboxBubbleStyle.MODERN -> 22.dp
      InboxBubbleStyle.MINIMAL -> 12.dp
      InboxBubbleStyle.GLASS -> 16.dp
    }
  val bubbleBrush =
    when {
      isOwn && bubbleStyle == InboxBubbleStyle.MODERN -> Brush.linearGradient(themeStyle.sentBubbleColors)
      isOwn && bubbleStyle == InboxBubbleStyle.MINIMAL ->
        Brush.linearGradient(
          listOf(themeStyle.accentPrimary.copy(alpha = 0.25f), themeStyle.accentPrimary.copy(alpha = 0.25f)),
        )
      isOwn ->
        Brush.linearGradient(
          listOf(themeStyle.sentBubbleColors.first().copy(alpha = 0.72f), themeStyle.sentBubbleColors.last().copy(alpha = 0.65f)),
        )
      else -> Brush.linearGradient(listOf(themeStyle.receivedBubbleColor, themeStyle.receivedBubbleColor))
    }
  val textColor =
    when {
      isOwn && (bubbleStyle == InboxBubbleStyle.MODERN || themeStyle.isLightStyle) -> Color.White
      !isOwn && themeStyle.isLightStyle -> Color(0xFF0F172A)
      else -> Color.White
    }

  Box(
    modifier = Modifier.fillMaxWidth(),
    contentAlignment = if (isOwn) Alignment.CenterEnd else Alignment.CenterStart,
  ) {
    Box(
      modifier =
        Modifier.widthIn(max = 290.dp)
          .clip(RoundedCornerShape(cornerRadius))
          .background(bubbleBrush)
          .border(
            width = if (bubbleStyle == InboxBubbleStyle.MINIMAL) 0.5.dp else 1.dp,
            color =
              if (isOwn) themeStyle.accentPrimary.copy(alpha = 0.55f)
              else colors.hairlineBorder,
            shape = RoundedCornerShape(cornerRadius),
          )
          .padding(horizontal = 13.dp, vertical = 9.dp),
    ) {
      Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        when (MessageMediaType.fromWire(msg.messageType)) {
          MessageMediaType.VOICE -> {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              modifier =
                Modifier.minimumInteractiveComponentSize()
                  .clickable(enabled = msg.attachmentUri.isNotBlank()) { onToggleVoice(msg.attachmentUri) },
            ) {
              Icon(
                imageVector = if (isPlayingVoice) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                contentDescription = "Play voice message",
                tint = if (isOwn) Color.White else themeStyle.accentPrimary,
                modifier = Modifier.size(18.dp),
              )
              Text(
                text = "Voice • ${(msg.voiceDurationMs / 1000L).coerceAtLeast(1L)}s",
                style = MaterialTheme.typography.labelLarge,
                color = textColor,
              )
            }
          }
          MessageMediaType.IMAGE -> {
            if (msg.attachmentUri.isNotBlank()) {
              AsyncImage(
                model = msg.attachmentUri,
                contentDescription = msg.attachmentName.ifBlank { "Image attachment" },
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(176.dp, 132.dp).clip(RoundedCornerShape(10.dp)),
              )
            }
            Text(text = msg.text, style = MaterialTheme.typography.bodySmall, color = textColor)
          }
          MessageMediaType.DOCUMENT -> {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Icon(
                imageVector = Icons.Filled.Description,
                contentDescription = null,
                tint = if (isOwn) Color.White else themeStyle.accentSecondary,
                modifier = Modifier.size(18.dp),
              )
              Text(
                text = msg.attachmentName.ifBlank { msg.text },
                style = MaterialTheme.typography.labelLarge,
                color = textColor,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
          MessageMediaType.CALL -> {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Icon(
                imageVector = Icons.Filled.Call,
                contentDescription = null,
                tint = colors.statusSuccess,
                modifier = Modifier.size(16.dp),
              )
              Text(text = msg.text, style = MaterialTheme.typography.labelLarge, color = colors.statusSuccess)
            }
          }
          MessageMediaType.TEXT -> {
            Text(
              text = msg.text,
              style = MaterialTheme.typography.bodyMedium,
              color = textColor,
            )
          }
        }
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Text(
            text = "@${msg.senderUsername}",
            style = MaterialTheme.typography.labelSmall,
            color = textColor.copy(alpha = 0.7f),
          )
          if (showReadReceipt) {
            Icon(
              imageVector = Icons.Filled.DoneAll,
              contentDescription = "Read receipt",
              tint = themeStyle.accentPrimary,
              modifier = Modifier.size(13.dp),
            )
          }
        }
      }
    }
  }
}

@Composable
private fun AdminBroadcastHighlightStrip(
  broadcast: AdminBroadcastRecord,
  accent: Color,
  onViewAll: () -> Unit,
) {
  LiquidGlassSurface(
    shape = RoundedCornerShape(16.dp),
    modifier =
      Modifier.fillMaxWidth()
        .minimumInteractiveComponentSize()
        .clickable(onClick = onViewAll)
        .testTag("inbox_admin_highlight_strip"),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Icon(
        imageVector = Icons.Filled.Campaign,
        contentDescription = null,
        tint = accent,
        modifier = Modifier.size(20.dp),
      )
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = broadcast.title,
          style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
          color = accent,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = broadcast.message,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      Text(
        text = "Open",
        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
        color = accent,
      )
    }
  }
}

@Composable
private fun AdminBroadcastInboxCard(
  broadcast: AdminBroadcastRecord,
  isTaskClaimed: Boolean,
  accent: Color,
  onCopyKey: (String) -> Unit,
  onClaimTask: () -> Unit,
) {
  val colors = ZorvexThemeTokens.colors
  val type = AdminBroadcastType.fromWire(broadcast.type)
  val icon =
    when (type) {
      AdminBroadcastType.KEY_DROP -> Icons.Filled.Key
      AdminBroadcastType.USER_TASK -> Icons.Filled.TaskAlt
      AdminBroadcastType.ANNOUNCEMENT -> Icons.Filled.Campaign
    }

  LiquidGlassSurface(
    shape = RoundedCornerShape(18.dp),
    modifier = Modifier.fillMaxWidth().testTag("inbox_admin_broadcast_${broadcast.broadcastId}"),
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
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.weight(1f),
        ) {
          Icon(imageVector = icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
          Text(
            text = broadcast.title,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
          )
        }
        Box(
          modifier =
            Modifier.clip(RoundedCornerShape(100.dp))
              .background(accent.copy(alpha = 0.16f))
              .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(100.dp))
              .padding(horizontal = 8.dp, vertical = 3.dp),
        ) {
          Text(
            text = type.label.uppercase(),
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = accent,
          )
        }
      }

      Text(
        text = broadcast.message,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      if (broadcast.accessKey.isNotBlank()) {
        Row(
          modifier =
            Modifier.fillMaxWidth()
              .clip(RoundedCornerShape(12.dp))
              .background(colors.glassFill)
              .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
              .clickable { onCopyKey(broadcast.accessKey) }
              .padding(horizontal = 12.dp, vertical = 8.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "Key: ${broadcast.accessKey}",
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = accent,
          )
          Icon(
            imageVector = Icons.Filled.ContentCopy,
            contentDescription = "Copy key",
            tint = accent,
            modifier = Modifier.size(16.dp),
          )
        }
      }

      if (type == AdminBroadcastType.USER_TASK || broadcast.taskActionLabel.isNotBlank() || broadcast.rewardPoints > 0L) {
        val actionText =
          if (isTaskClaimed) "Task Completed"
          else {
            val base = broadcast.taskActionLabel.ifBlank { "Complete Task" }
            if (broadcast.rewardPoints > 0L) "$base (+${broadcast.rewardPoints} pts)" else base
          }
        Button(
          onClick = onClaimTask,
          enabled = !isTaskClaimed,
          colors =
            ButtonDefaults.buttonColors(
              containerColor = if (isTaskClaimed) colors.statusSuccess.copy(alpha = 0.35f) else accent,
              contentColor = Color.Black,
            ),
          modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("inbox_claim_task_${broadcast.broadcastId}"),
        ) {
          if (isTaskClaimed) {
            Icon(imageVector = Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.size(6.dp))
          }
          Text(actionText, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
        }
      }
    }
  }
}

@Composable
private fun CreateGroupChatDialog(
  availableCreators: List<PublicUserProfile>,
  onDismiss: () -> Unit,
  onCreate: (String, List<PublicUserProfile>) -> Unit,
) {
  val colors = ZorvexThemeTokens.colors
  val candidates =
    remember(availableCreators) {
      if (availableCreators.isNotEmpty()) availableCreators
      else {
        listOf(
          PublicUserProfile("demo_c1", "demo_c1", "Lyra Solis", "lyrasolis"),
          PublicUserProfile("demo_c2", "demo_c2", "Kairo Vance", "kairovance"),
          PublicUserProfile("demo_c3", "demo_c3", "Soren Kade", "sorenkade"),
        )
      }
    }
  var groupName by remember { mutableStateOf("") }
  var selectedUids by remember { mutableStateOf<Set<String>>(emptySet()) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(stringResource(id = R.string.inbox_create_group_title)) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.testTag("inbox_create_group_dialog")) {
        OutlinedTextField(
          value = groupName,
          onValueChange = { groupName = it },
          label = { Text(stringResource(id = R.string.inbox_group_name_label)) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("inbox_group_name_input"),
        )
        LazyColumn(modifier = Modifier.heightIn(max = 200.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
          items(candidates, key = { it.uid }) { creator ->
            val checked = creator.uid in selectedUids
            Row(
              modifier =
                Modifier.fillMaxWidth()
                  .clip(RoundedCornerShape(12.dp))
                  .background(if (checked) colors.cyanSoft.copy(alpha = 0.35f) else Color.Transparent)
                  .clickable {
                    selectedUids = if (checked) selectedUids - creator.uid else selectedUids + creator.uid
                  }
                  .padding(horizontal = 8.dp, vertical = 6.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Checkbox(checked = checked, onCheckedChange = null)
              Text(
                text = "${creator.displayName.ifBlank { creator.username }} (@${creator.username})",
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        }
      }
    },
    confirmButton = {
      Button(
        onClick = { onCreate(groupName, candidates.filter { it.uid in selectedUids }) },
        enabled = selectedUids.isNotEmpty(),
        modifier = Modifier.testTag("inbox_group_confirm_button"),
      ) {
        Text(stringResource(id = R.string.inbox_group_create_action))
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Cancel") }
    },
  )
}

@Composable
private fun InboxTabButton(
  label: String,
  badgeCount: Int,
  selected: Boolean,
  accent: Color,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = ZorvexThemeTokens.colors
  Row(
    modifier =
      modifier
        .minimumInteractiveComponentSize()
        .clip(RoundedCornerShape(14.dp))
        .background(if (selected) accent.copy(alpha = 0.20f) else Color.Transparent)
        .border(
          width = if (selected) 1.dp else 0.dp,
          color = if (selected) accent.copy(alpha = 0.65f) else Color.Transparent,
          shape = RoundedCornerShape(14.dp),
        )
        .clickable(onClick = onClick)
        .padding(vertical = 8.dp, horizontal = 10.dp),
    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelLarge,
      color = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
    )
    if (badgeCount > 0) {
      Box(
        modifier =
          Modifier.clip(CircleShape)
            .background(colors.crimsonGlow)
            .padding(horizontal = 6.dp, vertical = 1.dp),
      ) {
        Text(
          text = badgeCount.toString(),
          style = MaterialTheme.typography.labelSmall,
          color = Color.White,
        )
      }
    }
  }
}

@Composable
private fun NotificationCard(
  notification: UserNotificationRecord,
  accentOverride: Color,
  onClick: () -> Unit,
) {
  val colors = ZorvexThemeTokens.colors
  val icon =
    when (notification.type) {
      NotificationKind.LIKE.wireValue -> Icons.Filled.Favorite
      NotificationKind.COMMENT.wireValue -> Icons.AutoMirrored.Filled.Chat
      NotificationKind.FOLLOW.wireValue -> Icons.Filled.GroupAdd
      NotificationKind.SYSTEM.wireValue -> Icons.Filled.Campaign
      else -> Icons.Filled.Notifications
    }
  val accent =
    when (notification.type) {
      NotificationKind.LIKE.wireValue -> colors.crimsonGlow
      NotificationKind.FOLLOW.wireValue -> accentOverride
      else -> colors.violetGlow
    }

  LiquidGlassSurface(
    shape = RoundedCornerShape(18.dp),
    modifier =
      Modifier.fillMaxWidth()
        .minimumInteractiveComponentSize()
        .clickable(onClick = onClick)
        .testTag("inbox_notification_${notification.notifId}"),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(14.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Box(
        modifier =
          Modifier.size(42.dp)
            .clip(CircleShape)
            .background(accent.copy(alpha = 0.18f))
            .border(1.dp, accent.copy(alpha = 0.45f), CircleShape),
        contentAlignment = Alignment.Center,
      ) {
        Icon(imageVector = icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
      }
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = notification.title,
          style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
          color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
          text = notification.body,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
      }
      if (!notification.read) {
        Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(accentOverride))
      }
    }
  }
}

@Composable
private fun ConversationCard(
  conversation: DemoConversation,
  isPeerVerified: Boolean,
  isMuted: Boolean,
  showActiveDot: Boolean,
  accent: Color,
  onClick: () -> Unit,
) {
  val colors = ZorvexThemeTokens.colors
  LiquidGlassSurface(
    shape = RoundedCornerShape(20.dp),
    modifier =
      Modifier.fillMaxWidth()
        .minimumInteractiveComponentSize()
        .clickable(onClick = onClick)
        .testTag("inbox_conversation_${conversation.id}"),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(14.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Box {
        if (conversation.isGroup) {
          Box(
            modifier =
              Modifier.size(48.dp)
                .clip(CircleShape)
                .background(colors.violetSoft)
                .border(1.dp, accent.copy(alpha = 0.5f), CircleShape),
            contentAlignment = Alignment.Center,
          ) {
            Icon(imageVector = Icons.Filled.Groups, contentDescription = "Group chat", tint = accent)
          }
        } else {
          ZorvexAvatar(
            displayName = conversation.senderName,
            username = conversation.senderUsername,
            size = 48.dp,
          )
        }
        if (showActiveDot && !conversation.isGroup) {
          Box(
            modifier =
              Modifier.align(Alignment.BottomEnd)
                .size(12.dp)
                .clip(CircleShape)
                .background(colors.statusSuccess)
                .border(1.5.dp, Color.Black, CircleShape),
          )
        }
      }
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.weight(1f),
          ) {
            Text(
              text = conversation.senderName,
              style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
              color = MaterialTheme.colorScheme.onSurface,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            if (isPeerVerified && !conversation.isGroup) {
              ZorvexMetallicVerifiedBadge(size = 15.dp, showRibbons = false)
            }
            if (isMuted) {
              Icon(
                imageVector = Icons.Filled.NotificationsOff,
                contentDescription = "Muted",
                tint = colors.textMuted,
                modifier = Modifier.size(14.dp),
              )
            }
          }
          Text(
            text = conversation.timestamp,
            style = MaterialTheme.typography.labelSmall,
            color =
              if (conversation.unreadCount > 0) accent
              else MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Text(
          text = conversation.lastMessage,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
      }
      if (conversation.unreadCount > 0) {
        Spacer(modifier = Modifier.size(2.dp))
        Box(
          modifier =
            Modifier.size(22.dp)
              .clip(CircleShape)
              .background(colors.crimsonGlow),
          contentAlignment = Alignment.Center,
        ) {
          Text(
            text = conversation.unreadCount.toString(),
            style = MaterialTheme.typography.labelSmall,
            color = Color.White,
          )
        }
      }
    }
  }
}
