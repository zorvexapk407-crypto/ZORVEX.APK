package com.example.features.home

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.outlined.FavoriteBorder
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.example.R
import com.example.core.media.VoiceAudioPlayer
import com.example.core.media.VoiceAudioRecorder
import com.example.data.demo.DemoFeedPost
import com.example.domain.model.PostCommentRecord
import com.example.ui.components.LiquidGlassSurface
import com.example.ui.theme.ZorvexThemeTokens
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeCommentsModalSheet(
  uiState: HomeFeedUiState,
  commentPost: DemoFeedPost?,
  viewerUid: String,
  onDismiss: () -> Unit,
  onCommentDraftChanged: (String) -> Unit,
  onSubmitComment: () -> Unit,
  onReplyToComment: (PostCommentRecord) -> Unit,
  onClearReplyTarget: () -> Unit,
  onDeleteComment: (String) -> Unit,
  onToggleCommentLike: (String) -> Unit,
  onInsertMention: (String) -> Unit,
  onVoiceRecorded: (String, Long) -> Unit,
  onClearVoice: () -> Unit,
  onImagePicked: (String) -> Unit,
  onClearImage: () -> Unit,
  onNotice: (String) -> Unit,
) {
  val context = LocalContext.current
  val colors = ZorvexThemeTokens.colors
  val voiceRecorder = remember(context) { VoiceAudioRecorder(context.applicationContext) }
  val voicePlayer = remember(context) { VoiceAudioPlayer(context.applicationContext) }
  var isRecordingVoice by remember { mutableStateOf(false) }
  var playingVoiceUri by remember { mutableStateOf<String?>(null) }

  DisposableEffect(Unit) {
    onDispose {
      voiceRecorder.stopAndDiscard()
      voicePlayer.stop()
    }
  }

  val imagePickerLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
      if (uri != null) {
        onImagePicked(uri.toString())
      }
    }

  val startVoiceCapture: () -> Unit = {
    val startRes = voiceRecorder.startRecording("zorvex_comment_voice")
    if (startRes.isSuccess) {
      isRecordingVoice = true
    } else {
      onNotice("Microphone unavailable on this device for voice comments.")
    }
  }

  val audioPermLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      if (granted) {
        startVoiceCapture()
      } else {
        onNotice("Microphone permission is needed to record voice comments.")
      }
    }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    containerColor = colors.obsidianBackdrop.copy(alpha = 0.90f),
    contentColor = MaterialTheme.colorScheme.onSurface,
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .padding(horizontal = 18.dp, vertical = 8.dp)
          .testTag("home_comments_sheet"),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column {
          Text(
            text = stringResource(id = R.string.home_comments_sheet_title),
            style = MaterialTheme.typography.headlineMedium,
          )
          if (commentPost != null) {
            Text(
              text = "@${commentPost.creatorUsername} • ${commentPost.commentCount} comments",
              style = MaterialTheme.typography.labelMedium,
              color = colors.cyanGlow,
            )
          }
        }
        TextButton(onClick = onDismiss) {
          Text(text = stringResource(id = R.string.home_comments_close))
        }
      }

      if (uiState.activePostComments.isEmpty()) {
        Text(
          text = stringResource(id = R.string.home_comments_empty),
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.padding(vertical = 10.dp),
        )
      } else {
        LazyColumn(
          modifier = Modifier.fillMaxWidth().heightIn(max = 260.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          items(items = uiState.activePostComments, key = { it.commentId }) { comment ->
            val isLikedByMe = viewerUid.ifBlank { "local_user" } in comment.likedByUids
            RichCommentRow(
              comment = comment,
              isLikedByMe = isLikedByMe,
              isVoicePlaying = comment.voiceUri.isNotBlank() && playingVoiceUri == comment.voiceUri,
              canDelete =
                viewerUid.isNotBlank() &&
                  (comment.authorUid == viewerUid || comment.postOwnerUid == viewerUid),
              onToggleLike = { onToggleCommentLike(comment.commentId) },
              onToggleVoicePlay = {
                if (comment.voiceUri.isNotBlank()) {
                  voicePlayer.togglePlay(comment.voiceUri) { active -> playingVoiceUri = active }
                }
              },
              onReply = { onReplyToComment(comment) },
              onDelete = { onDeleteComment(comment.commentId) },
            )
          }
        }
      }

      if (commentPost?.allowComments == false) {
        LiquidGlassSurface(modifier = Modifier.fillMaxWidth().testTag("home_comments_disabled_banner")) {
          Text(
            text = stringResource(id = R.string.home_comments_disabled),
            style = MaterialTheme.typography.bodySmall,
            color = colors.crimsonGlow,
            modifier = Modifier.padding(12.dp),
          )
        }
      } else {
        if (uiState.mentionCandidates.isNotEmpty()) {
          LazyRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            item(key = "mention_hint") {
              Text(
                text = stringResource(id = R.string.home_comment_mentions_hint),
                style = MaterialTheme.typography.labelSmall,
                color = colors.textMuted,
              )
            }
            items(items = uiState.mentionCandidates, key = { it }) { username ->
              Text(
                text = "@$username",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = colors.cyanGlow,
                modifier =
                  Modifier.minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(100.dp))
                    .background(colors.cyanSoft.copy(alpha = 0.28f))
                    .clickable { onInsertMention(username) }
                    .padding(horizontal = 8.dp, vertical = 4.dp)
                    .testTag("home_comment_mention_$username"),
              )
            }
          }
        }

        if (uiState.replyToUsername.isNotBlank()) {
          Row(
            modifier =
              Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(colors.violetSoft.copy(alpha = 0.35f))
                .padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = "Replying to @${uiState.replyToUsername}",
              style = MaterialTheme.typography.labelMedium,
              color = colors.cyanGlow,
            )
            IconButton(onClick = onClearReplyTarget, modifier = Modifier.minimumInteractiveComponentSize()) {
              Icon(
                imageVector = Icons.Filled.Close,
                contentDescription = "Clear reply",
                tint = colors.cyanGlow,
                modifier = Modifier.size(18.dp),
              )
            }
          }
        }

        if (uiState.commentVoiceUri.isNotBlank() || uiState.commentImageUri.isNotBlank()) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            if (uiState.commentVoiceUri.isNotBlank()) {
              Row(
                modifier =
                  Modifier.clip(RoundedCornerShape(100.dp))
                    .background(colors.violetSoft.copy(alpha = 0.45f))
                    .border(1.dp, colors.violetGlow.copy(alpha = 0.6f), RoundedCornerShape(100.dp))
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Icon(Icons.Filled.Mic, contentDescription = null, tint = colors.cyanGlow, modifier = Modifier.size(14.dp))
                Text(
                  text = "Voice ${formatCommentDuration(uiState.commentVoiceDurationMs)}",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurface,
                )
                Icon(
                  imageVector = Icons.Filled.Close,
                  contentDescription = "Remove voice note",
                  tint = colors.crimsonGlow,
                  modifier =
                    Modifier.minimumInteractiveComponentSize()
                      .clickable(onClick = onClearVoice)
                      .padding(4.dp)
                      .size(16.dp),
                )
              }
            }
            if (uiState.commentImageUri.isNotBlank()) {
              Row(
                modifier =
                  Modifier.clip(RoundedCornerShape(100.dp))
                    .background(colors.cyanSoft.copy(alpha = 0.35f))
                    .border(1.dp, colors.cyanGlow.copy(alpha = 0.6f), RoundedCornerShape(100.dp))
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Icon(Icons.Filled.Image, contentDescription = null, tint = colors.cyanGlow, modifier = Modifier.size(14.dp))
                Text(
                  text = "Image attached",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurface,
                )
                Icon(
                  imageVector = Icons.Filled.Close,
                  contentDescription = "Remove image",
                  tint = colors.crimsonGlow,
                  modifier =
                    Modifier.minimumInteractiveComponentSize()
                      .clickable(onClick = onClearImage)
                      .padding(4.dp)
                      .size(16.dp),
                )
              }
            }
          }
        }

        val canSend =
          !uiState.isPostingComment &&
            (uiState.commentDraftText.isNotBlank() ||
              uiState.commentVoiceUri.isNotBlank() ||
              uiState.commentImageUri.isNotBlank())

        Row(
          modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          IconButton(
            onClick = {
              imagePickerLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
              )
            },
            modifier =
              Modifier.minimumInteractiveComponentSize()
                .clip(CircleShape)
                .background(colors.glassFill.copy(alpha = 0.7f))
                .testTag("home_comment_gallery_button"),
          ) {
            Icon(
              imageVector = Icons.Filled.Image,
              contentDescription = stringResource(id = R.string.home_gallery_comment_cd),
              tint = colors.cyanGlow,
            )
          }

          IconButton(
            onClick = {
              if (isRecordingVoice) {
                isRecordingVoice = false
                voiceRecorder.stopRecording().fold(
                  onSuccess = { clip -> onVoiceRecorded(clip.uriString, clip.durationMs) },
                  onFailure = { onNotice("Unable to save voice comment.") },
                )
              } else {
                val granted =
                  ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                    PackageManager.PERMISSION_GRANTED
                if (granted) startVoiceCapture() else audioPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
              }
            },
            modifier =
              Modifier.minimumInteractiveComponentSize()
                .clip(CircleShape)
                .background(if (isRecordingVoice) colors.crimsonSoft else colors.glassFill.copy(alpha = 0.7f))
                .testTag("home_comment_voice_button"),
          ) {
            Icon(
              imageVector = if (isRecordingVoice) Icons.Filled.Stop else Icons.Filled.Mic,
              contentDescription =
                if (isRecordingVoice) stringResource(id = R.string.home_voice_comment_stop)
                else stringResource(id = R.string.home_voice_comment_start),
              tint = if (isRecordingVoice) colors.crimsonGlow else colors.violetGlow,
            )
          }

          OutlinedTextField(
            value = uiState.commentDraftText,
            onValueChange = onCommentDraftChanged,
            placeholder = { Text(stringResource(id = R.string.home_comments_input_hint)) },
            singleLine = true,
            modifier = Modifier.weight(1f).testTag("home_comment_input"),
          )

          IconButton(
            onClick = onSubmitComment,
            enabled = canSend,
            modifier =
              Modifier.minimumInteractiveComponentSize()
                .clip(CircleShape)
                .background(colors.cyanGlow)
                .testTag("home_comment_send_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.Send,
              contentDescription = stringResource(id = R.string.home_comments_send),
              tint = colors.obsidianBackdrop,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun RichCommentRow(
  comment: PostCommentRecord,
  isLikedByMe: Boolean,
  isVoicePlaying: Boolean,
  canDelete: Boolean,
  onToggleLike: () -> Unit,
  onToggleVoicePlay: () -> Unit,
  onReply: () -> Unit,
  onDelete: () -> Unit,
) {
  val colors = ZorvexThemeTokens.colors
  LiquidGlassSurface(
    shape = RoundedCornerShape(14.dp),
    modifier = Modifier.fillMaxWidth().testTag("home_comment_row_${comment.commentId}"),
  ) {
    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = "@${comment.authorUsername}",
          style = MaterialTheme.typography.labelLarge,
          color = colors.cyanGlow,
        )
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
          Row(
            modifier =
              Modifier.minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(100.dp))
                .clickable(onClick = onToggleLike)
                .padding(horizontal = 6.dp, vertical = 2.dp)
                .testTag("home_comment_like_${comment.commentId}"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
          ) {
            Icon(
              imageVector = if (isLikedByMe) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
              contentDescription = "Like comment",
              tint = if (isLikedByMe) colors.crimsonGlow else colors.textMuted,
              modifier = Modifier.size(16.dp),
            )
            if (comment.likeCount > 0L) {
              Text(
                text = comment.likeCount.toString(),
                style = MaterialTheme.typography.labelSmall,
                color = if (isLikedByMe) colors.crimsonGlow else colors.textMuted,
              )
            }
          }

          IconButton(onClick = onReply, modifier = Modifier.minimumInteractiveComponentSize()) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.Reply,
              contentDescription = "Reply",
              tint = colors.violetGlow,
              modifier = Modifier.size(16.dp),
            )
          }
          if (canDelete) {
            IconButton(onClick = onDelete, modifier = Modifier.minimumInteractiveComponentSize()) {
              Icon(
                imageVector = Icons.Filled.DeleteOutline,
                contentDescription = "Delete comment",
                tint = colors.crimsonGlow,
                modifier = Modifier.size(16.dp),
              )
            }
          }
        }
      }

      if (comment.replyToUsername.isNotBlank()) {
        Text(
          text = "↳ @${comment.replyToUsername}",
          style = MaterialTheme.typography.labelSmall,
          color = colors.violetGlow,
        )
      }

      if (comment.text.isNotBlank()) {
        Text(
          text = comment.text,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurface,
        )
      }

      if (comment.voiceUri.isNotBlank()) {
        Row(
          modifier =
            Modifier.minimumInteractiveComponentSize()
              .clip(RoundedCornerShape(12.dp))
              .background(colors.violetSoft.copy(alpha = 0.38f))
              .border(1.dp, colors.violetGlow.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
              .clickable(onClick = onToggleVoicePlay)
              .padding(horizontal = 10.dp, vertical = 6.dp)
              .testTag("home_comment_voice_pill_${comment.commentId}"),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Icon(
            imageVector = if (isVoicePlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
            contentDescription = "Play voice comment",
            tint = colors.cyanGlow,
            modifier = Modifier.size(18.dp),
          )
          Text(
            text = "Voice Note • ${formatCommentDuration(comment.voiceDurationMs)}",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface,
          )
        }
      }

      if (comment.imageUri.isNotBlank()) {
        AsyncImage(
          model = comment.imageUri,
          contentDescription = "Comment gallery image",
          contentScale = ContentScale.Crop,
          modifier =
            Modifier.fillMaxWidth()
              .height(120.dp)
              .clip(RoundedCornerShape(12.dp))
              .testTag("home_comment_image_${comment.commentId}"),
        )
      }
    }
  }
}

private fun formatCommentDuration(ms: Long): String {
  val totalSec = (ms / 1000L).coerceAtLeast(1L)
  return String.format(Locale.US, "0:%02d", totalSec)
}
