package com.example.data.backend

import android.content.Context
import com.example.R
import com.example.domain.model.BackendConnectionState
import com.example.domain.model.BackendDescriptor
import com.example.domain.model.BackendProviderKind
import com.example.domain.repository.BackendGateway
import com.google.firebase.FirebaseApp
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

/**
 * Firebase gateway reporting live initialization status for Auth & Cloud Firestore.
 */
class FirebaseBackendAdapter(
  private val context: Context? = null,
) : BackendGateway {
  override val provider: BackendProviderKind = BackendProviderKind.FIREBASE

  override fun observeStatus(): Flow<BackendDescriptor> = flowOf(currentDescriptor())

  override suspend fun inspectReadiness(): BackendDescriptor = currentDescriptor()

  private fun currentDescriptor(): BackendDescriptor {
    val appContext = context?.applicationContext
    val isConfigured =
      appContext != null &&
        try {
          FirebaseApp.getApps(appContext).isNotEmpty() &&
            appContext.getString(R.string.firestore_database_id).isNotBlank()
        } catch (_: Exception) {
          false
        }

    return if (isConfigured) {
      BackendDescriptor(
        provider = provider,
        state = BackendConnectionState.CONNECTED,
        summary = "Firebase Auth & Cloud Firestore connected.",
      )
    } else {
      BackendDescriptor(
        provider = provider,
        state = BackendConnectionState.NOT_CONFIGURED,
        summary = "Firebase configuration pending google-services.json.",
      )
    }
  }
}
