package io.github.yeiner00.rolendario.ui.theme

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ChipShapes
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color

internal val DarkColorScheme = darkColorScheme(
    primary = Color(0xFFD2AB61),
    onPrimary = Color(0xFF17150E),
    primaryContainer = Color(0xFF4B3D21),
    onPrimaryContainer = Color(0xFFF2D99F),
    secondary = Color(0xFFC9BEA5),
    onSecondary = Color(0xFF29261C),
    secondaryContainer = Color(0xFF3D392C),
    onSecondaryContainer = Color(0xFFF4EEDF),
    tertiary = Color(0xFFA5CDA7),
    onTertiary = Color(0xFF12371F),
    tertiaryContainer = Color(0xFF263E2B),
    onTertiaryContainer = Color(0xFFD1E9D2),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    background = Color(0xFF141513),
    onBackground = Color(0xFFF1ECDD),
    surface = Color(0xFF22231F),
    onSurface = Color(0xFFF1ECDD),
    surfaceVariant = Color(0xFF3A3B34),
    onSurfaceVariant = Color(0xFFC8C5B8),
    surfaceDim = Color(0xFF141513),
    surfaceBright = Color(0xFF383A32),
    surfaceContainerLowest = Color(0xFF10110F),
    surfaceContainerLow = Color(0xFF1B1C18),
    surfaceContainer = Color(0xFF22231F),
    surfaceContainerHigh = Color(0xFF2D2E28),
    surfaceContainerHighest = Color(0xFF383A32),
    inverseSurface = Color(0xFFEAE4D6),
    inverseOnSurface = Color(0xFF2C2B25),
    inversePrimary = Color(0xFF74571D),
    surfaceTint = Color(0xFFD2AB61),
    outline = Color(0xFF979487),
    outlineVariant = Color(0xFF4B4B41)
)

internal val LightColorScheme = lightColorScheme(
    primary = Color(0xFF916521),
    onPrimary = Color(0xFFFFF9EE),
    primaryContainer = Color(0xFFF5D38B),
    onPrimaryContainer = Color(0xFF4B2E08),
    secondary = Color(0xFF70502B),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFEBDCC6),
    onSecondaryContainer = Color(0xFF33210D),
    tertiary = Color(0xFF39664B),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFD5E8D7),
    onTertiaryContainer = Color(0xFF163C26),
    error = Color(0xFFBA1A1A),
    onError = Color.White,
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
    background = Color(0xFFF3EADD),
    onBackground = Color(0xFF14120F),
    surface = Color(0xFFF9F2E8),
    onSurface = Color(0xFF14120F),
    surfaceVariant = Color(0xFFE8DDCD),
    onSurfaceVariant = Color(0xFF51483D),
    surfaceDim = Color(0xFFE3D8C8),
    surfaceBright = Color(0xFFFFF8EE),
    surfaceContainerLowest = Color(0xFFFFFAF2),
    surfaceContainerLow = Color(0xFFF7EFE3),
    surfaceContainer = Color(0xFFF1E7D9),
    surfaceContainerHigh = Color(0xFFEBDFCF),
    surfaceContainerHighest = Color(0xFFE5D8C6),
    inverseSurface = Color(0xFF352D23),
    inverseOnSurface = Color(0xFFF9F0E3),
    inversePrimary = Color(0xFFF5CD7B),
    surfaceTint = Color(0xFF916521),
    outline = Color(0xFF827460),
    outlineVariant = Color(0xFFCEC3B3)
)

@Composable
fun RolendarioTheme(
    theme: ThemeMode = ThemeMode.DEFAULT,
    content: @Composable () -> Unit
) {
    val definition = themeDefinition(theme)

    CompositionLocalProvider(
        LocalCalendarAppearance provides definition.calendar
    ) {
        // Expressive: animaciones de resorte y valores por defecto expresivos en los componentes.
        MaterialExpressiveTheme(
            colorScheme = definition.colors,
            motionScheme = MotionScheme.expressive(),
            typography = Typography,
            content = content
        )
    }
}

/** Chips de filtro que se redondean del todo al quedar elegidos. */
@Composable
internal fun morphingChipShapes(): ChipShapes = FilterChipDefaults.shapes(selectedShape = CircleShape)
