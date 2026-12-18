package com.example.features.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.validation.AuthInputValidator
import com.example.domain.model.CollectionVisibility
import com.example.domain.model.FollowerListVisibility
import com.example.domain.model.ProfileVisibility
import com.example.domain.model.PublicUserProfile
import com.example.domain.model.RelationshipStatusKind
import com.example.domain.repository.MediaStorageRepository
import com.example.domain.repository.MediaUploadKind
import com.example.domain.repository.ProfileUpdateRequest
import com.example.domain.repository.UserProfileRepository
import com.example.features.auth.UsernameAvailabilityState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class ProfileViewModel(
  private val userProfileRepository: UserProfileRepository,
  private val mediaStorageRepository: MediaStorageRepository,
) : ViewModel() {

  private val _uiState =
    MutableStateFlow(
      ProfileScreenUiState(
        editor =
          ProfileEditorUiState(
            mediaStorageAvailability = mediaStorageRepository.availability(),
          ),
      ),
    )
  val uiState: StateFlow<ProfileScreenUiState> = _uiState.asStateFlow()

  fun selectTab(tab: ProfileTab) {
    _uiState.update { it.copy(activeTab = tab) }
  }

  fun startEditing(profile: PublicUserProfile, privateCountryCode: String = "") {
    val resolvedCountry = profile.countryCode.ifBlank { privateCountryCode }.trim().uppercase()
    _uiState.update { state ->
      state.copy(
        editor =
          ProfileEditorUiState(
            displayName = profile.displayName,
            username = profile.username,
            bio = profile.bio,
            countryCode = resolvedCountry,
            profileImageUrl = profile.profileImageUrl,
            coverImageUrl = profile.coverImageUrl,
            profileVisibility = profile.resolvedProfileVisibility(),
            followerListVisibility = profile.resolvedFollowerListVisibility(),
            savedContentVisibility = profile.resolvedSavedContentVisibility(),
            likedContentVisibility = profile.resolvedLikedContentVisibility(),
            relationshipStatus = profile.resolvedRelationshipStatus(),
            relationshipPartnerUid = profile.relationshipPartnerUid,
            relationshipPartnerName = profile.relationshipPartnerName,
            relationshipPartnerUsername = profile.relationshipPartnerUsername,
            relationshipPartnerAvatarUrl = profile.relationshipPartnerAvatarUrl,
            usernameAvailability = UsernameAvailabilityState.IDLE,
            mediaStorageAvailability = mediaStorageRepository.availability(),
          ),
      )
    }
  }

  fun onDisplayNameChanged(value: String) {
    updateEditor { it.copy(displayName = value, displayNameError = null, saveError = null, saveSuccessMessage = null) }
  }

  fun onUsernameChanged(value: String) {
    updateEditor {
      it.copy(
        username = value,
        usernameError = null,
        usernameAvailability = UsernameAvailabilityState.IDLE,
        saveError = null,
        saveSuccessMessage = null,
      )
    }
  }

  fun onBioChanged(value: String) {
    updateEditor { it.copy(bio = value, bioError = null, saveError = null, saveSuccessMessage = null) }
  }

  fun onCountryCodeChanged(value: String) {
    updateEditor {
      it.copy(
        countryCode = value.uppercase().take(3),
        countryCodeError = null,
        saveError = null,
        saveSuccessMessage = null,
      )
    }
  }

  fun onProfileImageUrlChanged(value: String) {
    if (isLocalImage(value)) { uploadPicked(value, MediaUploadKind.PROFILE_AVATAR); return }
    updateEditor {
      it.copy(
        profileImageUrl = value,
        profileImageUrlError = null,
        saveError = null,
        saveSuccessMessage = null,
      )
    }
  }

  fun onCoverImageUrlChanged(value: String) {
    if (isLocalImage(value)) { uploadPicked(value, MediaUploadKind.PROFILE_COVER); return }
    updateEditor {
      it.copy(
        coverImageUrl = value,
        coverImageUrlError = null,
        saveError = null,
        saveSuccessMessage = null,
      )
    }
  }

  private fun isLocalImage(v: String) = v.startsWith("file:") || v.startsWith("content:")

  private fun uploadPicked(local: String, kind: MediaUploadKind) {
    val avatar = kind == MediaUploadKind.PROFILE_AVATAR
    val before = _uiState.value.editor.let { if (avatar) it.profileImageUrl else it.coverImageUrl }
    fun setPhoto(url: String, saving: Boolean, err: String?, msg: String?) =
      updateEditor {
        val e =
          if (avatar) it.copy(profileImageUrl = url, profileImageUrlError = null)
          else it.copy(coverImageUrl = url, coverImageUrlError = null)
        e.copy(isSaving = saving, saveError = err, saveSuccessMessage = msg)
      }
    setPhoto(local, true, null, "Photo upload ho rahi hai...")
    viewModelScope.launch {
      mediaStorageRepository
        .uploadProfileMedia("profiles", kind, local)
        .onSuccess { setPhoto(it, false, null, "Photo ready. Save Changes dabao.") }
        .onFailure { setPhoto(before, false, "Upload fail: ${it.message}", null) }
    }
  }

  fun onProfileVisibilityChanged(visibility: ProfileVisibility) {
    updateEditor { it.copy(profileVisibility = visibility, saveError = null, saveSuccessMessage = null) }
  }

  fun onFollowerListVisibilityChanged(visibility: FollowerListVisibility) {
    updateEditor { it.copy(followerListVisibility = visibility, saveError = null, saveSuccessMessage = null) }
  }

  fun onSavedContentVisibilityChanged(visibility: CollectionVisibility) {
    updateEditor { it.copy(savedContentVisibility = visibility, saveError = null, saveSuccessMessage = null) }
  }

  fun onLikedContentVisibilityChanged(visibility: CollectionVisibility) {
    updateEditor { it.copy(likedContentVisibility = visibility, saveError = null, saveSuccessMessage = null) }
  }

  fun onRelationshipStatusChanged(status: RelationshipStatusKind) {
    updateEditor { editor ->
      if (status == RelationshipStatusKind.NONE || status == RelationshipStatusKind.SINGLE) {
        editor.copy(
          relationshipStatus = status,
          relationshipPartnerUid = "",
          relationshipPartnerName = "",
          relationshipPartnerUsername = "",
          relationshipPartnerAvatarUrl = "",
          saveError = null,
          saveSuccessMessage = null,
        )
      } else {
        editor.copy(relationshipStatus = status, saveError = null, saveSuccessMessage = null)
      }
    }
  }

  fun onRelationshipPartnerSelected(
    uid: String,
    displayName: String,
    username: String,
    avatarUrl: String,
  ) {
    updateEditor {
      it.copy(
        relationshipPartnerUid = uid.trim(),
        relationshipPartnerName = displayName.trim().ifBlank { username.trim() },
        relationshipPartnerUsername = username.trim().lowercase().removePrefix("@"),
        relationshipPartnerAvatarUrl = avatarUrl.trim(),
        saveError = null,
        saveSuccessMessage = null,
      )
    }
  }

  fun clearSaveFeedback() {
    updateEditor { it.copy(saveError = null, saveSuccessMessage = null) }
  }

  fun checkUsernameAvailability(currentProfileUsername: String) {
    val normalized = AuthInputValidator.normalizeUsername(_uiState.value.editor.username)
    val validation = AuthInputValidator.validateUsername(normalized)
    if (!validation.isValid) {
      updateEditor {
        it.copy(
          usernameError = validation.errorMessageOrNull,
          usernameAvailability = UsernameAvailabilityState.IDLE,
        )
      }
      return
    }

    if (normalized == AuthInputValidator.normalizeUsername(currentProfileUsername)) {
      updateEditor {
        it.copy(
          username = normalized,
          usernameError = null,
          usernameAvailability = UsernameAvailabilityState.AVAILABLE,
        )
      }
      return
    }

    updateEditor {
      it.copy(
        username = normalized,
        usernameError = null,
        usernameAvailability = UsernameAvailabilityState.CHECKING,
      )
    }
    viewModelScope.launch {
      val result = userProfileRepository.isUsernameAvailable(normalized)
      result.fold(
        onSuccess = { available ->
          updateEditor {
            it.copy(
              usernameAvailability =
                if (available) UsernameAvailabilityState.AVAILABLE else UsernameAvailabilityState.TAKEN,
              usernameError =
                if (available) null else "Username @$normalized is already taken.",
            )
          }
        },
        onFailure = { err ->
          updateEditor {
            it.copy(
              usernameAvailability = UsernameAvailabilityState.IDLE,
              usernameError = err.message ?: "Unable to verify username availability.",
            )
          }
        },
      )
    }
  }

  fun saveProfile(
    authenticatedUid: String,
    existingProfile: PublicUserProfile,
    currentPrivateCountryCode: String = "",
    onSuccess: () -> Unit = {},
  ) {
    if (authenticatedUid.isBlank() || authenticatedUid != existingProfile.uid) {
      updateEditor {
        it.copy(saveError = "You can only edit your own authenticated ZORVEX profile.")
      }
      return
    }

    val current = _uiState.value.editor
    val nameErr = AuthInputValidator.validateDisplayName(current.displayName).errorMessageOrNull
    val normalizedUsername = AuthInputValidator.normalizeUsername(current.username)
    val usernameErr = AuthInputValidator.validateUsername(normalizedUsername).errorMessageOrNull
    val bioErr = AuthInputValidator.validateBio(current.bio).errorMessageOrNull
    val countryErr = AuthInputValidator.validateCountryCode(current.countryCode).errorMessageOrNull
    val avatarErr = AuthInputValidator.validateImageUrl(current.profileImageUrl).errorMessageOrNull
    val coverErr = AuthInputValidator.validateImageUrl(current.coverImageUrl).errorMessageOrNull

    if (
      nameErr != null ||
      usernameErr != null ||
      bioErr != null ||
      countryErr != null ||
      avatarErr != null ||
      coverErr != null
    ) {
      updateEditor {
        it.copy(
          displayNameError = nameErr,
          usernameError = usernameErr,
          bioError = bioErr,
          countryCodeError = countryErr,
          profileImageUrlError = avatarErr,
          coverImageUrlError = coverErr,
          saveError = "Please review the highlighted profile fields.",
        )
      }
      return
    }

    updateEditor {
      it.copy(
        username = normalizedUsername,
        isSaving = true,
        saveError = null,
        saveSuccessMessage = null,
      )
    }

    viewModelScope.launch {
      val currentHandle = AuthInputValidator.normalizeUsername(existingProfile.username)
      if (normalizedUsername != currentHandle) {
        val availableResult = userProfileRepository.isUsernameAvailable(normalizedUsername)
        val isAvailable = availableResult.getOrNull()
        if (availableResult.isFailure) {
          updateEditor {
            it.copy(
              isSaving = false,
              saveError =
                availableResult.exceptionOrNull()?.message
                  ?: "Could not verify handle availability.",
            )
          }
          return@launch
        }
        if (isAvailable == false) {
          updateEditor {
            it.copy(
              isSaving = false,
              usernameAvailability = UsernameAvailabilityState.TAKEN,
              usernameError = "Username @$normalizedUsername is already taken.",
              saveError = "Choose a different @username before saving.",
            )
          }
          return@launch
        }
      }

      val request =
        ProfileUpdateRequest(
          displayName = current.displayName.trim(),
          rawUsername = normalizedUsername,
          bio = current.bio.trim(),
          countryCode = current.countryCode.trim().uppercase(),
          profileImageUrl = current.profileImageUrl.trim(),
          coverImageUrl = current.coverImageUrl.trim(),
          profileVisibility = current.profileVisibility,
          followerListVisibility = current.followerListVisibility,
          savedContentVisibility = current.savedContentVisibility,
          likedContentVisibility = current.likedContentVisibility,
          relationshipStatus = current.relationshipStatus.wireValue,
          relationshipPartnerUid = current.relationshipPartnerUid.trim(),
          relationshipPartnerName = current.relationshipPartnerName.trim(),
          relationshipPartnerUsername = current.relationshipPartnerUsername.trim().lowercase().removePrefix("@"),
          relationshipPartnerAvatarUrl = current.relationshipPartnerAvatarUrl.trim(),
        )

      val saveResult =
        userProfileRepository.updateFullProfile(
          userId = authenticatedUid,
          existingProfile = existingProfile,
          currentPrivateCountryCode = currentPrivateCountryCode,
          request = request,
        )

      saveResult.fold(
        onSuccess = {
          updateEditor {
            it.copy(
              isSaving = false,
              usernameAvailability = UsernameAvailabilityState.AVAILABLE,
              saveError = null,
              saveSuccessMessage = "Profile identity & privacy settings saved.",
            )
          }
          onSuccess()
        },
        onFailure = { err ->
          updateEditor {
            it.copy(
              isSaving = false,
              saveError = err.message ?: "Failed to update profile in Firestore.",
            )
          }
        },
      )
    }
  }

  private fun updateEditor(transform: (ProfileEditorUiState) -> ProfileEditorUiState) {
    _uiState.update { state -> state.copy(editor = transform(state.editor)) }
  }

  class Factory(
    private val userProfileRepository: UserProfileRepository,
    private val mediaStorageRepository: MediaStorageRepository,
  ) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T =
      ProfileViewModel(
        userProfileRepository = userProfileRepository,
        mediaStorageRepository = mediaStorageRepository,
      ) as T
  }
}
