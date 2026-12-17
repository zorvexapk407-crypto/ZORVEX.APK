package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddReaction
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.ModeComment
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.model.VideoReactionKind
import com.example.ui.theme.ZorvexThemeTokens
import java.util.Locale

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FeedActionRail(
  likeCount: Int,
  commentCount: Int,
  shareCount: Int,
  repostCount: Int,
  saveCount: Int,
  isLiked: Boolean,
  isReposted: Boolean,
  isSaved: Boolean,
  onLikeClick: () -> Unit,
  onCommentClick: () -> Unit,
  onShareClick: () -> Unit,
  onRepostClick: () -> Unit,
  onSaveClick: () -> Unit,
  modifier: Modifier = Modifier,
  activeReaction: VideoReactionKind? = null,
  onSelectReaction: (VideoReactionKind) -> Unit = {},
) {
  val colors = ZorvexThemeTokens.colors
  var showReactionBar by remember { mutableStateOf(false) }

  Row(
    modifier = modifier,
    verticalAlignment = Alignment.Top,
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    AnimatedVisibility(visible = showReactionBar) {
      Row(
        modifier =
          Modifier.clip(RoundedCornerShape(100.dp))
            .background(colors.glassFill.copy(alpha = 0.92f))
            .border(1.dp, colors.cyanGlow.copy(alpha = 0.55f), RoundedCornerShape(100.dp))
            .padding(horizontal = 8.dp, vertical = 6.dp)
            .testTag("feed_reaction_picker_bar"),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        VideoReactionKind.entries.forEach { reaction ->
          val selected = activeReaction == reaction
          Box(
            modifier =
              Modifier.minimumInteractiveComponentSize()
                .size(34.dp)
                .clip(CircleShape)
                .background(if (selected) colors.cyanSoft else Color.Transparent)
                .semantics { contentDescription = "React ${reaction.label}" }
                .clickable {
                  showReactionBar = false
                  onSelectReaction(reaction)
                }
                .testTag("feed_react_${reaction.wireValue}"),
            contentAlignment = Alignment.Center,
          ) {
            Text(text = reaction.emoji, fontSize = 18.sp)
          }
        }
      }
    }

    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      // Primary Like / React pill (tap toggles like, long-press or picker button opens 6 reactions)
      val scale by
        animateFloatAsState(
          targetValue = if (isLiked) 1.12f else 1f,
          animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
          label = "feed_like_scale",
        )
      Column(
        modifier =
          Modifier.minimumInteractiveComponentSize()
            .clip(MaterialTheme.shapes.medium)
            .combinedClickable(
              role = Role.Button,
              onClick = onLikeClick,
              onLongClick = { showReactionBar = !showReactionBar },
            )
            .padding(horizontal = 4.dp, vertical = 2.dp)
            .testTag("feed_action_like"),
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        Box(
          modifier =
            Modifier.size(44.dp)
              .scale(scale)
              .clip(CircleShape)
              .background(
                if (isLiked) colors.crimsonGlow.copy(alpha = 0.22f)
                else colors.glassFill.copy(alpha = if (colors.isDark) 0.72f else 0.88f),
              )
              .border(
                width = 1.dp,
                color = if (isLiked) colors.crimsonGlow else colors.glassHighlight,
                shape = CircleShape,
              ),
          contentAlignment = Alignment.Center,
        ) {
          if (activeReaction != null && activeReaction != VideoReactionKind.LIKE) {
            Text(text = activeReaction.emoji, fontSize = 20.sp)
          } else {
            Icon(
              imageVector = if (isLiked) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
              contentDescription = stringResource(id = R.string.home_action_like),
              tint = if (isLiked) colors.crimsonGlow else MaterialTheme.colorScheme.onSurface,
              modifier = Modifier.size(22.dp),
            )
          }
        }
        Spacer(modifier = Modifier.height(3.dp))
        Text(
          text = formatCompactCount(likeCount),
          style = MaterialTheme.typography.labelSmall,
          color = if (isLiked) colors.crimsonGlow else MaterialTheme.colorScheme.onSurface,
        )
      }

      // Quick 6-reaction bar toggle chip
      Box(
        modifier =
          Modifier.minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(100.dp))
            .background(if (showReactionBar) colors.cyanSoft else colors.glassFill.copy(alpha = 0.62f))
            .border(1.dp, if (showReactionBar) colors.cyanGlow else colors.hairlineBorder, RoundedCornerShape(100.dp))
            .clickable { showReactionBar = !showReactionBar }
            .padding(horizontal = 8.dp, vertical = 3.dp)
            .testTag("feed_action_react_picker"),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
          Icon(
            imageVector = Icons.Filled.AddReaction,
            contentDescription = "Choose reaction",
            tint = if (showReactionBar) colors.cyanGlow else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(13.dp),
          )
          Text(
            text = activeReaction?.label ?: "React",
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.SemiBold),
            color = if (showReactionBar) colors.cyanGlow else MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      FeedActionItem(
        icon = Icons.Filled.ModeComment,
        label = formatCompactCount(commentCount),
        contentDescription = stringResource(id = R.string.home_action_comment),
        isActive = false,
        activeTint = colors.cyanGlow,
        onClick = onCommentClick,
        tag = "feed_action_comment",
      )
      FeedActionItem(
        icon = Icons.Filled.Share,
        label = formatCompactCount(shareCount),
        contentDescription = stringResource(id = R.string.home_action_share),
        isActive = false,
        activeTint = colors.cyanGlow,
        onClick = onShareClick,
        tag = "feed_action_share",
      )
      FeedActionItem(
        icon = Icons.Filled.Repeat,
        label = formatCompactCount(repostCount),
        contentDescription = stringResource(id = R.string.home_action_repost),
        isActive = isReposted,
        activeTint = colors.cyanGlow,
        onClick = onRepostClick,
        tag = "feed_action_repost",
      )
      FeedActionItem(
        icon = if (isSaved) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
        label = formatCompactCount(saveCount),
        contentDescription = stringResource(id = R.string.home_action_save),
        isActive = isSaved,
        activeTint = colors.violetGlow,
        onClick = onSaveClick,
        tag = "feed_action_save",
      )
    }
  }
}

