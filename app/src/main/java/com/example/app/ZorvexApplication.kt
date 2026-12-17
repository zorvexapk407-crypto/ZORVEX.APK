package com.example.app

import android.app.Application
import com.example.data.security.FirebaseSecurityInitializer

class ZorvexApplication : Application() {
  lateinit var container: AppContainer
    private set

  override fun onCreate() {
    super.onCreate()
    FirebaseSecurityInitializer.prepareAppCheck(this)
    container = DefaultAppContainer(context = this)
  }
}
