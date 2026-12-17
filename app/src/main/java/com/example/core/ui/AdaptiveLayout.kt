package com.example.core.ui

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Container-based responsive width classifications derived from BoxWithConstraints rather than
 * fixed device display metrics, ensuring proper adaptation on foldables, tablets, and multi-window.
 */
enum class ZorvexWidthClass {
  Compact,
  Medium,
  Expanded,
}

data class AdaptiveMetrics(
  val widthClass: ZorvexWidthClass,
  val isShortHeight: Boolean,
  val maxContentWidth: Dp,
  val horizontalPadding: Dp,
)

fun resolveAdaptiveMetrics(
  availableWidth: Dp,
  availableHeight: Dp,
): AdaptiveMetrics {
  val widthClass =
    when {
      availableWidth < 600.dp -> ZorvexWidthClass.Compact
      availableWidth < 840.dp -> ZorvexWidthClass.Medium
      else -> ZorvexWidthClass.Expanded
    }

  val maxContentWidth =
    when (widthClass) {
      ZorvexWidthClass.Compact -> 520.dp
      ZorvexWidthClass.Medium -> 620.dp
      ZorvexWidthClass.Expanded -> 760.dp
    }

  val horizontalPadding =
    when (widthClass) {
      ZorvexWidthClass.Compact -> 24.dp
      ZorvexWidthClass.Medium -> 40.dp
      ZorvexWidthClass.Expanded -> 56.dp
    }

  return AdaptiveMetrics(
    widthClass = widthClass,
    isShortHeight = availableHeight < 520.dp,
    maxContentWidth = maxContentWidth,
    horizontalPadding = horizontalPadding,
  )
}
