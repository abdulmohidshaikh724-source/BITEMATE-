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

enum class ThemePreference { AUTO, LIGHT, DARK }

private val BitemateLightColors = lightColorScheme(
    primary = TerracottaPrimary,
    onPrimary = Color.White,
    primaryContainer = TerracottaLight,
    onPrimaryContainer = TerracottaDark,
    secondary = SaffronSecondary,
    onSecondary = Color.White,
    secondaryContainer = SaffronContainer,
    onSecondaryContainer = SaffronDarkContainer,
    tertiary = CardamomTertiary,
    onTertiary = Color.White,
    tertiaryContainer = CardamomContainer,
    onTertiaryContainer = CardamomDarkContainer,
    background = WarmCreamBackground,
    onBackground = EspressoOnSurface,
    surface = WarmSandSurface,
    onSurface = EspressoOnSurface,
    surfaceVariant = WarmSandSurface,
    onSurfaceVariant = CocoaMuted,
    surfaceContainerLowest = WarmCardSurface,
    surfaceContainerLow = WarmSandSurface,
    surfaceContainer = Color(0xFFF3EAE0),
    surfaceContainerHigh = Color(0xFFEDE1D5),
    outline = WarmOutline,
    error = StatusError,
    onError = Color.White
)

private val BitemateDarkColors = darkColorScheme(
    primary = TerracottaBright,
    onPrimary = Color(0xFF5D1300),
    primaryContainer = TerracottaDark,
    onPrimaryContainer = TerracottaLight,
    secondary = Color(0xFFF8BA5B),
    onSecondary = Color(0xFF432800),
    secondaryContainer = SaffronDarkContainer,
    onSecondaryContainer = SaffronContainer,
    tertiary = Color(0xFF8AD8A1),
    onTertiary = Color(0xFF00391B),
    tertiaryContainer = CardamomDarkContainer,
    onTertiaryContainer = CardamomContainer,
    background = EspressoBackground,
    onBackground = CreamOnDark,
    surface = EspressoSurface,
    onSurface = CreamOnDark,
    surfaceVariant = EspressoCard,
    onSurfaceVariant = SandMutedDark,
    surfaceContainerLowest = Color(0xFF120D0C),
    surfaceContainerLow = EspressoSurface,
    surfaceContainer = EspressoCard,
    surfaceContainerHigh = Color(0xFF362A25),
    outline = EspressoOutline,
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005)
)

val BitemateShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun BitemateTheme(
    themePreference: ThemePreference = ThemePreference.AUTO,
    isUrdu: Boolean = false,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themePreference) {
        ThemePreference.AUTO -> isSystemInDarkTheme()
        ThemePreference.LIGHT -> false
        ThemePreference.DARK -> true
    }

    MaterialTheme(
        colorScheme = if (darkTheme) BitemateDarkColors else BitemateLightColors,
        typography = if (isUrdu) UrduBitemateTypography else EnglishBitemateTypography,
        shapes = BitemateShapes,
        content = content
    )
}
