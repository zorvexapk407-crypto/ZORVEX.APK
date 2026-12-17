package com.example.ui.components

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.BatteryFull
import androidx.compose.material.icons.filled.BatteryStd
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.theme.ZorvexThemeTokens

data class DeviceBatterySnapshot(
  val percent: Int,
  val isCharging: Boolean,
)

fun readCurrentBatterySnapshot(context: Context): DeviceBatterySnapshot {
  val bm = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
  val pctFromManager = bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: -1
  val stickyIntent =
    runCatching { context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)) }.getOrNull()
  val level = stickyIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
  val scale = stickyIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
  val pctFromIntent =
    if (level >= 0 && scale > 0) ((level * 100f) / scale.toFloat()).toInt().coerceIn(0, 100) else -1
  val status = stickyIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
  val isCharging =
    status == BatteryManager.BATTERY_STATUS_CHARGING ||
      status == BatteryManager.BATTERY_STATUS_FULL ||
      (bm?.isCharging == true)
  val resolvedPct =
    when {
      pctFromIntent in 0..100 -> pctFromIntent
      pctFromManager in 0..100 -> pctFromManager
      else -> 100
    }
  return DeviceBatterySnapshot(percent = resolvedPct, isCharging = isCharging)
}

/**
 * Real-time Android phone battery percentage pill rendered with transparent liquid-glass styling.
 */
@Composable
fun SystemBatteryPill(
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val colors = ZorvexThemeTokens.colors
  var snapshot by remember { mutableStateOf(readCurrentBatterySnapshot(context)) }

  DisposableEffect(context) {
    val receiver =
      object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
          val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
          val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
          val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
          val pct =
            if (level >= 0 && scale > 0) ((level * 100f) / scale.toFloat()).toInt().coerceIn(0, 100)
            else snapshot.percent
          val charging =
            status == BatteryManager.BATTERY_STATUS_CHARGING ||
              status == BatteryManager.BATTERY_STATUS_FULL
          snapshot = DeviceBatterySnapshot(percent = pct, isCharging = charging)
        }
      }
    runCatching { context.registerReceiver(receiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED)) }
    onDispose {
      runCatching { context.unregisterReceiver(receiver) }
    }
  }

  val tint =
    when {
      snapshot.isCharging -> colors.statusSuccess
      snapshot.percent <= 15 -> colors.crimsonGlow
      else -> colors.cyanGlow
    }

  Row(
    modifier =
      modifier
        .clip(RoundedCornerShape(100.dp))
        .background(colors.glassFill.copy(alpha = 0.52f))
        .border(1.dp, tint.copy(alpha = 0.45f), RoundedCornerShape(100.dp))
        .padding(horizontal = 10.dp, vertical = 5.dp)
        .testTag("system_battery_pill"),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(4.dp),
  ) {
    Icon(
      imageVector =
        when {
          snapshot.isCharging -> Icons.Filled.BatteryChargingFull
          snapshot.percent >= 80 -> Icons.Filled.BatteryFull
          else -> Icons.Filled.BatteryStd
        },
      contentDescription = "Phone Battery ${snapshot.percent}%",
      tint = tint,
      modifier = Modifier.size(15.dp),
    )
    Text(
      text = "${snapshot.percent}%",
      style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
      color = MaterialTheme.colorScheme.onSurface,
    )
    if (snapshot.isCharging) {
      Icon(
        imageVector = Icons.Filled.Bolt,
        contentDescription = "Charging",
        tint = tint,
        modifier = Modifier.size(12.dp),
      )
    }
  }
}
