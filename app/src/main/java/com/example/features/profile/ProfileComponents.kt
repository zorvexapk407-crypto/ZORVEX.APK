package com.example.features.profile

import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.scale
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.core.ui.ZorvexWidthClass
import com.example.data.demo.DemoFeedPost
import com.example.domain.model.CollectionVisibility
import com.example.domain.model.FollowerListVisibility
import com.example.domain.model.ProfileVisibility
import com.example.domain.model.PublicUserProfile
import com.example.domain.model.RelationshipStatusKind
import com.example.ui.components.LevelSymbolBadge
import com.example.ui.components.LiquidGlassSurface
import com.example.ui.components.ZorvexAvatar
import com.example.ui.components.ZorvexEmptyState
import com.example.ui.components.ZorvexMetallicVerifiedBadge
import com.example.ui.theme.ZorvexThemeTokens
import com.google.firebase.Timestamp
import java.text.SimpleDateFormat
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HolographicProfileCard(
  profile: PublicUserProfile,
  countryLabel: String,
  countryOption: CountryOption?,
  modifier: Modifier = Modifier,
  isPreviewMode: Boolean = false,
  followersCountOverride: Long? = null,
  followingCountOverride: Long? = null,
  likesCountOverride: Long? = null,
  onFollowersClick: (() -> Unit)? = null,
  onFollowingClick: (() -> Unit)? = null,
  onPartnerClick: ((String) -> Unit)? = null,
) {
  val colors = ZorvexThemeTokens.colors
  val cardShape = RoundedCornerShape(26.dp)
  val flagAccents = countryOption?.flagAccents.orEmpty()
  val profileAnim = rememberInfiniteTransition(label = "profile_identity_anim")
  val avatarRingAngle by
    profileAnim.animateFloat(
      initialValue = 0f,
      targetValue = 360f,
      animationSpec = infiniteRepeatable(tween(6400, easing = LinearEasing)),
      label = "avatar_ring_angle",
    )
  val nameShimmerShift by
    profileAnim.animateFloat(
      initialValue = -220f,
      targetValue = 680f,
      animationSpec = infiniteRepeatable(tween(3000, easing = LinearEasing)),
      label = "name_shimmer_shift",
    )
  val namePulseScale by
    profileAnim.animateFloat(
      initialValue = 0.985f,
      targetValue = 1.025f,
      animationSpec = infiniteRepeatable(tween(1900, easing = FastOutSlowInEasing), RepeatMode.Reverse),
      label = "name_pulse_scale",
    )
  val nameHighlightAlpha by
    profileAnim.animateFloat(
      initialValue = 0.35f,
      targetValue = 0.90f,
      animationSpec = infiniteRepeatable(tween(1600, easing = FastOutSlowInEasing), RepeatMode.Reverse),
      label = "name_highlight_alpha",
    )
  val chromeBorder =
    Brush.linearGradient(
      colors =
        listOf(
          colors.glassHighlight,
          colors.cyanGlow.copy(alpha = 0.58f),
          colors.violetGlow.copy(alpha = 0.52f),
          colors.crimsonGlow.copy(alpha = 0.36f),
          colors.hairlineBorder,
        ),
    )

  Surface(
    modifier = modifier.fillMaxWidth().testTag("holographic_profile_card"),
    shape = cardShape,
    color = Color.Transparent,
    border = BorderStroke(1.2.dp, chromeBorder),
    shadowElevation = if (colors.isDark) 20.dp else 10.dp,
  ) {
    Box(
      modifier =
        Modifier.fillMaxWidth()
          .background(
            Brush.linearGradient(
              colors =
                if (colors.isDark) {
                  listOf(
                    colors.glassFill.copy(alpha = 0.90f),
                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.86f),
                    colors.deepVoid.copy(alpha = 0.94f),
                  )
                } else {
                  listOf(
                    colors.glassFill.copy(alpha = 0.96f),
                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.88f),
                    colors.deepVoid.copy(alpha = 0.85f),
                  )
                },
            ),
          )
          .drawWithContent {
            drawContent()
            drawLine(
              brush =
                Brush.horizontalGradient(
                  listOf(
                    Color.Transparent,
                    colors.chromeLight.copy(alpha = 0.38f),
                    colors.cyanGlow.copy(alpha = 0.34f),
                    colors.violetGlow.copy(alpha = 0.28f),
                    Color.Transparent,
                  ),
                ),
              start = Offset(size.width * 0.08f, 2f),
              end = Offset(size.width * 0.92f, 2f),
              strokeWidth = 2.5f,
            )
          },
    ) {
      // Softly blurred user avatar ambient backdrop inside the holographic glass card (does not replace foreground avatar)
      if (profile.profileImageUrl.isNotBlank()) {
        val blurModifier =
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Modifier.matchParentSize().alpha(if (colors.isDark) 0.24f else 0.16f).blur(26.dp)
          } else {
            Modifier.matchParentSize().alpha(if (colors.isDark) 0.14f else 0.09f)
          }
        AsyncImage(
          model = profile.profileImageUrl,
          contentDescription = null,
          contentScale = ContentScale.Crop,
          modifier = blurModifier,
        )
      }

      // Holographic refraction sheen overlay
      Box(
        modifier =
          Modifier.matchParentSize()
            .background(
              Brush.radialGradient(
                colors =
                  listOf(
                    colors.violetSoft.copy(alpha = 0.35f),
                    colors.cyanSoft.copy(alpha = 0.18f),
                    colors.crimsonSoft.copy(alpha = 0.14f),
                    Color.Transparent,
                  ),
              ),
            ),
      )

      Column(modifier = Modifier.fillMaxWidth()) {
        // Cover photo banner
        Box(
          modifier =
            Modifier.fillMaxWidth()
              .height(112.dp)
              .background(
                Brush.linearGradient(
                  colors =
                    listOf(
                      colors.violetSoft.copy(alpha = 0.85f),
                      colors.cyanSoft.copy(alpha = 0.7f),
                      colors.crimsonSoft.copy(alpha = 0.55f),
                    ),
                ),
              ),
        ) {
          if (profile.coverImageUrl.isNotBlank()) {
            AsyncImage(
              model = profile.coverImageUrl,
              contentDescription =
                stringResource(
                  id = R.string.profile_cover_cd,
                  profile.displayName.ifBlank { profile.username },
                ),
              contentScale = ContentScale.Crop,
              modifier = Modifier.fillMaxSize().testTag("profile_cover_image"),
            )
          }
          // Atmospheric fade from cover into holographic glass body
          Box(
            modifier =
              Modifier.fillMaxSize()
                .background(
                  Brush.verticalGradient(
                    colors =
                      listOf(
                        Color.Transparent,
                        colors.deepVoid.copy(alpha = if (colors.isDark) 0.72f else 0.35f),
                      ),
                  ),
                ),
          )

          Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            if (isPreviewMode) {
              ProfileGlassTag(
                label = stringResource(id = R.string.profile_preview_badge),
                accentColor = colors.cyanGlow,
              )
            } else {
              val visibilityLabel =
                when (profile.resolvedProfileVisibility()) {
                  ProfileVisibility.PUBLIC -> stringResource(id = R.string.profile_privacy_public)
                  ProfileVisibility.PRIVATE -> stringResource(id = R.string.profile_privacy_private)
                }
              ProfileGlassTag(
                label = visibilityLabel.uppercase(Locale.US),
                accentColor =
                  if (profile.resolvedProfileVisibility() == ProfileVisibility.PUBLIC) {
                    colors.cyanGlow
                  } else {
                    colors.crimsonGlow
                  },
              )
            }

            if (countryOption != null || profile.countryCode.isNotBlank()) {
              ProfileCountryChip(
                label = countryLabel,
                accents = flagAccents,
                flagEmoji = countryOption?.flagEmoji ?: countryFlagEmoji(profile.countryCode),
              )
            }
          }
        }

        // Foreground Identity Content
        Column(
          modifier =
            Modifier.fillMaxWidth()
              .padding(horizontal = 20.dp)
              .padding(top = 12.dp, bottom = 20.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
        ) {
          Box(
            modifier = Modifier.size(100.dp),
            contentAlignment = Alignment.Center,
          ) {
            // Continuously rotating holographic halo ring around DP
            Box(
              modifier =
                Modifier.size(100.dp)
                  .graphicsLayer { rotationZ = avatarRingAngle }
                  .clip(CircleShape)
                  .background(
                    Brush.sweepGradient(
                      listOf(
                        colors.cyanGlow,
                        colors.violetGlow,
                        colors.crimsonGlow,
                        colors.chromeLight,
                        colors.cyanGlow,
                      ),
                    ),
                  ),
            )
            Box(
              modifier =
                Modifier.size(93.dp)
                  .clip(CircleShape)
                  .background(colors.deepVoid),
              contentAlignment = Alignment.Center,
            ) {
              ZorvexAvatar(
                displayName = profile.displayName,
                username = profile.username,
                imageUrl = profile.profileImageUrl,
                size = 88.dp,
                modifier = Modifier.testTag("profile_foreground_avatar"),
              )
            }
          }

          Spacer(modifier = Modifier.height(12.dp))

          val baseNameColor = MaterialTheme.colorScheme.onSurface
          val shimmerNameBrush =
            Brush.linearGradient(
              colors =
                listOf(
                  baseNameColor,
                  colors.cyanGlow,
                  if (colors.isDark) colors.chromeLight else colors.violetGlow,
                  colors.crimsonGlow,
                  baseNameColor,
                ),
              start = Offset(nameShimmerShift, 0f),
              end = Offset(nameShimmerShift + 260f, 64f),
            )

          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              modifier =
                Modifier.graphicsLayer {
                  scaleX = namePulseScale
                  scaleY = namePulseScale
                },
            ) {
              Icon(
                imageVector = Icons.Filled.AutoAwesome,
                contentDescription = null,
                tint = colors.cyanGlow.copy(alpha = nameHighlightAlpha),
                modifier = Modifier.size(16.dp),
              )
              Text(
                text = profile.displayName.ifBlank { profile.username },
                style = MaterialTheme.typography.headlineMedium.copy(brush = shimmerNameBrush),
                textAlign = TextAlign.Center,
                modifier = Modifier.testTag("profile_display_name"),
              )
            }
            // Verified badge renders ONLY when authoritative backend flag profile.verified == true
            if (profile.verified) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.testTag("profile_verified_badge"),
              ) {
                ZorvexMetallicVerifiedBadge(size = 24.dp, showRibbons = true)
                ProfileCountryVerifiedBadge(countryOption = countryOption)
              }
            }
          }

          Spacer(modifier = Modifier.height(3.dp))

          Text(
            text = "@${profile.username}",
            style = MaterialTheme.typography.labelLarge,
            color = colors.cyanGlow.copy(alpha = 0.72f + (nameHighlightAlpha * 0.28f)),
            modifier = Modifier.testTag("profile_username_text"),
          )

          val memberSince = formatMemberSince(profile.createdAt)
          if (memberSince != null) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
              text = stringResource(id = R.string.profile_member_since, memberSince),
              style = MaterialTheme.typography.labelSmall,
              color = colors.textMuted,
              modifier = Modifier.testTag("profile_created_at"),
            )
          }

          if (profile.bio.isNotBlank()) {
            Spacer(modifier = Modifier.height(10.dp))
            Text(
              text = profile.bio,
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              textAlign = TextAlign.Center,
              modifier = Modifier.testTag("profile_bio_text"),
            )
          }

          if (profile.resolvedRelationshipStatus() != RelationshipStatusKind.NONE) {
            Spacer(modifier = Modifier.height(10.dp))
            AnimatedRelationshipPill(
              profile = profile,
              onPartnerClick = onPartnerClick,
            )
          }

          Spacer(modifier = Modifier.height(16.dp))

          ProfileStatsRow(
            followersCount = followersCountOverride ?: profile.followersCount,
            followingCount = followingCountOverride ?: profile.followingCount,
            likesCount = likesCountOverride ?: profile.likesCount,
            onFollowersClick = onFollowersClick,
            onFollowingClick = onFollowingClick,
          )
        }
      }
    }
  }
}

