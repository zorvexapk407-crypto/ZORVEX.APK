package com.example.features.profile

import android.content.Context
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.ui.draw.alpha
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.ui.resolveAdaptiveMetrics
import com.example.core.validation.AuthInputValidator
import com.example.domain.model.CollectionVisibility
import com.example.domain.model.FollowerListVisibility
import com.example.domain.model.ProfileVisibility
import com.example.domain.model.PublicUserProfile
import com.example.domain.model.RelationshipStatusKind
import com.example.domain.repository.MediaStorageAvailability
import com.example.features.auth.UsernameAvailabilityState
import com.example.ui.components.AtmosphericBackdrop
import com.example.ui.components.LiquidGlassSurface
import com.example.ui.components.ZorvexAvatar
import com.example.ui.components.ZorvexGlassOutlinedButton
import com.example.ui.components.ZorvexSectionHeading
import com.example.ui.theme.ZorvexThemeTokens
import java.io.File

private fun persistPickedImageToAppStorage(context: Context, uri: Uri, prefix: String): String {
  return try {
    val dir = File(context.filesDir, "profile_media").apply { mkdirs() }
    val dest = File(dir, "${prefix}_${System.currentTimeMillis()}.jpg")
    context.contentResolver.openInputStream(uri)?.use { input ->
      dest.outputStream().use { output -> input.copyTo(output) }
    }
    if (dest.exists() && dest.length() > 0L) dest.toURI().toString() else uri.toString()
  } catch (_: Exception) {
    uri.toString()
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileEditorScreen(
  baseProfile: PublicUserProfile,
  editorState: ProfileEditorUiState,
  onDisplayNameChanged: (String) -> Unit,
  onUsernameChanged: (String) -> Unit,
  onCheckUsernameAvailability: () -> Unit,
  onBioChanged: (String) -> Unit,
  onCountryCodeChanged: (String) -> Unit,
  onProfileImageUrlChanged: (String) -> Unit,
  onCoverImageUrlChanged: (String) -> Unit,
  onProfileVisibilityChanged: (ProfileVisibility) -> Unit,
  onFollowerListVisibilityChanged: (FollowerListVisibility) -> Unit,
  onSavedContentVisibilityChanged: (CollectionVisibility) -> Unit,
  onLikedContentVisibilityChanged: (CollectionVisibility) -> Unit,
  onSaveClick: () -> Unit,
  onCancelClick: () -> Unit,
  onRelationshipStatusChanged: (RelationshipStatusKind) -> Unit = {},
  onRelationshipPartnerSelected: (String, String, String, String) -> Unit = { _, _, _, _ -> },
  candidateCreators: List<PublicUserProfile> = emptyList(),
) {
  val context = LocalContext.current
  val colors = ZorvexThemeTokens.colors
  var showCountrySearchSheet by remember { mutableStateOf(false) }
  var showPartnerSheet by remember { mutableStateOf(false) }
  BackHandler(enabled = !editorState.isSaving) { onCancelClick() }

  val avatarPickerLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
      if (uri != null) {
        val persistedUri = persistPickedImageToAppStorage(context, uri, "avatar_${baseProfile.uid}")
        onProfileImageUrlChanged(persistedUri)
      }
    }
  val coverPickerLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
      if (uri != null) {
        val persistedUri = persistPickedImageToAppStorage(context, uri, "cover_${baseProfile.uid}")
        onCoverImageUrlChanged(persistedUri)
      }
    }

  val previewProfile =
    remember(baseProfile, editorState) { editorState.toPreviewProfile(baseProfile) }
  val previewCountryOption =
    remember(previewProfile.countryCode) {
      CountryThemeRegistry.findByCode(previewProfile.countryCode)
    }
  val previewCountryLabel =
    previewCountryOption?.label
      ?: previewProfile.countryCode.takeIf { it.isNotBlank() }
      ?: stringResource(id = R.string.profile_country_not_set)

  AtmosphericBackdrop(modifier = Modifier.fillMaxSize().testTag("profile_editor_screen")) {
    BoxWithConstraints(
      modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding(),
      contentAlignment = Alignment.TopCenter,
    ) {
      val metrics = resolveAdaptiveMetrics(maxWidth, maxHeight)

      LazyColumn(
        modifier =
          Modifier.fillMaxSize()
            .widthIn(max = metrics.maxContentWidth)
            .testTag("profile_editor_lazy_list"),
        contentPadding =
          PaddingValues(
            start = metrics.horizontalPadding,
            end = metrics.horizontalPadding,
            top = 14.dp,
            bottom = 32.dp,
          ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        item(key = "editor_top_bar") {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            IconButton(
              onClick = onCancelClick,
              enabled = !editorState.isSaving,
              modifier =
                Modifier.minimumInteractiveComponentSize()
                  .clip(CircleShape)
                  .background(colors.glassFill)
                  .border(1.dp, colors.hairlineBorder, CircleShape)
                  .testTag("profile_editor_back_button"),
            ) {
              Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = stringResource(id = R.string.cd_navigate_back),
                tint = MaterialTheme.colorScheme.onSurface,
              )
            }
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = stringResource(id = R.string.profile_editor_title),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Text(
                text = stringResource(id = R.string.profile_editor_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }

        item(key = "editor_live_preview_heading") {
          ZorvexSectionHeading(title = stringResource(id = R.string.profile_editor_live_preview))
        }

        item(key = "editor_live_preview_card") {
          HolographicProfileCard(
            profile = previewProfile,
            countryLabel = previewCountryLabel,
            countryOption = previewCountryOption,
            isPreviewMode = true,
          )
        }

        item(key = "editor_identity_fields") {
          LiquidGlassSurface(modifier = Modifier.fillMaxWidth()) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(18.dp),
              verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              OutlinedTextField(
                value = editorState.displayName,
                onValueChange = onDisplayNameChanged,
                label = { Text(stringResource(id = R.string.auth_display_name_label)) },
                supportingText = {
                  Text(
                    text = editorState.displayNameError ?: "${editorState.displayName.trim().length}/50",
                    color =
                      if (editorState.displayNameError != null) colors.crimsonGlow else colors.textMuted,
                  )
                },
                isError = editorState.displayNameError != null,
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("profile_editor_display_name_field"),
              )

              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Top,
              ) {
                OutlinedTextField(
                  value = editorState.username,
                  onValueChange = onUsernameChanged,
                  label = { Text(stringResource(id = R.string.auth_username_label)) },
                  supportingText = {
                    val normalizedCurrent = AuthInputValidator.normalizeUsername(baseProfile.username)
                    val normalizedDraft = AuthInputValidator.normalizeUsername(editorState.username)
                    val statusText =
                      when {
                        editorState.usernameError != null -> editorState.usernameError
                        editorState.usernameAvailability == UsernameAvailabilityState.CHECKING -> "Checking availability…"
                        editorState.usernameAvailability == UsernameAvailabilityState.AVAILABLE &&
                          normalizedDraft == normalizedCurrent ->
                          stringResource(id = R.string.profile_username_current, normalizedDraft)
                        editorState.usernameAvailability == UsernameAvailabilityState.AVAILABLE ->
                          stringResource(id = R.string.profile_username_available, normalizedDraft)
                        else -> "${normalizedDraft.length}/24 • lowercase, digits, _"
                      }
                    val statusColor =
                      when {
                        editorState.usernameError != null -> colors.crimsonGlow
                        editorState.usernameAvailability == UsernameAvailabilityState.AVAILABLE -> colors.statusSuccess
                        else -> colors.textMuted
                      }
                    Text(
                      text = statusText,
                      color = statusColor,
                      modifier = Modifier.testTag("profile_editor_username_status"),
                    )
                  },
                  isError = editorState.usernameError != null,
                  singleLine = true,
                  modifier = Modifier.weight(1f).testTag("profile_editor_username_field"),
                )
                ZorvexGlassOutlinedButton(
                  text = stringResource(id = R.string.auth_check_username_action),
                  onClick = onCheckUsernameAvailability,
                  enabled =
                    !editorState.isSaving &&
                      editorState.usernameAvailability != UsernameAvailabilityState.CHECKING,
                  accentColor = colors.cyanGlow,
                  modifier =
                    Modifier.padding(top = 6.dp).testTag("profile_editor_check_username_button"),
                )
              }

              OutlinedTextField(
                value = editorState.bio,
                onValueChange = onBioChanged,
                label = { Text(stringResource(id = R.string.auth_bio_label)) },
                supportingText = {
                  Text(
                    text = editorState.bioError ?: "${editorState.bio.trim().length}/160",
                    color = if (editorState.bioError != null) colors.crimsonGlow else colors.textMuted,
                  )
                },
                isError = editorState.bioError != null,
                minLines = 2,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth().testTag("profile_editor_bio_field"),
              )

              OutlinedTextField(
                value = editorState.profileImageUrl,
                onValueChange = onProfileImageUrlChanged,
                label = { Text(stringResource(id = R.string.profile_avatar_url_label)) },
                supportingText =
                  editorState.profileImageUrlError?.let { err ->
                    { Text(text = err, color = colors.crimsonGlow) }
                  },
                isError = editorState.profileImageUrlError != null,
                singleLine = true,
                modifier = Modifier.fillMaxWidth().height(0.dp).alpha(0f).testTag("profile_editor_avatar_url_field"),
              )

              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                ZorvexGlassOutlinedButton(
                  text = stringResource(id = R.string.profile_pick_avatar_action),
                  icon = Icons.Filled.PhotoLibrary,
                  onClick = {
                    avatarPickerLauncher.launch(
                      PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                    )
                  },
                  accentColor = colors.cyanGlow,
                  modifier = Modifier.weight(1f).testTag("profile_editor_pick_avatar_button"),
                )
                ZorvexGlassOutlinedButton(
                  text = stringResource(id = R.string.profile_pick_cover_action),
                  icon = Icons.Filled.PhotoLibrary,
                  onClick = {
                    coverPickerLauncher.launch(
                      PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                    )
                  },
                  accentColor = colors.violetGlow,
                  modifier = Modifier.weight(1f).testTag("profile_editor_pick_cover_button"),
                )
              }

              OutlinedTextField(
                value = editorState.coverImageUrl,
                onValueChange = onCoverImageUrlChanged,
                label = { Text(stringResource(id = R.string.profile_cover_photo_label)) },
                supportingText =
                  editorState.coverImageUrlError?.let { err ->
                    { Text(text = err, color = colors.crimsonGlow) }
                  },
                isError = editorState.coverImageUrlError != null,
                singleLine = true,
                modifier = Modifier.fillMaxWidth().height(0.dp).alpha(0f).testTag("profile_editor_cover_url_field"),
              )

              if (editorState.mediaStorageAvailability is MediaStorageAvailability.NotConfigured) {
                Row(
                  modifier =
                    Modifier.fillMaxWidth()
                      .clip(RoundedCornerShape(14.dp))
                      .background(colors.violetSoft.copy(alpha = 0.28f))
                      .border(1.dp, colors.violetGlow.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                      .padding(12.dp)
                      .testTag("profile_storage_contract_banner"),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  Icon(
                    imageVector = Icons.Filled.CloudQueue,
                    contentDescription = null,
                    tint = colors.cyanGlow,
                    modifier = Modifier.size(20.dp),
                  )
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      text = stringResource(id = R.string.profile_storage_not_configured_title),
                      style = MaterialTheme.typography.labelLarge,
                      color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                      text = stringResource(id = R.string.profile_storage_not_configured_desc),
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                }
              }
            }
          }
        }

        item(key = "editor_country_section") {
          LiquidGlassSurface(modifier = Modifier.fillMaxWidth()) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(18.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = stringResource(id = R.string.profile_country_label),
                  style = MaterialTheme.typography.titleMedium,
                  color = MaterialTheme.colorScheme.onSurface,
                )
                ZorvexGlassOutlinedButton(
                  text = stringResource(id = R.string.profile_country_picker_action),
                  icon = Icons.Filled.Public,
                  onClick = { showCountrySearchSheet = true },
                  accentColor = colors.cyanGlow,
                  modifier = Modifier.testTag("profile_editor_browse_countries_button"),
                )
              }

              FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                EditorChoiceChip(
                  label = stringResource(id = R.string.profile_country_clear),
                  selected = editorState.countryCode.isBlank(),
                  onClick = { onCountryCodeChanged("") },
                  modifier = Modifier.testTag("country_chip_clear"),
                )
                val selectedOption =
                  editorState.countryCode.takeIf { it.isNotBlank() }?.let { CountryThemeRegistry.findByCode(it) }
                if (selectedOption != null &&
                  CountryThemeRegistry.featuredCountries.none { it.code.equals(selectedOption.code, ignoreCase = true) }
                ) {
                  EditorChoiceChip(
                    label = "${selectedOption.flagEmoji} ${selectedOption.code} • ${selectedOption.label}",
                    selected = true,
                    onClick = { showCountrySearchSheet = true },
                    modifier = Modifier.testTag("country_chip_${selectedOption.code.lowercase()}"),
                  )
                }
                CountryThemeRegistry.featuredCountries.forEach { option ->
                  EditorChoiceChip(
                    label = "${option.flagEmoji} ${option.code} • ${option.label}",
                    selected = editorState.countryCode.equals(option.code, ignoreCase = true),
                    onClick = { onCountryCodeChanged(option.code) },
                    modifier = Modifier.testTag("country_chip_${option.code.lowercase()}"),
                  )
                }
              }

              OutlinedTextField(
                value = editorState.countryCode,
                onValueChange = onCountryCodeChanged,
                label = { Text(stringResource(id = R.string.profile_country_custom_label)) },
                supportingText =
                  editorState.countryCodeError?.let { err ->
                    { Text(text = err, color = colors.crimsonGlow) }
                  },
                isError = editorState.countryCodeError != null,
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("profile_editor_country_field"),
              )
            }
          }
        }

        item(key = "editor_relationship_section") {
          LiquidGlassSurface(modifier = Modifier.fillMaxWidth()) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(18.dp),
              verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Icon(
                  imageVector = Icons.Filled.Favorite,
                  contentDescription = null,
                  tint = colors.crimsonGlow,
                  modifier = Modifier.size(18.dp),
                )
                Text(
                  text = stringResource(id = R.string.profile_relationship_heading),
                  style = MaterialTheme.typography.titleMedium,
                  color = MaterialTheme.colorScheme.onSurface,
                )
              }

              FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                RelationshipStatusKind.entries.forEach { kind ->
                  EditorChoiceChip(
                    label = "${kind.emoji} ${kind.label}",
                    selected = editorState.relationshipStatus == kind,
                    onClick = { onRelationshipStatusChanged(kind) },
                    modifier =
                      Modifier.testTag(
                        "relationship_chip_${kind.wireValue.ifBlank { "none" }}",
                      ),
                  )
                }
              }

              if (
                editorState.relationshipStatus != RelationshipStatusKind.NONE &&
                  editorState.relationshipStatus != RelationshipStatusKind.SINGLE
              ) {
                Row(
                  modifier =
                    Modifier.fillMaxWidth()
                      .minimumInteractiveComponentSize()
                      .clip(RoundedCornerShape(14.dp))
                      .background(colors.glassFill.copy(alpha = 0.7f))
                      .border(1.dp, colors.violetGlow.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                      .clickable { showPartnerSheet = true }
                      .padding(horizontal = 14.dp, vertical = 10.dp)
                      .testTag("profile_editor_partner_picker_button"),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                  if (editorState.relationshipPartnerUsername.isNotBlank()) {
                    ZorvexAvatar(
                      displayName =
                        editorState.relationshipPartnerName.ifBlank { editorState.relationshipPartnerUsername },
                      username = editorState.relationshipPartnerUsername,
                      imageUrl = editorState.relationshipPartnerAvatarUrl,
                      size = 36.dp,
                    )
                    Column(modifier = Modifier.weight(1f)) {
                      Text(
                        text =
                          editorState.relationshipPartnerName.ifBlank {
                            "@${editorState.relationshipPartnerUsername}"
                          },
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                      )
                      Text(
                        text = "@${editorState.relationshipPartnerUsername}",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.cyanGlow,
                      )
                    }
                  } else {
                    Text(
                      text = stringResource(id = R.string.profile_relationship_partner_hint),
                      style = MaterialTheme.typography.bodyMedium,
                      color = colors.textMuted,
                      modifier = Modifier.weight(1f),
                    )
                  }
                }
              }
            }
          }
        }

        item(key = "editor_privacy_section") {
          LiquidGlassSurface(modifier = Modifier.fillMaxWidth()) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(18.dp),
              verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              Text(
                text = stringResource(id = R.string.profile_privacy_heading),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
              )

              PrivacySelectorRow(
                label = stringResource(id = R.string.profile_visibility_label),
                options =
                  listOf(
                    ProfileVisibility.PUBLIC to stringResource(id = R.string.profile_privacy_public),
                    ProfileVisibility.PRIVATE to stringResource(id = R.string.profile_privacy_private),
                  ),
                selected = editorState.profileVisibility,
                onSelect = onProfileVisibilityChanged,
                tagPrefix = "profile_visibility",
              )

              PrivacySelectorRow(
                label = stringResource(id = R.string.profile_follower_list_visibility_label),
                options =
                  listOf(
                    FollowerListVisibility.PUBLIC to stringResource(id = R.string.profile_privacy_public),
                    FollowerListVisibility.FOLLOWERS to stringResource(id = R.string.profile_privacy_followers),
                    FollowerListVisibility.PRIVATE to stringResource(id = R.string.profile_privacy_private),
                  ),
                selected = editorState.followerListVisibility,
                onSelect = onFollowerListVisibilityChanged,
                tagPrefix = "follower_visibility",
              )

              PrivacySelectorRow(
                label = stringResource(id = R.string.profile_saved_visibility_label),
                options =
                  listOf(
                    CollectionVisibility.PRIVATE to stringResource(id = R.string.profile_privacy_private),
                    CollectionVisibility.PUBLIC to stringResource(id = R.string.profile_privacy_public),
                  ),
                selected = editorState.savedContentVisibility,
                onSelect = onSavedContentVisibilityChanged,
                tagPrefix = "saved_visibility",
              )

              PrivacySelectorRow(
                label = stringResource(id = R.string.profile_liked_visibility_label),
                options =
                  listOf(
                    CollectionVisibility.PRIVATE to stringResource(id = R.string.profile_privacy_private),
                    CollectionVisibility.PUBLIC to stringResource(id = R.string.profile_privacy_public),
                  ),
                selected = editorState.likedContentVisibility,
                onSelect = onLikedContentVisibilityChanged,
                tagPrefix = "liked_visibility",
              )

              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Icon(
                  imageVector = Icons.Filled.Shield,
                  contentDescription = null,
                  tint = colors.violetGlow,
                  modifier = Modifier.size(16.dp),
                )
                Text(
                  text = stringResource(id = R.string.profile_editor_readonly_stats_note),
                  style = MaterialTheme.typography.bodySmall,
                  color = colors.textMuted,
                )
              }
            }
          }
        }

        if (editorState.saveError != null) {
          item(key = "editor_save_error") {
            Text(
              text = editorState.saveError,
              style = MaterialTheme.typography.bodyMedium,
              color = colors.crimsonGlow,
              modifier = Modifier.padding(horizontal = 4.dp).testTag("profile_editor_error_text"),
            )
          }
        }

        item(key = "editor_actions") {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            OutlinedButton(
              onClick = onCancelClick,
              enabled = !editorState.isSaving,
              modifier =
                Modifier.weight(1f)
                  .minimumInteractiveComponentSize()
                  .testTag("profile_editor_cancel_button"),
            ) {
              Text(stringResource(id = R.string.profile_cancel_action))
            }
            Button(
              onClick = onSaveClick,
              enabled = !editorState.isSaving,
              colors =
                ButtonDefaults.buttonColors(
                  containerColor = colors.cyanGlow,
                  contentColor = if (colors.isDark) colors.obsidianBackdrop else MaterialTheme.colorScheme.onPrimary,
                ),
              modifier =
                Modifier.weight(1f)
                  .minimumInteractiveComponentSize()
                  .testTag("profile_editor_save_button"),
            ) {
              if (editorState.isSaving) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
              } else {
                Text(stringResource(id = R.string.profile_save_action))
              }
            }
          }
        }
      }
    }

    if (showCountrySearchSheet) {
      CountrySearchBottomSheet(
        selectedCode = editorState.countryCode,
        onSelectCountry = onCountryCodeChanged,
        onDismiss = { showCountrySearchSheet = false },
      )
    }

    if (showPartnerSheet) {
      RelationshipPartnerPickerSheet(
        creators = candidateCreators,
        currentPartnerUsername = editorState.relationshipPartnerUsername,
        onSelectPartner = onRelationshipPartnerSelected,
        onClearPartner = { onRelationshipPartnerSelected("", "", "", "") },
        onDismiss = { showPartnerSheet = false },
      )
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <T> PrivacySelectorRow(
  label: String,
  options: List<Pair<T, String>>,
  selected: T,
  onSelect: (T) -> Unit,
  tagPrefix: String,
) {
  Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelLarge,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    FlowRow(
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      options.forEach { (value, optionLabel) ->
        EditorChoiceChip(
          label = optionLabel,
          selected = value == selected,
          onClick = { onSelect(value) },
          modifier = Modifier.testTag("${tagPrefix}_${optionLabel.lowercase()}"),
        )
      }
    }
  }
}

@Composable
private fun EditorChoiceChip(
  label: String,
  selected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = ZorvexThemeTokens.colors
  Box(
    modifier =
      modifier
        .minimumInteractiveComponentSize()
        .clip(RoundedCornerShape(100.dp))
        .background(if (selected) colors.cyanSoft else colors.glassFill.copy(alpha = 0.6f))
        .border(
          width = 1.dp,
          color = if (selected) colors.cyanGlow else colors.hairlineBorder,
          shape = RoundedCornerShape(100.dp),
        )
        .clickable(onClick = onClick)
        .padding(horizontal = 14.dp, vertical = 10.dp),
    contentAlignment = Alignment.Center,
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelLarge,
      color = if (selected) colors.cyanGlow else MaterialTheme.colorScheme.onSurface,
    )
  }
}
