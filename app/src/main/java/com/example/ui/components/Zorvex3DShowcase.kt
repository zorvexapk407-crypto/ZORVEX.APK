package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.features.profile.LevelSymbolKind
import com.example.features.profile.ProfileLevelCalculator
import com.example.ui.theme.OverlayAmber
import com.example.ui.theme.OverlayMint
import com.example.ui.theme.ZorvexChromeLight
import com.example.ui.theme.ZorvexChromeMid
import com.example.ui.theme.ZorvexChromeShadow
import com.example.ui.theme.ZorvexCrimson
import com.example.ui.theme.ZorvexCyan
import com.example.ui.theme.ZorvexThemeTokens
import com.example.ui.theme.ZorvexViolet
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Video-1 inspired 3D floating rounded-square neon app icons orbiting ZORVEX functions
 * (Camera Studio, Music Mix, Discover, Encrypted Inbox, AI Studio, Publish Upload).
 */
@Composable
fun ZorvexFloatingAppIconsShowcase(
  modifier: Modifier = Modifier,
  compact: Boolean = false,
) {
  val colors = ZorvexThemeTokens.colors
  val transition = rememberInfiniteTransition(label = "floating_3d_tiles")
  val phase by
    transition.animateFloat(
      initialValue = 0f,
      targetValue = (2f * PI).toFloat(),
      animationSpec =
        infiniteRepeatable(
          animation = tween(durationMillis = 5600, easing = LinearEasing),
          repeatMode = RepeatMode.Restart,
        ),
      label = "float_phase",
    )

  val tiles =
    remember {
      listOf(
        Triple("8K Studio", Icons.Filled.Videocam, ZorvexCyan),
        Triple("Synth Audio", Icons.Filled.MusicNote, ZorvexViolet),
        Triple("AI Spark", Icons.Filled.AutoAwesome, ZorvexCrimson),
        Triple("Discover", Icons.Filled.Explore, OverlayMint),
        Triple("Live Inbox", Icons.Filled.ChatBubble, ZorvexCyan),
        Triple("Fast Upload", Icons.Filled.RocketLaunch, OverlayAmber),
      )
    }

  val rowSpacing = if (compact) 6.dp else 10.dp
  val colSpacing = if (compact) 8.dp else 12.dp
  val tileSize = if (compact) 38.dp else 54.dp

  Column(
    modifier = modifier.testTag("zorvex_3d_floating_showcase"),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(rowSpacing),
  ) {
    Row(
      horizontalArrangement = Arrangement.spacedBy(colSpacing, Alignment.CenterHorizontally),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      tiles.take(3).forEachIndexed { idx, (label, icon, accent) ->
        Floating3DNeonTile(
          label = label,
          icon = icon,
          accent = accent,
          floatOffsetY = sin(phase + idx * 1.15f) * (if (compact) 3f else 6f),
          tiltDeg = if (idx == 0) -10f else if (idx == 2) 10f else 0f,
          surfaceColor = colors.obsidianBackdrop,
          tileSize = tileSize,
          showLabel = !compact,
        )
      }
    }
    Row(
      horizontalArrangement = Arrangement.spacedBy(colSpacing, Alignment.CenterHorizontally),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      tiles.drop(3).forEachIndexed { idx, (label, icon, accent) ->
        Floating3DNeonTile(
          label = label,
          icon = icon,
          accent = accent,
          floatOffsetY = cos(phase + idx * 1.25f) * (if (compact) 3f else 6f),
          tiltDeg = if (idx == 0) 9f else if (idx == 2) -9f else 0f,
          surfaceColor = colors.obsidianBackdrop,
          tileSize = tileSize,
          showLabel = !compact,
        )
      }
    }
  }
}

