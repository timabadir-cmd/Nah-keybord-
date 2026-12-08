package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

enum class KeyboardThemeMode(val label: String) {
  DARK("Dark"),
  LIGHT("Light"),
  CUSTOM("Custom"),
}

data class CustomColorSwatch(
  val name: String,
  val argb: Long,
)

data class CustomThemePreset(
  val id: String,
  val name: String,
  val isDarkBase: Boolean,
  val accentArgb: Long,
  val keyTintArgb: Long,
)

@Immutable
data class NuhResolvedTheme(
  val mode: KeyboardThemeMode,
  val isLight: Boolean,
  val studioBgTop: Color,
  val studioBgMid: Color,
  val studioBgBottom: Color,
  val studioSurface: Color,
  val studioSurfaceElevated: Color,
  val studioBorder: Color,
  val textPrimary: Color,
  val textSecondary: Color,
  val keyboardBackdrop: Color,
  val keySurfaceDefault: Color,
  val keySurfacePressed: Color,
  val keySurfaceSpecial: Color,
  val keySurfaceActiveShift: Color,
  val keySurfaceEnter: Color,
  val keyTextPrimary: Color,
  val keyTextHint: Color,
  val keyVowelAccent: Color,
  val accentColor: Color,
  val onAccentColor: Color,
  val hingeDivider: Color,
  val statusSuccess: Color,
  val statusWarning: Color,
)

object KeyboardThemeEngine {

  val customAccentSwatches: List<CustomColorSwatch> = listOf(
    CustomColorSwatch("Sky Blue", 0xFF5CA9FFL),
    CustomColorSwatch("Emerald", 0xFF10B981L),
    CustomColorSwatch("Sunset Amber", 0xFFF59E0BL),
    CustomColorSwatch("Coral Rose", 0xFFF43F5EL),
    CustomColorSwatch("Royal Violet", 0xFF8B5CF6L),
    CustomColorSwatch("Teal Mint", 0xFF14B8A6L),
    CustomColorSwatch("Crimson", 0xFFEF4444L),
    CustomColorSwatch("Cobalt", 0xFF2563EBL),
  )

  val customKeyTintSwatchesDark: List<CustomColorSwatch> = listOf(
    CustomColorSwatch("Obsidian", 0xFF2B2E35L),
    CustomColorSwatch("Deep Navy", 0xFF1F2A3DL),
    CustomColorSwatch("Forest Slate", 0xFF1D2E28L),
    CustomColorSwatch("Plum Night", 0xFF2B2238L),
    CustomColorSwatch("Warm Espresso", 0xFF332622L),
  )

  val customKeyTintSwatchesLight: List<CustomColorSwatch> = listOf(
    CustomColorSwatch("Pure Frost", 0xFFFFFFFFL),
    CustomColorSwatch("Ice Mist", 0xFFF0F6FFL),
    CustomColorSwatch("Mint Paper", 0xFFECFDF5L),
    CustomColorSwatch("Warm Ivory", 0xFFFFFBEB),
    CustomColorSwatch("Lavender Mist", 0xFFF5F3FFL),
  )

  val customPresets: List<CustomThemePreset> = listOf(
    CustomThemePreset(
      id = "axum_emerald",
      name = "Axum Emerald",
      isDarkBase = true,
      accentArgb = 0xFF10B981L,
      keyTintArgb = 0xFF1D2E28L,
    ),
    CustomThemePreset(
      id = "lalibela_sunset",
      name = "Lalibela Sunset",
      isDarkBase = true,
      accentArgb = 0xFFF59E0BL,
      keyTintArgb = 0xFF332622L,
    ),
    CustomThemePreset(
      id = "abyssinian_violet",
      name = "Abyssinian Violet",
      isDarkBase = true,
      accentArgb = 0xFF8B5CF6L,
      keyTintArgb = 0xFF2B2238L,
    ),
    CustomThemePreset(
      id = "tana_daylight",
      name = "Tana Mist",
      isDarkBase = false,
      accentArgb = 0xFF14B8A6L,
      keyTintArgb = 0xFFECFDF5L,
    ),
  )

