package com.example.features.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.validation.AuthInputValidator
import com.example.data.remote.mapFirebaseErrorToUserMessage
import com.example.domain.model.AuthAccountSnapshot
import com.example.domain.model.UserSessionState
import com.example.domain.repository.AuthRepository
import com.example.domain.repository.UserProfileRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class AuthViewModel(
  private val authRepository: AuthRepository,
  private val userProfileRepository: UserProfileRepository,
) : ViewModel() {

  private val _formState = MutableStateFlow(AuthFormState())
  val formState: StateFlow<AuthFormState> = _formState.asStateFlow()

  private val _sessionError = MutableStateFlow<String?>(null)
  val sessionError: StateFlow<String?> = _sessionError.asStateFlow()

  val sessionState: StateFlow<UserSessionState> =
    authRepository
      .observeAuthAccount()
      .flatMapLatest { account ->
        if (account == null) {
          flowOf(UserSessionState.Unauthenticated)
        } else {
          combine(
            userProfileRepository.observePublicProfile(account.uid),
            userProfileRepository.observePrivateAccount(account.uid).catch { error ->
              if (error is CancellationException && error.cause == null) throw error
              emit(null)
            },
          ) { publicProfile, privateAccount ->
            if (publicProfile == null) {
              prefillOnboardingFields(account)
              UserSessionState.NeedsRegistration(
                account = account,
                suggestedUsername =
                  AuthInputValidator.suggestUsername(account.displayName, account.email),
              )
            } else {
              UserSessionState.Authenticated(
                account = account,
                profile = publicProfile,
                privateAccount = privateAccount,
              )
            }
          }
            .catch { error ->
              if (error is CancellationException && error.cause == null) throw error
              _sessionError.value =
                mapFirebaseErrorToUserMessage(error, "Unable to load your ZORVEX profile.")
              emit(
                UserSessionState.NeedsRegistration(
                  account = account,
                  suggestedUsername =
                    AuthInputValidator.suggestUsername(account.displayName, account.email),
                )
              )
            }
        }
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = UserSessionState.Restoring,
      )

  private fun prefillOnboardingFields(account: AuthAccountSnapshot) {
    _formState.update { state ->
      val nextDisplayName = state.displayName.ifBlank { account.displayName }
      val nextUsername =
        state.username.ifBlank {
          AuthInputValidator.suggestUsername(account.displayName, account.email)
        }
      state.copy(displayName = nextDisplayName, username = nextUsername)
    }
  }

  fun onModeChanged(mode: AuthScreenMode) {
    _formState.update {
      it.copy(
        mode = mode,
        errorBanner = null,
        infoBanner = null,
        emailError = null,
        passwordError = null,
        displayNameError = null,
        usernameError = null,
      )
    }
  }

  fun onEmailChanged(value: String) {
    _formState.update { it.copy(email = value, emailError = null, errorBanner = null) }
  }

  fun onPasswordChanged(value: String) {
    _formState.update { it.copy(password = value, passwordError = null, errorBanner = null) }
  }

  fun onDisplayNameChanged(value: String) {
    _formState.update { it.copy(displayName = value, displayNameError = null, errorBanner = null) }
  }

  fun onUsernameChanged(value: String) {
    val normalized = AuthInputValidator.normalizeUsername(value)
    _formState.update {
      it.copy(
        username = normalized,
        usernameError = null,
        usernameAvailability = UsernameAvailabilityState.IDLE,
        errorBanner = null,
      )
    }
  }

  fun onBioChanged(value: String) {
    _formState.update { it.copy(bio = value, bioError = null, errorBanner = null) }
  }

  fun onCountryCodeChanged(value: String) {
    _formState.update {
      it.copy(
        countryCode = value.uppercase().take(3),
        countryCodeError = null,
        errorBanner = null,
      )
    }
  }

  fun clearBanners() {
    _formState.update { it.copy(errorBanner = null, infoBanner = null) }
    _sessionError.value = null
  }

  fun onGoogleSignInStarted() {
    _formState.update { it.copy(isSubmitting = true, errorBanner = null, infoBanner = null) }
  }

  fun onGoogleSignInCancelled() {
    _formState.update { it.copy(isSubmitting = false) }
  }

  fun onGoogleSignInFailed(message: String) {
    _formState.update { it.copy(isSubmitting = false, errorBanner = message) }
  }

  fun onGoogleIdTokenReceived(idToken: String) {
    viewModelScope.launch {
      _formState.update { it.copy(isSubmitting = true, errorBanner = null, infoBanner = null) }
      val result = authRepository.signInWithGoogleIdToken(idToken)
      result.fold(
        onSuccess = { _formState.update { it.copy(isSubmitting = false) } },
        onFailure = { error ->
          _formState.update {
            it.copy(
              isSubmitting = false,
              errorBanner = error.message ?: "Google Sign-In failed.",
            )
          }
        },
      )
    }
  }

  fun onSubmitEmailForm() {
    val current = _formState.value
    val emailErr = AuthInputValidator.validateEmail(current.email).errorMessageOrNull
    val passwordErr = AuthInputValidator.validatePassword(current.password).errorMessageOrNull
    val nameErr =
      if (current.mode == AuthScreenMode.REGISTER) {
        AuthInputValidator.validateDisplayName(current.displayName).errorMessageOrNull
      } else {
        null
      }
    val usernameErr =
      if (current.mode == AuthScreenMode.REGISTER) {
        AuthInputValidator.validateUsername(current.username).errorMessageOrNull
      } else {
        null
      }

    if (emailErr != null || passwordErr != null || nameErr != null || usernameErr != null) {
      _formState.update {
        it.copy(
          emailError = emailErr,
          passwordError = passwordErr,
          displayNameError = nameErr,
          usernameError = usernameErr,
          infoBanner = null,
        )
      }
      return
    }

    _formState.update {
      it.copy(
        emailError = null,
        passwordError = null,
        displayNameError = null,
        usernameError = null,
        errorBanner = null,
        infoBanner = authRepository.emailAuthConsoleInstruction(),
      )
    }
  }

  fun checkUsernameAvailability() {
    val currentUsername = _formState.value.username
    val validation = AuthInputValidator.validateUsername(currentUsername)
    if (!validation.isValid) {
      _formState.update {
        it.copy(
          usernameError = validation.errorMessageOrNull,
          usernameAvailability = UsernameAvailabilityState.IDLE,
        )
      }
      return
    }

    viewModelScope.launch {
      _formState.update {
        it.copy(
          usernameError = null,
          usernameAvailability = UsernameAvailabilityState.CHECKING,
        )
      }
      val result = userProfileRepository.isUsernameAvailable(currentUsername)
      result.fold(
        onSuccess = { available ->
          _formState.update {
            it.copy(
              usernameAvailability =
                if (available) UsernameAvailabilityState.AVAILABLE
                else UsernameAvailabilityState.TAKEN,
              usernameError =
                if (available) null else "This @username is already taken. Try another.",
            )
          }
        },
        onFailure = { error ->
          _formState.update {
            it.copy(
              usernameAvailability = UsernameAvailabilityState.IDLE,
              errorBanner = error.message ?: "Unable to verify username availability.",
            )
          }
        },
      )
    }
  }

  fun completeProfileRegistration(account: AuthAccountSnapshot) {
    val current = _formState.value
    val nameErr = AuthInputValidator.validateDisplayName(current.displayName).errorMessageOrNull
    val usernameErr = AuthInputValidator.validateUsername(current.username).errorMessageOrNull
    val bioErr = AuthInputValidator.validateBio(current.bio).errorMessageOrNull
    val countryErr = AuthInputValidator.validateCountryCode(current.countryCode).errorMessageOrNull

    if (nameErr != null || usernameErr != null || bioErr != null || countryErr != null) {
      _formState.update {
        it.copy(
          displayNameError = nameErr,
          usernameError = usernameErr,
          bioError = bioErr,
          countryCodeError = countryErr,
        )
      }
      return
    }

    viewModelScope.launch {
      _formState.update { it.copy(isSubmitting = true, errorBanner = null, infoBanner = null) }
      val result =
        userProfileRepository.createUserProfileAtomically(
          userId = account.uid,
          email = account.email,
          displayName = current.displayName,
          rawUsername = current.username,
          bio = current.bio,
          countryCode = current.countryCode,
          profileImageUrl = account.photoUrl,
        )
      result.fold(
        onSuccess = { _formState.update { it.copy(isSubmitting = false) } },
        onFailure = { error ->
          _formState.update {
            it.copy(
              isSubmitting = false,
              errorBanner = error.message ?: "Unable to complete registration.",
            )
          }
        },
      )
    }
  }

  fun signOut(clearCredentialState: suspend () -> Unit) {
    viewModelScope.launch {
      _formState.update { it.copy(isSubmitting = true, errorBanner = null) }
      kotlinx.coroutines.withContext(kotlinx.coroutines.NonCancellable) {
        launch { clearCredentialState() }
        authRepository.signOut()
      }
      _formState.value = AuthFormState()
    }
  }

  class Factory(
    private val authRepository: AuthRepository,
    private val userProfileRepository: UserProfileRepository,
  ) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
      require(modelClass.isAssignableFrom(AuthViewModel::class.java)) {
        "Unknown ViewModel class: ${modelClass.name}"
      }
      return AuthViewModel(
        authRepository = authRepository,
        userProfileRepository = userProfileRepository,
      ) as T
    }
  }
}