@Composable
fun ProfileStatsRow(
  followersCount: Long,
  followingCount: Long,
  likesCount: Long,
  modifier: Modifier = Modifier,
  onFollowersClick: (() -> Unit)? = null,
  onFollowingClick: (() -> Unit)? = null,
) {
  val colors = ZorvexThemeTokens.colors
  Row(
    modifier =
      modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(16.dp))
        .background(colors.glassFill.copy(alpha = 0.55f))
        .border(1.dp, colors.hairlineBorder, RoundedCornerShape(16.dp))
        .padding(vertical = 12.dp, horizontal = 8.dp)
        .testTag("profile_stats_row"),
    horizontalArrangement = Arrangement.SpaceEvenly,
  ) {
    ProfileStatColumn(
      label = stringResource(id = R.string.profile_followers_label),
      value = formatCompactCount(followersCount),
      tag = "profile_stat_followers",
      onClick = onFollowersClick,
    )
    ProfileStatColumn(
      label = stringResource(id = R.string.profile_following_label),
      value = formatCompactCount(followingCount),
      tag = "profile_stat_following",
      onClick = onFollowingClick,
    )
    ProfileStatColumn(
      label = stringResource(id = R.string.profile_likes_label),
      value = formatCompactCount(likesCount),
      tag = "profile_stat_likes",
      onClick = null,
    )
  }
}

