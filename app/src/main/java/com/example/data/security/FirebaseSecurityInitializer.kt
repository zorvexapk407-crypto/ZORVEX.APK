package com.example.data.security

import android.content.Context
import android.util.Log
import com.example.BuildConfig
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory

/**
 * Prepares Firebase App Check initialization when FirebaseApp is present in the project.
 * Safe no-op if google-services.json is absent in custom environments.
 */
object FirebaseSecurityInitializer {
  private const val TAG = "ZorvexSecurity"

  fun prepareAppCheck(context: Context): Boolean {
    return try {
      val app =
        FirebaseApp.getApps(context).firstOrNull()
          ?: FirebaseApp.initializeApp(context)
          ?: return false

      if (BuildConfig.DEBUG) {
        val appCheck = FirebaseAppCheck.getInstance(app)
        appCheck.installAppCheckProviderFactory(DebugAppCheckProviderFactory.getInstance())
        Log.i(TAG, "Firebase App Check debug provider prepared.")
      }
      true
    } catch (e: Exception) {
      Log.w(TAG, "App Check preparation skipped: ${e.message}")
      false
    }
  }
}
