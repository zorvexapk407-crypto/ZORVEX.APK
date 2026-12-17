package com.example

import com.example.domain.model.AuthAccountSnapshot
import com.example.domain.model.PrivateUserAccount
import com.example.domain.model.PublicUserProfile
import com.example.domain.model.UserSessionState
import com.example.domain.repository.AuthRepository
import com.example.domain.repository.ProfileUpdateRequest
import com.example.domain.repository.UserProfileRepository
import com.example.features.auth.AuthScreenMode
import com.example.features.auth.AuthViewModel
import com.example.features.auth.UsernameAvailabilityState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AuthViewModelTest {

  private val testDispatcher = StandardTestDispatcher()

  @Before
  fun setUp() {
    Dispatchers.setMain(testDispatcher)
  }

  @After
  fun tearDown() {
    Dispatchers.resetMain()
  }

  @Test
  fun sessionFlow_transitionsFromNeedsRegistrationToAuthenticatedAndSignOut() =
    runTest(testDispatcher) {
      val fakeAuth = FakeAuthRepository()
      val fakeProfileRepo = FakeUserProfileRepository()
      val vm = AuthViewModel(fakeAuth, fakeProfileRepo)

      val collectJob = backgroundScope.launch { vm.sessionState.collect() }
      advanceUntilIdle()
      assertEquals(UserSessionState.Unauthenticated, vm.sessionState.value)

      // Sign in with Google token -> NeedsRegistration because no profile exists yet
      vm.onGoogleIdTokenReceived("valid_google_token")
      advanceUntilIdle()
      assertTrue(vm.sessionState.value is UserSessionState.NeedsRegistration)

      // Check taken username vs available username
      fakeProfileRepo.takenUsernames.add("taken_user")
      vm.onUsernameChanged("taken_user")
      vm.checkUsernameAvailability()
      advanceUntilIdle()
      assertEquals(UsernameAvailabilityState.TAKEN, vm.formState.value.usernameAvailability)
      assertNotNull(vm.formState.value.usernameError)

      vm.onUsernameChanged("nova_creator")
      vm.checkUsernameAvailability()
      advanceUntilIdle()
      assertEquals(UsernameAvailabilityState.AVAILABLE, vm.formState.value.usernameAvailability)
      assertNull(vm.formState.value.usernameError)

      // Complete profile registration -> Authenticated
      val needsReg = vm.sessionState.value as UserSessionState.NeedsRegistration
      vm.onDisplayNameChanged("Nova")
      vm.onCountryCodeChanged("US")
      vm.completeProfileRegistration(needsReg.account)
      advanceUntilIdle()

      val authed = vm.sessionState.value as UserSessionState.Authenticated
      assertEquals("nova_creator", authed.profile.username)
      assertEquals("US", authed.privateAccount?.countryCode)

      // Sign out -> Unauthenticated
      vm.signOut {}
      advanceUntilIdle()
      assertEquals(UserSessionState.Unauthenticated, vm.sessionState.value)

      collectJob.cancel()
    }

  @Test
  fun emailForm_validatesInputsAndShowsConsoleNoticeWithoutFakeAuth() =
    runTest(testDispatcher) {
      val fakeAuth = FakeAuthRepository()
      val fakeProfileRepo = FakeUserProfileRepository()
      val vm = AuthViewModel(fakeAuth, fakeProfileRepo)

      vm.onModeChanged(AuthScreenMode.REGISTER)
      vm.onEmailChanged("bad")
      vm.onPasswordChanged("short")
      vm.onSubmitEmailForm()

      assertNotNull(vm.formState.value.emailError)
      assertNotNull(vm.formState.value.passwordError)
      assertNotNull(vm.formState.value.displayNameError)
      assertNotNull(vm.formState.value.usernameError)
      assertNull(vm.formState.value.infoBanner)

      vm.onDisplayNameChanged("Nova")
      vm.onUsernameChanged("nova_01")
      vm.onEmailChanged("nova@zorvex.app")
      vm.onPasswordChanged("Zorvex2026")
      vm.onSubmitEmailForm()

      assertNull(vm.formState.value.emailError)
      assertNull(vm.formState.value.passwordError)
      assertEquals(fakeAuth.emailAuthConsoleInstruction(), vm.formState.value.infoBanner)
    }
}

class FakeAuthRepository : AuthRepository {
  private val accountFlow = MutableStateFlow<AuthAccountSnapshot?>(null)

