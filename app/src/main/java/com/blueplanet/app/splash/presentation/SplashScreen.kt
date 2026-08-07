package com.blueplanet.app.splash.presentation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.blueplanet.app.core.theme.BluePlanetPrimary
import com.blueplanet.app.core.theme.BluePlanetPrimaryDark
import com.blueplanet.app.core.theme.BluePlanetSecondary
import com.blueplanet.app.core.theme.BluePlanetSurfaceDark
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private const val MIN_SPLASH_DURATION_MILLIS = 1200L

@Composable
fun SplashScreen(
    onNavigateToHome: () -> Unit,
    onNavigateToLogin: () -> Unit,
    viewModel: SplashViewModel = hiltViewModel(),
) {
    val isLoggedIn by viewModel.isLoggedIn.collectAsStateWithLifecycle()
    var minDurationElapsed by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        delay(MIN_SPLASH_DURATION_MILLIS)
        minDurationElapsed = true
    }

    LaunchedEffect(isLoggedIn, minDurationElapsed) {
        if (minDurationElapsed && isLoggedIn != null) {
            if (isLoggedIn == true) onNavigateToHome() else onNavigateToLogin()
        }
    }

    SplashAnimation()
}

@Composable
private fun SplashAnimation() {
    val infiniteTransition = rememberInfiniteTransition(label = "splash")

    val planetRotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(animation = tween(14000, easing = LinearEasing)),
        label = "planetRotation",
    )
    val satelliteAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(animation = tween(6000, easing = LinearEasing)),
        label = "satelliteAngle",
    )
    val starTwinkle by infiniteTransition.animateFloat(
        initialValue = 0.2f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1800, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "starTwinkle",
    )

    var logoVisible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(300)
        logoVisible = true
    }

    val stars = remember { generateStars(count = 50) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.radialGradient(colors = listOf(BluePlanetPrimaryDark, BluePlanetSurfaceDark))),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            stars.forEach { star ->
                val phase = ((starTwinkle + star.phaseOffset) % 1f)
                drawCircle(
                    color = Color.White.copy(alpha = 0.3f + 0.7f * phase),
                    radius = star.radius,
                    center = Offset(star.x * size.width, star.y * size.height),
                )
            }
        }

        Box(modifier = Modifier.size(180.dp), contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val orbitRadius = this.size.minDimension / 2 * 0.85f
                val angleRad = Math.toRadians(satelliteAngle.toDouble())
                val satelliteX = center.x + orbitRadius * cos(angleRad).toFloat()
                val satelliteY = center.y + orbitRadius * sin(angleRad).toFloat() * 0.4f
                drawCircle(
                    color = Color.White.copy(alpha = 0.6f),
                    radius = 6.dp.toPx(),
                    center = Offset(satelliteX, satelliteY),
                )
            }
            Canvas(
                modifier = Modifier
                    .size(120.dp)
                    .graphicsLayer { rotationZ = planetRotation },
            ) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(BluePlanetSecondary, BluePlanetPrimary, BluePlanetPrimaryDark),
                        center = Offset(size.width * 0.35f, size.height * 0.35f),
                        radius = size.minDimension * 0.75f,
                    ),
                )
                drawCircle(
                    color = Color.White.copy(alpha = 0.08f),
                    radius = size.minDimension * 0.42f,
                    center = Offset(size.width * 0.6f, size.height * 0.65f),
                )
            }
        }

        AnimatedVisibility(
            visible = logoVisible,
            enter = fadeIn(tween(600)) + scaleIn(initialScale = 0.85f, animationSpec = tween(600)),
            modifier = Modifier.padding(top = 220.dp),
        ) {
            Text(text = "BluePlanet", color = Color.White, style = MaterialTheme.typography.headlineMedium)
        }
    }
}

private data class Star(val x: Float, val y: Float, val radius: Float, val phaseOffset: Float)

private fun generateStars(count: Int): List<Star> {
    val seededRandom = Random(42)
    return List(count) {
        Star(
            x = seededRandom.nextFloat(),
            y = seededRandom.nextFloat(),
            radius = 1f + seededRandom.nextFloat() * 2f,
            phaseOffset = seededRandom.nextFloat(),
        )
    }
}
