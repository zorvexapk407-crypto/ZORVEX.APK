package com.example.features.home

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.annotation.OptIn as AndroidOptIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SmartDisplay
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Snackbar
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
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.example.R
import com.example.core.ui.resolveAdaptiveMetrics
import com.example.data.demo.DemoFeedPost
import com.example.data.demo.DemoPaletteTone
import com.example.domain.model.AdminAdCampaignRecord
import com.example.domain.model.PostCommentRecord
import com.example.domain.model.VideoReactionKind
import com.example.ui.components.AdRunnerOverlay
import com.example.ui.components.AiGeneratedGradientBadge
import com.example.ui.components.AtmosphericBackdrop
import com.example.ui.components.FeedActionRail
import com.example.ui.components.LevelSymbolBadge
import com.example.ui.components.LiquidGlassSurface
import com.example.ui.components.ReportTargetDialog
import com.example.ui.components.SponsoredAdBannerStrip
import com.example.ui.components.SystemBatteryPill
import com.example.ui.components.ZorvexAvatar
import com.example.ui.components.ZorvexEmptyState
import com.example.ui.components.ZorvexGlassOutlinedButton
import com.example.ui.components.ZorvexMetallicVerifiedBadge
import com.example.ui.components.formatCompactCount
import com.example.ui.theme.ZorvexThemeTokens
import kotlinx.coroutines.flow.distinctUntilChanged

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeRouteScreen(
  uiState: HomeFeedUiState,
  onSelectTab: (FeedStreamTab) -> Unit,
  onPageChanged: (Int) -> Unit,
  onToggleLike: (String) -> Unit,
  onToggleRepost: (String) -> Unit,
  onToggleSave: (String) -> Unit,
  onToggleFollow: (String) -> Unit,
  onOpenComments: (String) -> Unit,
  onCloseComments: () -> Unit,
  onShareClick: (String) -> Unit,
  onDismissNotice: () -> Unit,
  onTrendingClick: () -> Unit,
  onHashtagClick: (String) -> Unit,
  bottomContentPadding: Dp = 0.dp,
  viewerUid: String = "",
  onCommentDraftChanged: (String) -> Unit = {},
  onSubmitComment: () -> Unit = {},
  onReplyToComment: (PostCommentRecord) -> Unit = {},
  onClearReplyTarget: () -> Unit = {},
  onDeleteComment: (String) -> Unit = {},
  onRecordShare: (String) -> Unit = {},
  onRecordView: (String) -> Unit = {},
  onOpenCreatorProfile: (String) -> Unit = {},
  onSelectReaction: (String, VideoReactionKind) -> Unit = { _, _ -> },
  onToggleCommentLike: (String) -> Unit = {},
  onInsertCommentMention: (String) -> Unit = {},
  onCommentVoiceRecorded: (String, Long) -> Unit = { _, _ -> },
  onClearCommentVoice: () -> Unit = {},
  onCommentImagePicked: (String) -> Unit = {},
  onClearCommentImage: () -> Unit = {},
  onReportPost: (DemoFeedPost, String, String) -> Unit = { _, _, _ -> },
  activeAds: List<AdminAdCampaignRecord> = emptyList(),
  onRecordAdImpression: (String) -> Unit = {},
) {
  val context = LocalContext.current
  val colors = ZorvexThemeTokens.colors
  val shareNotice = stringResource(id = R.string.home_share_preview_notice)
  var reportingPost by remember { mutableStateOf<DemoFeedPost?>(null) }
  var dismissedBannerAdId by remember { mutableStateOf<String?>(null) }
  var runningAdCampaign by remember { mutableStateOf<AdminAdCampaignRecord?>(null) }

  AtmosphericBackdrop(modifier = Modifier.fillMaxSize().testTag("home_route_screen")) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
      val metrics = resolveAdaptiveMetrics(maxWidth, maxHeight)
      val visiblePosts = uiState.visiblePosts

      Box(modifier = Modifier.fillMaxSize().widthIn(max = metrics.maxContentWidth + 160.dp)) {
        if (visiblePosts.isEmpty()) {
          val emptyTitle =
            when (uiState.activeTab) {
              FeedStreamTab.FOLLOWERS -> stringResource(id = R.string.home_followers_empty_title)
              else -> stringResource(id = R.string.home_following_empty_title)
            }
          val emptySubtitle =
            when (uiState.activeTab) {
              FeedStreamTab.FOLLOWERS -> stringResource(id = R.string.home_followers_empty_subtitle)
              else -> stringResource(id = R.string.home_following_empty_subtitle)
            }
          Box(
            modifier =
              Modifier.fillMaxSize()
                .padding(horizontal = metrics.horizontalPadding)
                .padding(top = 128.dp, bottom = bottomContentPadding + 24.dp),
            contentAlignment = Alignment.Center,
          ) {
            Column(
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
              ZorvexEmptyState(
                title = emptyTitle,
                subtitle = emptySubtitle,
              )
              Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                ZorvexGlassOutlinedButton(
                  text = stringResource(id = R.string.home_browse_for_you_cta),
                  onClick = { onSelectTab(FeedStreamTab.FOR_YOU) },
                  accentColor = colors.cyanGlow,
                  modifier = Modifier.testTag("home_empty_for_you_cta"),
                )
                ZorvexGlassOutlinedButton(
                  text = stringResource(id = R.string.home_discover_creators_cta),
                  onClick = onTrendingClick,
                  accentColor = colors.crimsonGlow,
                  modifier = Modifier.testTag("home_empty_discover_cta"),
                )
              }
            }
          }
        } else {
          val pagerState =
            rememberPagerState(
              initialPage = uiState.currentPageIndex.coerceIn(0, visiblePosts.lastIndex),
              pageCount = { visiblePosts.size },
            )

          LaunchedEffect(uiState.activeTab, visiblePosts.size) {
            val target = uiState.currentPageIndex.coerceIn(0, visiblePosts.lastIndex)
            if (pagerState.currentPage != target) {
              pagerState.scrollToPage(target)
            }
          }

          LaunchedEffect(pagerState) {
            snapshotFlow { pagerState.currentPage }
              .distinctUntilChanged()
              .collect { page -> onPageChanged(page) }
          }

          VerticalPager(
            state = pagerState,
            key = { index -> visiblePosts[index].id },
            modifier = Modifier.fillMaxSize().testTag("home_vertical_pager"),
          ) { pageIndex ->
            val post = visiblePosts[pageIndex]
            val isActiveNow = pageIndex == pagerState.currentPage
            LaunchedEffect(post.id, isActiveNow) {
              if (isActiveNow) {
                kotlinx.coroutines.delay(3000L)
                onRecordView(post.id)
              }
            }
            FeedVideoStageCard(
              post = post,
              viewerUid = viewerUid,
              isActivePage = pageIndex == pagerState.currentPage,
              bottomContentPadding = bottomContentPadding,
              onToggleLike = { onToggleLike(post.id) },
              onSelectReaction = { reaction -> onSelectReaction(post.id, reaction) },
              onToggleRepost = { onToggleRepost(post.id) },
              onToggleSave = { onToggleSave(post.id) },
              onToggleFollow = { onToggleFollow(post.creatorUsername) },
              onCommentClick = { onOpenComments(post.id) },
              onShareClick = {
                launchAndroidShareIntent(context = context, post = post)
                onRecordShare(post.id)
                onShareClick(shareNotice)
              },
              onHashtagClick = onHashtagClick,
              onCreatorClick = {
                if (post.ownerUid.isNotBlank()) {
                  onOpenCreatorProfile(post.ownerUid)
                } else {
                  onHashtagClick(post.creatorUsername)
                }
              },
              onReportClick = { reportingPost = post },
            )
          }
        }

        // Top stream switcher + Trending entry
        Column(
          modifier =
            Modifier.align(Alignment.TopCenter)
              .fillMaxWidth()
              .statusBarsPadding()
              .padding(horizontal = 16.dp, vertical = 12.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          HomeTopHeader(
            activeTab = uiState.activeTab,
            onSelectTab = onSelectTab,
            onTrendingClick = onTrendingClick,
            modifier = Modifier.fillMaxWidth(),
          )
          val topAd = activeAds.firstOrNull { it.active && it.adId != dismissedBannerAdId }
          if (topAd != null) {
            SponsoredAdBannerStrip(
              campaign = topAd,
              onClick = { runningAdCampaign = topAd },
              onDismiss = { dismissedBannerAdId = topAd.adId },
            )
          }
        }

        if (uiState.transientNotice != null) {
          Snackbar(
            action = {
              Text(
                text = stringResource(id = R.string.home_comments_close),
                color = colors.cyanGlow,
                style = MaterialTheme.typography.labelLarge,
                modifier =
                  Modifier.minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onDismissNotice)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
              )
            },
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            contentColor = MaterialTheme.colorScheme.onSurface,
            modifier =
              Modifier.align(Alignment.BottomCenter)
                .padding(horizontal = 16.dp)
                .padding(bottom = bottomContentPadding + 16.dp),
          ) {
            Text(text = uiState.transientNotice, style = MaterialTheme.typography.bodySmall)
          }
        }
      }
    }

    if (uiState.activeCommentPostId != null) {
      val commentPost = uiState.posts.firstOrNull { it.id == uiState.activeCommentPostId }
      HomeCommentsModalSheet(
        uiState = uiState,
        commentPost = commentPost,
        viewerUid = viewerUid,
        onDismiss = onCloseComments,
        onCommentDraftChanged = onCommentDraftChanged,
        onSubmitComment = onSubmitComment,
        onReplyToComment = onReplyToComment,
        onClearReplyTarget = onClearReplyTarget,
        onDeleteComment = onDeleteComment,
        onToggleCommentLike = onToggleCommentLike,
        onInsertMention = onInsertCommentMention,
        onVoiceRecorded = onCommentVoiceRecorded,
        onClearVoice = onClearCommentVoice,
        onImagePicked = onCommentImagePicked,
        onClearImage = onClearCommentImage,
        onNotice = onShareClick,
      )
    }

    reportingPost?.let { target ->
      ReportTargetDialog(
        targetTitle = "@${target.creatorUsername} • ${target.title.ifBlank { target.caption.take(40) }}",
        onSubmitReport = { reason, details ->
          onReportPost(target, reason, details)
          reportingPost = null
        },
        onDismiss = { reportingPost = null },
      )
    }

    runningAdCampaign?.let { ad ->
      AdRunnerOverlay(
        campaign = ad,
        onImpression = onRecordAdImpression,
        onDismiss = { runningAdCampaign = null },
      )
    }
  }
}

