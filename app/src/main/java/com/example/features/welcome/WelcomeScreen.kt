package com.example.features.welcome

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.core.ui.ZorvexWidthClass
import com.example.core.ui.resolveAdaptiveMetrics
import com.example.ui.components.AtmosphericBackdrop
import com.example.ui.components.ChromeWordmark
import com.example.ui.components.LiquidGlassSurface
import com.example.ui.components.PrismLoadingIndicator
import com.example.ui.components.ZorvexFloatingAppIconsShowcase
import com.example.ui.theme.ZorvexThemeTokens
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun WelcomeScreen(
  viewModel: WelcomeViewModel,
  onContinue: () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  WelcomeScreenContent(uiState = uiState, onContinue = onContinue, modifier = modifier)
}

@Composable
fun WelcomeScreenContent(
  uiState: WelcomeUiState,
  onContinue: () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  var heroVisible by remember { mutableStateOf(false) }
  var showcaseVisible by remember { mutableStateOf(false) }
  LaunchedEffect(Unit) {
    heroVisible = true
    showcaseVisible = true
  }
  LaunchedEffect(uiState.isReady) {
    if (uiState.isReady) {
      kotlinx.coroutines.delay(750L)
      onContinue()
    }
  }

  AtmosphericBackdrop(modifier = modifier.testTag("welcome_screen")) {
    WelcomeCosmicParticlesLayer(modifier = Modifier.fillMaxSize())
    Scaffold(
      containerColor = Color.Transparent,
      contentWindowInsets = WindowInsets.safeDrawing,
    ) { innerPadding ->
      BoxWithConstraints(
        modifier =
          Modifier.fillMaxSize()
            .padding(innerPadding),
        contentAlignment = Alignment.Center,
      ) {
        val availableHeight = maxHeight
        val metrics = resolveAdaptiveMetrics(maxWidth, maxHeight)
        val useSideBySide =
          metrics.widthClass == ZorvexWidthClass.Expanded || metrics.isShortHeight

        Column(
          modifier =
            Modifier.fillMaxSize()
              .widthIn(max = metrics.maxContentWidth)
              .padding(horizontal = metrics.horizontalPadding, vertical = 20.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.SpaceBetween,
        ) {
          StageHeaderPill(
            isReady = uiState.isReady,
          )

          AnimatedVisibility(
            visible = heroVisible,
            enter =
              fadeIn(animationSpec = tween(durationMillis = 520)) +
                scaleIn(
                  initialScale = 0.88f,
                  animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
                ) +
                slideInVertically(
                  initialOffsetY = { it / 10 },
                  animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing),
                ),
            modifier = Modifier.weight(1f).fillMaxWidth(),
          ) {
            if (useSideBySide) {
              Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterHorizontally),
              ) {
                Column(
                  modifier = Modifier.weight(1f),
                  horizontalAlignment = Alignment.CenterHorizontally,
                  verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  ChromeWordmark(compactMode = true)
                  AnimatedVisibility(
                    visible = showcaseVisible,
                    enter = fadeIn(tween(650)) + scaleIn(initialScale = 0.85f, animationSpec = tween(650)),
                  ) {
                    ZorvexFloatingAppIconsShowcase(compact = true)
                  }
                }
                BootstrapGlassModule(
                  uiState = uiState,
                  compactMode = true,
                  onContinue = onContinue,
                  modifier = Modifier.weight(1f),
                )
              }
            } else {
              val isCompactPortrait = availableHeight < 740.dp
              Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceEvenly,
              ) {
                ChromeWordmark(compactMode = isCompactPortrait)
                AnimatedVisibility(
                  visible = showcaseVisible,
                  enter = fadeIn(tween(650)) + scaleIn(initialScale = 0.86f, animationSpec = tween(650)),
                ) {
                  ZorvexFloatingAppIconsShowcase(compact = isCompactPortrait)
                }
                BootstrapGlassModule(
                  uiState = uiState,
                  compactMode = isCompactPortrait,
                  onContinue = onContinue,
                  modifier = Modifier.fillMaxWidth(),
                )
              }
            }
          }

          Spacer(modifier = Modifier.height(8.dp))
        }
      }
    }
  }
}

@Composable
private fun WelcomeCosmicParticlesLayer(modifier: Modifier = Modifier) {
  val colors = ZorvexThemeTokens.colors
  val transition = rememberInfiniteTransition(label = "welcome_cosmic_aurora")
  val phase by
    transition.animateFloat(
      initialValue = 0f,
      targetValue = (2f * PI).toFloat(),
      animationSpec = infiniteRepeatable(animation = tween(9000, easing = LinearEasing), repeatMode = RepeatMode.Restart),
      label = "welcome_particle_phase",
    )

  Canvas(modifier = modifier) {
    val w = size.width
    val h = size.height
    // Soft orbiting cosmic aurora ring
    drawCircle(
      brush =
        Brush.sweepGradient(
          colors =
            listOf(
              colors.cyanGlow.copy(alpha = 0.10f),
              colors.violetGlow.copy(alpha = 0.16f),
              colors.crimsonGlow.copy(alpha = 0.08f),
              colors.cyanGlow.copy(alpha = 0.10f),
            ),
        ),
      radius = minOf(w, h) * 0.48f,
      center = Offset(w * 0.5f, h * 0.42f),
      style = Stroke(width = 2.dp.toPx()),
    )
    // Floating luminous particles
    val particleCount = 14
    for (i in 0 until particleCount) {
      val angle = phase + (i * (2f * PI.toFloat() / particleCount))
      val rx = w * (0.18f + (i % 5) * 0.15f)
      val ry = h * (0.14f + (i % 4) * 0.18f)
      val cx = (w * 0.5f + cos(angle) * rx * 0.45f).coerceIn(16f, w - 16f)
      val cy = (h * 0.46f + sin(angle * 1.2f) * ry * 0.5f).coerceIn(24f, h - 24f)
      val pColor =
        when (i % 3) {
          0 -> colors.cyanGlow
          1 -> colors.violetGlow
          else -> colors.chromeLight
        }
      drawCircle(
        color = pColor.copy(alpha = 0.25f + 0.2f * sin(phase + i)),
        radius = (2.5f + (i % 3) * 1.4f).dp.toPx(),
        center = Offset(cx, cy),
      )
    }
  }
}

