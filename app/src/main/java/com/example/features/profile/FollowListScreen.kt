package com.example.features.profile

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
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
import com.example.ui.components.AtmosphericBackdrop
import com.example.ui.components.LiquidGlassSurface
import com.example.ui.components.ZorvexAvatar
import com.example.ui.components.ZorvexEmptyState
import com.example.ui.components.ZorvexGlassOutlinedButton
import com.example.ui.theme.ZorvexThemeTokens

@Composable
fun FollowListScreen(
  uiState: FollowListUiState,
  viewerUid: String,
  onSelectMode: (FollowListMode) -> Unit,
  onToggleFollowUser: (targetUid: String, displayName: String, username: String) -> Unit,
  onOpenCreatorProfile: (String) -> Unit,
  onNavigateBack: () -> Unit,
) {
  val colors = ZorvexThemeTokens.colors
  BackHandler { onNavigateBack() }

  AtmosphericBackdrop(modifier = Modifier.fillMaxSize().testTag("follow_list_screen")) {
    BoxWithConstraints(
      modifier = Modifier.fillMaxSize().statusBarsPadding(),
      contentAlignment = Alignment.TopCenter,
    ) {
      val metrics = resolveAdaptiveMetrics(maxWidth, maxHeight)
      val activeEdges =
        if (uiState.activeMode == FollowListMode.FOLLOWERS) uiState.followers else uiState.following

      LazyColumn(
        modifier = Modifier.fillMaxSize().widthIn(max = metrics.maxContentWidth).testTag("follow_list_lazy"),
        contentPadding =
          PaddingValues(
            start = metrics.horizontalPadding,
            end = metrics.horizontalPadding,
            top = 14.dp,
            bottom = 28.dp,
          ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        item(key = "follow_list_header") {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            IconButton(
              onClick = onNavigateBack,
              modifier =
                Modifier.minimumInteractiveComponentSize()
                  .clip(CircleShape)
                  .background(colors.glassFill)
                  .border(1.dp, colors.hairlineBorder, CircleShape)
                  .testTag("follow_list_back_button"),
            ) {
              Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = stringResource(id = R.string.cd_navigate_back),
                tint = MaterialTheme.colorScheme.onSurface,
              )
            }
            Column {
              Text(
                text = "@${uiState.targetUsername}",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Text(
                text =
                  if (uiState.activeMode == FollowListMode.FOLLOWERS) "Followers"
                  else "Following",
                style = MaterialTheme.typography.labelMedium,
                color = colors.cyanGlow,
              )
            }
          }
        }

        item(key = "follow_list_tabs") {
          Row(
            modifier =
              Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(colors.glassFill.copy(alpha = 0.72f))
                .border(1.dp, colors.hairlineBorder, RoundedCornerShape(18.dp))
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            FollowModeTab(
              label = "${stringResource(id = R.string.profile_followers_label)} (${uiState.followers.size})",
              selected = uiState.activeMode == FollowListMode.FOLLOWERS,
              onClick = { onSelectMode(FollowListMode.FOLLOWERS) },
              modifier = Modifier.weight(1f).testTag("follow_list_tab_followers"),
            )
            FollowModeTab(
              label = "${stringResource(id = R.string.profile_following_label)} (${uiState.following.size})",
              selected = uiState.activeMode == FollowListMode.FOLLOWING,
              onClick = { onSelectMode(FollowListMode.FOLLOWING) },
              modifier = Modifier.weight(1f).testTag("follow_list_tab_following"),
            )
          }
        }

        when {
          uiState.isRestricted -> {
            item(key = "follow_list_restricted") {
              ZorvexEmptyState(
                title = stringResource(id = R.string.profile_collection_restricted_title),
                subtitle = uiState.restrictedMessage ?: stringResource(id = R.string.profile_followers_list_restricted),
                icon = Icons.Filled.Lock,
                modifier = Modifier.testTag("follow_list_restricted_state"),
              )
            }
          }

          activeEdges.isEmpty() -> {
            item(key = "follow_list_empty") {
              ZorvexEmptyState(
                title =
                  if (uiState.activeMode == FollowListMode.FOLLOWERS) "No Followers Yet"
                  else "Not Following Anyone Yet",
                subtitle = "Connections created across Discover and the Home Feed appear here.",
                icon = Icons.Filled.Group,
                modifier = Modifier.testTag("follow_list_empty_state"),
              )
            }
          }

          else -> {
            items(items = activeEdges, key = { it.followId }) { edge ->
              val isFollowerMode = uiState.activeMode == FollowListMode.FOLLOWERS
              val personUid = if (isFollowerMode) edge.followerUid else edge.targetUid
              val personName = if (isFollowerMode) edge.followerDisplayName else edge.targetDisplayName
              val personUsername = if (isFollowerMode) edge.followerUsername else edge.targetUsername
              val isViewerFollowing = personUid in uiState.myFollowingUids

              LiquidGlassSurface(
                shape = RoundedCornerShape(18.dp),
                modifier =
                  Modifier.fillMaxWidth()
                    .clickable(enabled = personUid.isNotBlank()) { onOpenCreatorProfile(personUid) }
                    .testTag("follow_row_$personUid"),
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth().padding(14.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                  ZorvexAvatar(displayName = personName, username = personUsername, size = 44.dp)
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      text = personName,
                      style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                      color = MaterialTheme.colorScheme.onSurface,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                      text = "@$personUsername",
                      style = MaterialTheme.typography.bodySmall,
                      color = colors.cyanGlow,
                      maxLines = 1,
                    )
                  }
                  if (personUid != viewerUid) {
                    ZorvexGlassOutlinedButton(
                      text =
                        stringResource(
                          id = if (isViewerFollowing) R.string.home_following_action else R.string.home_follow_action,
                        ),
                      onClick = { onToggleFollowUser(personUid, personName, personUsername) },
                      accentColor = if (isViewerFollowing) colors.cyanGlow else colors.violetGlow,
                    )
                  }
                }
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun FollowModeTab(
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
        .background(if (selected) colors.violetSoft.copy(alpha = 0.48f) else Color.Transparent)
        .border(
          width = if (selected) 1.dp else 0.dp,
          color = if (selected) colors.cyanGlow.copy(alpha = 0.65f) else Color.Transparent,
          shape = RoundedCornerShape(14.dp),
        )
        .clickable(onClick = onClick)
        .padding(vertical = 8.dp),
    contentAlignment = Alignment.Center,
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelLarge,
      color = if (selected) colors.cyanGlow else MaterialTheme.colorScheme.onSurfaceVariant,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}