  fun resolve(
    mode: KeyboardThemeMode,
    customAccentArgb: Long,
    customKeyTintArgb: Long,
    customDarkBase: Boolean,
  ): NuhResolvedTheme {
    return when (mode) {
      KeyboardThemeMode.DARK -> darkTheme()
      KeyboardThemeMode.LIGHT -> lightTheme()
      KeyboardThemeMode.CUSTOM -> customTheme(
        accent = Color(customAccentArgb.toInt()),
        keyTint = Color(customKeyTintArgb.toInt()),
        darkBase = customDarkBase,
      )
    }
  }

  fun darkTheme(): NuhResolvedTheme = NuhResolvedTheme(
    mode = KeyboardThemeMode.DARK,
    isLight = false,
    studioBgTop = Color(0xFF101622),
    studioBgMid = ObsidianBg,
    studioBgBottom = Color(0xFF0A0C10),
    studioSurface = ObsidianSurface,
    studioSurfaceElevated = ObsidianSurfaceElevated,
    studioBorder = ObsidianCardBorder,
    textPrimary = TextPrimary,
    textSecondary = TextSecondary,
    keyboardBackdrop = KeyboardBackdrop,
    keySurfaceDefault = KeySurfaceDefault,
    keySurfacePressed = KeySurfacePressed,
    keySurfaceSpecial = KeySurfaceSpecial,
    keySurfaceActiveShift = KeySurfaceActiveShift,
    keySurfaceEnter = KeySurfaceEnter,
    keyTextPrimary = KeyTextPrimary,
    keyTextHint = KeyTextHint,
    keyVowelAccent = KeyVowelBlue,
    accentColor = KeyAccentCyan,
    onAccentColor = Color(0xFF061523),
    hingeDivider = KeyDividerHinge,
    statusSuccess = StatusSuccess,
    statusWarning = StatusWarning,
  )

  fun lightTheme(): NuhResolvedTheme = NuhResolvedTheme(
    mode = KeyboardThemeMode.LIGHT,
    isLight = true,
    studioBgTop = Color(0xFFF4F7FC),
    studioBgMid = Color(0xFFEDF1F7),
    studioBgBottom = Color(0xFFE4EAF3),
    studioSurface = Color(0xFFFFFFFF),
    studioSurfaceElevated = Color(0xFFF3F6FB),
    studioBorder = Color(0xFFD2DBE8),
    textPrimary = Color(0xFF111827),
    textSecondary = Color(0xFF526075),
    keyboardBackdrop = Color(0xFFE2E7F0),
    keySurfaceDefault = Color(0xFFFFFFFF),
    keySurfacePressed = Color(0xFFD6E2F5),
    keySurfaceSpecial = Color(0xFFCFD7E6),
    keySurfaceActiveShift = Color(0xFF1D63D8),
    keySurfaceEnter = Color(0xFFDBEAFE),
    keyTextPrimary = Color(0xFF0F172A),
    keyTextHint = Color(0xFF64748B),
    keyVowelAccent = Color(0xFF1D63D8),
    accentColor = Color(0xFF1D63D8),
    onAccentColor = Color(0xFFFFFFFF),
    hingeDivider = Color(0xFFBAC5D6),
    statusSuccess = Color(0xFF16A34A),
    statusWarning = Color(0xFFD97706),
  )