private fun launchAndroidShareIntent(context: Context, post: DemoFeedPost) {
  val shareBody =
    buildString {
      append("${post.creatorDisplayName} (@${post.creatorUsername}) on ZORVEX\n")
      if (post.title.isNotBlank()) append("${post.title}\n")
      append(post.caption)
      if (post.hashtags.isNotEmpty()) {
        append("\n${post.hashtags.joinToString(" ")}")
      }
    }
  val intent =
    Intent(Intent.ACTION_SEND).apply {
      type = "text/plain"
      putExtra(Intent.EXTRA_SUBJECT, "ZORVEX • @${post.creatorUsername}")
      putExtra(Intent.EXTRA_TEXT, shareBody)
    }
  try {
    val chooser = Intent.createChooser(intent, "Share ZORVEX clip")
    if (context !is android.app.Activity) {
      chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    context.startActivity(chooser)
  } catch (_: ActivityNotFoundException) {
    // Gracefully ignored if device test environment has no share target
  }
}

@Composable
private fun HomeTopHeader(
  activeTab: FeedStreamTab,
  onSelectTab: (FeedStreamTab) -> Unit,
  onTrendingClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val shadow =
    androidx.compose.ui.graphics.Shadow(
      color = androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.7f),
      offset = androidx.compose.ui.geometry.Offset(0f, 2f),
      blurRadius = 8f,
    )
  Box(
    modifier =
      modifier
        .fillMaxWidth()
        .background(
          androidx.compose.ui.graphics.Brush.verticalGradient(
            listOf(
              androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.55f),
              androidx.compose.ui.graphics.Color.Transparent,
            ),
          ),
        )
        .padding(vertical = 6.dp),
  ) {
    Row(
      modifier = Modifier.align(Alignment.Center).selectableGroup().testTag("home_feed_radio_group"),
      horizontalArrangement = Arrangement.spacedBy(22.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      listOf(
          Triple(FeedStreamTab.FOLLOWING, R.string.home_tab_following, "home_tab_following"),
          Triple(FeedStreamTab.FOR_YOU, R.string.home_tab_for_you, "home_tab_for_you"),
        )
        .forEach { (tab, label, tag) ->
          val selected = activeTab == tab
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier =
              Modifier.minimumInteractiveComponentSize()
                .clickable { onSelectTab(tab) }
                .testTag(tag),
          ) {
            Text(
              text = stringResource(id = label),
              style =
                MaterialTheme.typography.titleMedium.copy(
                  shadow = shadow,
                  fontWeight =
                    if (selected) androidx.compose.ui.text.font.FontWeight.Bold
                    else androidx.compose.ui.text.font.FontWeight.Medium,
                ),
              color =
                androidx.compose.ui.graphics.Color.White.copy(alpha = if (selected) 1f else 0.62f),
              maxLines = 1,
              softWrap = false,
            )
            Box(
              modifier =
                Modifier.padding(top = 3.dp)
                  .size(width = 22.dp, height = 2.dp)
                  .background(
                    if (selected) androidx.compose.ui.graphics.Color.White
                    else androidx.compose.ui.graphics.Color.Transparent,
                  ),
            )
          }
        }
    }
    Icon(
      imageVector = Icons.Filled.LocalFireDepartment,
      contentDescription = stringResource(id = R.string.home_trending_action),
      tint = androidx.compose.ui.graphics.Color.White,
      modifier =
        Modifier.align(Alignment.CenterEnd)
          .padding(end = 14.dp)
          .minimumInteractiveComponentSize()
          .clickable(onClick = onTrendingClick)
          .testTag("home_trending_button"),
    )
  }
}