@Composable
private fun ProfileStatColumn(
  label: String,
  value: String,
  tag: String,
  onClick: (() -> Unit)?,
) {
  Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    modifier =
      Modifier.clip(RoundedCornerShape(12.dp))
        .let { base ->
          if (onClick != null) {
            base.minimumInteractiveComponentSize().clickable(onClick = onClick).padding(horizontal = 10.dp, vertical = 4.dp)
          } else {
            base.padding(horizontal = 10.dp, vertical = 4.dp)
          }
        }
        .testTag(tag),
  ) {
    Text(
      text = value,
      style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
      color = MaterialTheme.colorScheme.onSurface,
    )
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall,
      color = ZorvexThemeTokens.colors.textMuted,
    )
  }
}

@Composable
fun ProfileCountryVerifiedBadge(
  countryOption: CountryOption?,
  modifier: Modifier = Modifier,
) {
  val colors = ZorvexThemeTokens.colors
  val accents =
    countryOption?.flagAccents?.takeIf { it.isNotEmpty() }
      ?: listOf(colors.cyanGlow, colors.violetGlow, colors.crimsonGlow)

  Row(
    modifier =
      modifier
        .clip(RoundedCornerShape(100.dp))
        .background(
          Brush.horizontalGradient(
            colors = accents.map { it.copy(alpha = 0.24f) },
          ),
        )
        .border(1.dp, colors.cyanGlow.copy(alpha = 0.72f), RoundedCornerShape(100.dp))
        .padding(horizontal = 9.dp, vertical = 4.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(5.dp),
  ) {
    Icon(
      imageVector = Icons.Filled.Verified,
      contentDescription = stringResource(id = R.string.profile_verified_cd),
      tint = colors.cyanGlow,
      modifier = Modifier.size(15.dp),
    )
    Text(
      text = stringResource(id = R.string.profile_verified_badge_label),
      style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
      color = MaterialTheme.colorScheme.onSurface,
    )
    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
      accents.forEach { tint ->
        Box(
          modifier =
            Modifier.size(width = 4.dp, height = 10.dp)
              .clip(RoundedCornerShape(2.dp))
              .background(tint),
        )
      }
    }
  }
}

