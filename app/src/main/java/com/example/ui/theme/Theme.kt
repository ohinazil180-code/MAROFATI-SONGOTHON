package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
    primary = EmeraldPrimary,
    onPrimary = Color.White,
    primaryContainer = EmeraldSoft,
    onPrimaryContainer = EmeraldDeep,
    secondary = GoldHeritage,
    onSecondary = Color.White,
    secondaryContainer = GoldSoft,
    onSecondaryContainer = DeepCharcoal,
    tertiary = CrimsonUrgent,
    onTertiary = Color.White,
    tertiaryContainer = CrimsonSoft,
    onTertiaryContainer = CrimsonUrgent,
    background = WarmIvoryBg,
    onBackground = DeepCharcoal,
    surface = AlabasterSurface,
    onSurface = DeepCharcoal,
    surfaceVariant = WarmSurfaceVariant,
    onSurfaceVariant = SlateSage,
    outline = OutlineStone,
    outlineVariant = WarmStoneShadow,
    error = CrimsonUrgent,
    onError = Color.White,
    errorContainer = CrimsonSoft,
    onErrorContainer = CrimsonUrgent
)

private val DarkColorScheme = darkColorScheme(
    primary = DarkEmeraldPrimary,
    onPrimary = EmeraldDeep,
    primaryContainer = DarkEmeraldContainer,
    onPrimaryContainer = EmeraldSoft,
    secondary = GoldHeritage,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFF3E3114),
    onSecondaryContainer = GoldSoft,
    tertiary = Color(0xFFF28B82),
    onTertiary = Color(0xFF4A0E0E),
    tertiaryContainer = Color(0xFF5D1F1F),
    onTertiaryContainer = CrimsonSoft,
    background = DarkIvoryBg,
    onBackground = DarkTextPrimary,
    surface = DarkSurface,
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkTextSecondary,
    outline = Color(0xFF43504B),
    outlineVariant = Color(0xFF2D3833),
    error = Color(0xFFF28B82),
    onError = Color(0xFF4A0E0E)
)

val AppShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun MarfotiTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    // Use our intentional Emerald & Warm Ivory embossed identity by default
    val colorScheme = if (darkTheme && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        DarkColorScheme
    } else if (darkTheme) {
        DarkColorScheme
    } else {
        LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        shapes = AppShapes,
        content = content
    )
}