@Composable
private fun StreamRadioOption(
  label: String,
  selected: Boolean,
  onClick: () -> Unit,
  testTag: String,
) {
  val colors = ZorvexThemeTokens.colors
  Row(
    modifier =
      Modifier.minimumInteractiveComponentSize()
        .clip(RoundedCornerShape(100.dp))
        .background(
          if (selected) colors.cyanGlow.copy(alpha = if (colors.isDark) 0.22f else 0.16f)
          else Color.Transparent,
        )
        .border(
          width = if (selected) 1.dp else 0.dp,
          color = if (selected) colors.cyanGlow.copy(alpha = 0.78f) else Color.Transparent,
          shape = RoundedCornerShape(100.dp),
        )
        .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
        .padding(horizontal = 16.dp, vertical = 8.dp)
        .testTag(testTag),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(7.dp),
  ) {
    Box(
      modifier =
        Modifier.size(10.dp)
          .clip(CircleShape)
          .background(if (selected) colors.cyanGlow else Color.Transparent)
          .border(
            width = 1.5.dp,
            color = if (selected) colors.cyanGlow else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
            shape = CircleShape,
          ),
    )
    Text(
      text = label,
      style = MaterialTheme.typography.labelLarge.copy(fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium),
      color = if (selected) colors.cyanGlow else MaterialTheme.colorScheme.onSurfaceVariant,
      maxLines = 1,
      softWrap = false,
    )
  }
}

