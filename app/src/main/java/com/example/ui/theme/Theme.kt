package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val NuhDarkColorScheme = darkColorScheme(
  primary = KeyAccentCyan,
  onPrimary = Color(0xFF071526),
  primaryContainer = Color(0xFF1A314D),
  onPrimaryContainer = Color(0xFFD5E9FF),
  secondary = KeyVowelBlue,
  onSecondary = Color(0xFF081B2E),
  secondaryContainer = ObsidianSurfaceElevated,
  onSecondaryContainer = TextPrimary,
  background = ObsidianBg,
  onBackground = TextPrimary,
  surface = ObsidianSurface,
  onSurface = TextPrimary,
  surfaceVariant = ObsidianSurfaceElevated,
  onSurfaceVariant = TextSecondary,
  outline = ObsidianCardBorder,
)

@Composable
fun NuhKeyboardTheme(content: @Composable () -> Unit) {
  MaterialTheme(
    colorScheme = NuhDarkColorScheme,
    typography = Typography,
    content = content,
  )
}
