package fi.jspit.mileagetracker.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/** The colour of the application. */
val Brand = Color(0xFF3949AB)

private val light =
    lightColorScheme(
        primary = Brand,
        onPrimary = Color.White,
        primaryContainer = Color(0xFFDEE1FA),
        onPrimaryContainer = Color(0xFF1A2466),
        secondary = Color(0xFF50567A),
        onSecondary = Color.White,
        secondaryContainer = Color(0xFFDEE1FA),
        onSecondaryContainer = Color(0xFF1A2466),
        background = Color(0xFFF4F5F9),
        onBackground = Color(0xFF1B1D29),
        surface = Color.White,
        onSurface = Color(0xFF1B1D29),
        onSurfaceVariant = Color(0xFF50566A),
        surfaceContainer = Color(0xFFECEEF6),
        surfaceContainerHigh = Color.White,
        surfaceContainerHighest = Color(0xFFE3E6F0),
        outline = Color(0xFF747A90),
        outlineVariant = Color(0xFFD5D9E5),
        error = Color(0xFFB3261E),
        onError = Color.White,
    )

private val dark =
    darkColorScheme(
        primary = Color(0xFFB4BEFF),
        onPrimary = Color(0xFF1A2466),
        primaryContainer = Color(0xFF333E8C),
        onPrimaryContainer = Color(0xFFDEE1FA),
        secondary = Color(0xFFC2C6E8),
        onSecondary = Color(0xFF2A2F4D),
        secondaryContainer = Color(0xFF333E8C),
        onSecondaryContainer = Color(0xFFDEE1FA),
        background = Color(0xFF11131C),
        onBackground = Color(0xFFE4E6F0),
        surface = Color(0xFF1A1D29),
        onSurface = Color(0xFFE4E6F0),
        onSurfaceVariant = Color(0xFFB3B8CC),
        surfaceContainer = Color(0xFF181B26),
        surfaceContainerHigh = Color(0xFF232736),
        surfaceContainerHighest = Color(0xFF2C3143),
        outline = Color(0xFF8E94AB),
        outlineVariant = Color(0xFF353B4F),
        error = Color(0xFFFFB4AB),
        onError = Color(0xFF690005),
    )

@Composable
fun Theme.isDark(): Boolean =
    when (this) {
        Theme.SYSTEM -> isSystemInDarkTheme()
        Theme.LIGHT -> false
        Theme.DARK -> true
    }

@Composable
fun AppTheme(
    theme: Theme,
    content: @Composable () -> Unit,
) = MaterialTheme(colorScheme = if (theme.isDark()) dark else light, content = content)
