package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.example.ui.theme.ZorvexThemeTokens

/**
 * Full-bleed dark obsidian backdrop featuring subtle animated violet, cyan, and crimson ambient
 * light fields alongside a restrained architectural coordinate grid.
 */
@Composable
fun AtmosphericBackdrop(
  modifier: Modifier = Modifier,
  content: @Composable BoxScope.() -> Unit,
) {
  val colors = ZorvexThemeTokens.colors
  val transition = rememberInfiniteTransition(label = "zorvex_atmosphere")

  val drift by
    transition.animateFloat(
      initialValue = 0f,
      targetValue = 1f,
      animationSpec =
        infiniteRepeatable(
          animation = tween(durationMillis = 8000, easing = FastOutSlowInEasing),
          repeatMode = RepeatMode.Reverse,
        ),
      label = "ambient_drift",
    )

  Box(modifier = modifier.fillMaxSize().background(colors.obsidianBackdrop)) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val w = size.width
      val h = size.height

      // Base vertical depth gradient
      drawRect(
        brush =
          Brush.verticalGradient(
            colors = listOf(colors.obsidianBackdrop, colors.deepVoid, colors.obsidianBackdrop),
          ),
      )

      // Subtle purple halo (upper right)
      val violetCenter = Offset(x = w * (0.82f - drift * 0.06f), y = h * (0.18f + drift * 0.04f))
      drawCircle(
        brush =
          Brush.radialGradient(
            colors = listOf(colors.violetSoft.copy(alpha = 0.24f), Color.Transparent),
            center = violetCenter,
            radius = maxOf(w, h) * 0.55f,
          ),
        center = violetCenter,
        radius = maxOf(w, h) * 0.55f,
      )

      // Subtle cyan halo (upper left / mid)
      val cyanCenter = Offset(x = w * (0.16f + drift * 0.05f), y = h * (0.34f - drift * 0.03f))
      drawCircle(
        brush =
          Brush.radialGradient(
            colors = listOf(colors.cyanSoft.copy(alpha = 0.18f), Color.Transparent),
            center = cyanCenter,
            radius = maxOf(w, h) * 0.48f,
          ),
        center = cyanCenter,
        radius = maxOf(w, h) * 0.48f,
      )

      // Subtle crimson accent glow (lower right)
      val crimsonCenter = Offset(x = w * (0.76f + drift * 0.04f), y = h * (0.84f - drift * 0.03f))
      drawCircle(
        brush =
          Brush.radialGradient(
            colors = listOf(colors.crimsonSoft.copy(alpha = 0.16f), Color.Transparent),
            center = crimsonCenter,
            radius = maxOf(w, h) * 0.42f,
          ),
        center = crimsonCenter,
        radius = maxOf(w, h) * 0.42f,
      )

      // Ultra-subtle architectural coordinate grid lines
      val gridStep = 72f
      val gridColor = colors.hairlineBorder.copy(alpha = 0.08f)
      var x = 0f
      while (x <= w) {
        drawLine(color = gridColor, start = Offset(x, 0f), end = Offset(x, h), strokeWidth = 1f)
        x += gridStep
      }
      var y = 0f
      while (y <= h) {
        drawLine(color = gridColor, start = Offset(0f, y), end = Offset(w, y), strokeWidth = 1f)
        y += gridStep
      }
    }

    content()
  }
}
