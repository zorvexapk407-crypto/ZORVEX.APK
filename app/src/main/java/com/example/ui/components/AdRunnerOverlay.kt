package com.example.ui.components

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdsClick
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.domain.model.AdminAdCampaignRecord
import com.example.domain.model.AdminAdFormat
import com.example.domain.model.MAX_AD_DURATION_SECONDS
import com.example.ui.theme.ZorvexThemeTokens
import kotlinx.coroutines.delay
import java.util.Locale

@Composable
fun SponsoredAdBannerStrip(
  campaign: AdminAdCampaignRecord,
  onClick: () -> Unit,
  onDismiss: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = ZorvexThemeTokens.colors
  val secs = campaign.clampedDurationSeconds
  val format = AdminAdFormat.fromWire(campaign.adFormat)

  LiquidGlassSurface(
    shape = RoundedCornerShape(16.dp),
    modifier =
      modifier
        .fillMaxWidth()
        .clickable(onClick = onClick)
        .testTag("sponsored_ad_banner_${campaign.adId}"),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 9.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Box(
        modifier =
          Modifier.clip(RoundedCornerShape(8.dp))
            .background(colors.violetSoft)
            .border(1.dp, colors.cyanGlow.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
            .padding(horizontal = 7.dp, vertical = 3.dp),
      ) {
        Text(
          text = "AD • ${secs}s",
          style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
          color = colors.cyanGlow,
        )
      }
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = "${campaign.title} (${format.label})",
          style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
          color = MaterialTheme.colorScheme.onSurface,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = campaign.headline,
          style = MaterialTheme.typography.labelSmall,
          color = colors.textMuted,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      Text(
        text = campaign.ctaLabel,
        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
        color = colors.cyanGlow,
      )
      IconButton(
        onClick = onDismiss,
        modifier = Modifier.minimumInteractiveComponentSize().size(32.dp),
      ) {
        Icon(
          imageVector = Icons.Filled.Close,
          contentDescription = "Hide ad",
          tint = colors.textMuted,
          modifier = Modifier.size(16.dp),
        )
      }
    }
  }
}

@Composable
fun AdRunnerOverlay(
  campaign: AdminAdCampaignRecord,
  onImpression: (String) -> Unit = {},
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  val colors = ZorvexThemeTokens.colors
  // Enforce hard 2-minute (120 seconds) ceiling at playback time
  val totalSeconds = campaign.clampedDurationSeconds.coerceAtMost(MAX_AD_DURATION_SECONDS)
  var remainingSeconds by remember(campaign.adId) { mutableIntStateOf(totalSeconds) }
  val format = AdminAdFormat.fromWire(campaign.adFormat)

  LaunchedEffect(campaign.adId) {
    onImpression(campaign.adId)
    while (remainingSeconds > 0) {
      delay(1000L)
      remainingSeconds -= 1
    }
    onDismiss()
  }

  val formattedRemaining =
    String.format(Locale.US, "%02d:%02d", remainingSeconds / 60, remainingSeconds % 60)

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Box(
      modifier =
        Modifier.fillMaxSize()
          .background(
            Brush.verticalGradient(
              listOf(colors.obsidianBackdrop, Color(0xFF140D2D), colors.deepVoid),
            ),
          )
          .statusBarsPadding()
          .navigationBarsPadding()
          .padding(20.dp)
          .testTag("ad_runner_overlay"),
    ) {
      if (campaign.mediaUrl.isNotBlank()) {
        AsyncImage(
          model = campaign.mediaUrl,
          contentDescription = campaign.title,
          contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(24.dp)),
        )
        Box(
          modifier =
            Modifier.fillMaxSize()
              .clip(RoundedCornerShape(24.dp))
              .background(
                Brush.verticalGradient(
                  listOf(
                    colors.obsidianBackdrop.copy(alpha = 0.72f),
                    Color.Transparent,
                    colors.obsidianBackdrop.copy(alpha = 0.88f),
                  ),
                ),
              ),
        )
      }

      Column(
        modifier = Modifier.fillMaxSize().padding(12.dp),
        verticalArrangement = Arrangement.SpaceBetween,
      ) {
        // Top Sponsored + Max 2:00 Timer Strip
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              modifier =
                Modifier.clip(RoundedCornerShape(100.dp))
                  .background(colors.glassFill.copy(alpha = 0.85f))
                  .border(1.dp, colors.cyanGlow.copy(alpha = 0.5f), RoundedCornerShape(100.dp))
                  .padding(horizontal = 12.dp, vertical = 6.dp),
            ) {
              Icon(
                imageVector = Icons.Filled.Timer,
                contentDescription = null,
                tint = colors.cyanGlow,
                modifier = Modifier.size(15.dp),
              )
              Text(
                text = "SPONSORED • $formattedRemaining (MAX 2:00)",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = colors.cyanGlow,
                modifier = Modifier.testTag("ad_runner_timer_badge"),
              )
            }

            IconButton(
              onClick = onDismiss,
              modifier =
                Modifier.minimumInteractiveComponentSize()
                  .clip(CircleShape)
                  .background(colors.glassFill.copy(alpha = 0.85f))
                  .border(1.dp, colors.hairlineBorder, CircleShape)
                  .testTag("ad_runner_close_button"),
            ) {
              Icon(
                imageVector = Icons.Filled.Close,
                contentDescription = "Skip ad",
                tint = Color.White,
              )
            }
          }

          LinearProgressIndicator(
            progress = {
              if (totalSeconds > 0) (totalSeconds - remainingSeconds).toFloat() / totalSeconds.toFloat()
              else 1f
            },
            color = colors.cyanGlow,
            trackColor = colors.glassFill,
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(100.dp)),
          )
        }

        // Bottom Ad Content & CTA
        LiquidGlassSurface(
          shape = RoundedCornerShape(24.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(
                imageVector = Icons.Filled.AdsClick,
                contentDescription = null,
                tint = colors.violetGlow,
                modifier = Modifier.size(18.dp),
              )
              Text(
                text = format.label.uppercase(),
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = colors.violetGlow,
              )
            }
            Text(
              text = campaign.title,
              style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
              color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
              text = campaign.headline,
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Button(
              onClick = {
                if (campaign.ctaUrl.startsWith("http://") || campaign.ctaUrl.startsWith("https://")) {
                  runCatching {
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(campaign.ctaUrl))
                    if (context !is android.app.Activity) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(intent)
                  }
                }
                onDismiss()
              },
              colors = ButtonDefaults.buttonColors(containerColor = colors.cyanGlow, contentColor = Color.Black),
              modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("ad_runner_cta_button"),
            ) {
              Text(campaign.ctaLabel, fontWeight = FontWeight.Bold)
              Spacer(modifier = Modifier.size(6.dp))
              Icon(imageVector = Icons.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
            }
          }
        }
      }
    }
  }
}
