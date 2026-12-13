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
    primary = SkyDarkPrimary,
    onPrimary = Color(0xFF003259),
    primaryContainer = SkyDarkContainer,
    onPrimaryContainer = OnSkyDarkContainer,
    secondary = PeriwinkleDarkSecondary,
    onSecondary = Color(0xFF0D2E54),
    secondaryContainer = PeriwinkleDarkContainer,
    onSecondaryContainer = OnPeriwinkleDarkContainer,
    tertiary = Color(0xFFFFD180),
    onTertiary = Color(0xFF472C00),
    tertiaryContainer = Color(0xFF52380C),
    onTertiaryContainer = Color(0xFFFFECC9),
    background = NightSkyBg,
    onBackground = OnNightSkyText,
    surface = NightSkySurface,
    onSurface = OnNightSkyText,
    surfaceVariant = NightSkyVariant,
    onSurfaceVariant = OnNightSkyMuted,
    outline = OutlineNightSky,
    error = Color(0xFFFFB3BD),
    onError = Color(0xFF660D1D),
    errorContainer = Color(0xFF6E1A28),
    onErrorContainer = Color(0xFFFFD9DF),
  )

private val LightColorScheme =
  lightColorScheme(
    primary = SkyPrimary,
    onPrimary = Color.White,
    primaryContainer = SkyContainer,
    onPrimaryContainer = OnSkyContainer,
    secondary = PeriwinkleSecondary,
    onSecondary = Color.White,
    secondaryContainer = PeriwinkleContainer,
    onSecondaryContainer = OnPeriwinkleContainer,
    tertiary = SunnyAccent,
    onTertiary = Color(0xFF362100),
    tertiaryContainer = SunnyContainer,
    onTertiaryContainer = OnSunnyContainer,
    background = CloudBackground,
    onBackground = InkBlueText,
    surface = PureWhiteSurface,
    onSurface = InkBlueText,
    surfaceVariant = MistSurfaceVariant,
    onSurfaceVariant = MutedSkyText,
    outline = SoftSkyOutline,
    error = SoftCoralError,
    onError = Color.White,
    errorContainer = SoftCoralContainer,
    onErrorContainer = OnSoftCoralContainer,
  )

val XmasShapes =
  Shapes(
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(30.dp),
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
