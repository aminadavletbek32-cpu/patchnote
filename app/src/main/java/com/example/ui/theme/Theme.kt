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

private val DarkColorScheme = darkColorScheme(
  primary = KaznuBlue,
  onPrimary = Color.White,
  primaryContainer = KaznuNavy,
  onPrimaryContainer = Color(0xFFD6E7FF),
  secondary = KaznuGold,
  onSecondary = KaznuNavyDeep,
  secondaryContainer = Color(0xFF4A3516),
  onSecondaryContainer = KaznuGoldSoft,
  tertiary = AccentViolet,
  onTertiary = Color.White,
  background = KaznuDarkBg,
  onBackground = Color(0xFFF1F5FB),
  surface = KaznuDarkSurface,
  onSurface = Color(0xFFF1F5FB),
  surfaceVariant = KaznuDarkSurfaceVariant,
  onSurfaceVariant = Color(0xFFB6C3DA),
  outline = Color(0xFF334770),
  error = AccentCoral,
  onError = Color.White,
)

private val LightColorScheme = lightColorScheme(
  primary = KaznuBlue,
  onPrimary = Color.White,
  primaryContainer = KaznuBlueSoft,
  onPrimaryContainer = KaznuNavy,
  secondary = KaznuGold,
  onSecondary = Color.White,
  secondaryContainer = KaznuGoldSoft,
  onSecondaryContainer = Color(0xFF5D3A09),
  tertiary = AccentViolet,
  onTertiary = Color.White,
  tertiaryContainer = AccentVioletSoft,
  onTertiaryContainer = Color(0xFF3B0764),
  background = KaznuBgLight,
  onBackground = TextPrimaryLight,
  surface = KaznuSurfaceLight,
  onSurface = TextPrimaryLight,
  surfaceVariant = KaznuSurfaceVariant,
  onSurfaceVariant = TextSecondaryLight,
  outline = OutlineLight,
  error = AccentCoral,
  onError = Color.White,
)

val PatchNoteShapes = Shapes(
  small = RoundedCornerShape(10.dp),
  medium = RoundedCornerShape(16.dp),
  large = RoundedCornerShape(22.dp),
  extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun PatchNoteTheme(
  darkTheme: Boolean = isSystemInDarkTheme(),
  content: @Composable () -> Unit,
) {
  val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

  MaterialTheme(
    colorScheme = colorScheme,
    typography = Typography,
    shapes = PatchNoteShapes,
    content = content,
  )
}
