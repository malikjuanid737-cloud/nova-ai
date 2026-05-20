package com.example.ui.theme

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

private val DarkColorScheme = darkColorScheme(
    primary = BentoPurplePrimary,
    secondary = BentoEmerald,
    tertiary = BentoVaultCharcoal,
    background = BentoDarkBg,
    surface = BentoDarkSurface,
    onPrimary = Color.White,
    onSecondary = Color.White,
    onBackground = BentoTextDarkPrimary,
    onSurface = BentoTextDarkPrimary
)

private val LightColorScheme = lightColorScheme(
    primary = BentoPurplePrimary,
    secondary = BentoEmerald,
    tertiary = BentoVaultCharcoal,
    background = BentoLightBg,
    surface = BentoLightSurface,
    onPrimary = Color.White,
    onSecondary = Color.White,
    onBackground = BentoTextLightPrimary,
    onSurface = BentoTextLightPrimary
)

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false, // Force our custom Slate Indigo identity as it is extremely beautiful and matched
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
        typography = Typography,
        content = content
    )
}
