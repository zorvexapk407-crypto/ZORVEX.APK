package com.example.features.profile

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.ui.resolveAdaptiveMetrics
import com.example.data.demo.DemoFeedPost
import com.example.domain.model.PublicUserProfile
import com.example.ui.components.AtmosphericBackdrop
import com.example.ui.components.ReportTargetDialog
import com.example.ui.components.SystemBatteryPill
import com.example.ui.components.ZorvexEmptyState
import com.example.ui.components.ZorvexGlassOutlinedButton
import com.example.ui.components.ZorvexLoadingState
import com.example.ui.theme.ZorvexThemeTokens

@Composable
fun CreatorProfileScreen(
  uiState: CreatorProfileUiState,
  viewerUid: String,
  onSelectTab: (ProfileTab) -> Unit,
  onToggleFollow: () -> Unit,
  onMessageCreator: (PublicUserProfile) -> Unit,
  onOpenFollowers: (PublicUserProfile) -> Unit,
  onOpenFollowing: (PublicUserProfile) -> Unit,
  onOpenPost: (DemoFeedPost) -> Unit = {},
  onNavigateBack: () -> Unit,
  onReportCreator: (PublicUserProfile, String, String) -> Unit = { _, _, _ -> },
  onOpenCreatorProfile: (String) -> Unit = {},
) {
  val colors = ZorvexThemeTokens.colors
  var showReportDialog by remember { mutableStateOf(false) }
  BackHandler { onNavigateBack() }

  AtmosphericBackdrop(modifier = Modifier.fillMaxSize().testTag("creator_profile_screen")) {
    BoxWithConstraints(
      modifier = Modifier.fillMaxSize().statusBarsPadding(),
      contentAlignment = Alignment.TopCenter,
    ) {
      val metrics = resolveAdaptiveMetrics(maxWidth, maxHeight)

      when {
        uiState.isLoading -> {
          Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            ZorvexLoadingState(message = stringResource(id = R.string.profile_loading_message))
          }
        }

        uiState.profile == null -> {
          Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            ZorvexEmptyState(
              title = stringResource(id = R.string.profile_empty_title),
              subtitle = uiState.errorMessage ?: stringResource(id = R.string.profile_empty_subtitle),
              icon = Icons.Filled.Lock,
              modifier = Modifier.testTag("creator_profile_restricted_state"),
            )
          }
        }

        else -> {
          val profile = uiState.profile
          val isSelf = profile.uid == viewerUid
          val countryOption =
            remember(profile.countryCode) { CountryThemeRegistry.findByCode(profile.countryCode) }
          val countryLabel =
            countryOption?.label
              ?: profile.countryCode.takeIf { it.isNotBlank() }
              ?: stringResource(id = R.string.profile_country_not_set)
          val levelProgress =
            remember(profile.followersCount, profile.likesCount, uiState.followers.size) {
              ProfileLevelCalculator.evaluate(
                followersCount = maxOf(profile.followersCount, uiState.followers.size.toLong()),
                likesCount = profile.likesCount,
              )
            }

          LazyColumn(
            modifier = Modifier.fillMaxSize().widthIn(max = metrics.maxContentWidth).testTag("creator_profile_list"),
            contentPadding =
              PaddingValues(
                start = metrics.horizontalPadding,
                end = metrics.horizontalPadding,
                top = 14.dp,
                bottom = 28.dp,
              ),
            verticalArrangement = Arrangement.spacedBy(14.dp),
          ) {
            item(key = "creator_top_bar") {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Row(
                  horizontalArrangement = Arrangement.spacedBy(12.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  IconButton(
                    onClick = onNavigateBack,
                    modifier =
                      Modifier.minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .background(colors.glassFill)
                        .border(1.dp, colors.hairlineBorder, CircleShape)
                        .testTag("creator_profile_back_button"),
                  ) {
                    Icon(
                      imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                      contentDescription = stringResource(id = R.string.cd_navigate_back),
                      tint = MaterialTheme.colorScheme.onSurface,
                    )
                  }
                  Text(
                    text = "@${profile.username}",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                  )
                }
                Row(
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  if (!isSelf) {
                    IconButton(
                      onClick = { showReportDialog = true },
                      modifier =
                        Modifier.minimumInteractiveComponentSize()
                          .clip(CircleShape)
                          .background(colors.glassFill)
                          .border(1.dp, colors.hairlineBorder, CircleShape)
                          .testTag("creator_report_button"),
                    ) {
                      Icon(
                        imageVector = Icons.Outlined.Flag,
                        contentDescription = stringResource(id = R.string.report_content_action),
                        tint = colors.crimsonGlow,
                      )
                    }
                  }
                  SystemBatteryPill()
                }
              }
            }

            item(key = "creator_holographic_card") {
              HolographicProfileCard(
                profile = profile,
                countryLabel = countryLabel,
                countryOption = countryOption,
                followersCountOverride = maxOf(profile.followersCount, uiState.followers.size.toLong()),
                followingCountOverride = maxOf(profile.followingCount, uiState.following.size.toLong()),
                onFollowersClick = { onOpenFollowers(profile) },
                onFollowingClick = { onOpenFollowing(profile) },
                onPartnerClick = onOpenCreatorProfile,
              )
            }

            if (!isSelf) {
              item(key = "creator_social_actions") {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                  ZorvexGlassOutlinedButton(
                    text =
                      stringResource(
                        id =
                          if (uiState.isFollowingCreator) R.string.home_following_action
                          else R.string.home_follow_action,
                      ),
                    icon = Icons.Filled.GroupAdd,
                    onClick = onToggleFollow,
                    enabled = !uiState.isFollowActionPending,
                    accentColor = if (uiState.isFollowingCreator) colors.cyanGlow else colors.crimsonGlow,
                    modifier = Modifier.weight(1f).testTag("creator_follow_button"),
                  )
                  ZorvexGlassOutlinedButton(
                    text = stringResource(id = R.string.profile_message_creator_action),
                    icon = Icons.AutoMirrored.Filled.Chat,
                    onClick = { onMessageCreator(profile) },
                    accentColor = colors.violetGlow,
                    modifier = Modifier.weight(1f).testTag("creator_message_button"),
                  )
                }
              }
            }

            item(key = "creator_level_card") {
              ProfileLevelCard(progress = levelProgress)
            }

            item(key = "creator_tabs") {
              ProfileTabSelector(
                activeTab = uiState.activeTab,
                onSelectTab = onSelectTab,
              )
            }

            item(key = "creator_tab_content") {
              ProfileGridTabContent(
                activeTab = uiState.activeTab,
                profile = profile,
                viewerUid = viewerUid,
                localSavedCount = 0,
                localLikedCount = 0,
                widthClass = metrics.widthClass,
                videos = uiState.videos,
                onOpenPost = onOpenPost,
              )
            }
          }

          if (showReportDialog) {
            ReportTargetDialog(
              targetTitle = "@${profile.username}",
              onSubmitReport = { reason, details ->
                onReportCreator(profile, reason, details)
                showReportDialog = false
              },
              onDismiss = { showReportDialog = false },
            )
          }
        }
      }
    }
  }
}
