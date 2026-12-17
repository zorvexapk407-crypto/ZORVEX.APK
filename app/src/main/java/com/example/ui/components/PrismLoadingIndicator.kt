package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.ZorvexThemeTokens
import kotlin.math.cos
import kotlin.math.sin

/**
 * Futuristic orbital prism loading indicator combining counter-rotating cyan, purple, and crimson
 * light arcs around a pulsing liquid-chrome core.
 */
@Composable
fun PrismLoadingIndicator(
  progress: Float,
  isReady: Boolean,
  modifier: Modifier = Modifier,
  size: Dp = 84.dp,
) {
  val colors = ZorvexThemeTokens.colors
  val transition = rememberInfiniteTransition(label = "prism_orbit")

  val outerRotation by
    transition.animateFloat(
      initialValue = 0f,
      targetValue = 360f,
      animationSpec =
        infiniteRepeatable(
          animation = tween(durationMillis = 2800, easing = LinearEasing),
          repeatMode = RepeatMode.Restart,
        ),
      label = "outer_rotation",
    )

  val innerRotation by
    transition.animateFloat(
      initialValue = 360f,
      targetValue = 0f,
      animationSpec =
        infiniteRepeatable(
          animation = tween(durationMillis = 2100, easing = LinearEasing),
          repeatMode = RepeatMode.Restart,
        ),
      label = "inner_rotation",
    )

  val corePulse by
    transition.animateFloat(
      initialValue = 0.72f,
      targetValue = 1.0f,
      animationSpec =
        infiniteRepeatable(
          animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
          repeatMode = RepeatMode.Reverse,
        ),
      label = "core_pulse",
    )

  val animatedProgress by
    animateFloatAsState(
      targetValue = progress.coerceIn(0f, 1f),
      animationSpec = spring(dampingRatio = 0.85f, stiffness = 240f),
      label = "animated_progress",
    )

  Box(
    modifier = modifier.size(size).testTag("prism_loading_indicator"),
    contentAlignment = Alignment.Center,
  ) {
    Canvas(modifier = Modifier.size(size)) {
      val strokeOuter = this.size.minDimension * 0.055f
      val strokeInner = this.size.minDimension * 0.045f
      val center = Offset(this.size.width / 2f, this.size.height / 2f)

      // Ambient holographic glow behind prism core
      drawCircle(
        brush =
          Brush.radialGradient(
            colors =
              listOf(
                (if (isReady) colors.statusSuccess else colors.cyanGlow).copy(alpha = 0.24f * corePulse),
                colors.violetGlow.copy(alpha = 0.14f),
                androidx.compose.ui.graphics.Color.Transparent,
              ),
            center = center,
            radius = this.size.minDimension * 0.52f,
          ),
        radius = this.size.minDimension * 0.52f,
        center = center,
      )

      // Faint hairline orbital track
      drawCircle(
        color = colors.hairlineBorder.copy(alpha = 0.34f),
        radius = (this.size.minDimension - strokeOuter) / 2f,
        style = Stroke(width = 1.4f),
      )

      // Outer progress / cyan-to-violet arc
      val outerInset = strokeOuter / 2f
      val outerSize = Size(this.size.width - strokeOuter, this.size.height - strokeOuter)
      val outerSweep = if (isReady) 360f else (84f + 250f * animatedProgress)
      drawArc(
        brush =
          Brush.sweepGradient(
            colors =
              listOf(
                colors.cyanGlow,
                colors.violetGlow,
                colors.crimsonGlow,
                colors.cyanGlow,
              ),
            center = center,
          ),
        startAngle = if (isReady) -90f else outerRotation,
        sweepAngle = outerSweep,
        useCenter = false,
        topLeft = Offset(outerInset, outerInset),
        size = outerSize,
        style = Stroke(width = strokeOuter, cap = StrokeCap.Round),
      )

      // Inner counter-rotating chrome & violet arc
      val innerPadding = this.size.minDimension * 0.19f
      val innerSize =
        Size(this.size.width - innerPadding * 2f, this.size.height - innerPadding * 2f)
      drawArc(
        brush =
          Brush.linearGradient(
            colors = listOf(colors.chromeLight, colors.violetGlow, colors.cyanGlow),
          ),
        startAngle = innerRotation,
        sweepAngle = if (isReady) 250f else 175f,
        useCenter = false,
        topLeft = Offset(innerPadding, innerPadding),
        size = innerSize,
        style = Stroke(width = strokeInner, cap = StrokeCap.Round),
      )

      // Orbiting sparks on outer & inner rings
      val orbitRadius = (this.size.minDimension - strokeOuter) / 2f
      val rad = Math.toRadians(outerRotation.toDouble())
      val sparkOffset =
        Offset(
          x = center.x + (orbitRadius * cos(rad)).toFloat(),
          y = center.y + (orbitRadius * sin(rad)).toFloat(),
        )
      drawCircle(
        color = if (isReady) colors.statusSuccess else colors.crimsonGlow,
        radius = strokeOuter * 0.84f,
        center = sparkOffset,
      )

      val innerOrbitR = (this.size.minDimension - innerPadding * 2f) / 2f
      val innerRad = Math.toRadians(innerRotation.toDouble())
      drawCircle(
        color = colors.chromeLight,
        radius = strokeInner * 0.7f,
        center =
          Offset(
            x = center.x + (innerOrbitR * cos(innerRad)).toFloat(),
            y = center.y + (innerOrbitR * sin(innerRad)).toFloat(),
          ),
      )

      // Central pulsing prism core
      val coreRadius = this.size.minDimension * 0.15f * corePulse
      drawCircle(
        brush =
          Brush.radialGradient(
            colors =
              listOf(
                colors.chromeLight,
                if (isReady) colors.statusSuccess else colors.cyanGlow,
                colors.violetSoft,
              ),
            center = center,
            radius = coreRadius * 2.1f,
          ),
        radius = coreRadius,
        center = center,
      )
    }
  }
}