  fun customTheme(
    accent: Color,
    keyTint: Color,
    darkBase: Boolean,
  ): NuhResolvedTheme {
    val onAccent = if (accent.luminance() > 0.42f) Color(0xFF08131E) else Color(0xFFFFFFFF)
    return if (darkBase) {
      val resolvedKeyDefault = if (keyTint.luminance() > 0.45f) Color(0xFF28303D) else keyTint
      val backdrop = blendColor(resolvedKeyDefault, Color(0xFF090B0F), 0.62f)
      val specialKey = blendColor(resolvedKeyDefault, Color(0xFF0B0E14), 0.36f)
      val pressedKey = blendColor(resolvedKeyDefault, accent, 0.32f)
      val enterKey = blendColor(specialKey, accent, 0.28f)
      val surface = blendColor(resolvedKeyDefault, Color(0xFF0E1218), 0.48f)
      val elevated = blendColor(resolvedKeyDefault, accent, 0.08f)
      val border = blendColor(elevated, accent, 0.25f)
      val vowelAccent = blendColor(accent, Color.White, 0.22f)

      NuhResolvedTheme(
        mode = KeyboardThemeMode.CUSTOM,
        isLight = false,
        studioBgTop = blendColor(backdrop, accent, 0.08f),
        studioBgMid = backdrop,
        studioBgBottom = Color(0xFF080A0E),
        studioSurface = surface,
        studioSurfaceElevated = elevated,
        studioBorder = border,
        textPrimary = Color(0xFFF4F6FA),
        textSecondary = Color(0xFFA6B0C0),
        keyboardBackdrop = backdrop,
        keySurfaceDefault = resolvedKeyDefault,
        keySurfacePressed = pressedKey,
        keySurfaceSpecial = specialKey,
        keySurfaceActiveShift = accent,
        keySurfaceEnter = enterKey,
        keyTextPrimary = Color(0xFFF6F8FC),
        keyTextHint = Color(0xFF9EA9BA),
        keyVowelAccent = vowelAccent,
        accentColor = accent,
        onAccentColor = onAccent,
        hingeDivider = border,
        statusSuccess = StatusSuccess,
        statusWarning = StatusWarning,
      )
    } else {
      val resolvedKeyDefault = if (keyTint.luminance() < 0.55f) Color(0xFFFFFFFF) else keyTint
      val backdrop = blendColor(resolvedKeyDefault, Color(0xFFD5DCE8), 0.55f)
      val specialKey = blendColor(resolvedKeyDefault, Color(0xFFC2CBD9), 0.48f)
      val pressedKey = blendColor(resolvedKeyDefault, accent, 0.24f)
      val enterKey = blendColor(Color(0xFFFFFFFF), accent, 0.18f)
      val surface = Color(0xFFFFFFFF)
      val elevated = blendColor(resolvedKeyDefault, accent, 0.07f)
      val border = blendColor(Color(0xFFCBD5E1), accent, 0.25f)
      val vowelAccent = blendColor(accent, Color(0xFF0B1324), 0.18f)

      NuhResolvedTheme(
        mode = KeyboardThemeMode.CUSTOM,
        isLight = true,
        studioBgTop = blendColor(Color(0xFFF8FAFC), accent, 0.05f),
        studioBgMid = backdrop,
        studioBgBottom = blendColor(backdrop, Color(0xFFCBD5E1), 0.35f),
        studioSurface = surface,
        studioSurfaceElevated = elevated,
        studioBorder = border,
        textPrimary = Color(0xFF0F172A),
        textSecondary = Color(0xFF526075),
        keyboardBackdrop = backdrop,
        keySurfaceDefault = resolvedKeyDefault,
        keySurfacePressed = pressedKey,
        keySurfaceSpecial = specialKey,
        keySurfaceActiveShift = accent,
        keySurfaceEnter = enterKey,
        keyTextPrimary = Color(0xFF0F172A),
        keyTextHint = Color(0xFF64748B),
        keyVowelAccent = vowelAccent,
        accentColor = accent,
        onAccentColor = onAccent,
        hingeDivider = border,
        statusSuccess = Color(0xFF16A34A),
        statusWarning = Color(0xFFD97706),
      )
    }
  }

  private fun blendColor(base: Color, target: Color, ratio: Float): Color {
    val t = ratio.coerceIn(0f, 1f)
    val inv = 1f - t
    return Color(
      red = base.red * inv + target.red * t,
      green = base.green * inv + target.green * t,
      blue = base.blue * inv + target.blue * t,
      alpha = 1f,
    )
  }
}

val LocalNuhTheme = staticCompositionLocalOf { KeyboardThemeEngine.darkTheme() }
