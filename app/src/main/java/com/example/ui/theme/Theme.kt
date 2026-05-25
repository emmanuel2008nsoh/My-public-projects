package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

private val DarkColorScheme =
  darkColorScheme(
    primary = CyberBlue,
    secondary = CyberCyan,
    tertiary = CyberAmber,
    background = SlateDark,
    surface = SlateSurface,
    onBackground = OnSlateBackground,
    onSurface = OnSlateSurface,
    outline = SlateBorder
  )

private val LightColorScheme = DarkColorScheme // Set same slate design for absolute consistency

@Composable
fun MyApplicationTheme(
  darkTheme: Boolean = true, // Force dark mode for optimal remote controller experience
  // Disable dynamic colors to enforce the customized brand experience
  dynamicColor: Boolean = false,
  content: @Composable () -> Unit,
) {
  val colorScheme = DarkColorScheme

  MaterialTheme(colorScheme = colorScheme, typography = Typography, content = content)
}
