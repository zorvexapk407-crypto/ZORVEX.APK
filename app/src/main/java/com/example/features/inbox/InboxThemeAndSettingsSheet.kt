package com.example.features.inbox

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.RadioButtonChecked
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.demo.DemoConversation
import com.example.ui.components.ZorvexGlassOutlinedButton
import com.example.ui.theme.ZorvexThemeTokens

enum class InboxThemeStyle(
  val id: String,
  val displayName: String,
  val accentPrimary: Color,
  val accentSecondary: Color,
  val backdropColors: List<Color>,
  val sentBubbleColors: List<Color>,
  val receivedBubbleColor: Color,
  val isLightStyle: Boolean = false,
) {
  OBSIDIAN_CYAN(
    id = "obsidian_cyan",
    displayName = "Obsidian Cyan",
    accentPrimary = Color(0xFF39E8FF),
    accentSecondary = Color(0xFF8C52FF),
    backdropColors = listOf(Color(0xFF060B17), Color(0xFF0E1B33), Color(0xFF080D1A)),
    sentBubbleColors = listOf(Color(0xFF0C5B7A), Color(0xFF282B7A)),
    receivedBubbleColor = Color(0xFF141D31),
  ),
  ROYAL_VIOLET(
    id = "royal_violet",
    displayName = "Royal Violet",
    accentPrimary = Color(0xFFC084FC),
    accentSecondary = Color(0xFF38BDF8),
    backdropColors = listOf(Color(0xFF120822), Color(0xFF24114A), Color(0xFF0D081B)),
    sentBubbleColors = listOf(Color(0xFF5B21B6), Color(0xFF7C3AED)),
    receivedBubbleColor = Color(0xFF1E1338),
  ),
  CRIMSON_PULSE(
    id = "crimson_pulse",
    displayName = "Crimson Pulse",
    accentPrimary = Color(0xFFFF4D8D),
    accentSecondary = Color(0xFFFF8A3D),
    backdropColors = listOf(Color(0xFF1A0712), Color(0xFF380D24), Color(0xFF13060D)),
    sentBubbleColors = listOf(Color(0xFF9D174D), Color(0xFFBE185D)),
    receivedBubbleColor = Color(0xFF29101D),
  ),
  EMERALD_MATRIX(
    id = "emerald_matrix",
    displayName = "Emerald Matrix",
    accentPrimary = Color(0xFF2EE59D),
    accentSecondary = Color(0xFF06B6D4),
    backdropColors = listOf(Color(0xFF051814), Color(0xFF0B2F2B), Color(0xFF051213)),
    sentBubbleColors = listOf(Color(0xFF047857), Color(0xFF0E7490)),
    receivedBubbleColor = Color(0xFF0E2522),
  ),
  GOLDEN_AURORA(
    id = "golden_aurora",
    displayName = "Golden Aurora",
    accentPrimary = Color(0xFFFBBF24),
    accentSecondary = Color(0xFFF472B6),
    backdropColors = listOf(Color(0xFF181106), Color(0xFF311F0D), Color(0xFF120C06)),
    sentBubbleColors = listOf(Color(0xFFB45309), Color(0xFF9D174D)),
    receivedBubbleColor = Color(0xFF251A10),
  ),
  NEON_SAKURA(
    id = "neon_sakura",
    displayName = "Neon Sakura",
    accentPrimary = Color(0xFFF472B6),
    accentSecondary = Color(0xFF38BDF8),
    backdropColors = listOf(Color(0xFF190A24), Color(0xFF2E123B), Color(0xFF110A22)),
    sentBubbleColors = listOf(Color(0xFFBE185D), Color(0xFF0284C7)),
    receivedBubbleColor = Color(0xFF241336),
  ),
  FROST_LIGHT(
    id = "frost_light",
    displayName = "Frost Quartz",
    accentPrimary = Color(0xFF0284C7),
    accentSecondary = Color(0xFF7C3AED),
    backdropColors = listOf(Color(0xFFEFF6FF), Color(0xFFF5F3FF), Color(0xFFE0F2FE)),
    sentBubbleColors = listOf(Color(0xFF0284C7), Color(0xFF4F46E5)),
    receivedBubbleColor = Color(0xFFFFFFFF),
    isLightStyle = true,
  );

  companion object {
    fun fromId(id: String?): InboxThemeStyle =
      entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: OBSIDIAN_CYAN
  }
}

enum class InboxBubbleStyle(
  val id: String,
  val label: String,
) {
  GLASS("glass", "Liquid Glass"),
  MODERN("modern", "Vibrant"),
  MINIMAL("minimal", "Minimal");

  companion object {
    fun fromId(id: String?): InboxBubbleStyle =
      entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: GLASS
  }
}

