package com.tapas.redminote12.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

// Used below Android 12, where wallpaper colours aren't available.
private val LightColors = lightColorScheme(
    primary = Color(0xFF006B55),
    primaryContainer = Color(0xFF7FF8D2),
    secondaryContainer = Color(0xFFCDE9DD),
    tertiaryContainer = Color(0xFFC4E7FF)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF61DBB6),
    primaryContainer = Color(0xFF005140),
    secondaryContainer = Color(0xFF344C43),
    tertiaryContainer = Color(0xFF244C66)
)

private val AppShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp)
)

@Composable
fun RedmiNote12Theme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val colors = when {
        Build.VERSION.SDK_INT >= 31 ->
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        darkTheme -> DarkColors
        else -> LightColors
    }
    MaterialTheme(colorScheme = colors, shapes = AppShapes, content = content)
}