@Composable
fun ProfileLevelCard(
  progress: ProfileLevelProgress,
  modifier: Modifier = Modifier,
) {
  val colors = ZorvexThemeTokens.colors
  LiquidGlassSurface(modifier = modifier.fillMaxWidth().testTag("profile_level_card")) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(18.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Box(
            modifier =
              Modifier.size(32.dp)
                .clip(CircleShape)
                .background(colors.violetSoft)
                .border(1.dp, colors.violetGlow.copy(alpha = 0.6f), CircleShape),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = Icons.Filled.AutoAwesome,
              contentDescription = null,
              tint = colors.cyanGlow,
              modifier = Modifier.size(18.dp),
            )
          }
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = stringResource(id = R.string.profile_level_badge, progress.currentLevel, progress.currentTitle),
              style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
              color = MaterialTheme.colorScheme.onSurface,
              modifier = Modifier.testTag("profile_level_title"),
            )
            Text(
              text =
                if (progress.nextLevel != null) {
                  stringResource(
                    id = R.string.profile_level_next_target,
                    progress.nextLevel,
                    progress.nextFollowersTarget,
                    progress.nextLikesTarget,
                  )
                } else {
                  stringResource(id = R.string.profile_level_max_reached)
                },
              style = MaterialTheme.typography.bodySmall,
              color = colors.textMuted,
              modifier = Modifier.testTag("profile_level_next_target"),
            )
          }
          LevelSymbolBadge(level = progress.currentLevel, compact = true)
        }
      }

      LinearProgressIndicator(
        progress = { progress.overallProgress },
        modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(100.dp)),
        color = colors.cyanGlow,
        trackColor = colors.hairlineBorder,
        strokeCap = StrokeCap.Round,
      )

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text(
          text = "${formatCompactCount(progress.followersCount)} / ${formatCompactCount(progress.nextFollowersTarget)} ${stringResource(id = R.string.profile_followers_label)}",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
          text = "${formatCompactCount(progress.likesCount)} / ${formatCompactCount(progress.nextLikesTarget)} ${stringResource(id = R.string.profile_likes_label)}",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      Text(
        text = stringResource(id = R.string.profile_level_readonly_note),
        style = MaterialTheme.typography.labelSmall,
        color = colors.textMuted,
      )
    }
  }
}

