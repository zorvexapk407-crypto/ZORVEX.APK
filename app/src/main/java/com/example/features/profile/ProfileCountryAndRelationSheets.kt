package com.example.features.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.demo.DemoSocialCatalog
import com.example.domain.model.PublicUserProfile
import com.example.ui.components.ZorvexAvatar
import com.example.ui.theme.ZorvexThemeTokens

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CountrySearchBottomSheet(
  selectedCode: String,
  onSelectCountry: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  val colors = ZorvexThemeTokens.colors
  var query by remember { mutableStateOf("") }
  val allCountries = remember { CountryThemeRegistry.supportedCountries }
  val filtered =
    remember(query, allCountries) {
      val q = query.trim().lowercase()
      if (q.isEmpty()) {
        allCountries
      } else {
        allCountries.filter {
          it.label.lowercase().contains(q) || it.code.lowercase().contains(q)
        }
      }
    }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    containerColor = MaterialTheme.colorScheme.surface,
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .navigationBarsPadding()
          .padding(horizontal = 20.dp, vertical = 10.dp)
          .testTag("profile_country_search_sheet"),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = "Select Country / Region (${allCountries.size})",
          style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
          color = MaterialTheme.colorScheme.onSurface,
        )
        TextButton(onClick = onDismiss) {
          Text(stringResource(id = R.string.home_comments_close), color = colors.cyanGlow)
        }
      }

      OutlinedTextField(
        value = query,
        onValueChange = { query = it },
        label = { Text(stringResource(id = R.string.profile_country_search_hint)) },
        leadingIcon = { Icon(imageVector = Icons.Filled.Search, contentDescription = null) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("profile_country_search_input"),
      )

      LazyColumn(
        modifier = Modifier.fillMaxWidth().heightIn(max = 380.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        items(filtered, key = { it.code }) { option ->
          val isSelected = option.code.equals(selectedCode, ignoreCase = true)
          Row(
            modifier =
              Modifier.fillMaxWidth()
                .minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(12.dp))
                .background(if (isSelected) colors.cyanSoft.copy(alpha = 0.35f) else colors.glassFill)
                .border(
                  1.dp,
                  if (isSelected) colors.cyanGlow else colors.hairlineBorder,
                  RoundedCornerShape(12.dp),
                )
                .clickable {
                  onSelectCountry(option.code)
                  onDismiss()
                }
                .padding(horizontal = 14.dp, vertical = 10.dp)
                .testTag("country_sheet_item_${option.code.lowercase()}"),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
              modifier = Modifier.weight(1f),
            ) {
              Text(text = option.flagEmoji, style = MaterialTheme.typography.titleMedium)
              Text(
                text = "${option.label} (${option.code})",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
              )
            }
            if (isSelected) {
              Icon(imageVector = Icons.Filled.Check, contentDescription = null, tint = colors.cyanGlow)
            }
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RelationshipPartnerPickerSheet(
  creators: List<PublicUserProfile>,
  currentPartnerUsername: String,
  onSelectPartner: (uid: String, displayName: String, username: String, avatarUrl: String) -> Unit,
  onClearPartner: () -> Unit,
  onDismiss: () -> Unit,
) {
  val colors = ZorvexThemeTokens.colors
  var searchOrHandle by remember { mutableStateOf("") }

  val combinedCandidates =
    remember(creators) {
      if (creators.isNotEmpty()) {
        creators
      } else {
        DemoSocialCatalog.suggestedCreators.map { creator ->
          PublicUserProfile(
            uid = creator.uid,
            displayName = creator.displayName,
            username = creator.username,
          )
        }
      }
    }

  val filtered =
    remember(searchOrHandle, combinedCandidates) {
      val q = searchOrHandle.trim().removePrefix("@").lowercase()
      if (q.isEmpty()) {
        combinedCandidates
      } else {
        combinedCandidates.filter {
          it.username.lowercase().contains(q) || it.displayName.lowercase().contains(q)
        }
      }
    }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    containerColor = MaterialTheme.colorScheme.surface,
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .navigationBarsPadding()
          .padding(horizontal = 20.dp, vertical = 10.dp)
          .testTag("profile_relationship_partner_sheet"),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = "Select Relationship Partner",
          style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
          color = MaterialTheme.colorScheme.onSurface,
        )
        TextButton(
          onClick = {
            onClearPartner()
            onDismiss()
          },
        ) {
          Text("Clear", color = colors.crimsonGlow)
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        OutlinedTextField(
          value = searchOrHandle,
          onValueChange = { searchOrHandle = it },
          label = { Text(stringResource(id = R.string.profile_relationship_partner_hint)) },
          singleLine = true,
          modifier = Modifier.weight(1f),
        )
        Button(
          onClick = {
            val clean = searchOrHandle.trim().removePrefix("@").lowercase()
            if (clean.isNotBlank()) {
              onSelectPartner("", clean, clean, "")
              onDismiss()
            }
          },
          enabled = searchOrHandle.trim().removePrefix("@").isNotBlank(),
          colors = ButtonDefaults.buttonColors(containerColor = colors.cyanGlow, contentColor = colors.obsidianBackdrop),
          modifier = Modifier.minimumInteractiveComponentSize(),
        ) {
          Text("Link")
        }
      }

      LazyColumn(
        modifier = Modifier.fillMaxWidth().heightIn(max = 300.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        items(filtered, key = { "${it.uid}_${it.username}" }) { candidate ->
          val isSelected = candidate.username.equals(currentPartnerUsername, ignoreCase = true)
          Row(
            modifier =
              Modifier.fillMaxWidth()
                .minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(14.dp))
                .background(if (isSelected) colors.violetSoft.copy(alpha = 0.4f) else colors.glassFill)
                .border(
                  1.dp,
                  if (isSelected) colors.violetGlow else colors.hairlineBorder,
                  RoundedCornerShape(14.dp),
                )
                .clickable {
                  onSelectPartner(
                    candidate.uid,
                    candidate.displayName.ifBlank { candidate.username },
                    candidate.username,
                    candidate.profileImageUrl,
                  )
                  onDismiss()
                }
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
              modifier = Modifier.weight(1f),
            ) {
              ZorvexAvatar(
                displayName = candidate.displayName.ifBlank { candidate.username },
                username = candidate.username,
                imageUrl = candidate.profileImageUrl,
                size = 38.dp,
              )
              Column {
                Text(
                  text = candidate.displayName.ifBlank { candidate.username },
                  style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                  color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                  text = "@${candidate.username}",
                  style = MaterialTheme.typography.labelSmall,
                  color = colors.cyanGlow,
                )
              }
            }
            if (isSelected) {
              Icon(imageVector = Icons.Filled.Check, contentDescription = null, tint = colors.violetGlow)
            }
          }
        }
      }
    }
  }
}
