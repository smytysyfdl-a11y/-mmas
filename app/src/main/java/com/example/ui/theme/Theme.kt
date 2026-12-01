package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun EkhtiberniTheme(
    themeStyle: AppThemeStyle = AppThemeStyle.ROYAL_BLUE,
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) {
        darkColorScheme(
            primary = themeStyle.darkPrimary,
            onPrimary = DarkOnEmeraldPrimary,
            primaryContainer = themeStyle.darkPrimaryContainer,
            onPrimaryContainer = DarkOnEmeraldContainer,
            secondary = DarkAmberSecondary,
            onSecondary = DarkOnAmberSecondary,
            secondaryContainer = DarkAmberContainer,
            onSecondaryContainer = DarkOnAmberContainer,
            background = DarkObsidianBackground,
            onBackground = DarkInk,
            surface = DarkSurface,
            onSurface = DarkInk,
            surfaceVariant = DarkSurfaceVariant,
            onSurfaceVariant = DarkMutedInk,
            outline = DarkOutline,
        )
    } else {
        lightColorScheme(
            primary = themeStyle.lightPrimary,
            onPrimary = Color.White,
            primaryContainer = themeStyle.lightPrimaryContainer,
            onPrimaryContainer = SlateInk,
            secondary = themeStyle.lightSecondary,
            onSecondary = Color.White,
            secondaryContainer = themeStyle.lightSecondaryContainer,
            onSecondaryContainer = SlateInk,
            tertiary = IndigoTertiary,
            onTertiary = OnIndigoTertiary,
            tertiaryContainer = IndigoContainer,
            onTertiaryContainer = OnIndigoTertiaryContainer,
            background = themeStyle.lightBackground,
            onBackground = SlateInk,
            surface = CrispSurface,
            onSurface = SlateInk,
            surfaceVariant = WarmParchment,
            onSurfaceVariant = MutedSlate,
            outline = SoftOutline,
            error = WrongRed,
            errorContainer = WrongRedContainer,
        )
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            shapes = AppShapes,
            content = content,
        )
    }
}