@Composable
private fun FeedActionItem(
  icon: ImageVector,
  label: String,
  contentDescription: String,
  isActive: Boolean,
  activeTint: Color,
  onClick: () -> Unit,
  tag: String,
) {
  val colors = ZorvexThemeTokens.colors
  val scale by
    animateFloatAsState(
      targetValue = if (isActive) 1.12f else 1f,
      animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
      label = "feed_action_scale",
    )

  Column(
    modifier =
      Modifier.minimumInteractiveComponentSize()
        .clip(MaterialTheme.shapes.medium)
        .clickable(role = Role.Button, onClick = onClick)
        .padding(horizontal = 4.dp, vertical = 2.dp)
        .testTag(tag),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Box(
      modifier =
        Modifier.size(44.dp)
          .scale(scale)
          .clip(CircleShape)
          .background(
            if (isActive) activeTint.copy(alpha = 0.22f)
            else colors.glassFill.copy(alpha = if (colors.isDark) 0.72f else 0.88f),
          )
          .border(
            width = 1.dp,
            color = if (isActive) activeTint else colors.glassHighlight,
            shape = CircleShape,
          ),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        imageVector = icon,
        contentDescription = contentDescription,
        tint = if (isActive) activeTint else MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.size(22.dp),
      )
    }
    Spacer(modifier = Modifier.height(3.dp))
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall,
      color = if (isActive) activeTint else MaterialTheme.colorScheme.onSurface,
    )
  }
}

fun formatCompactCount(count: Int): String = formatCompactCount(count.toLong())

fun formatCompactCount(count: Long): String =
  when {
    count >= 1_000_000L ->
      String.format(Locale.US, "%.1f", count / 1_000_000f).removeSuffix(".0") + "M"
    count >= 1_000L ->
      String.format(Locale.US, "%.1f", count / 1_000f).removeSuffix(".0") + "K"
    else -> count.coerceAtLeast(0L).toString()
  }