@Composable
fun ProfileVerificationFoundationCard(
  profile: PublicUserProfile,
  countryOption: CountryOption?,
  countryLabel: String,
  modifier: Modifier = Modifier,
) {
  val colors = ZorvexThemeTokens.colors
  LiquidGlassSurface(modifier = modifier.fillMaxWidth().testTag("profile_verification_card")) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(18.dp),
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
        ) {
          if (profile.verified) {
            ZorvexMetallicVerifiedBadge(size = 24.dp, showRibbons = true)
          } else {
            Icon(
              imageVector = Icons.Filled.Shield,
              contentDescription = null,
              tint = colors.violetGlow,
              modifier = Modifier.size(20.dp),
            )
          }
          Text(
            text =
              if (profile.verified) {
                stringResource(id = R.string.profile_verified_badge_label)
              } else {
                stringResource(id = R.string.profile_unverified_badge_label)
              },
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.testTag("profile_verification_status_label"),
          )
        }
        ProfileCountryChip(
          label = countryLabel,
          accents = countryOption?.flagAccents.orEmpty(),
          flagEmoji = countryOption?.flagEmoji ?: countryFlagEmoji(profile.countryCode),
        )
      }

      Text(
        text = stringResource(id = R.string.profile_verification_disclaimer),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfilePrivacySummaryChips(
  profile: PublicUserProfile,
  modifier: Modifier = Modifier,
) {
  val colors = ZorvexThemeTokens.colors
  FlowRow(
    modifier = modifier.fillMaxWidth().testTag("profile_privacy_summary"),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    val profileVis =
      when (profile.resolvedProfileVisibility()) {
        ProfileVisibility.PUBLIC -> stringResource(id = R.string.profile_privacy_public)
        ProfileVisibility.PRIVATE -> stringResource(id = R.string.profile_privacy_private)
      }
    val followersVis =
      when (profile.resolvedFollowerListVisibility()) {
        FollowerListVisibility.PUBLIC -> stringResource(id = R.string.profile_privacy_public)
        FollowerListVisibility.FOLLOWERS -> stringResource(id = R.string.profile_privacy_followers)
        FollowerListVisibility.PRIVATE -> stringResource(id = R.string.profile_privacy_private)
      }
    val savedVis =
      when (profile.resolvedSavedContentVisibility()) {
        CollectionVisibility.PUBLIC -> stringResource(id = R.string.profile_privacy_public)
        CollectionVisibility.PRIVATE -> stringResource(id = R.string.profile_privacy_private)
      }
    val likedVis =
      when (profile.resolvedLikedContentVisibility()) {
        CollectionVisibility.PUBLIC -> stringResource(id = R.string.profile_privacy_public)
        CollectionVisibility.PRIVATE -> stringResource(id = R.string.profile_privacy_private)
      }

    PrivacyPill(
      icon = if (profile.resolvedProfileVisibility() == ProfileVisibility.PUBLIC) Icons.Filled.Public else Icons.Filled.Lock,
      text = "${stringResource(id = R.string.profile_visibility_label)}: $profileVis",
      accent = colors.cyanGlow,
    )
    PrivacyPill(
      icon = Icons.Filled.Group,
      text = "${stringResource(id = R.string.profile_follower_list_visibility_label)}: $followersVis",
      accent = colors.violetGlow,
    )
    PrivacyPill(
      icon = Icons.Filled.BookmarkBorder,
      text = "${stringResource(id = R.string.profile_saved_visibility_label)}: $savedVis",
      accent = colors.violetGlow,
    )
    PrivacyPill(
      icon = Icons.Filled.FavoriteBorder,
      text = "${stringResource(id = R.string.profile_liked_visibility_label)}: $likedVis",
      accent = colors.crimsonGlow,
    )
  }
}

@Composable
private fun PrivacyPill(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  text: String,
  accent: Color,
) {
  val colors = ZorvexThemeTokens.colors
  Row(
    modifier =
      Modifier.clip(RoundedCornerShape(100.dp))
        .background(colors.glassFill.copy(alpha = 0.7f))
        .border(1.dp, accent.copy(alpha = 0.4f), RoundedCornerShape(100.dp))
        .padding(horizontal = 10.dp, vertical = 6.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(5.dp),
  ) {
    Icon(
      imageVector = icon,
      contentDescription = null,
      tint = accent,
      modifier = Modifier.size(14.dp),
    )
    Text(
      text = text,
      style = MaterialTheme.typography.labelSmall,
      color = MaterialTheme.colorScheme.onSurface,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

@Composable
fun ProfileTabSelector(
  activeTab: ProfileTab,
  onSelectTab: (ProfileTab) -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = ZorvexThemeTokens.colors
  Row(
    modifier =
      modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(18.dp))
        .background(colors.glassFill.copy(alpha = 0.65f))
        .border(1.dp, colors.hairlineBorder, RoundedCornerShape(18.dp))
        .padding(4.dp),
    horizontalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    ProfileTabChip(
      label = stringResource(id = R.string.profile_tab_videos),
      selected = activeTab == ProfileTab.VIDEOS,
      onClick = { onSelectTab(ProfileTab.VIDEOS) },
      modifier = Modifier.weight(1f).testTag("profile_tab_videos"),
    )
    ProfileTabChip(
      label = stringResource(id = R.string.profile_tab_saved),
      selected = activeTab == ProfileTab.SAVED,
      onClick = { onSelectTab(ProfileTab.SAVED) },
      modifier = Modifier.weight(1f).testTag("profile_tab_saved"),
    )
    ProfileTabChip(
      label = stringResource(id = R.string.profile_tab_liked),
      selected = activeTab == ProfileTab.LIKED,
      onClick = { onSelectTab(ProfileTab.LIKED) },
      modifier = Modifier.weight(1f).testTag("profile_tab_liked"),
    )
  }
}

@Composable
private fun ProfileTabChip(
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
        .padding(vertical = 10.dp),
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

@Composable
fun ProfileGridTabContent(
  activeTab: ProfileTab,
  profile: PublicUserProfile,
  viewerUid: String,
  localSavedCount: Int,
  localLikedCount: Int,
  widthClass: ZorvexWidthClass,
  videos: List<DemoFeedPost> = emptyList(),
  savedPosts: List<DemoFeedPost> = emptyList(),
  likedPosts: List<DemoFeedPost> = emptyList(),
  onOpenPost: (DemoFeedPost) -> Unit = {},
) {
  val isOwner = viewerUid.isNotBlank() && viewerUid == profile.uid
  val columns = if (widthClass == ZorvexWidthClass.Expanded) 3 else 2

  when (activeTab) {
    ProfileTab.VIDEOS -> {
      if (videos.isNotEmpty()) {
        ProfilePostGrid(
          posts = videos,
          columns = columns,
          accent = ZorvexThemeTokens.colors.cyanGlow,
          onOpenPost = onOpenPost,
          gridTag = "profile_videos_grid",
        )
      } else {
        ZorvexEmptyState(
          title = stringResource(id = R.string.profile_videos_empty_title),
          subtitle = stringResource(id = R.string.profile_videos_empty_subtitle),
          icon = Icons.Filled.VideoLibrary,
          modifier = Modifier.testTag("profile_videos_empty_state"),
        )
      }
    }

    ProfileTab.SAVED -> {
      val canViewSaved =
        isOwner || profile.resolvedSavedContentVisibility() == CollectionVisibility.PUBLIC
      if (!canViewSaved) {
        ZorvexEmptyState(
          title = stringResource(id = R.string.profile_collection_restricted_title),
          subtitle = stringResource(id = R.string.profile_collection_restricted_desc),
          icon = Icons.Filled.Lock,
          modifier = Modifier.testTag("profile_saved_restricted_state"),
        )
      } else {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
          if (isOwner && profile.resolvedSavedContentVisibility() == CollectionVisibility.PRIVATE) {
            ProfileGlassTag(
              label = stringResource(id = R.string.profile_collection_private_badge),
              accentColor = ZorvexThemeTokens.colors.violetGlow,
            )
          }
          if (savedPosts.isNotEmpty()) {
            ProfilePostGrid(
              posts = savedPosts,
              columns = columns,
              accent = ZorvexThemeTokens.colors.violetGlow,
              onOpenPost = onOpenPost,
              gridTag = "profile_saved_grid",
            )
          } else if (localSavedCount > 0) {
            SessionCollectionPreviewGrid(
              count = localSavedCount,
              columns = columns,
              accent = ZorvexThemeTokens.colors.violetGlow,
              labelPrefix = stringResource(id = R.string.profile_tab_saved),
              note = stringResource(id = R.string.profile_saved_preview_note, localSavedCount),
            )
          } else {
            ZorvexEmptyState(
              title = stringResource(id = R.string.profile_saved_empty_title),
              subtitle = stringResource(id = R.string.profile_saved_empty_subtitle),
              icon = Icons.Filled.BookmarkBorder,
              modifier = Modifier.testTag("profile_saved_empty_state"),
            )
          }
        }
      }
    }

    ProfileTab.LIKED -> {
      val canViewLiked =
        isOwner || profile.resolvedLikedContentVisibility() == CollectionVisibility.PUBLIC
      if (!canViewLiked) {
        ZorvexEmptyState(
          title = stringResource(id = R.string.profile_collection_restricted_title),
          subtitle = stringResource(id = R.string.profile_collection_restricted_desc),
          icon = Icons.Filled.Lock,
          modifier = Modifier.testTag("profile_liked_restricted_state"),
        )
      } else {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
          if (isOwner && profile.resolvedLikedContentVisibility() == CollectionVisibility.PRIVATE) {
            ProfileGlassTag(
              label = stringResource(id = R.string.profile_collection_private_badge),
              accentColor = ZorvexThemeTokens.colors.crimsonGlow,
            )
          }
          if (likedPosts.isNotEmpty()) {
            ProfilePostGrid(
              posts = likedPosts,
              columns = columns,
              accent = ZorvexThemeTokens.colors.crimsonGlow,
              onOpenPost = onOpenPost,
              gridTag = "profile_liked_grid",
            )
          } else if (localLikedCount > 0) {
            SessionCollectionPreviewGrid(
              count = localLikedCount,
              columns = columns,
              accent = ZorvexThemeTokens.colors.crimsonGlow,
              labelPrefix = stringResource(id = R.string.profile_tab_liked),
              note = stringResource(id = R.string.profile_liked_preview_note, localLikedCount),
            )
          } else {
            ZorvexEmptyState(
              title = stringResource(id = R.string.profile_liked_empty_title),
              subtitle = stringResource(id = R.string.profile_liked_empty_subtitle),
              icon = Icons.Filled.FavoriteBorder,
              modifier = Modifier.testTag("profile_liked_empty_state"),
            )
          }
        }
      }
    }
  }
}

@Composable
private fun ProfilePostGrid(
  posts: List<DemoFeedPost>,
  columns: Int,
  accent: Color,
  onOpenPost: (DemoFeedPost) -> Unit,
  gridTag: String,
) {
  val rows = posts.chunked(columns)
  Column(
    modifier = Modifier.fillMaxWidth().testTag(gridTag),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    rows.forEach { rowItems ->
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        rowItems.forEach { post ->
          Box(
            modifier =
              Modifier.weight(1f)
                .aspectRatio(0.76f)
                .clip(RoundedCornerShape(16.dp))
                .background(
                  Brush.verticalGradient(
                    listOf(
                      accent.copy(alpha = 0.28f),
                      MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.92f),
                    ),
                  ),
                )
                .border(1.dp, accent.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
                .clickable { onOpenPost(post) }
                .padding(12.dp)
                .testTag("profile_post_tile_${post.id}"),
          ) {
            Column(
              modifier = Modifier.fillMaxSize(),
              verticalArrangement = Arrangement.SpaceBetween,
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                ProfileGlassTag(
                  label = post.durationLabel,
                  accentColor = accent,
                )
                if (post.aiGenerated) {
                  ProfileGlassTag(label = "AI", accentColor = ZorvexThemeTokens.colors.cyanGlow)
                }
              }
              Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                  text = post.title.ifBlank { post.caption },
                  style = MaterialTheme.typography.titleSmall,
                  color = MaterialTheme.colorScheme.onSurface,
                  maxLines = 2,
                  overflow = TextOverflow.Ellipsis,
                )
                Text(
                  text = "${post.viewCount} views • ${post.likeCount} likes • ${post.audience}",
                  style = MaterialTheme.typography.labelSmall,
                  color = ZorvexThemeTokens.colors.textMuted,
                  maxLines = 1,
                )
              }
            }
          }
        }
        repeat(columns - rowItems.size) {
          Spacer(modifier = Modifier.weight(1f))
        }
      }
    }
  }
}

