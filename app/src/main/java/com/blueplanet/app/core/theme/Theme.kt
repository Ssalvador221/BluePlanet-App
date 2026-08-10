package com.blueplanet.app.core.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val BluePlanetColorScheme = lightColorScheme(
    primary = BluePlanetPrimary,
    onPrimary = Color.White,
    secondary = BluePlanetSecondary,
    onSecondary = Color.White,
    background = BluePlanetBackground,
    error = BluePlanetError,
)

@Composable
fun BluePlanetTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = BluePlanetColorScheme,
        typography = BluePlanetTypography,
        content = content,
    )
}
