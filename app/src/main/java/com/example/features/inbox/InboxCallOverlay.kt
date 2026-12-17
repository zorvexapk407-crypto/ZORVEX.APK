package com.example.features.inbox

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.automirrored.filled.VolumeDown
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.ui.components.LiquidGlassSurface
import com.example.ui.components.SystemBatteryPill
import com.example.ui.components.ZorvexAvatar
import com.example.ui.components.ZorvexMetallicVerifiedBadge
import com.example.ui.theme.ZorvexThemeTokens
import kotlinx.coroutines.delay
import java.util.Locale

@Composable
fun InboxCallOverlay(
  peerName: String,
  peerUsername: String,
  isVideo: Boolean,
  isVerified: Boolean,
  onEndCall: (elapsedSec: Long, isVideo: Boolean) -> Unit,
) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val colors = ZorvexThemeTokens.colors

  var elapsedSec by remember { mutableLongStateOf(0L) }
  var isMuted by remember { mutableStateOf(false) }
  var isSpeakerOn by remember { mutableStateOf(isVideo) }
  var useFrontCamera by remember { mutableStateOf(true) }
  var cameraGranted by remember {
    mutableStateOf(
      ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
        PackageManager.PERMISSION_GRANTED,
    )
  }
  var cameraProviderRef by remember { mutableStateOf<ProcessCameraProvider?>(null) }
  var previewViewRef by remember { mutableStateOf<PreviewView?>(null) }

  val cameraPermissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      cameraGranted = granted
    }

  LaunchedEffect(isVideo) {
    if (isVideo && !cameraGranted) {
      cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
    }
  }

  LaunchedEffect(Unit) {
    while (true) {
      delay(1000L)
      elapsedSec += 1L
    }
  }

  DisposableEffect(Unit) {
    onDispose {
      runCatching { cameraProviderRef?.unbindAll() }
    }
  }

  LaunchedEffect(isVideo, cameraGranted, useFrontCamera, previewViewRef) {
    if (!isVideo || !cameraGranted) return@LaunchedEffect
    val previewView = previewViewRef ?: return@LaunchedEffect
    val providerFuture = runCatching { ProcessCameraProvider.getInstance(context) }.getOrNull() ?: return@LaunchedEffect
    providerFuture.addListener(
      {
        runCatching {
          val provider = providerFuture.get()
          cameraProviderRef = provider
          val hasFront = runCatching { provider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA) }.getOrDefault(false)
          val hasBack = runCatching { provider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA) }.getOrDefault(false)
          val selector =
            when {
              useFrontCamera && hasFront -> CameraSelector.DEFAULT_FRONT_CAMERA
              hasBack -> CameraSelector.DEFAULT_BACK_CAMERA
              hasFront -> CameraSelector.DEFAULT_FRONT_CAMERA
              else -> return@addListener
            }
          val preview = Preview.Builder().build().also { it.surfaceProvider = previewView.surfaceProvider }
          provider.unbindAll()
          provider.bindToLifecycle(lifecycleOwner, selector, preview)
        }
      },
      ContextCompat.getMainExecutor(context),
    )
  }

  Dialog(
    onDismissRequest = { onEndCall(elapsedSec, isVideo) },
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Box(
      modifier =
        Modifier.fillMaxSize()
          .background(
            Brush.verticalGradient(
              listOf(
                colors.obsidianBackdrop,
                colors.deepVoid,
                colors.obsidianBackdrop,
              ),
            ),
          )
          .statusBarsPadding()
          .navigationBarsPadding()
          .testTag("inbox_call_overlay"),
    ) {
      if (isVideo && cameraGranted) {
        AndroidView(
          factory = { ctx ->
            PreviewView(ctx).apply {
              scaleType = PreviewView.ScaleType.FILL_CENTER
              previewViewRef = this
            }
          },
          modifier = Modifier.fillMaxSize(),
        )
        Box(
          modifier =
            Modifier.fillMaxSize()
              .background(colors.obsidianBackdrop.copy(alpha = 0.36f)),
        )
      }

      Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Box(
            modifier =
              Modifier.clip(RoundedCornerShape(100.dp))
                .background(colors.glassFill.copy(alpha = 0.65f))
                .border(1.dp, colors.cyanGlow.copy(alpha = 0.45f), RoundedCornerShape(100.dp))
                .padding(horizontal = 12.dp, vertical = 6.dp),
          ) {
            Text(
              text = if (isVideo) "ZORVEX VIDEO CALL" else "ZORVEX AUDIO CALL",
              style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
              color = colors.cyanGlow,
            )
          }
          SystemBatteryPill()
        }

        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          ZorvexAvatar(
            displayName = peerName,
            username = peerUsername,
            size = 96.dp,
          )
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Text(
              text = peerName,
              style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
              color = MaterialTheme.colorScheme.onSurface,
            )
            if (isVerified) {
              ZorvexMetallicVerifiedBadge(size = 20.dp, showRibbons = false)
            }
          }
          Text(
            text = "@$peerUsername",
            style = MaterialTheme.typography.labelLarge,
            color = colors.cyanGlow,
          )
          val timerText =
            if (elapsedSec < 2L) "Connecting…"
            else String.format(Locale.US, "%02d:%02d", elapsedSec / 60L, elapsedSec % 60L)
          Text(
            text = timerText,
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
            color = if (elapsedSec < 2L) colors.violetGlow else colors.statusSuccess,
          )
          if (isVideo && !cameraGranted) {
            Text(
              text = "Audio active • Grant camera permission for live video preview",
              style = MaterialTheme.typography.labelSmall,
              color = colors.textMuted,
            )
          }
        }

        LiquidGlassSurface(
          shape = RoundedCornerShape(28.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            CallControlButton(
              icon = if (isMuted) Icons.Filled.MicOff else Icons.Filled.Mic,
              label = stringResource(id = R.string.inbox_call_mute),
              active = isMuted,
              onClick = { isMuted = !isMuted },
              tag = "inbox_call_mute_button",
            )
            CallControlButton(
              icon = if (isSpeakerOn) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeDown,
              label = stringResource(id = R.string.inbox_call_speaker),
              active = isSpeakerOn,
              onClick = { isSpeakerOn = !isSpeakerOn },
              tag = "inbox_call_speaker_button",
            )
            if (isVideo) {
              CallControlButton(
                icon = Icons.Filled.Cameraswitch,
                label = "Flip",
                active = !useFrontCamera,
                onClick = { useFrontCamera = !useFrontCamera },
                tag = "inbox_call_flip_button",
              )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
              IconButton(
                onClick = {
                  runCatching { cameraProviderRef?.unbindAll() }
                  onEndCall(elapsedSec, isVideo)
                },
                modifier =
                  Modifier.size(54.dp)
                    .clip(CircleShape)
                    .background(colors.crimsonGlow)
                    .testTag("inbox_call_end_button"),
              ) {
                Icon(
                  imageVector = Icons.Filled.CallEnd,
                  contentDescription = stringResource(id = R.string.inbox_call_end),
                  tint = Color.White,
                )
              }
              Spacer(modifier = Modifier.height(4.dp))
              Text(
                text = stringResource(id = R.string.inbox_call_end),
                style = MaterialTheme.typography.labelSmall,
                color = colors.crimsonGlow,
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun CallControlButton(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  label: String,
  active: Boolean,
  onClick: () -> Unit,
  tag: String,
) {
  val colors = ZorvexThemeTokens.colors
  Column(horizontalAlignment = Alignment.CenterHorizontally) {
    IconButton(
      onClick = onClick,
      modifier =
        Modifier.minimumInteractiveComponentSize()
          .size(48.dp)
          .clip(CircleShape)
          .background(if (active) colors.cyanSoft else colors.glassFill)
          .border(1.dp, if (active) colors.cyanGlow else colors.hairlineBorder, CircleShape)
          .testTag(tag),
    ) {
      Icon(
        imageVector = icon,
        contentDescription = label,
        tint = if (active) colors.cyanGlow else MaterialTheme.colorScheme.onSurface,
      )
    }
    Spacer(modifier = Modifier.height(4.dp))
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
}
