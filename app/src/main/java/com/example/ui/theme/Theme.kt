package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val EstickDarkColorScheme = darkColorScheme(
    primary = Sky500,
    onPrimary = Slate950,
    primaryContainer = Sky500Tint,
    onPrimaryContainer = Sky400,
    secondary = Blue600,
    onSecondary = Slate50,
    tertiary = Indigo600,
    onTertiary = Slate50,
    background = Slate950,
    onBackground = Slate50,
    surface = Slate900,
    onSurface = Slate100,
    surfaceVariant = Slate800,
    onSurfaceVariant = Slate400,
    outline = Slate700,
    outlineVariant = Slate800,
    error = Rose400,
    onError = Slate950,
    errorContainer = Rose500Tint,
    onErrorContainer = Rose400
)

private val EstickShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp)
)

@Composable
fun EstickIaTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = EstickDarkColorScheme,
        typography = EstickTypography,
        shapes = EstickShapes,
        content = content
    )
}
