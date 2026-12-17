package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import com.example.ui.theme.ZorvexThemeTokens

/**
 * Reusable liquid-glass surface with subtle specular chrome rim, translucent obsidian fill, and
 * tri-accent edge reflection.
 */
@Composable
fun LiquidGlassSurface(
  modifier: Modifier = Modifier,
  shape: Shape = MaterialTheme.shapes.large,
  content: @Composable BoxScope.() -> Unit,
) {
  val colors = ZorvexThemeTokens.colors
  val chromeBorderBrush =
    Brush.linearGradient(
      colors =
        listOf(
          colors.glassHighlight,
          colors.cyanSoft,
          colors.violetSoft,
          colors.crimsonSoft.copy(alpha = 0.25f),
          colors.hairlineBorder,
        ),
    )

  Surface(
    modifier = modifier,
    shape = shape,
    color = Color.Transparent,
    border = BorderStroke(1.dp, chromeBorderBrush),
    tonalElevation = 0.dp,
    shadowElevation = if (colors.isDark) 18.dp else 8.dp,
  ) {
    Box(
      modifier =
        Modifier.fillMaxWidth()
          .background(
            brush =
              Brush.verticalGradient(
                colors =
                  if (colors.isDark) {
                    listOf(
                      colors.glassFill.copy(alpha = 0.84f),
                      colors.deepVoid.copy(alpha = 0.78f),
                    )
                  } else {
                    listOf(
                      colors.glassFill.copy(alpha = 0.92f),
                      colors.deepVoid.copy(alpha = 0.72f),
                    )
                  },
              ),
          )
          .drawWithContent {
            drawContent()
            // Top glossy specular highlight line
            drawLine(
              brush =
                Brush.horizontalGradient(
                  colors =
                    listOf(
                      Color.Transparent,
                      colors.chromeLight.copy(alpha = 0.26f),
                      colors.cyanGlow.copy(alpha = 0.22f),
                      Color.Transparent,
                    ),
                ),
              start = Offset(size.width * 0.12f, 1.5f),
              end = Offset(size.width * 0.88f, 1.5f),
              strokeWidth = 2f,
            )
          },
      content = content,
    )
  }
}