@Composable
private fun SessionCollectionPreviewGrid(
  count: Int,
  columns: Int,
  accent: Color,
  labelPrefix: String,
  note: String,
) {
  val itemIndices = (1..count).toList()
  val rows = itemIndices.chunked(columns)

  Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
    Text(
      text = note,
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    rows.forEach { rowItems ->
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        rowItems.forEach { idx ->
          Box(
            modifier =
              Modifier.weight(1f)
                .aspectRatio(0.78f)
                .clip(RoundedCornerShape(16.dp))
                .background(
                  Brush.verticalGradient(
                    listOf(
                      accent.copy(alpha = 0.25f),
                      MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.9f),
                    ),
                  ),
                )
                .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                .padding(12.dp),
          ) {
            Column(
              modifier = Modifier.fillMaxSize(),
              verticalArrangement = Arrangement.SpaceBetween,
            ) {
              ProfileGlassTag(
                label = stringResource(id = R.string.demo_preview_badge),
                accentColor = accent,
              )
              Text(
                text = "$labelPrefix #$idx",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
              )
            }
          }
        }
        repeat(columns - rowItems.size) {
          Spacer(modifier = Modifier.weight(1f))
        }
      }
    }
  }
}

@Composable
fun AnimatedRelationshipPill(
  profile: PublicUserProfile,
  onPartnerClick: ((String) -> Unit)? = null,
  modifier: Modifier = Modifier,
) {
  val status = profile.resolvedRelationshipStatus()
  if (status == RelationshipStatusKind.NONE) return
  val colors = ZorvexThemeTokens.colors
  val transition = rememberInfiniteTransition(label = "relationship_glow")
  val glowAlpha by
    transition.animateFloat(
      initialValue = 0.45f,
      targetValue = 0.96f,
      animationSpec = infiniteRepeatable(tween(1500, easing = FastOutSlowInEasing), RepeatMode.Reverse),
      label = "glow_alpha",
    )
  val symbolScale by
    transition.animateFloat(
      initialValue = 0.92f,
      targetValue = 1.18f,
      animationSpec = infiniteRepeatable(tween(1150, easing = FastOutSlowInEasing), RepeatMode.Reverse),
      label = "symbol_scale",
    )
  val orbitAngle by
    transition.animateFloat(
      initialValue = 0f,
      targetValue = 360f,
      animationSpec = infiniteRepeatable(tween(5200, easing = LinearEasing)),
      label = "couple_orbit",
    )
  val dashPhase by
    transition.animateFloat(
      initialValue = 0f,
      targetValue = 40f,
      animationSpec = infiniteRepeatable(tween(1600, easing = LinearEasing)),
      label = "couple_dash_phase",
    )

  val hasPartner =
    profile.relationshipPartnerUsername.isNotBlank() || profile.relationshipPartnerName.isNotBlank()
  val canClickPartner =
    hasPartner && profile.relationshipPartnerUid.isNotBlank() && onPartnerClick != null

  if (!hasPartner) {
    Row(
      modifier =
        modifier
          .minimumInteractiveComponentSize()
          .clip(RoundedCornerShape(100.dp))
          .background(
            Brush.horizontalGradient(
              listOf(
                colors.violetSoft.copy(alpha = 0.55f),
                colors.crimsonSoft.copy(alpha = 0.45f),
              ),
            ),
          )
          .border(
            width = 1.2.dp,
            brush =
              Brush.horizontalGradient(
                listOf(
                  colors.crimsonGlow.copy(alpha = glowAlpha),
                  colors.cyanGlow.copy(alpha = glowAlpha),
                ),
              ),
            shape = RoundedCornerShape(100.dp),
          )
          .padding(horizontal = 14.dp, vertical = 7.dp)
          .testTag("profile_relationship_pill"),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Text(
        text = status.emoji,
        style = MaterialTheme.typography.titleSmall,
        modifier = Modifier.scale(symbolScale),
      )
      Text(
        text = status.label,
        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
        color = MaterialTheme.colorScheme.onSurface,
      )
    }
    return
  }

  val selfDisplay = profile.displayName.ifBlank { "@${profile.username}" }
  val partnerDisplay =
    profile.relationshipPartnerName.ifBlank {
      if (profile.relationshipPartnerUsername.isNotBlank()) "@${profile.relationshipPartnerUsername}"
      else "Partner"
    }

  Column(
    modifier =
      modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(22.dp))
        .background(
          Brush.linearGradient(
            listOf(
              colors.crimsonSoft.copy(alpha = 0.45f),
              colors.glassFill.copy(alpha = 0.85f),
              colors.violetSoft.copy(alpha = 0.48f),
            ),
          ),
        )
        .border(
          width = 1.4.dp,
          brush =
            Brush.horizontalGradient(
              listOf(
                colors.crimsonGlow.copy(alpha = glowAlpha),
                colors.cyanGlow.copy(alpha = glowAlpha),
                colors.violetGlow.copy(alpha = glowAlpha),
              ),
            ),
          shape = RoundedCornerShape(22.dp),
        )
        .let { base ->
          if (canClickPartner) {
            base.minimumInteractiveComponentSize().clickable {
              onPartnerClick?.invoke(profile.relationshipPartnerUid)
            }
          } else {
            base
          }
        }
        .padding(horizontal = 14.dp, vertical = 12.dp)
        .testTag("profile_relationship_pill"),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Text(
        text = status.emoji,
        style = MaterialTheme.typography.titleSmall,
        modifier = Modifier.scale(symbolScale),
      )
      Text(
        text = status.label,
        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
        color = MaterialTheme.colorScheme.onSurface,
      )
      Text(
        text = "• Connected",
        style = MaterialTheme.typography.labelSmall,
        color = colors.cyanGlow.copy(alpha = glowAlpha),
      )
    }

    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      // User DP + Name
      Column(
        modifier = Modifier.weight(1f),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Box(
          modifier = Modifier.size(48.dp),
          contentAlignment = Alignment.Center,
        ) {
          Box(
            modifier =
              Modifier.size(48.dp)
                .graphicsLayer { rotationZ = orbitAngle }
                .clip(CircleShape)
                .background(
                  Brush.sweepGradient(listOf(colors.crimsonGlow, colors.cyanGlow, colors.crimsonGlow)),
                ),
          )
          ZorvexAvatar(
            displayName = selfDisplay,
            username = profile.username,
            imageUrl = profile.profileImageUrl,
            size = 42.dp,
            modifier = Modifier.testTag("profile_couple_self_avatar"),
          )
        }
        Text(
          text = selfDisplay,
          style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
          color = MaterialTheme.colorScheme.onSurface,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          textAlign = TextAlign.Center,
        )
        Text(
          text = "@${profile.username}",
          style = MaterialTheme.typography.labelSmall,
          color = colors.cyanGlow,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }

      // Animated Glowing Bond Bridge
      Box(
        modifier = Modifier.width(64.dp).height(44.dp),
        contentAlignment = Alignment.Center,
      ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
          val midY = size.height / 2f
          drawLine(
            brush = Brush.horizontalGradient(listOf(colors.crimsonGlow, colors.cyanGlow, colors.violetGlow)),
            start = Offset(0f, midY),
            end = Offset(size.width, midY),
            strokeWidth = 3f,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f), dashPhase),
          )
        }
        Box(
          modifier =
            Modifier.size(32.dp)
              .scale(symbolScale)
              .clip(CircleShape)
              .background(colors.obsidianBackdrop.copy(alpha = 0.9f))
              .border(1.2.dp, colors.crimsonGlow.copy(alpha = glowAlpha), CircleShape),
          contentAlignment = Alignment.Center,
        ) {
          Text(
            text = status.emoji,
            style = MaterialTheme.typography.labelLarge,
          )
        }
      }

      // Partner DP + Name
      Column(
        modifier = Modifier.weight(1f),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Box(
          modifier = Modifier.size(48.dp),
          contentAlignment = Alignment.Center,
        ) {
          Box(
            modifier =
              Modifier.size(48.dp)
                .graphicsLayer { rotationZ = -orbitAngle }
                .clip(CircleShape)
                .background(
                  Brush.sweepGradient(listOf(colors.violetGlow, colors.crimsonGlow, colors.violetGlow)),
                ),
          )
          ZorvexAvatar(
            displayName = partnerDisplay,
            username = profile.relationshipPartnerUsername,
            imageUrl = profile.relationshipPartnerAvatarUrl,
            size = 42.dp,
            modifier = Modifier.testTag("profile_partner_avatar"),
          )
        }
        Text(
          text = partnerDisplay,
          style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
          color = MaterialTheme.colorScheme.onSurface,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          textAlign = TextAlign.Center,
        )
        if (profile.relationshipPartnerUsername.isNotBlank()) {
          Text(
            text = "@${profile.relationshipPartnerUsername}",
            style = MaterialTheme.typography.labelSmall,
            color = colors.violetGlow,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
    }
  }
}

