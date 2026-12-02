package it.silleellie.dndsync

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

private val LightColorPalette = lightColorScheme(
    primary = Color(0xFF1976D2),
    primaryContainer = Color(0xFF63A4FF),
    onPrimary = Color(0xFFFFFFFF),
    secondary = Color(0xFF4272F5),
    secondaryContainer = Color(0xFF67DAFF),
    onSecondary = Color(0xFF000000),
    background = Color(0xFFFFFFFF),
    surface = Color(0xFFFFFFFF),
    onBackground = Color(0xFF000000),
    onSurface = Color(0xFF000000),
)

private val DarkColorPalette = darkColorScheme(
    primary = Color(0xFF1976D2),
    primaryContainer = Color(0xFF004BA0),
    onPrimary = Color(0xFFFFFFFF),
    secondary = Color(0xFF4272F5),
    secondaryContainer = Color(0xFF007AC1),
    onSecondary = Color(0xFF000000),
    background = Color(0xFF121212),
    surface = Color(0xFF121212),
    onBackground = Color(0xFFFFFFFF),
    onSurface = Color(0xFFFFFFFF),
)

@Composable
fun AppTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorPalette
        else -> LightColorPalette
    }

    MaterialTheme(
        colorScheme = colorScheme,
        content = content,
    )
}
