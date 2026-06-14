package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val DarkColorScheme =
  darkColorScheme(
    primary = SophisticatedPrimary,
    secondary = SophisticatedSecondary,
    tertiary = Pink80,
    background = DarkBackground,
    surface = DarkSurface,
    onPrimary = SophisticatedOnPrimary,
    onBackground = SophisticatedOnSurface,
    onSurface = SophisticatedOnSurface,
    onSecondary = SophisticatedOnSecondary
  )

private val LightColorScheme =
  lightColorScheme(
    primary = SophisticatedPrimary,
    secondary = SophisticatedSecondary,
    tertiary = Pink40,
    background = DarkBackground,
    surface = DarkSurface,
    onPrimary = SophisticatedOnPrimary,
    onBackground = SophisticatedOnSurface,
    onSurface = SophisticatedOnSurface,
    onSecondary = SophisticatedOnSecondary
  )

@Composable
fun MyApplicationTheme(
  darkTheme: Boolean = true, // Force dark mode for a pristine Sophisticated Dark look
  dynamicColor: Boolean = false, // Disable dynamic colors by default so branding is strictly respected
  content: @Composable () -> Unit,
) {
  val colorScheme =
    when {
      dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
        val context = LocalContext.current
        if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
      }

      darkTheme -> DarkColorScheme
      else -> LightColorScheme
    }

  MaterialTheme(colorScheme = colorScheme, typography = Typography, content = content)
}
