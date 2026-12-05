package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Shapes
import androidx.compose.material3.TextFieldColors
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

data class ScribblesExtraColors(
    val inkBorder: Color,
    val cardBevel: Color,
    val badgeAdminBg: Color,
    val badgeAdminFg: Color,
    val badgeDrawingBg: Color,
    val badgeDrawingFg: Color,
    val badgeGuessedBg: Color,
    val badgeGuessedFg: Color,
    val badgeYouBg: Color,
    val badgeYouFg: Color,
    val badgeReadyBg: Color,
    val badgeReadyFg: Color,
    val isDark: Boolean,
)

val LocalScribblesColors = staticCompositionLocalOf {
    ScribblesExtraColors(
        inkBorder = InkOutline,
        cardBevel = Color(0xFFCBD5E1),
        badgeAdminBg = BadgeAdminLightBg,
        badgeAdminFg = BadgeAdminLightFg,
        badgeDrawingBg = BadgeDrawingLightBg,
        badgeDrawingFg = BadgeDrawingLightFg,
        badgeGuessedBg = BadgeGuessedLightBg,
        badgeGuessedFg = BadgeGuessedLightFg,
        badgeYouBg = BadgeYouLightBg,
        badgeYouFg = BadgeYouLightFg,
        badgeReadyBg = BadgeReadyLightBg,
        badgeReadyFg = BadgeReadyLightFg,
        isDark = false,
    )
}

private val ScribblesLightScheme = lightColorScheme(
    primary = SplashOrange,
    onPrimary = InkOutline,
    primaryContainer = Color(0xFFFFF3C4),
    onPrimaryContainer = Color(0xFF78350F),
    secondary = PopTeal,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFCCFBF1),
    onSecondaryContainer = PopTealDeep,
    tertiary = PopCoral,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFE4E6),
    onTertiaryContainer = PopCoralDeep,
    background = LightCanvasBg,
    onBackground = LightTextPrimary,
    surface = LightCardSurface,
    onSurface = LightTextPrimary,
    surfaceVariant = LightCardElevated,
    onSurfaceVariant = LightTextSecondary,
    outline = InkOutline,
    outlineVariant = Color(0xFFCBD5E1),
)

private val ScribblesDarkScheme = darkColorScheme(
    primary = SplashOrange,
    onPrimary = InkOutline,
    primaryContainer = Color(0xFF422A08),
    onPrimaryContainer = Color(0xFFFDE68A),
    secondary = Color(0xFF2DD4BF),
    onSecondary = InkOutline,
    secondaryContainer = Color(0xFF0E3B38),
    onSecondaryContainer = Color(0xFF99F6E4),
    tertiary = Color(0xFFFB7185),
    onTertiary = InkOutline,
    tertiaryContainer = Color(0xFF4C141B),
    onTertiaryContainer = Color(0xFFFECDD3),
    background = DarkCanvasBg,
    onBackground = DarkTextPrimary,
    surface = DarkCardSurface,
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkCardElevated,
    onSurfaceVariant = DarkTextSecondary,
    outline = Color(0xFF4A6FA5),
    outlineVariant = Color(0xFF253F66),
)

val ScribblesShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp),
)

@Composable
fun scribblesTextFieldColors(): TextFieldColors = OutlinedTextFieldDefaults.colors(
    focusedTextColor = MaterialTheme.colorScheme.onSurface,
    unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
    focusedContainerColor = MaterialTheme.colorScheme.surface,
    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
    focusedBorderColor = MaterialTheme.colorScheme.primary,
    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
    focusedLabelColor = MaterialTheme.colorScheme.primary,
    unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
    focusedPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant,
    unfocusedPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant,
    cursorColor = MaterialTheme.colorScheme.primary,
)

@Composable
fun ScribblesTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) ScribblesDarkScheme else ScribblesLightScheme
    val extra = if (darkTheme) {
        ScribblesExtraColors(
            inkBorder = Color(0xFF4A6FA5),
            cardBevel = Color(0xFF030914),
            badgeAdminBg = BadgeAdminDarkBg,
            badgeAdminFg = BadgeAdminDarkFg,
            badgeDrawingBg = BadgeDrawingDarkBg,
            badgeDrawingFg = BadgeDrawingDarkFg,
            badgeGuessedBg = BadgeGuessedDarkBg,
            badgeGuessedFg = BadgeGuessedDarkFg,
            badgeYouBg = BadgeYouDarkBg,
            badgeYouFg = BadgeYouDarkFg,
            badgeReadyBg = BadgeReadyDarkBg,
            badgeReadyFg = BadgeReadyDarkFg,
            isDark = true,
        )
    } else {
        ScribblesExtraColors(
            inkBorder = InkOutline,
            cardBevel = Color(0xFFCBD5E1),
            badgeAdminBg = BadgeAdminLightBg,
            badgeAdminFg = BadgeAdminLightFg,
            badgeDrawingBg = BadgeDrawingLightBg,
            badgeDrawingFg = BadgeDrawingLightFg,
            badgeGuessedBg = BadgeGuessedLightBg,
            badgeGuessedFg = BadgeGuessedLightFg,
            badgeYouBg = BadgeYouLightBg,
            badgeYouFg = BadgeYouLightFg,
            badgeReadyBg = BadgeReadyLightBg,
            badgeReadyFg = BadgeReadyLightFg,
            isDark = false,
        )
    }

    CompositionLocalProvider(LocalScribblesColors provides extra) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = ScribblesTypography,
            shapes = ScribblesShapes,
            content = content,
        )
    }
}
