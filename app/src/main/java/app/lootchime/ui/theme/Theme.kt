package app.lootchime.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

/** Fallback brand colours for Android 11 and older (no dynamic colour there). */
private val LootDark = darkColorScheme(
    primary = Color(0xFFFFC94D), onPrimary = Color(0xFF2A1460),
    primaryContainer = Color(0xFF5B2EE0), onPrimaryContainer = Color(0xFFFFF1CC),
    secondary = Color(0xFFB9A3FF), onSecondary = Color(0xFF24104F),
    secondaryContainer = Color(0xFF3A2670), onSecondaryContainer = Color(0xFFEDE5FF),
    tertiary = Color(0xFF7FE3C4),
    background = Color(0xFF120B24), onBackground = Color(0xFFEDE7FF),
    surface = Color(0xFF120B24), onSurface = Color(0xFFEDE7FF),
    surfaceVariant = Color(0xFF2B2245), onSurfaceVariant = Color(0xFFC3B8E0),
)

private val LootLight = lightColorScheme(
    primary = Color(0xFF5B2EE0), onPrimary = Color.White,
    primaryContainer = Color(0xFFE6DDFF), onPrimaryContainer = Color(0xFF1E0B57),
    secondary = Color(0xFFB7791F), onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFE9B8), onSecondaryContainer = Color(0xFF3D2600),
    tertiary = Color(0xFF00876A),
)

/** Material 3 theme that follows the colours the user picked for their phone (Material You). */
@Composable
fun LootChimeTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val context = LocalContext.current
    val colors = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        dark -> LootDark
        else -> LootLight
    }
    MaterialTheme(colorScheme = colors, typography = LootChimeTypography, content = content)
}
