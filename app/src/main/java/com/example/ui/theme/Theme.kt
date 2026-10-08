package com.example.ui.theme

import android.os.Build
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver

private val DarkColorScheme =
  darkColorScheme(
    primary = BankBlueAccent,
    onPrimary = Color.White,
    primaryContainer = BankNavyPrimary,
    onPrimaryContainer = Color.White,
    secondary = BankSkyBlue,
    onSecondary = Color.White,
    secondaryContainer = BankNavyDark,
    onSecondaryContainer = BankIceBlue,
    tertiary = BankSuccessGreen,
    background = Color(0xFF0A1120),
    surface = Color(0xFF111B2D),
    onBackground = Color.White,
    onSurface = Color.White,
    surfaceVariant = Color(0xFF1E293B),
    onSurfaceVariant = Color(0xFFCBD5E1),
    outline = Color(0xFF334155),
    error = BankErrorRed,
  )

private val LightColorScheme =
  lightColorScheme(
    primary = BankBlueAccent,
    onPrimary = Color.White,
    primaryContainer = BankNavyPrimary,
    onPrimaryContainer = Color.White,
    secondary = BankBlueAccent,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFEFF6FF),
    onSecondaryContainer = BankNavyDark,
    tertiary = BankSuccessGreen,
    onTertiary = Color.White,
    background = Color(0xFFF8FAFC),
    surface = Color.White,
    onBackground = BankTextPrimary,
    onSurface = BankTextPrimary,
    surfaceVariant = Color(0xFFF1F5F9),
    onSurfaceVariant = BankTextSecondary,
    outline = Color(0xFFE2E8F0),
    error = BankErrorRed,
    onError = Color.White,
  )

@Composable
fun bankPremiumBackgroundBrush(): Brush {
  val base = MaterialTheme.colorScheme.background
  return Brush.linearGradient(
    listOf(
      base,
      BankIceBlue.copy(alpha = 0.32f).compositeOver(base),
      BankTeal.copy(alpha = 0.08f).compositeOver(base),
      BankPurple.copy(alpha = 0.07f).compositeOver(base),
      BankMagenta.copy(alpha = 0.06f).compositeOver(base),
      base
    )
  )
}

@Composable
fun MyApplicationTheme(
  darkTheme: Boolean = false,
  // Dynamic color disabled to prevent system wallpaper from creating low-contrast black-on-blue artifacts
  dynamicColor: Boolean = false,
  content: @Composable () -> Unit,
) {
  val useDynamic = dynamicColor && Build.VERSION.SDK_INT >= 31
  val colorScheme = when {
    useDynamic && darkTheme -> androidx.compose.material3.dynamicDarkColorScheme(androidx.compose.ui.platform.LocalContext.current)
    useDynamic && !darkTheme -> androidx.compose.material3.dynamicLightColorScheme(androidx.compose.ui.platform.LocalContext.current)
    darkTheme -> DarkColorScheme
    else -> LightColorScheme
  }

  MaterialTheme(colorScheme = colorScheme, typography = Typography, shapes = Shapes, content = content)
}