@Composable
fun ProfileCountryChip(
  label: String,
  accents: List<Color>,
  modifier: Modifier = Modifier,
  flagEmoji: String? = null,
) {
  val colors = ZorvexThemeTokens.colors
  Row(
    modifier =
      modifier
        .clip(RoundedCornerShape(100.dp))
        .background(colors.glassFill.copy(alpha = 0.85f))
        .border(1.dp, colors.hairlineBorder, RoundedCornerShape(100.dp))
        .padding(horizontal = 10.dp, vertical = 5.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    if (!flagEmoji.isNullOrBlank()) {
      Text(
        text = flagEmoji,
        style = MaterialTheme.typography.labelMedium,
      )
    }
    if (accents.isNotEmpty()) {
      Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        accents.forEach { tint ->
          Box(
            modifier =
              Modifier.size(width = 4.dp, height = 10.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(tint),
          )
        }
      }
    }
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall,
      color = MaterialTheme.colorScheme.onSurface,
    )
  }
}

@Composable
private fun ProfileGlassTag(label: String, accentColor: Color) {
  val colors = ZorvexThemeTokens.colors
  Box(
    modifier =
      Modifier.clip(RoundedCornerShape(100.dp))
        .background(colors.glassFill.copy(alpha = 0.85f))
        .border(1.dp, accentColor.copy(alpha = 0.6f), RoundedCornerShape(100.dp))
        .padding(horizontal = 10.dp, vertical = 4.dp),
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall,
      color = accentColor,
    )
  }
}

fun formatCompactCount(value: Long): String {
  val safe = value.coerceAtLeast(0L)
  return when {
    safe >= 1_000_000L -> String.format(Locale.US, "%.1fM", safe / 1_000_000f)
    safe >= 1_000L -> String.format(Locale.US, "%.1fK", safe / 1_000f)
    else -> safe.toString()
  }
}

fun formatMemberSince(timestamp: Timestamp?): String? {
  val date = timestamp?.toDate() ?: return null
  return SimpleDateFormat("MMM yyyy", Locale.US).format(date)
}
