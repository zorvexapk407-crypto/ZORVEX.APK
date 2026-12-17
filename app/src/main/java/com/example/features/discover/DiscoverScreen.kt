package com.example.features.discover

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.ui.resolveAdaptiveMetrics
import com.example.data.demo.DemoCreator
import com.example.data.demo.DemoHashtag
import com.example.data.demo.DemoTopic
import com.example.features.profile.ProfileLevelCalculator
import com.example.ui.components.AtmosphericBackdrop
import com.example.ui.components.LevelSymbolBadge
import com.example.ui.components.LiquidGlassSurface
import com.example.ui.components.SystemBatteryPill
import com.example.ui.components.ZorvexAvatar
import com.example.ui.components.ZorvexEmptyState
import com.example.ui.components.ZorvexGlassOutlinedButton
import com.example.ui.components.ZorvexMetallicVerifiedBadge
import com.example.ui.components.ZorvexSearchField
import com.example.ui.components.ZorvexSectionHeading
import com.example.ui.theme.ZorvexThemeTokens

@Composable
fun DiscoverScreen(
  uiState: DiscoverUiState,
  onQueryChange: (String) -> Unit,
  onSelectCategory: (String) -> Unit,
  onToggleFollowCreator: (String) -> Unit,
  bottomContentPadding: Dp = 0.dp,
  onOpenCreatorProfile: (String) -> Unit = {},
) {
  val colors = ZorvexThemeTokens.colors

  AtmosphericBackdrop(modifier = Modifier.fillMaxSize().testTag("discover_route_screen")) {
    BoxWithConstraints(
      modifier = Modifier.fillMaxSize().statusBarsPadding(),
      contentAlignment = Alignment.TopCenter,
    ) {
      val metrics = resolveAdaptiveMetrics(maxWidth, maxHeight)

      LazyColumn(
        modifier = Modifier.fillMaxSize().widthIn(max = metrics.maxContentWidth),
        contentPadding =
          PaddingValues(
            start = metrics.horizontalPadding,
            end = metrics.horizontalPadding,
            top = 16.dp,
            bottom = bottomContentPadding + 24.dp,
          ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        item(key = "discover_header") {
          Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = stringResource(id = R.string.discover_title),
                style = MaterialTheme.typography.displayMedium,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                SystemBatteryPill()
                Box(
                  modifier =
                    Modifier.clip(RoundedCornerShape(100.dp))
                      .background(colors.violetSoft.copy(alpha = 0.45f))
                      .border(1.dp, colors.violetGlow.copy(alpha = 0.5f), RoundedCornerShape(100.dp))
                      .padding(horizontal = 10.dp, vertical = 4.dp),
                ) {
                  Text(
                    text = stringResource(id = R.string.demo_preview_badge),
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.violetGlow,
                  )
                }
              }
            }

            ZorvexSearchField(
              query = uiState.query,
              onQueryChange = onQueryChange,
              placeholder = stringResource(id = R.string.discover_search_placeholder),
              fieldTag = "discover_search_field",
              clearTag = "discover_search_clear",
            )

            Text(
              text = stringResource(id = R.string.discover_demo_catalog_note),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }

        item(key = "discover_categories") {
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ZorvexSectionHeading(title = stringResource(id = R.string.discover_categories_heading))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              items(items = uiState.categories, key = { it }) { category ->
                val selected = category == uiState.selectedCategory
                FilterChip(
                  selected = selected,
                  onClick = { onSelectCategory(category) },
                  label = { Text(text = category, style = MaterialTheme.typography.labelLarge) },
                  colors =
                    FilterChipDefaults.filterChipColors(
                      selectedContainerColor = colors.violetSoft.copy(alpha = 0.55f),
                      selectedLabelColor = colors.cyanGlow,
                      containerColor = colors.glassFill.copy(alpha = 0.55f),
                      labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    ),
                  modifier = Modifier.minimumInteractiveComponentSize().testTag("discover_cat_$category"),
                )
              }
            }
          }
        }

        if (uiState.isSearchActive) {
          item(key = "search_results_heading") {
            ZorvexSectionHeading(title = stringResource(id = R.string.discover_search_results_heading))
          }

          if (!uiState.hasAnyMatches) {
            item(key = "search_empty") {
              ZorvexEmptyState(
                title = stringResource(id = R.string.discover_search_empty_title),
                subtitle = stringResource(id = R.string.discover_search_empty_subtitle),
                icon = Icons.Filled.SearchOff,
              )
            }
          } else {
            items(items = uiState.filteredCreators, key = { "match_creator_${it.id}" }) { creator ->
              DiscoverCreatorRow(
                creator = creator,
                onToggleFollow = { onToggleFollowCreator(creator.id) },
                onClick = { if (creator.uid.isNotBlank()) onOpenCreatorProfile(creator.uid) },
              )
            }
            items(items = uiState.filteredPosts, key = { "match_post_${it.id}" }) { post ->
              LiquidGlassSurface(
                modifier =
                  Modifier.fillMaxWidth()
                    .clickable(enabled = post.ownerUid.isNotBlank()) {
                      onOpenCreatorProfile(post.ownerUid)
                    },
              ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                  Text(
                    text = "${post.creatorDisplayName} (@${post.creatorUsername}) • ${post.previewBadge}",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.cyanGlow,
                  )
                  Text(
                    text = post.caption,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
              }
            }
          }
        } else {
          if (uiState.filteredHashtags.isNotEmpty()) {
            item(key = "hashtags_section") {
              Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ZorvexSectionHeading(title = stringResource(id = R.string.discover_trending_hashtags_heading))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                  items(items = uiState.filteredHashtags, key = { it.tag }) { hashtag ->
                    DiscoverHashtagCard(
                      hashtag = hashtag,
                      onClick = { onQueryChange(hashtag.tag) },
                    )
                  }
                }
              }
            }
          }

          if (uiState.filteredTopics.isNotEmpty()) {
            item(key = "topics_heading") {
              ZorvexSectionHeading(title = stringResource(id = R.string.discover_popular_topics_heading))
            }
            items(items = uiState.filteredTopics, key = { it.title }) { topic ->
              DiscoverTopicCard(
                topic = topic,
                onClick = { onQueryChange(topic.category) },
              )
            }
          }

          if (uiState.filteredCreators.isNotEmpty()) {
            item(key = "creators_heading") {
              ZorvexSectionHeading(title = stringResource(id = R.string.discover_suggested_creators_heading))
            }
            items(items = uiState.filteredCreators, key = { it.id }) { creator ->
              DiscoverCreatorRow(
                creator = creator,
                onToggleFollow = { onToggleFollowCreator(creator.id) },
                onClick = { if (creator.uid.isNotBlank()) onOpenCreatorProfile(creator.uid) },
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun DiscoverHashtagCard(
  hashtag: DemoHashtag,
  onClick: () -> Unit,
) {
  val colors = ZorvexThemeTokens.colors
  LiquidGlassSurface(
    shape = RoundedCornerShape(18.dp),
    modifier =
      Modifier.width(196.dp)
        .minimumInteractiveComponentSize()
        .clickable(onClick = onClick)
        .testTag("discover_hashtag_${hashtag.tag}"),
  ) {
    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(
          imageVector = Icons.Filled.Tag,
          contentDescription = null,
          tint = colors.violetGlow,
          modifier = Modifier.size(16.dp),
        )
        Text(
          text = hashtag.tag,
          style = MaterialTheme.typography.titleSmall,
          color = colors.cyanGlow,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      Text(
        text = hashtag.previewSummary,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@Composable
private fun DiscoverTopicCard(
  topic: DemoTopic,
  onClick: () -> Unit,
) {
  val colors = ZorvexThemeTokens.colors
  LiquidGlassSurface(
    shape = RoundedCornerShape(18.dp),
    modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().clickable(onClick = onClick),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(16.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Icon(
        imageVector = Icons.Filled.AutoAwesome,
        contentDescription = null,
        tint = colors.crimsonGlow,
        modifier = Modifier.size(22.dp),
      )
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = topic.title,
          style = MaterialTheme.typography.titleSmall,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
          text = topic.subtitle,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
  }
}

@Composable
private fun DiscoverCreatorRow(
  creator: DemoCreator,
  onToggleFollow: () -> Unit,
  onClick: () -> Unit,
) {
  val colors = ZorvexThemeTokens.colors
  LiquidGlassSurface(
    shape = RoundedCornerShape(18.dp),
    modifier =
      Modifier.fillMaxWidth()
        .clickable(enabled = creator.uid.isNotBlank(), onClick = onClick)
        .testTag("discover_creator_${creator.id}"),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(14.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      ZorvexAvatar(
        displayName = creator.displayName,
        username = creator.username,
        imageUrl = creator.profileImageUrl,
        size = 44.dp,
      )
      Column(modifier = Modifier.weight(1f)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
          Text(
            text = creator.displayName,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
          )
          if (creator.verified) {
            ZorvexMetallicVerifiedBadge(size = 18.dp, showRibbons = false)
          }
          val lvl = ProfileLevelCalculator.evaluate(creator.followersCount, creator.likesCount).currentLevel
          LevelSymbolBadge(level = lvl, compact = true)
        }
        Text(
          text = "@${creator.username} • ${creator.specialty}",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      Spacer(modifier = Modifier.width(4.dp))
      ZorvexGlassOutlinedButton(
        text =
          stringResource(
            id = if (creator.isFollowing) R.string.home_following_action else R.string.home_follow_action,
          ),
        onClick = onToggleFollow,
        accentColor = if (creator.isFollowing) colors.cyanGlow else colors.violetGlow,
      )
    }
  }
}
