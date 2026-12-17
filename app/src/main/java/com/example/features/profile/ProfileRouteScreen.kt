package com.example.features.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PersonOff
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.ui.resolveAdaptiveMetrics
import com.example.domain.model.UserSessionState
import com.example.ui.components.AtmosphericBackdrop
import com.example.ui.components.LiquidGlassSurface
import com.example.ui.components.SystemBatteryPill
import com.example.ui.components.ZorvexEmptyState
import com.example.ui.components.ZorvexErrorState
import com.example.ui.components.ZorvexGlassOutlinedButton
import com.example.ui.components.ZorvexLoadingState
import com.example.ui.theme.ZorvexThemeTokens

import com.example.data.demo.DemoFeedPost

@Composable
fun ProfileRouteScreen(
  sessionState: UserSessionState.Authenticated,
  uiState: ProfileScreenUiState,
  loadState: ProfileLoadState = ProfileLoadState.Ready(sessionState.profile),
  localSavedCount: Int = 0,
  localLikedCount: Int = 0,
  onSelectTab: (ProfileTab) -> Unit,
  onEditProfile: () -> Unit,
  onOpenSettings: () -> Unit,
  onDismissSaveMessage: () -> Unit = {},
  bottomContentPadding: Dp = 0.dp,
  videos: List<DemoFeedPost> = emptyList(),
  savedPosts: List<DemoFeedPost> = emptyList(),
  likedPosts: List<DemoFeedPost> = emptyList(),
  liveFollowersCount: Long? = null,
  liveFollowingCount: Long? = null,
  liveLikesCount: Long? = null,
  onFollowersClick: () -> Unit = {},
  onFollowingClick: () -> Unit = {},
  onOpenPost: (DemoFeedPost) -> Unit = {},
  onPartnerClick: (String) -> Unit = {},
) {
  val colors = ZorvexThemeTokens.colors

  AtmosphericBackdrop(modifier = Modifier.fillMaxSize().testTag("profile_route_screen")) {
    BoxWithConstraints(
      modifier = Modifier.fillMaxSize().statusBarsPadding(),
      contentAlignment = Alignment.TopCenter,
    ) {
      val metrics = resolveAdaptiveMetrics(maxWidth, maxHeight)

      when (loadState) {
        is ProfileLoadState.Loading -> {
          Box(
            modifier = Modifier.fillMaxSize().widthIn(max = metrics.maxContentWidth).padding(24.dp),
            contentAlignment = Alignment.Center,
          ) {
            ZorvexLoadingState(
              message = stringResource(id = R.string.profile_loading_message),
              modifier = Modifier.testTag("profile_loading_state"),
            )
          }
        }

        is ProfileLoadState.Empty -> {
          Box(
            modifier = Modifier.fillMaxSize().widthIn(max = metrics.maxContentWidth).padding(24.dp),
            contentAlignment = Alignment.Center,
          ) {
            ZorvexEmptyState(
              title = stringResource(id = R.string.profile_empty_title),
              subtitle = stringResource(id = R.string.profile_empty_subtitle),
              icon = Icons.Filled.PersonOff,
              modifier = Modifier.testTag("profile_empty_state"),
            )
          }
        }

        is ProfileLoadState.Error -> {
          Box(
            modifier = Modifier.fillMaxSize().widthIn(max = metrics.maxContentWidth).padding(24.dp),
            contentAlignment = Alignment.Center,
          ) {
            ZorvexErrorState(
              message = loadState.message,
              modifier = Modifier.testTag("profile_error_state"),
            )
          }
        }

        is ProfileLoadState.Ready -> {
          val profile = loadState.profile
          val effectiveCountryCode =
            profile.countryCode.ifBlank { sessionState.privateAccount?.countryCode.orEmpty() }
          val countryOption =
            remember(effectiveCountryCode) { CountryThemeRegistry.findByCode(effectiveCountryCode) }
          val countryLabel =
            countryOption?.label
              ?: effectiveCountryCode.takeIf { it.isNotBlank() }
              ?: stringResource(id = R.string.profile_country_not_set)
          val effectiveFollowersForLevel =
            liveFollowersCount?.let { maxOf(profile.followersCount, it) } ?: profile.followersCount
          val effectiveLikesForLevel =
            liveLikesCount?.let { maxOf(profile.likesCount, it) } ?: profile.likesCount
          val levelProgress =
            remember(effectiveFollowersForLevel, effectiveLikesForLevel) {
              ProfileLevelCalculator.evaluate(
                followersCount = effectiveFollowersForLevel,
                likesCount = effectiveLikesForLevel,
              )
            }
          val isOwner = sessionState.account.uid == profile.uid

          LazyColumn(
            modifier =
              Modifier.fillMaxSize()
                .widthIn(max = metrics.maxContentWidth)
                .testTag("profile_lazy_list"),
            contentPadding =
              PaddingValues(
                start = metrics.horizontalPadding,
                end = metrics.horizontalPadding,
                top = 14.dp,
                bottom = bottomContentPadding + 24.dp,
              ),
            verticalArrangement = Arrangement.spacedBy(16.dp),
          ) {
            item(key = "profile_top_bar") {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Row(
                  modifier =
                    Modifier.clip(RoundedCornerShape(100.dp))
                      .background(colors.glassFill)
                      .border(1.dp, colors.hairlineBorder, RoundedCornerShape(100.dp))
                      .padding(horizontal = 12.dp, vertical = 6.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(colors.statusSuccess))
                  Text(
                    text = stringResource(id = R.string.profile_account_badge),
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.statusSuccess,
                  )
                }

                Row(
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  SystemBatteryPill()
                  IconButton(
                    onClick = onOpenSettings,
                    modifier =
                      Modifier.minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .background(colors.glassFill)
                        .border(1.dp, colors.hairlineBorder, CircleShape)
                        .testTag("profile_settings_button"),
                  ) {
                    Icon(
                      imageVector = Icons.Filled.Settings,
                      contentDescription = stringResource(id = R.string.profile_settings_cd),
                      tint = MaterialTheme.colorScheme.onSurface,
                    )
                  }
                }
              }
            }

            if (uiState.editor.saveSuccessMessage != null) {
              item(key = "profile_save_banner") {
                LiquidGlassSurface(modifier = Modifier.fillMaxWidth().testTag("profile_save_success_banner")) {
                  Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Text(
                      text = uiState.editor.saveSuccessMessage,
                      style = MaterialTheme.typography.bodySmall,
                      color = colors.statusSuccess,
                      modifier = Modifier.weight(1f),
                    )
                    ZorvexGlassOutlinedButton(
                      text = stringResource(id = R.string.home_comments_close),
                      onClick = onDismissSaveMessage,
                      accentColor = colors.statusSuccess,
                    )
                  }
                }
              }
            }

            item(key = "profile_holographic_card") {
              HolographicProfileCard(
                profile = profile,
                countryLabel = countryLabel,
                countryOption = countryOption,
                followersCountOverride = liveFollowersCount?.let { maxOf(profile.followersCount, it) },
                followingCountOverride = liveFollowingCount?.let { maxOf(profile.followingCount, it) },
                likesCountOverride = liveLikesCount?.let { maxOf(profile.likesCount, it) },
                onFollowersClick = onFollowersClick,
                onFollowingClick = onFollowingClick,
                onPartnerClick = onPartnerClick,
              )
            }

            if (isOwner) {
              item(key = "profile_edit_action") {
                ZorvexGlassOutlinedButton(
                  text = stringResource(id = R.string.profile_edit_action),
                  icon = Icons.Filled.Edit,
                  onClick = onEditProfile,
                  accentColor = colors.cyanGlow,
                  modifier = Modifier.fillMaxWidth().testTag("edit_profile_button"),
                )
              }
            }

            item(key = "profile_level_card") {
              ProfileLevelCard(progress = levelProgress)
            }

            item(key = "profile_verification_foundation") {
              ProfileVerificationFoundationCard(
                profile = profile,
                countryOption = countryOption,
                countryLabel = countryLabel,
              )
            }

            item(key = "profile_privacy_summary") {
              ProfilePrivacySummaryChips(profile = profile)
            }

            item(key = "profile_tabs") {
              ProfileTabSelector(
                activeTab = uiState.activeTab,
                onSelectTab = onSelectTab,
              )
            }

            item(key = "profile_tab_content") {
              ProfileGridTabContent(
                activeTab = uiState.activeTab,
                profile = profile,
                viewerUid = sessionState.account.uid,
                localSavedCount = localSavedCount,
                localLikedCount = localLikedCount,
                widthClass = metrics.widthClass,
                videos = videos,
                savedPosts = savedPosts,
                likedPosts = likedPosts,
                onOpenPost = onOpenPost,
              )
            }
          }
        }
      }
    }
  }
}