@Composable
private fun Floating3DNeonTile(
  label: String,
  icon: ImageVector,
  accent: Color,
  floatOffsetY: Float,
  tiltDeg: Float,
  surfaceColor: Color,
  tileSize: Dp = 54.dp,
  showLabel: Boolean = true,
) {
  Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(4.dp),
    modifier =
      Modifier.graphicsLayer {
        translationY = floatOffsetY
        rotationZ = tiltDeg * 0.45f
        rotationY = tiltDeg
        cameraDistance = 14f * density
      },
  ) {
    Box(
      modifier =
        Modifier.size(tileSize)
          .clip(RoundedCornerShape(if (tileSize < 44.dp) 12.dp else 16.dp))
          .background(
            Brush.linearGradient(
              colors =
                listOf(
                  surfaceColor.copy(alpha = 0.92f),
                  accent.copy(alpha = 0.18f),
                ),
            ),
          )
          .border(
            width = 1.4.dp,
            brush =
              Brush.linearGradient(
                colors = listOf(accent.copy(alpha = 0.95f), ZorvexChromeLight.copy(alpha = 0.45f), ZorvexViolet),
              ),
            shape = RoundedCornerShape(if (tileSize < 44.dp) 12.dp else 16.dp),
          ),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        imageVector = icon,
        contentDescription = label,
        tint = accent,
        modifier = Modifier.size(if (tileSize < 44.dp) 20.dp else 25.dp),
      )
    }
    if (showLabel) {
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

/**
 * Image-2 inspired brushed 3D metallic hexagonal verification shield with dual bottom ribbons and
 * sculpted white checkmark.
 */
@Composable
fun ZorvexMetallicVerifiedBadge(
  modifier: Modifier = Modifier,
  size: Dp = 22.dp,
  showRibbons: Boolean = true,
) {
  Canvas(modifier = modifier.size(size)) {
    val w = this.size.width
    val h = this.size.height
    val cx = w / 2f
    val cy = if (showRibbons) h * 0.44f else h * 0.5f
    val radius = if (showRibbons) minOf(w, h) * 0.39f else minOf(w, h) * 0.45f

    if (showRibbons) {
      val leftRibbon =
        Path().apply {
          moveTo(cx - radius * 0.62f, cy + radius * 0.58f)
          lineTo(cx - radius * 0.95f, h * 0.95f)
          lineTo(cx - radius * 0.55f, h * 0.87f)
          lineTo(cx - radius * 0.25f, h * 0.98f)
          lineTo(cx - radius * 0.08f, cy + radius * 0.68f)
          close()
        }
      val rightRibbon =
        Path().apply {
          moveTo(cx + radius * 0.08f, cy + radius * 0.68f)
          lineTo(cx + radius * 0.28f, h * 0.98f)
          lineTo(cx + radius * 0.56f, h * 0.87f)
          lineTo(cx + radius * 0.95f, h * 0.95f)
          lineTo(cx + radius * 0.62f, cy + radius * 0.58f)
          close()
        }
      val ribbonBrush =
        Brush.linearGradient(
          colors = listOf(Color(0xFF7C63FF), Color(0xFF4932CC), ZorvexChromeMid),
        )
      drawPath(leftRibbon, brush = ribbonBrush)
      drawPath(rightRibbon, brush = ribbonBrush)
    }

    fun buildHex(r: Float, offsetY: Float = 0f): Path {
      val p = Path()
      for (i in 0 until 6) {
        val angle = (PI / 3.0) * i - (PI / 2.0)
        val px = cx + (r * cos(angle)).toFloat()
        val py = cy + offsetY + (r * sin(angle)).toFloat()
        if (i == 0) p.moveTo(px, py) else p.lineTo(px, py)
      }
      p.close()
      return p
    }

    // Drop shadow rim
    drawPath(
      path = buildHex(radius * 1.03f, offsetY = h * 0.03f),
      color = Color(0xFF28224A).copy(alpha = 0.65f),
    )

    // Brushed metallic silver outer hexagon
    drawPath(
      path = buildHex(radius),
      brush =
        Brush.linearGradient(
          colors = listOf(Color(0xFFFFFFFF), Color(0xFFD5DCFA), Color(0xFF9196C9), Color(0xFFEFF2FF)),
          start = Offset.Zero,
          end = Offset(w, h),
        ),
    )
    drawPath(
      path = buildHex(radius),
      color = ZorvexChromeLight.copy(alpha = 0.7f),
      style = Stroke(width = (radius * 0.09f).coerceAtLeast(1f)),
    )

    // Deep sapphire/violet recessed inner hexagon
    drawPath(
      path = buildHex(radius * 0.72f),
      brush =
        Brush.linearGradient(
          colors = listOf(Color(0xFF3E2CE6), Color(0xFF6B53FF), Color(0xFF24168F)),
          start = Offset(cx - radius, cy - radius),
          end = Offset(cx + radius, cy + radius),
        ),
    )

    // Crisp beveled checkmark
    val checkPath =
      Path().apply {
        moveTo(cx - radius * 0.34f, cy + radius * 0.02f)
        lineTo(cx - radius * 0.09f, cy + radius * 0.27f)
        lineTo(cx + radius * 0.37f, cy - radius * 0.22f)
      }
    drawPath(
      path = checkPath,
      color = Color.White,
      style =
        Stroke(
          width = (radius * 0.23f).coerceAtLeast(1.8f),
          cap = StrokeCap.Round,
          join = StrokeJoin.Round,
        ),
    )
  }
}

/**
 * Video-2 inspired full-screen verification reveal celebration shown once when a user earns
 * the ZORVEX Verified badge.
 */
@Composable
fun VerifiedCelebrationOverlay(
  visible: Boolean,
  username: String,
  onDismiss: () -> Unit,
) {
  if (!visible) return
  val colors = ZorvexThemeTokens.colors
  var animateIn by remember { mutableStateOf(false) }
  LaunchedEffect(Unit) { animateIn = true }

  val badgeScale by
    animateFloatAsState(
      targetValue = if (animateIn) 1f else 0.3f,
      animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
      label = "verified_reveal_scale",
    )
  val infiniteTransition = rememberInfiniteTransition(label = "verified_orbit")
  val haloRotation by
    infiniteTransition.animateFloat(
      initialValue = 0f,
      targetValue = 360f,
      animationSpec = infiniteRepeatable(animation = tween(6000, easing = LinearEasing)),
      label = "verified_halo_rot",
    )

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Box(
      modifier =
        Modifier.fillMaxSize()
          .background(colors.obsidianBackdrop.copy(alpha = 0.9f))
          .padding(24.dp)
          .testTag("verified_celebration_overlay"),
      contentAlignment = Alignment.Center,
    ) {
      AnimatedVisibility(
        visible = animateIn,
        enter = fadeIn(tween(350)) + scaleIn(initialScale = 0.85f, animationSpec = tween(420, easing = FastOutSlowInEasing)),
        exit = fadeOut(tween(200)),
      ) {
        LiquidGlassSurface(modifier = Modifier.fillMaxWidth()) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
          ) {
            Box(
              modifier = Modifier.size(152.dp),
              contentAlignment = Alignment.Center,
            ) {
              // Morphing halo burst
              Canvas(modifier = Modifier.fillMaxSize().graphicsLayer { rotationZ = haloRotation }) {
                val c = Offset(this.size.width / 2f, this.size.height / 2f)
                val r = this.size.minDimension * 0.45f
                for (i in 0 until 8) {
                  val ang = (PI / 4.0 * i).toFloat()
                  val p = Offset(c.x + r * cos(ang), c.y + r * sin(ang))
                  drawCircle(
                    color = if (i % 2 == 0) ZorvexCyan.copy(alpha = 0.5f) else ZorvexViolet.copy(alpha = 0.55f),
                    radius = 5.dp.toPx(),
                    center = p,
                  )
                }
              }
              ZorvexMetallicVerifiedBadge(
                size = 116.dp,
                showRibbons = true,
                modifier = Modifier.scale(badgeScale),
              )
            }

            Text(
              text = stringResource(id = R.string.verified_reveal_title),
              style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
              color = colors.chromeLight,
              textAlign = TextAlign.Center,
            )
            Text(
              text = stringResource(id = R.string.verified_reveal_subtitle, username),
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              textAlign = TextAlign.Center,
            )

            Button(
              onClick = onDismiss,
              colors =
                ButtonDefaults.buttonColors(
                  containerColor = colors.cyanGlow,
                  contentColor = colors.obsidianBackdrop,
                ),
              shape = RoundedCornerShape(14.dp),
              modifier =
                Modifier.fillMaxWidth()
                  .minimumInteractiveComponentSize()
                  .testTag("verified_celebration_dismiss_button"),
            ) {
              Text(
                text = stringResource(id = R.string.verified_reveal_cta),
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
              )
            }
          }
        }
      }
    }
  }
}