val InboxWallpaperPresets =
  listOf(
    "preset:aurora" to listOf(Color(0xFF0A1E3A), Color(0xFF33145C)),
    "preset:crimson" to listOf(Color(0xFF280B1E), Color(0xFF531338)),
    "preset:emerald" to listOf(Color(0xFF092524), Color(0xFF103F4F)),
    "preset:cobalt" to listOf(Color(0xFF0D1438), Color(0xFF261E64)),
  )

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InboxProfessionalSettingsSheet(
  activeThemeId: String,
  activeBubbleStyleId: String,
  readReceiptsEnabled: Boolean,
  activeStatusEnabled: Boolean,
  soundEffectsEnabled: Boolean,
  activeConversation: DemoConversation? = null,
  currentWallpaperSpec: String = "",
  isConversationMuted: Boolean = false,
  onSelectTheme: (String) -> Unit,
  onSelectBubbleStyle: (String) -> Unit,
  onToggleReadReceipts: (Boolean) -> Unit,
  onToggleActiveStatus: (Boolean) -> Unit,
  onToggleSoundEffects: (Boolean) -> Unit,
  onRenameGroup: (String) -> Unit = {},
  onToggleMuteConversation: (Boolean) -> Unit = {},
  onSelectWallpaper: (String) -> Unit = {},
  onMarkAllNotificationsRead: () -> Unit = {},
  onDismiss: () -> Unit,
) {
  val colors = ZorvexThemeTokens.colors
  val activeTheme = InboxThemeStyle.fromId(activeThemeId)
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var editedGroupName by remember(activeConversation?.id) {
    mutableStateOf(activeConversation?.groupName?.ifBlank { activeConversation.senderName }.orEmpty())
  }
  val wallpaperGalleryLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
      if (uri != null) {
        onSelectWallpaper(uri.toString())
      }
    }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = MaterialTheme.colorScheme.surface,
    contentColor = MaterialTheme.colorScheme.onSurface,
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 20.dp, vertical = 10.dp)
          .testTag("inbox_professional_settings_sheet"),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Box(
            modifier =
              Modifier.size(36.dp)
                .clip(CircleShape)
                .background(activeTheme.accentPrimary.copy(alpha = 0.16f))
                .border(1.dp, activeTheme.accentPrimary.copy(alpha = 0.5f), CircleShape),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = Icons.Filled.Palette,
              contentDescription = null,
              tint = activeTheme.accentPrimary,
              modifier = Modifier.size(18.dp),
            )
          }
          Column {
            Text(
              text = stringResource(id = R.string.inbox_pro_settings_title),
              style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
              color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
              text = "Active theme: ${activeTheme.displayName}",
              style = MaterialTheme.typography.labelSmall,
              color = activeTheme.accentPrimary,
            )
          }
        }
        TextButton(onClick = onDismiss) {
          Text(stringResource(id = R.string.home_comments_close))
        }
      }

      // Theme & Color Palette Picker
      Text(
        text = stringResource(id = R.string.inbox_pro_themes_label),
        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
        color = MaterialTheme.colorScheme.onSurface,
      )

      LazyRow(
        contentPadding = PaddingValues(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        items(InboxThemeStyle.entries, key = { it.id }) { theme ->
          val selected = theme.id == activeTheme.id
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(5.dp),
            modifier =
              Modifier.minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(14.dp))
                .background(
                  if (selected) theme.accentPrimary.copy(alpha = 0.16f)
                  else colors.glassFill.copy(alpha = 0.55f),
                )
                .border(
                  width = if (selected) 1.5.dp else 1.dp,
                  color = if (selected) theme.accentPrimary else colors.hairlineBorder,
                  shape = RoundedCornerShape(14.dp),
                )
                .clickable { onSelectTheme(theme.id) }
                .padding(horizontal = 10.dp, vertical = 8.dp)
                .testTag("inbox_theme_${theme.id}"),
          ) {
            Box(
              modifier =
                Modifier.size(36.dp)
                  .clip(CircleShape)
                  .background(Brush.linearGradient(theme.sentBubbleColors))
                  .border(
                    width = 2.dp,
                    color = theme.accentPrimary,
                    shape = CircleShape,
                  ),
              contentAlignment = Alignment.Center,
            ) {
              if (selected) {
                Icon(
                  imageVector = Icons.Filled.Check,
                  contentDescription = "Selected",
                  tint = Color.White,
                  modifier = Modifier.size(18.dp),
                )
              }
            }
            Text(
              text = theme.displayName,
              style = MaterialTheme.typography.labelSmall,
              color = if (selected) theme.accentPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }

      // Bubble Style Picker
      Text(
        text = stringResource(id = R.string.inbox_pro_bubbles_label),
        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
        color = MaterialTheme.colorScheme.onSurface,
      )
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        InboxBubbleStyle.entries.forEach { style ->
          val selected = style.id.equals(activeBubbleStyleId, ignoreCase = true)
          FilterChip(
            selected = selected,
            onClick = { onSelectBubbleStyle(style.id) },
            label = { Text(style.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            colors =
              FilterChipDefaults.filterChipColors(
                selectedContainerColor = activeTheme.accentPrimary.copy(alpha = 0.2f),
                selectedLabelColor = activeTheme.accentPrimary,
              ),
            modifier = Modifier.weight(1f).testTag("inbox_bubble_style_${style.id}"),
          )
        }
      }

      HorizontalDivider(color = colors.hairlineBorder)

      // Professional Inbox Toggles
      ProSettingSwitchRow(
        icon = Icons.Filled.DoneAll,
        title = stringResource(id = R.string.inbox_pro_read_receipts),
        subtitle = "Show double-check read indicators in threads",
        accent = activeTheme.accentPrimary,
        checked = readReceiptsEnabled,
        onCheckedChange = onToggleReadReceipts,
        tag = "inbox_pro_read_receipts_switch",
      )
      ProSettingSwitchRow(
        icon = Icons.Filled.RadioButtonChecked,
        title = stringResource(id = R.string.inbox_pro_active_status),
        subtitle = "Display live green online status on chats",
        accent = colors.statusSuccess,
        checked = activeStatusEnabled,
        onCheckedChange = onToggleActiveStatus,
        tag = "inbox_pro_active_status_switch",
      )
      ProSettingSwitchRow(
        icon = Icons.Filled.VolumeUp,
        title = stringResource(id = R.string.inbox_pro_sound_effects),
        subtitle = "Subtle audio feedback for sent & incoming messages",
        accent = activeTheme.accentSecondary,
        checked = soundEffectsEnabled,
        onCheckedChange = onToggleSoundEffects,
        tag = "inbox_pro_sound_switch",
      )

      if (activeConversation != null) {
        HorizontalDivider(color = colors.hairlineBorder)

        Text(
          text = "Chat Options • ${activeConversation.senderName}",
          style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
          color = activeTheme.accentPrimary,
        )

        if (activeConversation.isGroup) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            OutlinedTextField(
              value = editedGroupName,
              onValueChange = { editedGroupName = it },
              label = { Text(stringResource(id = R.string.inbox_group_name_label)) },
              singleLine = true,
              modifier = Modifier.weight(1f),
            )
            TextButton(onClick = { onRenameGroup(editedGroupName) }) {
              Text("Save", color = activeTheme.accentPrimary)
            }
          }
        }

        ProSettingSwitchRow(
          icon = Icons.Filled.NotificationsOff,
          title = "Mute Thread Notifications",
          subtitle = "Silence alerts for this conversation",
          accent = colors.crimsonGlow,
          checked = isConversationMuted,
          onCheckedChange = onToggleMuteConversation,
          tag = "inbox_pro_mute_thread_switch",
        )

        Text(
          text = stringResource(id = R.string.inbox_wallpaper_title),
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          InboxWallpaperPresets.forEach { (key, grad) ->
            val selected = currentWallpaperSpec == key
            Box(
              modifier =
                Modifier.minimumInteractiveComponentSize()
                  .size(40.dp)
                  .clip(CircleShape)
                  .background(Brush.linearGradient(grad))
                  .border(
                    if (selected) 2.5.dp else 1.dp,
                    if (selected) activeTheme.accentPrimary else colors.hairlineBorder,
                    CircleShape,
                  )
                  .clickable { onSelectWallpaper(key) }
                  .testTag("inbox_wallpaper_$key"),
            )
          }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          ZorvexGlassOutlinedButton(
            text = stringResource(id = R.string.inbox_wallpaper_pick_gallery),
            icon = Icons.Filled.PhotoLibrary,
            onClick = {
              wallpaperGalleryLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
              )
            },
            accentColor = activeTheme.accentPrimary,
            modifier = Modifier.weight(1f).testTag("inbox_wallpaper_gallery_button"),
          )
          TextButton(onClick = { onSelectWallpaper("") }) {
            Text(stringResource(id = R.string.inbox_wallpaper_reset))
          }
        }
      } else {
        ZorvexGlassOutlinedButton(
          text = stringResource(id = R.string.inbox_mark_all_read),
          icon = Icons.Filled.DoneAll,
          onClick = {
            onMarkAllNotificationsRead()
            onDismiss()
          },
          accentColor = activeTheme.accentPrimary,
          modifier = Modifier.fillMaxWidth().testTag("inbox_pro_mark_all_read_button"),
        )
      }

      Spacer(modifier = Modifier.height(16.dp))
    }
  }
}

@Composable
private fun ProSettingSwitchRow(
  icon: ImageVector,
  title: String,
  subtitle: String,
  accent: Color,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  tag: String,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Row(
      modifier = Modifier.weight(1f).padding(end = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = accent,
        modifier = Modifier.size(20.dp),
      )
      Column {
        Text(
          text = title,
          style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
          color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
          text = subtitle,
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
    Switch(
      checked = checked,
      onCheckedChange = onCheckedChange,
      modifier = Modifier.testTag(tag),
    )
  }
}
