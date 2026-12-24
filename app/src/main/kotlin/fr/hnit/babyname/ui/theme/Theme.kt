package fr.hnit.babyname.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val BabyNameLightColors = lightColorScheme(
    primary = Color(0xFF514B8A),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE8E4FF),
    onPrimaryContainer = Color(0xFF302B60),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF1C1B20),
    surfaceVariant = Color(0xFFF7F6FA),
    onSurfaceVariant = Color(0xFF666471),
    outline = Color(0xFFC8C5D1),
    outlineVariant = Color(0xFFE5E2EB),
    background = Color(0xFFFFFFFF),
    onBackground = Color(0xFF1C1B20)
)

private val BabyNameDarkColors = darkColorScheme(
    primary = Color(0xFFC8C1FF),
    onPrimary = Color(0xFF2A245D),
    primaryContainer = Color(0xFF3D376E),
    onPrimaryContainer = Color(0xFFE8E4FF),
    surface = Color(0xFF1C1B20),
    onSurface = Color(0xFFE6E1E9),
    surfaceVariant = Color(0xFF2D2B33),
    onSurfaceVariant = Color(0xFFC8C5D1),
    outline = Color(0xFF918E9A),
    outlineVariant = Color(0xFF4B4852),
    background = Color(0xFF1C1B20),
    onBackground = Color(0xFFE6E1E9)
)

internal fun babyNameColorScheme(darkTheme: Boolean): ColorScheme =
    if (darkTheme) BabyNameDarkColors else BabyNameLightColors

@Composable
fun BabyNameTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = babyNameColorScheme(darkTheme),
        content = content,
    )
}
