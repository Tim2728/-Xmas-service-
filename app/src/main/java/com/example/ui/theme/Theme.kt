package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val DarkColorScheme =
  darkColorScheme(
    primary = PineDarkPrimary,
    onPrimary = Color(0xFF003828),
    primaryContainer = PineDarkContainer,
    onPrimaryContainer = OnPineDarkContainer,
    secondary = CranberryDarkSecondary,
    onSecondary = Color(0xFF5F0E15),
    secondaryContainer = CranberryDarkContainer,
    onSecondaryContainer = OnCranberryDarkContainer,
    tertiary = GoldDarkTertiary,
    onTertiary = Color(0xFF3E2E00),
    tertiaryContainer = GoldDarkContainer,
    onTertiaryContainer = OnGoldDarkContainer,
    background = MidnightEvergreenBg,
    onBackground = OnMidnightText,
    surface = MidnightEvergreenSurface,
    onSurface = OnMidnightText,
    surfaceVariant = MidnightEvergreenVariant,
    onSurfaceVariant = OnMidnightMuted,
    outline = OutlineMidnight,
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
  )

private val LightColorScheme =
  lightColorScheme(
    primary = PinePrimary,
    onPrimary = Color.White,
    primaryContainer = PineContainer,
    onPrimaryContainer = OnPineContainer,
    secondary = CranberrySecondary,
    onSecondary = Color.White,
    secondaryContainer = CranberryContainer,
    onSecondaryContainer = OnCranberryContainer,
    tertiary = ChampagneGold,
    onTertiary = Color(0xFF241A00),
    tertiaryContainer = ChampagneContainer,
    onTertiaryContainer = OnChampagneContainer,
    background = SnowBackground,
    onBackground = OnSnowText,
    surface = SnowSurface,
    onSurface = OnSnowText,
    surfaceVariant = SnowSurfaceVariant,
    onSurfaceVariant = OnSnowMuted,
    outline = OutlineSnow,
    error = Color(0xFFBA1A1A),
    onError = Color.White,
  )

val XmasShapes =
  Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp),
  )

@Composable
fun XmasServiceTheme(
  darkTheme: Boolean = isSystemInDarkTheme(),
  content: @Composable () -> Unit,
) {
  val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

  MaterialTheme(
    colorScheme = colorScheme,
    typography = AppTypography,
    shapes = XmasShapes,
    content = content,
  )
}
