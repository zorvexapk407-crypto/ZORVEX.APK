package com.example.data.firestore

import com.example.core.validation.AuthInputValidator
import com.example.data.remote.OperationType
import com.example.data.remote.handleFirestoreError
import com.example.data.remote.mapFirebaseErrorToUserMessage
import com.example.domain.model.PrivateUserAccount
import com.example.domain.model.PublicUserProfile
import com.example.domain.repository.ProfileUpdateRequest
import com.example.domain.repository.UserProfileRepository
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

/**
 * Cloud Firestore implementation for split public/private user profiles, atomic username locking,
 * and privacy-enforced profile editing.
 */
class FirestoreUserProfileRepository(
  private val db: FirebaseFirestore,
  private val auth: FirebaseAuth,
) : UserProfileRepository {

  private fun requireUserId(): String =
    auth.currentUser?.uid
      ?: throw IllegalStateException("User must be signed in before accessing Firestore.")

  override fun observePublicProfile(userId: String): Flow<PublicUserProfile?> = flow {
    if (userId.isBlank() || auth.currentUser == null) {
      emit(null)
      return@flow
    }
    val path = "users/$userId"
    emitAll(
      db.collection("users")
        .document(userId)
        .snapshots()
        .map { snapshot ->
          if (!snapshot.exists()) {
            null
          } else {
            snapshot.toObject(
              PublicUserProfile::class.java,
              DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
            )
          }
        }
        .catch { error ->
          val firestoreError =
            generateSequence(error) { it.cause }
              .filterIsInstance<FirebaseFirestoreException>()
              .firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          val exceptionToLog = firestoreError ?: (error as? Exception)
          if (exceptionToLog != null && auth.currentUser?.uid == userId) {
            handleFirestoreError(exceptionToLog, OperationType.GET, path)
          }
          throw error
        },
    )
  }

  override fun observePrivateAccount(userId: String): Flow<PrivateUserAccount?> = flow {
    if (userId.isBlank() || auth.currentUser?.uid != userId) {
      emit(null)
      return@flow
    }
    val path = "users/$userId/private/account"
    emitAll(
      db.collection("users")
        .document(userId)
        .collection("private")
        .document("account")
        .snapshots()
        .map { snapshot ->
          if (!snapshot.exists()) {
            null
          } else {
            snapshot.toObject(
              PrivateUserAccount::class.java,
              DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
            )
          }
        }
        .catch { error ->
          val firestoreError =
            generateSequence(error) { it.cause }
              .filterIsInstance<FirebaseFirestoreException>()
              .firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          val exceptionToLog = firestoreError ?: (error as? Exception)
          if (exceptionToLog != null && auth.currentUser?.uid == userId) {
            handleFirestoreError(exceptionToLog, OperationType.GET, path)
          }
          throw error
        },
    )
  }

  override suspend fun isUsernameAvailable(rawUsername: String): Result<Boolean> {
    val normalized = AuthInputValidator.normalizeUsername(rawUsername)
    val validation = AuthInputValidator.validateUsername(normalized)
    if (!validation.isValid) {
      return Result.failure(IllegalArgumentException(validation.errorMessageOrNull))
    }

    val path = "usernames/$normalized"
    return try {
      requireUserId()
      val snapshot = db.collection("usernames").document(normalized).get().await()
      Result.success(!snapshot.exists())
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.GET, path)
      Result.failure(
        IllegalStateException(
          mapFirebaseErrorToUserMessage(e, "Unable to verify username availability."),
          e,
        ),
      )
    }
  }

  override suspend fun createUserProfileAtomically(
    userId: String,
    email: String,
    displayName: String,
    rawUsername: String,
    bio: String,
    countryCode: String,
    profileImageUrl: String,
  ): Result<PublicUserProfile> {
    val normalizedUsername = AuthInputValidator.normalizeUsername(rawUsername)
    val trimmedDisplayName = displayName.trim()
    val trimmedBio = bio.trim()
    val normalizedCountry = countryCode.trim().uppercase()
    val trimmedEmail = email.trim()
    val trimmedPhoto = profileImageUrl.trim().take(500)

    AuthInputValidator.validateDisplayName(trimmedDisplayName).errorMessageOrNull?.let {
      return Result.failure(IllegalArgumentException(it))
    }
    AuthInputValidator.validateUsername(normalizedUsername).errorMessageOrNull?.let {
      return Result.failure(IllegalArgumentException(it))
    }
    AuthInputValidator.validateEmail(trimmedEmail).errorMessageOrNull?.let {
      return Result.failure(IllegalArgumentException(it))
    }
    AuthInputValidator.validateBio(trimmedBio).errorMessageOrNull?.let {
      return Result.failure(IllegalArgumentException(it))
    }
    AuthInputValidator.validateCountryCode(normalizedCountry).errorMessageOrNull?.let {
      return Result.failure(IllegalArgumentException(it))
    }

    val path = "users/$userId"
    return try {
      val activeUid = requireUserId()
      check(activeUid == userId) { "Authenticated user mismatch." }

      val usernameRef = db.collection("usernames").document(normalizedUsername)
      val existingLock = usernameRef.get().await()
      if (existingLock.exists()) {
        return Result.failure(
          IllegalStateException("Username @$normalizedUsername is already taken."),
        )
      }

      val publicRef = db.collection("users").document(userId)
      val privateRef = publicRef.collection("private").document("account")

      val publicProfile =
        PublicUserProfile(
          documentId = userId,
          uid = userId,
          displayName = trimmedDisplayName,
          username = normalizedUsername,
          profileImageUrl = trimmedPhoto,
          coverImageUrl = "",
          bio = trimmedBio,
          countryCode = normalizedCountry,
        )

      val privateAccount =
        PrivateUserAccount(
          documentId = "account",
          uid = userId,
          email = trimmedEmail,
          countryCode = normalizedCountry,
        )

      val usernameReservation =
        mapOf(
          "uid" to userId,
          "username" to normalizedUsername,
          "createdAt" to FieldValue.serverTimestamp(),
        )

      db.batch()
        .set(publicRef, publicProfile.toCreateMap())
        .set(privateRef, privateAccount.toCreateMap())
        .set(usernameRef, usernameReservation)
        .commit()
        .await()

      Result.success(publicProfile)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, path)
      Result.failure(
        IllegalStateException(
          mapFirebaseErrorToUserMessage(e, "Failed to create your ZORVEX profile."),
          e,
        ),
      )
    }
  }

  override suspend fun updatePublicProfile(
    userId: String,
    displayName: String,
    bio: String,
    profileImageUrl: String,
  ): Result<Unit> {
    val trimmedName = displayName.trim()
    val trimmedBio = bio.trim()
    val trimmedPhoto = profileImageUrl.trim().take(500)

    AuthInputValidator.validateDisplayName(trimmedName).errorMessageOrNull?.let {
      return Result.failure(IllegalArgumentException(it))
    }
    AuthInputValidator.validateBio(trimmedBio).errorMessageOrNull?.let {
      return Result.failure(IllegalArgumentException(it))
    }

    val path = "users/$userId"
    return try {
      val activeUid = requireUserId()
      check(activeUid == userId) { "Authenticated user mismatch." }

      db.collection("users")
        .document(userId)
        .update(
          mapOf(
            "displayName" to trimmedName,
            "bio" to trimmedBio,
            "profileImageUrl" to trimmedPhoto,
            "updatedAt" to FieldValue.serverTimestamp(),
          ),
        )
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(
        IllegalStateException(
          mapFirebaseErrorToUserMessage(e, "Failed to update your profile."),
          e,
        ),
      )
    }
  }

  override suspend fun updateFullProfile(
    userId: String,
    existingProfile: PublicUserProfile,
    currentPrivateCountryCode: String,
    request: ProfileUpdateRequest,
  ): Result<PublicUserProfile> {
    val trimmedName = request.displayName.trim()
    val normalizedUsername = AuthInputValidator.normalizeUsername(request.rawUsername)
    val trimmedBio = request.bio.trim()
    val normalizedCountry = request.countryCode.trim().uppercase()
    val trimmedAvatar = request.profileImageUrl.trim()
    val trimmedCover = request.coverImageUrl.trim()

    AuthInputValidator.validateDisplayName(trimmedName).errorMessageOrNull?.let {
      return Result.failure(IllegalArgumentException(it))
    }
    AuthInputValidator.validateUsername(normalizedUsername).errorMessageOrNull?.let {
      return Result.failure(IllegalArgumentException(it))
    }
    AuthInputValidator.validateBio(trimmedBio).errorMessageOrNull?.let {
      return Result.failure(IllegalArgumentException(it))
    }
    AuthInputValidator.validateCountryCode(normalizedCountry).errorMessageOrNull?.let {
      return Result.failure(IllegalArgumentException(it))
    }
    AuthInputValidator.validateImageUrl(trimmedAvatar).errorMessageOrNull?.let {
      return Result.failure(IllegalArgumentException(it))
    }
    AuthInputValidator.validateImageUrl(trimmedCover).errorMessageOrNull?.let {
      return Result.failure(IllegalArgumentException(it))
    }

    val path = "users/$userId"
    return try {
      val activeUid = requireUserId()
      check(activeUid == userId) { "Authenticated user mismatch." }
      check(existingProfile.uid == userId) { "Profile ownership mismatch." }

      val usernameChanged = normalizedUsername != existingProfile.username
      val publicRef = db.collection("users").document(userId)

      val relationshipStatusWire =
        com.example.domain.model.RelationshipStatusKind.fromWire(request.relationshipStatus).wireValue
      val isUnpairedStatus =
        relationshipStatusWire == com.example.domain.model.RelationshipStatusKind.NONE.wireValue ||
          relationshipStatusWire == com.example.domain.model.RelationshipStatusKind.SINGLE.wireValue
      val rawPartnerUid = if (isUnpairedStatus) "" else request.relationshipPartnerUid.trim().take(128)
      val rawPartnerUsername = if (isUnpairedStatus) "" else request.relationshipPartnerUsername.trim().removePrefix("@").lowercase().take(24)
      val rawPartnerName = if (isUnpairedStatus) "" else request.relationshipPartnerName.trim().take(50)
      val clearPartner = isUnpairedStatus || (rawPartnerUid.isBlank() && rawPartnerUsername.isBlank() && rawPartnerName.isBlank())
      val partnerUid = if (clearPartner) "" else rawPartnerUid
      val partnerUsername = if (clearPartner) "" else rawPartnerUsername
      val partnerName = if (clearPartner) "" else rawPartnerName.ifBlank { partnerUsername }
      val partnerAvatar =
        if (clearPartner) "" else request.relationshipPartnerAvatarUrl.trim().take(500)

      val publicUpdates =
        mutableMapOf<String, Any>(
          "displayName" to trimmedName,
          "bio" to trimmedBio,
          "profileImageUrl" to trimmedAvatar,
          "coverImageUrl" to trimmedCover,
          "countryCode" to normalizedCountry,
          "profileVisibility" to request.profileVisibility.wireValue,
          "followerListVisibility" to request.followerListVisibility.wireValue,
          "savedContentVisibility" to request.savedContentVisibility.wireValue,
          "likedContentVisibility" to request.likedContentVisibility.wireValue,
          "relationshipStatus" to relationshipStatusWire,
          "relationshipPartnerUid" to partnerUid,
          "relationshipPartnerName" to partnerName,
          "relationshipPartnerUsername" to partnerUsername,
          "relationshipPartnerAvatarUrl" to partnerAvatar,
          "updatedAt" to FieldValue.serverTimestamp(),
        )

      if (usernameChanged) {
        val newUsernameRef = db.collection("usernames").document(normalizedUsername)
        val existingLock = newUsernameRef.get().await()
        if (existingLock.exists()) {
          return Result.failure(
            IllegalStateException("Username @$normalizedUsername is already taken."),
          )
        }
        publicUpdates["username"] = normalizedUsername

        val batch = db.batch()
        batch.update(publicRef, publicUpdates)
        batch.set(
          newUsernameRef,
          mapOf(
            "uid" to userId,
            "username" to normalizedUsername,
            "createdAt" to FieldValue.serverTimestamp(),
          ),
        )
        batch.delete(db.collection("usernames").document(existingProfile.username))

        if (normalizedCountry != currentPrivateCountryCode.trim().uppercase()) {
          batch.update(
            publicRef.collection("private").document("account"),
            mapOf(
              "countryCode" to normalizedCountry,
              "updatedAt" to FieldValue.serverTimestamp(),
            ),
          )
        }
        batch.commit().await()
      } else {
        if (normalizedCountry != currentPrivateCountryCode.trim().uppercase()) {
          val batch = db.batch()
          batch.update(publicRef, publicUpdates)
          batch.update(
            publicRef.collection("private").document("account"),
            mapOf(
              "countryCode" to normalizedCountry,
              "updatedAt" to FieldValue.serverTimestamp(),
            ),
          )
          batch.commit().await()
        } else {
          publicRef.update(publicUpdates).await()
        }
      }

      Result.success(
        existingProfile.copy(
          displayName = trimmedName,
          username = normalizedUsername,
          bio = trimmedBio,
          profileImageUrl = trimmedAvatar,
          coverImageUrl = trimmedCover,
          countryCode = normalizedCountry,
          profileVisibility = request.profileVisibility.wireValue,
          followerListVisibility = request.followerListVisibility.wireValue,
          savedContentVisibility = request.savedContentVisibility.wireValue,
          likedContentVisibility = request.likedContentVisibility.wireValue,
          relationshipStatus = relationshipStatusWire,
          relationshipPartnerUid = partnerUid,
          relationshipPartnerName = partnerName,
          relationshipPartnerUsername = partnerUsername,
          relationshipPartnerAvatarUrl = partnerAvatar,
        ),
      )
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(
        IllegalStateException(
          mapFirebaseErrorToUserMessage(e, "Failed to update your ZORVEX profile."),
          e,
        ),
      )
    }
  }
}
