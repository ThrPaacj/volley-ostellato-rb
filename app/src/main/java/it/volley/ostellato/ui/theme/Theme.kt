package it.volley.ostellato.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

val VolleyLightColorScheme = lightColorScheme(
    primary = VoNavy,
    onPrimary = Color.White,
    primaryContainer = VoGoldSoft,
    onPrimaryContainer = VoNavy,
    secondary = VoGold,
    onSecondary = VoNavy,
    secondaryContainer = Color(0xFFE6EEF8),
    onSecondaryContainer = VoNavy,
    tertiary = VoNavyMid,
    onTertiary = VoGold,
    tertiaryContainer = Color(0xFFFFF3BF),
    onTertiaryContainer = VoNavyDeep,
    background = VoCanvasLight,
    onBackground = VoNavy,
    surface = VoSurfaceWhite,
    onSurface = VoNavy,
    surfaceVariant = VoSurfaceAlt,
    onSurfaceVariant = VoTextMuted,
    outline = Color(0xFFCBD5E1),
    outlineVariant = VoBorderSubtle,
    error = VoErrorBorder,
    onError = Color.White,
    errorContainer = VoErrorBg,
    onErrorContainer = VoErrorText,
)

val VolleyDarkColorScheme = darkColorScheme(
    primary = VoGold,
    onPrimary = VoNavyDeep,
    primaryContainer = Color(0xFF1A365D),
    onPrimaryContainer = VoGoldBright,
    secondary = VoGoldBright,
    onSecondary = VoNavyDeep,
    secondaryContainer = VoDarkSurfaceVariant,
    onSecondaryContainer = Color.White,
    tertiary = VoNavySoft,
    onTertiary = Color.White,
    background = VoDarkCanvas,
    onBackground = Color(0xFFF1F5F9),
    surface = VoDarkSurface,
    onSurface = Color(0xFFF1F5F9),
    surfaceVariant = VoDarkSurfaceVariant,
    onSurfaceVariant = Color(0xFF94A3B8),
    outline = Color(0xFF334E68),
    outlineVariant = VoDarkBorder,
    error = Color(0xFFF87171),
    onError = VoNavyDeep,
    errorContainer = Color(0xFF450A0A),
    onErrorContainer = Color(0xFFFECACA),
)

val VolleyShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

/**
 * Brand theme mirroring https://volleyostellato.com (hybrid dark-navy chrome
 * with crisp light-mode content bands and signature #FFD700 gold accents).
 * Dynamic wallpaper colors are intentionally disabled to preserve club branding.
 */
@Composable
fun VolleyOstellatoTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) VolleyDarkColorScheme else VolleyLightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = VolleyTypography,
        shapes = VolleyShapes,
        content = content,
    )
}
