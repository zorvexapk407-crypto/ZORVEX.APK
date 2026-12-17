package com.example.features.auth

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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.ui.resolveAdaptiveMetrics
import com.example.domain.model.AccountAppealRecord
import com.example.ui.components.AtmosphericBackdrop
import com.example.ui.components.LiquidGlassSurface
import com.example.ui.components.ZorvexGlassOutlinedButton
import com.example.ui.theme.ZorvexThemeTokens

@Composable
fun SuspendedAccountAppealScreen(
  username: String,
  email: String,
  appeals: List<AccountAppealRecord>,
  isSubmitting: Boolean,
  notice: String?,
  onSubmitAppeal: (String) -> Unit,
  onSignOut: () -> Unit,
) {
  val colors = ZorvexThemeTokens.colors
  var reasonText by remember { mutableStateOf("") }
  val scrollState = rememberScrollState()

  AtmosphericBackdrop(modifier = Modifier.fillMaxSize().testTag("suspended_appeal_screen")) {
    Scaffold(
      containerColor = Color.Transparent,
      contentWindowInsets = WindowInsets.safeDrawing,
    ) { innerPadding ->
      BoxWithConstraints(
        modifier = Modifier.fillMaxSize().padding(innerPadding),
        contentAlignment = Alignment.Center,
      ) {
        val metrics = resolveAdaptiveMetrics(maxWidth, maxHeight)
        Column(
          modifier =
            Modifier.fillMaxSize()
              .widthIn(max = metrics.maxContentWidth)
              .verticalScroll(scrollState)
              .padding(horizontal = metrics.horizontalPadding, vertical = 24.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
          LiquidGlassSurface(modifier = Modifier.fillMaxWidth()) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(22.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              Box(
                modifier =
                  Modifier.size(56.dp)
                    .clip(CircleShape)
                    .background(colors.crimsonSoft)
                    .border(1.5.dp, colors.crimsonGlow, CircleShape),
                contentAlignment = Alignment.Center,
              ) {
                Icon(
                  imageVector = Icons.Filled.Gavel,
                  contentDescription = null,
                  tint = colors.crimsonGlow,
                  modifier = Modifier.size(28.dp),
                )
              }

              Text(
                text = stringResource(id = R.string.appeal_suspended_title),
                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                color = colors.crimsonGlow,
                textAlign = TextAlign.Center,
              )
              Text(
                text = "@$username ($email)",
                style = MaterialTheme.typography.labelLarge,
                color = colors.cyanGlow,
              )
              Text(
                text = stringResource(id = R.string.appeal_suspended_desc),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
              )

              if (!notice.isNullOrBlank()) {
                Text(
                  text = notice,
                  style = MaterialTheme.typography.bodySmall,
                  color = colors.statusSuccess,
                  textAlign = TextAlign.Center,
                )
              }

              OutlinedTextField(
                value = reasonText,
                onValueChange = { reasonText = it.take(400) },
                label = { Text("Explain why your account should be reinstated") },
                minLines = 3,
                maxLines = 5,
                modifier = Modifier.fillMaxWidth().testTag("appeal_reason_input"),
              )

              Button(
                onClick = {
                  if (reasonText.trim().length >= 8) {
                    onSubmitAppeal(reasonText.trim())
                    reasonText = ""
                  }
                },
                enabled = !isSubmitting && reasonText.trim().length >= 8,
                colors =
                  ButtonDefaults.buttonColors(
                    containerColor = colors.cyanGlow,
                    contentColor = colors.obsidianBackdrop,
                  ),
                shape = RoundedCornerShape(14.dp),
                modifier =
                  Modifier.fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("appeal_submit_button"),
              ) {
                Text(text = stringResource(id = R.string.appeal_submit_action))
              }
            }
          }

          if (appeals.isNotEmpty()) {
            LiquidGlassSurface(modifier = Modifier.fillMaxWidth()) {
              Column(
                modifier = Modifier.fillMaxWidth().padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Text(
                  text = "Submitted Appeals",
                  style = MaterialTheme.typography.titleSmall,
                  color = MaterialTheme.colorScheme.onSurface,
                )
                appeals.forEach { appeal ->
                  Row(
                    modifier =
                      Modifier.fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.glassFill.copy(alpha = 0.65f))
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Column(modifier = Modifier.weight(1f)) {
                      Text(
                        text = appeal.reason,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                      )
                      if (appeal.decisionNote.isNotBlank()) {
                        Text(
                          text = "Note: ${appeal.decisionNote}",
                          style = MaterialTheme.typography.labelSmall,
                          color = colors.textMuted,
                        )
                      }
                    }
                    Text(
                      text = appeal.status.uppercase(),
                      style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                      color =
                        when (appeal.status) {
                          "approved" -> colors.statusSuccess
                          "rejected" -> colors.crimsonGlow
                          else -> colors.cyanGlow
                        },
                    )
                  }
                }
              }
            }
          }

          Spacer(modifier = Modifier.height(4.dp))

          ZorvexGlassOutlinedButton(
            text = stringResource(id = R.string.settings_logout_action),
            icon = Icons.AutoMirrored.Filled.Logout,
            onClick = onSignOut,
            accentColor = colors.crimsonGlow,
            modifier = Modifier.fillMaxWidth().testTag("appeal_sign_out_button"),
          )
        }
      }
    }
  }
}