@AndroidOptIn(UnstableApi::class)
@Composable
private fun FeedVideoExoPlayerSurface(
  videoUri: String,
  isPlaying: Boolean,
  onPlaybackError: (Boolean) -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val exoPlayer =
    remember(videoUri) {
      runCatching {
        ExoPlayer.Builder(context).build().apply {
          setMediaItem(MediaItem.fromUri(Uri.parse(videoUri)))
          repeatMode = Player.REPEAT_MODE_ONE
          prepare()
        }
      }.getOrNull()
    }

  LaunchedEffect(videoUri, exoPlayer) {
    onPlaybackError(exoPlayer == null)
  }

  if (exoPlayer != null) {
    LaunchedEffect(isPlaying, exoPlayer) {
      exoPlayer.playWhenReady = isPlaying
    }
    DisposableEffect(exoPlayer) {
      val listener =
        object : Player.Listener {
          override fun onPlayerError(error: PlaybackException) {
            onPlaybackError(true)
          }

          override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState == Player.STATE_READY) {
              onPlaybackError(false)
            }
          }
        }
      exoPlayer.addListener(listener)
      onDispose {
        exoPlayer.removeListener(listener)
        exoPlayer.release()
      }
    }
    AndroidView(
      factory = { ctx ->
        PlayerView(ctx).apply {
          player = exoPlayer
          useController = false
          resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM
          layoutParams =
            FrameLayout.LayoutParams(
              ViewGroup.LayoutParams.MATCH_PARENT,
              ViewGroup.LayoutParams.MATCH_PARENT,
            )
        }
      },
      update = { view ->
        if (view.player !== exoPlayer) {
          view.player = exoPlayer
        }
      },
      modifier = modifier,
    )
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FeedVideoStageCard(
  post: DemoFeedPost,
  viewerUid: String,
  isActivePage: Boolean,
  bottomContentPadding: Dp,
  onToggleLike: () -> Unit,
  onSelectReaction: (VideoReactionKind) -> Unit,
  onToggleRepost: () -> Unit,
  onToggleSave: () -> Unit,
  onToggleFollow: () -> Unit,
  onCommentClick: () -> Unit,
  onShareClick: () -> Unit,
  onHashtagClick: (String) -> Unit,
  onCreatorClick: () -> Unit,
  onReportClick: () -> Unit = {},
) {
  val colors = ZorvexThemeTokens.colors
  var isPreviewPlaying by remember(post.id) { mutableStateOf(true) }
  var hasPlaybackError by remember(post.id, post.videoUri) { mutableStateOf(false) }
  val isPhotoPost = post.mediaType.equals("photo", ignoreCase = true)
  val isOwnPost = viewerUid.isNotBlank() && post.ownerUid == viewerUid

  val toneColors =
    when (post.paletteTone) {
      DemoPaletteTone.CYAN_VIOLET -> listOf(colors.cyanSoft, colors.violetSoft)
      DemoPaletteTone.VIOLET_CRIMSON -> listOf(colors.violetSoft, colors.crimsonSoft)
      DemoPaletteTone.CRIMSON_CYAN -> listOf(colors.crimsonSoft, colors.cyanSoft)
    }

  Box(modifier = Modifier.fillMaxSize().testTag("feed_post_card_${post.id}")) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      drawCircle(
        brush =
          Brush.radialGradient(
            colors = listOf(toneColors[0].copy(alpha = 0.42f), Color.Transparent),
            center = Offset(size.width * 0.35f, size.height * 0.42f),
            radius = size.maxDimension * 0.48f,
          ),
        center = Offset(size.width * 0.35f, size.height * 0.42f),
        radius = size.maxDimension * 0.48f,
      )
      drawCircle(
        brush =
          Brush.radialGradient(
            colors = listOf(toneColors[1].copy(alpha = 0.35f), Color.Transparent),
            center = Offset(size.width * 0.72f, size.height * 0.58f),
            radius = size.maxDimension * 0.44f,
          ),
        center = Offset(size.width * 0.72f, size.height * 0.58f),
        radius = size.maxDimension * 0.44f,
      )
    }

    if (post.videoUri.isNotBlank()) {
      if (isPhotoPost) {
        AsyncImage(
          model = post.videoUri,
          contentDescription = post.title.ifBlank { post.caption },
          contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxSize().testTag("feed_photo_stage_${post.id}"),
        )
      } else if (isActivePage && !hasPlaybackError) {
        FeedVideoExoPlayerSurface(
          videoUri = post.videoUri,
          isPlaying = isPreviewPlaying,
          onPlaybackError = { error -> hasPlaybackError = error },
          modifier =
            Modifier.fillMaxSize()
              .clickable { isPreviewPlaying = !isPreviewPlaying }
              .testTag("feed_exoplayer_${post.id}"),
        )
      }
    }

    // Center stage badge (shown when URI is blank, paused, or ExoPlayer reports decode error)
    if (post.videoUri.isBlank() || hasPlaybackError || (!isPhotoPost && !isPreviewPlaying)) {
      LiquidGlassSurface(
        shape = RoundedCornerShape(24.dp),
        modifier =
          Modifier.align(Alignment.Center)
            .padding(horizontal = 32.dp)
            .widthIn(max = 320.dp),
      ) {
        Column(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 18.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              imageVector = Icons.Filled.SmartDisplay,
              contentDescription = null,
              tint = colors.cyanGlow,
              modifier = Modifier.size(18.dp),
            )
            Text(
              text = "${post.previewBadge} • ${post.durationLabel}",
              style = MaterialTheme.typography.labelSmall,
              color = colors.cyanGlow,
            )
          }
          Text(
            text = post.title.ifBlank { stringResource(id = R.string.home_player_ready_badge) },
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Text(
            text = stringResource(id = R.string.home_player_stage_subtitle),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Box(
            modifier =
              Modifier.minimumInteractiveComponentSize()
                .size(48.dp)
                .clip(CircleShape)
                .background(colors.violetSoft.copy(alpha = 0.45f))
                .border(1.dp, colors.glassHighlight, CircleShape)
                .clickable {
                  if (hasPlaybackError) {
                    hasPlaybackError = false
                    isPreviewPlaying = true
                  } else {
                    isPreviewPlaying = !isPreviewPlaying
                  }
                },
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = if (isPreviewPlaying && !hasPlaybackError) Icons.Filled.Pause else Icons.Filled.PlayArrow,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onSurface,
            )
          }
        }
      }
    }

    // Bottom creator overlay + Right vertical FeedActionRail
    Row(
      modifier =
        Modifier.align(Alignment.BottomCenter)
          .fillMaxWidth()
          .padding(start = 16.dp, end = 12.dp, bottom = bottomContentPadding + 16.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.Bottom,
    ) {
      Column(
        modifier = Modifier.weight(1f).padding(end = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Row(
            modifier =
              Modifier.weight(1f, fill = false)
                .minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(14.dp))
                .clickable(onClick = onCreatorClick)
                .padding(end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            ZorvexAvatar(
              displayName = post.creatorDisplayName,
              username = post.creatorUsername,
              size = 42.dp,
            )
            Column {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
              ) {
                Text(
                  text = post.creatorDisplayName,
                  style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                  color = MaterialTheme.colorScheme.onSurface,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                if (post.creatorVerified) {
                  ZorvexMetallicVerifiedBadge(size = 18.dp, showRibbons = true)
                }
                LevelSymbolBadge(level = post.creatorLevel, compact = true)
              }
              val followersSummary =
                if (post.creatorFollowersCount > 0L) {
                  " • " +
                    stringResource(
                      id = R.string.home_creator_followers_count,
                      formatCompactCount(post.creatorFollowersCount),
                    )
                } else {
                  ""
                }
              Text(
                text = "@${post.creatorUsername}$followersSummary",
                style = MaterialTheme.typography.labelMedium,
                color = colors.cyanGlow,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }

          if (isOwnPost) {
            OutlinedButton(
              onClick = onCreatorClick,
              shape = RoundedCornerShape(16.dp),
              contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
              border = BorderStroke(1.dp, colors.violetGlow.copy(alpha = 0.7f)),
              colors =
                ButtonDefaults.outlinedButtonColors(
                  containerColor = colors.violetSoft.copy(alpha = 0.25f),
                  contentColor = MaterialTheme.colorScheme.onSurface,
                ),
              modifier = Modifier.minimumInteractiveComponentSize().testTag("feed_own_badge_${post.id}"),
            ) {
              Text(
                text = stringResource(id = R.string.home_own_post_badge),
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                softWrap = false,
              )
            }
          } else {
            OutlinedButton(
              onClick = onToggleFollow,
              shape = RoundedCornerShape(16.dp),
              contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
              border =
                BorderStroke(
                  1.dp,
                  if (post.isFollowingCreator) colors.cyanGlow else colors.crimsonGlow,
                ),
              colors =
                ButtonDefaults.outlinedButtonColors(
                  containerColor =
                    if (post.isFollowingCreator) colors.cyanSoft.copy(alpha = 0.25f)
                    else colors.crimsonSoft.copy(alpha = 0.30f),
                  contentColor = MaterialTheme.colorScheme.onSurface,
                ),
              modifier = Modifier.minimumInteractiveComponentSize().testTag("feed_follow_${post.id}"),
            ) {
              Text(
                text =
                  stringResource(
                    id =
                      if (post.isFollowingCreator) R.string.home_following_action
                      else R.string.home_follow_action,
                  ),
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                softWrap = false,
              )
            }
          }
          IconButton(
            onClick = onReportClick,
            modifier =
              Modifier.minimumInteractiveComponentSize()
                .testTag("feed_report_${post.id}"),
          ) {
            Icon(
              imageVector = Icons.Outlined.Flag,
              contentDescription = stringResource(id = R.string.report_content_action),
              tint = colors.textMuted,
              modifier = Modifier.size(18.dp),
            )
          }
        }

        if (post.aiGenerated) {
          AiGeneratedGradientBadge(
            modifier = Modifier.testTag("feed_ai_badge_${post.id}"),
          )
        }

        if (post.locationName.isNotBlank() || isPhotoPost) {
          Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            if (isPhotoPost) {
              Text(
                text = "PHOTO",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = colors.cyanGlow,
                modifier =
                  Modifier.clip(RoundedCornerShape(8.dp))
                    .background(colors.cyanSoft.copy(alpha = 0.55f))
                    .padding(horizontal = 8.dp, vertical = 3.dp),
              )
            }
            if (post.locationName.isNotBlank()) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                modifier =
                  Modifier.clip(RoundedCornerShape(10.dp))
                    .background(colors.glassFill.copy(alpha = 0.72f))
                    .padding(horizontal = 8.dp, vertical = 3.dp),
              ) {
                Icon(
                  imageVector = Icons.Filled.LocationOn,
                  contentDescription = null,
                  tint = colors.cyanGlow,
                  modifier = Modifier.size(13.dp),
                )
                Text(
                  text = post.locationName,
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurface,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
          }
        }

        Text(
          text = post.caption,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurface,
          maxLines = 3,
          overflow = TextOverflow.Ellipsis,
        )

        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          post.hashtags.forEach { tag ->
            Text(
              text = tag,
              style = MaterialTheme.typography.labelMedium,
              color = colors.violetGlow,
              modifier =
                Modifier.minimumInteractiveComponentSize()
                  .clip(RoundedCornerShape(10.dp))
                  .background(colors.glassFill.copy(alpha = 0.6f))
                  .border(0.75.dp, colors.violetGlow.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                  .clickable { onHashtagClick(tag) }
                  .padding(horizontal = 8.dp, vertical = 4.dp),
            )
          }
        }

        Row(
          modifier =
            Modifier.clip(RoundedCornerShape(14.dp))
              .background(colors.glassFill.copy(alpha = 0.72f))
              .border(0.75.dp, colors.hairlineBorder, RoundedCornerShape(14.dp))
              .padding(horizontal = 10.dp, vertical = 6.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Icon(
            imageVector = Icons.Filled.MusicNote,
            contentDescription = null,
            tint = colors.cyanGlow,
            modifier = Modifier.size(16.dp),
          )
          Text(
            text = "${post.soundTitle} — ${post.soundArtist}",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }

      FeedActionRail(
        likeCount = post.likeCount,
        commentCount = post.commentCount,
        shareCount = post.shareCount,
        repostCount = post.repostCount,
        saveCount = post.saveCount,
        isLiked = post.isLiked,
        isReposted = post.isReposted,
        isSaved = post.isSaved,
        activeReaction = post.activeReaction,
        onSelectReaction = onSelectReaction,
        onLikeClick = onToggleLike,
        onCommentClick = onCommentClick,
        onShareClick = onShareClick,
        onRepostClick = onToggleRepost,
        onSaveClick = onToggleSave,
      )
    }
  }
}