/**
 * Unique geometric emblem badge rendered for each ZORVEX Level (1..10).
 */
@Composable
fun LevelSymbolBadge(
  level: Int,
  modifier: Modifier = Modifier,
  compact: Boolean = false,
) {
  val tier = remember(level) { ProfileLevelCalculator.tierForLevel(level) }
  val colors = ZorvexThemeTokens.colors

  Row(
    modifier =
      modifier
        .clip(RoundedCornerShape(100.dp))
        .background(tier.accentColor.copy(alpha = 0.16f))
        .border(1.dp, tier.accentColor.copy(alpha = 0.55f), RoundedCornerShape(100.dp))
        .padding(horizontal = if (compact) 7.dp else 10.dp, vertical = if (compact) 3.dp else 5.dp)
        .testTag("level_symbol_badge_$level"),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(5.dp),
  ) {
    Canvas(modifier = Modifier.size(if (compact) 12.dp else 16.dp)) {
      val cx = this.size.width / 2f
      val cy = this.size.height / 2f
      val r = this.size.minDimension * 0.44f
      val stroke = Stroke(width = (r * 0.25f).coerceAtLeast(1.4f), cap = StrokeCap.Round, join = StrokeJoin.Round)
      when (tier.symbolKind) {
        LevelSymbolKind.SPARK -> {
          val p =
            Path().apply {
              moveTo(cx, cy - r)
              lineTo(cx + r * 0.35f, cy - r * 0.35f)
              lineTo(cx + r, cy)
              lineTo(cx + r * 0.35f, cy + r * 0.35f)
              lineTo(cx, cy + r)
              lineTo(cx - r * 0.35f, cy + r * 0.35f)
              lineTo(cx - r, cy)
              lineTo(cx - r * 0.35f, cy - r * 0.35f)
              close()
            }
          drawPath(p, color = tier.accentColor)
        }
        LevelSymbolKind.SIGNAL_WAVE -> {
          drawCircle(color = tier.accentColor, radius = r * 0.32f, center = Offset(cx, cy))
          drawCircle(color = tier.accentColor, radius = r * 0.72f, center = Offset(cx, cy), style = stroke)
          drawCircle(color = tier.accentColor.copy(alpha = 0.6f), radius = r, center = Offset(cx, cy), style = stroke)
        }
        LevelSymbolKind.PRISM_DIAMOND -> {
          val p =
            Path().apply {
              moveTo(cx, cy - r)
              lineTo(cx + r * 0.85f, cy)
              lineTo(cx, cy + r)
              lineTo(cx - r * 0.85f, cy)
              close()
            }
          drawPath(p, color = tier.accentColor)
        }
        LevelSymbolKind.CHROME_SHIELD -> {
          val p =
            Path().apply {
              moveTo(cx - r * 0.75f, cy - r * 0.85f)
              lineTo(cx + r * 0.75f, cy - r * 0.85f)
              lineTo(cx + r * 0.75f, cy + r * 0.1f)
              lineTo(cx, cy + r)
              lineTo(cx - r * 0.75f, cy + r * 0.1f)
              close()
            }
          drawPath(p, color = tier.accentColor, style = stroke)
        }
        LevelSymbolKind.APEX_STAR -> {
          val p = Path()
          for (i in 0 until 10) {
            val rad = if (i % 2 == 0) r else r * 0.45f
            val a = (PI / 5.0 * i - PI / 2.0).toFloat()
            val px = cx + rad * cos(a)
            val py = cy + rad * sin(a)
            if (i == 0) p.moveTo(px, py) else p.lineTo(px, py)
          }
          p.close()
          drawPath(p, color = tier.accentColor)
        }
        LevelSymbolKind.VORTEX_SPIRAL -> {
          drawCircle(color = tier.accentColor, radius = r, style = stroke)
          drawLine(tier.accentColor, Offset(cx - r * 0.7f, cy - r * 0.7f), Offset(cx + r * 0.7f, cy + r * 0.7f), strokeWidth = stroke.width)
          drawLine(tier.accentColor, Offset(cx + r * 0.7f, cy - r * 0.7f), Offset(cx - r * 0.7f, cy + r * 0.7f), strokeWidth = stroke.width)
        }
        LevelSymbolKind.ECLIPSE_CRESCENT -> {
          drawCircle(color = tier.accentColor, radius = r * 0.88f, center = Offset(cx - r * 0.1f, cy))
          drawCircle(color = colors.obsidianBackdrop, radius = r * 0.68f, center = Offset(cx + r * 0.28f, cy - r * 0.12f))
        }
        LevelSymbolKind.COBALT_CROWN -> {
          val p =
            Path().apply {
              moveTo(cx - r * 0.9f, cy + r * 0.65f)
              lineTo(cx - r * 0.9f, cy - r * 0.4f)
              lineTo(cx - r * 0.35f, cy + r * 0.05f)
              lineTo(cx, cy - r * 0.75f)
              lineTo(cx + r * 0.35f, cy + r * 0.05f)
              lineTo(cx + r * 0.9f, cy - r * 0.4f)
              lineTo(cx + r * 0.9f, cy + r * 0.65f)
              close()
            }
          drawPath(p, color = tier.accentColor)
        }
        LevelSymbolKind.CELESTIAL_NOVA -> {
          for (i in 0 until 6) {
            val a = (PI / 3.0 * i).toFloat()
            drawLine(
              color = tier.accentColor,
              start = Offset(cx, cy),
              end = Offset(cx + r * cos(a), cy + r * sin(a)),
              strokeWidth = stroke.width,
              cap = StrokeCap.Round,
            )
          }
          drawCircle(color = ZorvexChromeLight, radius = r * 0.32f, center = Offset(cx, cy))
        }
        LevelSymbolKind.SOVEREIGN_INFINITY -> {
          drawCircle(color = tier.accentColor, radius = r * 0.45f, center = Offset(cx - r * 0.42f, cy), style = stroke)
          drawCircle(color = ZorvexCyan, radius = r * 0.45f, center = Offset(cx + r * 0.42f, cy), style = stroke)
        }
      }
    }
    Text(
      text = if (compact) "LV$level" else "LV $level • ${tier.title}",
      style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
      color = tier.accentColor,
    )
  }
}