  override fun observeAuthAccount(): Flow<AuthAccountSnapshot?> = accountFlow

  override fun currentAccount(): AuthAccountSnapshot? = accountFlow.value

  override suspend fun signInWithGoogleIdToken(idToken: String): Result<AuthAccountSnapshot> {
    val account =
      AuthAccountSnapshot(
        uid = "uid_123",
        email = "nova@zorvex.app",
        displayName = "Nova",
        photoUrl = "",
        isEmailVerified = true,
      )
    accountFlow.value = account
    return Result.success(account)
  }

  override suspend fun signOut() {
    accountFlow.value = null
  }

  override fun emailAuthConsoleInstruction(): String =
    "Enable Email/Password in Firebase Console or use Google Sign-In."
}

class FakeUserProfileRepository : UserProfileRepository {
  val takenUsernames = mutableSetOf<String>()
  private val publicProfileFlow = MutableStateFlow<PublicUserProfile?>(null)
  private val privateAccountFlow = MutableStateFlow<PrivateUserAccount?>(null)

  fun seedAuthenticatedProfile(profile: PublicUserProfile, privateAccount: PrivateUserAccount) {
    publicProfileFlow.value = profile
    privateAccountFlow.value = privateAccount
  }

  fun clear() {
    publicProfileFlow.value = null
    privateAccountFlow.value = null
  }

  override fun observePublicProfile(userId: String): Flow<PublicUserProfile?> = publicProfileFlow

  override fun observePrivateAccount(userId: String): Flow<PrivateUserAccount?> = privateAccountFlow

  override suspend fun isUsernameAvailable(rawUsername: String): Result<Boolean> =
    Result.success(rawUsername !in takenUsernames)

  override suspend fun createUserProfileAtomically(
    userId: String,
    email: String,
    displayName: String,
    rawUsername: String,
    bio: String,
    countryCode: String,
    profileImageUrl: String,
  ): Result<PublicUserProfile> {
    if (rawUsername in takenUsernames) {
      return Result.failure(IllegalStateException("Username already taken"))
    }
    takenUsernames.add(rawUsername)
    val profile =
      PublicUserProfile(
        documentId = userId,
        uid = userId,
        displayName = displayName,
        username = rawUsername,
        profileImageUrl = profileImageUrl,
        bio = bio,
      )
    val priv =
      PrivateUserAccount(
        documentId = "account",
        uid = userId,
        email = email,
        countryCode = countryCode,
      )
    publicProfileFlow.value = profile
    privateAccountFlow.value = priv
    return Result.success(profile)
  }

  override suspend fun updatePublicProfile(
    userId: String,
    displayName: String,
    bio: String,
    profileImageUrl: String,
  ): Result<Unit> {
    val current = publicProfileFlow.value ?: return Result.failure(IllegalStateException("Missing profile"))
    publicProfileFlow.value =
      current.copy(displayName = displayName, bio = bio, profileImageUrl = profileImageUrl)
    return Result.success(Unit)
  }

  override suspend fun updateFullProfile(
    userId: String,
    existingProfile: PublicUserProfile,
    currentPrivateCountryCode: String,
    request: ProfileUpdateRequest,
  ): Result<PublicUserProfile> {
    if (existingProfile.uid != userId) {
      return Result.failure(IllegalStateException("Profile ownership mismatch."))
    }
    val normalizedUsername = request.rawUsername.trim().lowercase().removePrefix("@")
    if (normalizedUsername != existingProfile.username) {
      if (normalizedUsername in takenUsernames) {
        return Result.failure(IllegalStateException("Username @$normalizedUsername is already taken."))
      }
      takenUsernames.remove(existingProfile.username)
      takenUsernames.add(normalizedUsername)
    }
    val updated =
      existingProfile.copy(
        displayName = request.displayName.trim(),
        username = normalizedUsername,
        bio = request.bio.trim(),
        countryCode = request.countryCode.trim().uppercase(),
        profileImageUrl = request.profileImageUrl.trim(),
        coverImageUrl = request.coverImageUrl.trim(),
        profileVisibility = request.profileVisibility.wireValue,
        followerListVisibility = request.followerListVisibility.wireValue,
        savedContentVisibility = request.savedContentVisibility.wireValue,
        likedContentVisibility = request.likedContentVisibility.wireValue,
      )
    publicProfileFlow.value = updated
    privateAccountFlow.value =
      privateAccountFlow.value?.copy(countryCode = request.countryCode.trim().uppercase())
    return Result.success(updated)
  }
}
