package com.example.ordinarioalansalinas.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import android.os.Build
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme

private val ColorOnPurple = Color(0xFF26113E)

private val DarkColorScheme = darkColorScheme(
    primary = PurpleVibrant,
    onPrimary = ColorOnPurple,
    primaryContainer = PurpleDeep,
    onPrimaryContainer = PurpleSoft,
    inversePrimary = PurpleLavender,
    secondary = PurpleLavender,
    onSecondary = ColorOnPurple,
    secondaryContainer = CharcoalSurfaceHigh,
    onSecondaryContainer = PurpleSoft,
    tertiary = PurpleSoft,
    onTertiary = ColorOnPurple,
    tertiaryContainer = CharcoalSurfaceContainer,
    onTertiaryContainer = PurpleLavender,
    background = BlackBackground,
    onBackground = OnDarkSurface,
    surface = CharcoalSurface,
    onSurface = OnDarkSurface,
    surfaceVariant = CharcoalSurfaceContainer,
    onSurfaceVariant = Color(0xFFD0C5DB),
    surfaceContainerLowest = BlackSurfaceLowest,
    surfaceContainerLow = CharcoalSurfaceLow,
    surfaceContainer = CharcoalSurface,
    surfaceContainerHigh = CharcoalSurfaceContainer,
    surfaceContainerHighest = CharcoalSurfaceHigh,
    inverseSurface = OnDarkSurface,
    inverseOnSurface = BlackBackground,
    outline = Color(0xFF9D91AA),
    outlineVariant = Color(0xFF51475D),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
)

private val LightColorScheme = lightColorScheme(
    primary = PurpleLightPrimary,
    onPrimary = Color.White,
    primaryContainer = PurpleSoft,
    onPrimaryContainer = Color(0xFF271044),
    inversePrimary = PurpleVibrant,
    secondary = PurpleLightSecondary,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE9DDF8),
    onSecondaryContainer = Color(0xFF26163D),
    tertiary = Color(0xFF76558D),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFF1DAFF),
    onTertiaryContainer = Color(0xFF2C153F),
    background = LightBackground,
    onBackground = OnLightSurface,
    surface = LightSurface,
    onSurface = OnLightSurface,
    surfaceVariant = Color(0xFFEAE2F2),
    onSurfaceVariant = Color(0xFF4B4455),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF6F1FB),
    surfaceContainer = LightSurfaceContainer,
    surfaceContainerHigh = Color(0xFFEAE3F2),
    surfaceContainerHighest = Color(0xFFE4DCEE),
    inverseSurface = Color(0xFF302A38),
    inverseOnSurface = Color(0xFFF5EFFA),
    outline = Color(0xFF7C7286),
    outlineVariant = Color(0xFFCDC3D6),
    error = Color(0xFFBA1A1A),
    onError = Color.White,
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun OrdinarioAlanSalinasTheme(
    darkTheme: Boolean = true,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val useDarkTheme = if (dynamicColor) isSystemInDarkTheme() else darkTheme
    val context = LocalContext.current
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && useDarkTheme ->
            dynamicDarkColorScheme(context)
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            dynamicLightColorScheme(context)
        useDarkTheme -> DarkColorScheme
        else -> LightColorScheme
    }
    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = AppShapes,
        content = content,
    )
}
