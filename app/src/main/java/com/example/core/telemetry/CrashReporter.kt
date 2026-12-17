package com.example.core.telemetry

import android.util.Log

/**
 * Abstraction for crash and non-fatal diagnostics reporting (Crashlytics preparation hook).
 */
interface CrashReporter {
  fun recordNonFatal(tag: String, message: String, throwable: Throwable? = null)

  fun setUserIdentifier(uid: String?)
}

class LogcatCrashReporter : CrashReporter {
  override fun recordNonFatal(tag: String, message: String, throwable: Throwable?) {
    if (throwable != null) {
      Log.w(tag, message, throwable)
    } else {
      Log.w(tag, message)
    }
  }

  override fun setUserIdentifier(uid: String?) {
    // Intentionally does not log PII; binds session context when Crashlytics SDK is enabled.
  }
}
