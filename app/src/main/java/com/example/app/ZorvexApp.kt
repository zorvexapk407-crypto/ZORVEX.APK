package com.example.app

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import com.example.navigation.ZorvexNavHost
import com.example.ui.theme.ZorvexTheme
import kotlinx.coroutines.flow.first

@Composable
fun ZorvexApp(
  appContainer: AppContainer,
  navController: NavHostController = rememberNavController(),
) {
  val themeMode by appContainer.themeController.themeMode.collectAsStateWithLifecycle()

  LaunchedEffect(appContainer.userPreferencesRepository) {
    val savedPrefs = appContainer.userPreferencesRepository.observePreferences().first()
    appContainer.themeController.setThemeMode(savedPrefs.themeMode)
  }

  ZorvexTheme(themeMode = themeMode) {
    ZorvexNavHost(
      appContainer = appContainer,
      navController = navController,
      modifier = Modifier.fillMaxSize(),
    )
  }
}
