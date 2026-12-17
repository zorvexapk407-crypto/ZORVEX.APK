package com.example

import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.app.DefaultAppContainer
import com.example.app.ZorvexApp
import com.example.app.ZorvexApplication

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    enableEdgeToEdge(
      statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
      navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
    )
    super.onCreate(savedInstanceState)

    val container =
      (application as? ZorvexApplication)?.container
        ?: DefaultAppContainer(context = applicationContext)
    setContent { ZorvexApp(appContainer = container) }
  }
}