@Composable
private fun StageHeaderPill(
  isReady: Boolean,
) {
  val colors = ZorvexThemeTokens.colors
  val indicatorColor = if (isReady) colors.statusSuccess else colors.cyanGlow

  Row(
    modifier =
      Modifier.clip(RoundedCornerShape(100.dp))
        .background(colors.glassFill)
        .border(1.dp, colors.hairlineBorder, RoundedCornerShape(100.dp))
        .padding(horizontal = 16.dp, vertical = 8.dp)
        .testTag("stage_header_pill"),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Box(
      modifier =
        Modifier.size(8.dp)
          .clip(CircleShape)
          .background(indicatorColor),
    )
    Text(
      text = stringResource(id = R.string.welcome_stage_label),
      style = MaterialTheme.typography.labelSmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Text(
      text = if (isReady) "LIVE" else "LOADING",
      style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
      color = indicatorColor,
    )
  }
}

@Composable
private fun BootstrapGlassModule(
  uiState: WelcomeUiState,
  compactMode: Boolean,
  onContinue: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = ZorvexThemeTokens.colors
  val headlineText =
    when (uiState.phase) {
      BootstrapPhase.INITIALIZING -> stringResource(id = R.string.welcome_status_initializing)
      BootstrapPhase.VERIFYING_NAVIGATION ->
        stringResource(id = R.string.welcome_status_verifying_nav)
      BootstrapPhase.PREPARING_GATEWAYS ->
        stringResource(id = R.string.welcome_status_verifying_gateways)
      BootstrapPhase.READY -> stringResource(id = R.string.welcome_status_ready)
    }

  val detailText =
    when (uiState.phase) {
      BootstrapPhase.INITIALIZING ->
        stringResource(id = R.string.welcome_status_detail_initializing)
      BootstrapPhase.VERIFYING_NAVIGATION -> stringResource(id = R.string.welcome_status_detail_nav)
      BootstrapPhase.PREPARING_GATEWAYS ->
        stringResource(id = R.string.welcome_status_detail_gateways)
      BootstrapPhase.READY -> stringResource(id = R.string.welcome_status_detail_ready)
    }

  LiquidGlassSurface(
    modifier = modifier.testTag("bootstrap_glass_module"),
    shape = MaterialTheme.shapes.large,
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = if (compactMode) 20.dp else 26.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      PrismLoadingIndicator(
        progress = uiState.progress,
        isReady = uiState.isReady,
        size = if (compactMode) 68.dp else 84.dp,
      )

      Spacer(modifier = Modifier.height(if (compactMode) 16.dp else 20.dp))

      AnimatedContent(
        targetState = headlineText,
        transitionSpec = {
          fadeIn(tween(240)) togetherWith fadeOut(tween(180))
        },
        label = "status_headline_transition",
      ) { label ->
        Text(
          text = label,
          style = MaterialTheme.typography.labelLarge,
          color = if (uiState.isReady) colors.statusSuccess else colors.cyanGlow,
          textAlign = TextAlign.Center,
          modifier = Modifier.testTag("welcome_status_headline"),
        )
      }

      Spacer(modifier = Modifier.height(8.dp))

      Text(
        text = detailText,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier.testTag("welcome_status_detail"),
      )

      Spacer(modifier = Modifier.height(18.dp))

      LinearProgressIndicator(
        progress = { uiState.progress },
        modifier =
          Modifier.fillMaxWidth()
            .height(4.dp)
            .clip(RoundedCornerShape(100.dp))
            .testTag("welcome_progress_bar"),
        color = if (uiState.isReady) colors.statusSuccess else colors.cyanGlow,
        trackColor = colors.hairlineBorder,
        strokeCap = StrokeCap.Round,
      )

      AnimatedVisibility(visible = uiState.isReady) {
        Column(modifier = Modifier.fillMaxWidth()) {
          Spacer(modifier = Modifier.height(18.dp))
          Button(
            onClick = onContinue,
            modifier =
              Modifier.fillMaxWidth()
                .minimumInteractiveComponentSize()
                .testTag("enter_zorvex_button"),
            shape = RoundedCornerShape(14.dp),
            colors =
              ButtonDefaults.buttonColors(
                containerColor = colors.cyanGlow,
                contentColor = colors.obsidianBackdrop,
              ),
          ) {
            Text(text = stringResource(id = R.string.welcome_enter_action))
          }
        }
      }
    }
  }
}