/**
 * Colourful animated multi-stop gradient pill rendered on AI-labeled videos & publish preview.
 */
@Composable
fun AiGeneratedGradientBadge(
  modifier: Modifier = Modifier,
  text: String = stringResource(id = R.string.studio_publish_ai_badge),
) {
  val transition = rememberInfiniteTransition(label = "ai_badge_shimmer")
  val shift by
    transition.animateFloat(
      initialValue = 0f,
      targetValue = 1f,
      animationSpec = infiniteRepeatable(animation = tween(2600, easing = LinearEasing), repeatMode = RepeatMode.Reverse),
      label = "ai_badge_shift",
    )

  val bgBrush =
    Brush.linearGradient(
      colors =
        listOf(
          ZorvexCyan.copy(alpha = 0.85f),
          ZorvexViolet.copy(alpha = 0.9f),
          ZorvexCrimson.copy(alpha = 0.88f),
          OverlayAmber.copy(alpha = 0.85f),
        ),
      start = Offset(shift * 140f, 0f),
      end = Offset(220f + shift * 140f, 80f),
    )

  Row(
    modifier =
      modifier
        .clip(RoundedCornerShape(100.dp))
        .background(bgBrush)
        .border(1.dp, Color.White.copy(alpha = 0.55f), RoundedCornerShape(100.dp))
        .padding(horizontal = 10.dp, vertical = 5.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(5.dp),
  ) {
    Icon(
      imageVector = Icons.Filled.AutoAwesome,
      contentDescription = null,
      tint = Color.White,
      modifier = Modifier.size(14.dp),
    )
    Text(
      text = text,
      style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
      color = Color.White,
    )
  }
}
