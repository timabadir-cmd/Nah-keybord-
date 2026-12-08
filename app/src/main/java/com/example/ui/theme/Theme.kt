package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember

@Composable
fun NuhKeyboardTheme(
  themeMode: KeyboardThemeMode = KeyboardThemeMode.DARK,
  customAccentArgb: Long = 0xFF10B981L,
  customKeyTintArgb: Long = 0xFF1D2E28L,
  customDarkBase: Boolean = true,
  content: @Composable () -> Unit,
) {
  val resolved = remember(themeMode, customAccentArgb, customKeyTintArgb, customDarkBase) {
    KeyboardThemeEngine.resolve(
      mode = themeMode,
      customAccentArgb = customAccentArgb,
      customKeyTintArgb = customKeyTintArgb,
      customDarkBase = customDarkBase,
    )
  }

  val colorScheme = remember(resolved) {
    if (resolved.isLight) {
      lightColorScheme(
        primary = resolved.accentColor,
        onPrimary = resolved.onAccentColor,
        primaryContainer = resolved.keySurfaceEnter,
        onPrimaryContainer = resolved.textPrimary,
        secondary = resolved.keyVowelAccent,
        onSecondary = resolved.onAccentColor,
        secondaryContainer = resolved.studioSurfaceElevated,
        onSecondaryContainer = resolved.textPrimary,
        background = resolved.studioBgMid,
        onBackground = resolved.textPrimary,
        surface = resolved.studioSurface,
        onSurface = resolved.textPrimary,
        surfaceVariant = resolved.studioSurfaceElevated,
        onSurfaceVariant = resolved.textSecondary,
        outline = resolved.studioBorder,
      )
    } else {
      darkColorScheme(
        primary = resolved.accentColor,
        onPrimary = resolved.onAccentColor,
        primaryContainer = resolved.keySurfaceEnter,
        onPrimaryContainer = resolved.textPrimary,
        secondary = resolved.keyVowelAccent,
        onSecondary = resolved.onAccentColor,
        secondaryContainer = resolved.studioSurfaceElevated,
        onSecondaryContainer = resolved.textPrimary,
        background = resolved.studioBgMid,
        onBackground = resolved.textPrimary,
        surface = resolved.studioSurface,
        onSurface = resolved.textPrimary,
        surfaceVariant = resolved.studioSurfaceElevated,
        onSurfaceVariant = resolved.textSecondary,
        outline = resolved.studioBorder,
      )
    }
  }

  CompositionLocalProvider(LocalNuhTheme provides resolved) {
    MaterialTheme(
      colorScheme = colorScheme,
      typography = Typography,
      content = content,
    )
  }
}
