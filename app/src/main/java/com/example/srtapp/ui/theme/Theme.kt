package com.example.srtapp.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val SrtRed = Color(0xFFB71C1C)
private val KtxBlue = Color(0xFF0277BD)

private val LightColorScheme = lightColorScheme(
    primary = SrtRed,
    secondary = KtxBlue,
    tertiary = Color(0xFF388E3C),
)

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFFEF5350),
    secondary = Color(0xFF4FC3F7),
    tertiary = Color(0xFF66BB6A),
)

@Composable
fun SrtAppTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit,
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography(),
        content = content,
    )
}
