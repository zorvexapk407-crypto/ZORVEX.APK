package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.ZorvexThemeTokens

private val REPORT_REASONS =
  listOf(
    "Spam / Scam",
    "Harassment",
    "Hate Speech",
    "Misleading / Impersonation",
    "Copyright / Unsafe Content",
  )

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReportTargetDialog(
  targetTitle: String,
  onSubmitReport: (reason: String, details: String) -> Unit,
  onDismiss: () -> Unit,
) {
  val colors = ZorvexThemeTokens.colors
  var selectedReason by remember { mutableStateOf(REPORT_REASONS.first()) }
  var details by remember { mutableStateOf("") }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Text(
        text = stringResource(id = R.string.report_dialog_title),
        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
      )
    },
    text = {
      Column(
        modifier = Modifier.fillMaxWidth().testTag("report_target_dialog"),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Text(
          text = "Reporting: $targetTitle",
          style = MaterialTheme.typography.bodySmall,
          color = colors.textMuted,
        )
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          REPORT_REASONS.forEach { reason ->
            val selected = reason == selectedReason
            Box(
              modifier =
                Modifier.minimumInteractiveComponentSize()
                  .clip(RoundedCornerShape(100.dp))
                  .background(if (selected) colors.crimsonSoft else colors.glassFill)
                  .border(
                    1.dp,
                    if (selected) colors.crimsonGlow else colors.hairlineBorder,
                    RoundedCornerShape(100.dp),
                  )
                  .clickable { selectedReason = reason }
                  .padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
              Text(
                text = reason,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) colors.crimsonGlow else MaterialTheme.colorScheme.onSurface,
              )
            }
          }
        }
        OutlinedTextField(
          value = details,
          onValueChange = { details = it.take(300) },
          label = { Text("Additional details (optional)") },
          minLines = 2,
          maxLines = 4,
          modifier = Modifier.fillMaxWidth().testTag("report_details_field"),
        )
      }
    },
    confirmButton = {
      Button(
        onClick = { onSubmitReport(selectedReason, details.trim()) },
        colors = ButtonDefaults.buttonColors(containerColor = colors.crimsonGlow, contentColor = colors.chromeLight),
        modifier = Modifier.minimumInteractiveComponentSize().testTag("report_submit_button"),
      ) {
        Text(stringResource(id = R.string.report_submit_action))
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss, modifier = Modifier.minimumInteractiveComponentSize()) {
        Text("Cancel")
      }
    },
  )
}
