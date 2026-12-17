package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.ZorvexThemeTokens
import kotlin.math.PI
import kotlin.math.sin

/**
 * ZORVEX hero identity block featuring the sculpted transparent-glass emblem, animated orbital aura,
 * holographic metallic ZORVEX wordmark, and official tagline.
 */
@Composable
fun ChromeWordmark(
  compactMode: Boolean,
  modifier: Modifier = Modifier,
) {
  val colors = ZorvexThemeTokens.colors
  val transition = rememberInfiniteTransition(label = "chrome_sheen")
  val sheenOffset by
    transition.animateFloat(
      initialValue = -0.35f,
      targetValue = 1.35f,
      animationSpec =
        infiniteRepeatable(
          animation = tween(durationMillis = 3600, easing = LinearEasing),
          repeatMode = RepeatMode.Restart,
        ),
      label = "wordmark_sheen_offset",
    )
  val floatPhase by
    transition.animateFloat(
      initialValue = 0f,
      targetValue = (2f * PI).toFloat(),
      animationSpec =
        infiniteRepeatable(
          animation = tween(durationMillis = 4200, easing = LinearEasing),
          repeatMode = RepeatMode.Restart,
        ),
      label = "emblem_float_phase",
    )
  val haloPulse by
    transition.animateFloat(
      initialValue = 0.78f,
      targetValue = 1.06f,
      animationSpec =
        infiniteRepeatable(
          animation = tween(durationMillis = 2200, easing = FastOutSlowInEasing),
          repeatMode = RepeatMode.Reverse,
        ),
      label = "emblem_halo_pulse",
    )

  val wordmarkBrush =
    Brush.linearGradient(
      colorStops =
        arrayOf(
          0.0f to colors.chromeMid,
          (sheenOffset - 0.22f).coerceIn(0f, 1f) to colors.violetGlow.copy(alpha = 0.85f),
          sheenOffset.coerceIn(0f, 1f) to colors.chromeLight,
          (sheenOffset + 0.18f).coerceIn(0f, 1f) to colors.cyanGlow,
          1.0f to colors.chromeMid,
        ),
      start = Offset.Zero,
      end = Offset(720f, 180f),
    )

  val baseWordmarkStyle: TextStyle =
    if (compactMode) {
      MaterialTheme.typography.displayMedium
    } else {
      MaterialTheme.typography.displayLarge
    }

  val emblemBoxSize = if (compactMode) 82.dp else 104.dp
  val cornerRadius = if (compactMode) 24.dp else 30.dp

  Column(
    modifier = modifier,
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.Center,
  ) {
    // Floating translucent crystal-glass emblem with breathing aurora halo
    Box(
      contentAlignment = Alignment.Center,
      modifier =
        Modifier.size(emblemBoxSize + 22.dp)
          .graphicsLayer {
            translationY = sin(floatPhase) * (if (compactMode) 3.5f else 6f)
            rotationY = sin(floatPhase * 0.5f) * 6f
            cameraDistance = 14f * density
          },
    ) {
      Canvas(modifier = Modifier.matchParentSize()) {
        val c = Offset(this.size.width / 2f, this.size.height / 2f)
        val haloR = (this.size.minDimension * 0.5f) * haloPulse
        drawCircle(
          brush =
            Brush.radialGradient(
              colors =
                listOf(
                  colors.cyanGlow.copy(alpha = 0.34f),
                  colors.violetGlow.copy(alpha = 0.20f),
                  Color.Transparent,
                ),
              center = c,
              radius = haloR,
            ),
          radius = haloR,
          center = c,
        )
        drawCircle(
          color = colors.cyanGlow.copy(alpha = 0.24f),
          radius = haloR * 0.92f,
          center = c,
          style = Stroke(width = 1.4f),
        )
      }

      Box(
        modifier =
          Modifier.size(emblemBoxSize)
            .clip(RoundedCornerShape(cornerRadius))
            .background(colors.glassFill.copy(alpha = 0.55f))
            .border(
              width = 1.5.dp,
              brush =
                Brush.linearGradient(
                  colors =
                    listOf(
                      colors.chromeLight.copy(alpha = 0.72f),
                      colors.cyanGlow.copy(alpha = 0.65f),
                      colors.violetGlow.copy(alpha = 0.58f),
                      colors.crimsonGlow.copy(alpha = 0.38f),
                    ),
                ),
              shape = RoundedCornerShape(cornerRadius),
            ),
        contentAlignment = Alignment.Center,
      ) {
        Image(
          painter = painterResource(id = R.drawable.zorvex_icon_foreground),
          contentDescription = stringResource(id = R.string.zorvex_emblem_cd),
          contentScale = ContentScale.Crop,
          modifier =
            Modifier.size(emblemBoxSize - 4.dp)
              .clip(RoundedCornerShape(cornerRadius - 2.dp)),
        )
      }
    }

    Spacer(modifier = Modifier.height(if (compactMode) 14.dp else 20.dp))

    Text(
      text = stringResource(id = R.string.zorvex_wordmark),
      style = baseWordmarkStyle.copy(brush = wordmarkBrush),
      textAlign = TextAlign.Center,
      modifier = Modifier.testTag("zorvex_wordmark"),
    )

    Spacer(modifier = Modifier.height(if (compactMode) 6.dp else 10.dp))

    Text(
      text = stringResource(id = R.string.zorvex_tagline),
      style = MaterialTheme.typography.titleMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      textAlign = TextAlign.Center,
      modifier = Modifier.padding(horizontal = 8.dp).testTag("zorvex_tagline"),
    )
  }
}
