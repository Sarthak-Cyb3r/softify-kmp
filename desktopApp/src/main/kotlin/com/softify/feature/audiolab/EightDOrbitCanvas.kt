package com.softify.feature.audiolab

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.softify.core.design.LocalReduceMotion
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Pixel-exact concentric radar rings + live orbiting white dot matching Audio Lab screenshot.
 */
@Composable
fun EightDOrbitCanvas(
    enabled: Boolean,
    speedHz: Float,
    modifier: Modifier = Modifier
        .fillMaxWidth()
        .height(132.dp),
) {
    val reduceMotion = LocalReduceMotion.current
    val safeHz = speedHz.coerceIn(0.05f, 0.8f)
    val periodMs = (1000f / safeHz).toInt().coerceIn(1200, 20000)
    val phase = if (enabled && !reduceMotion) {
        val transition = rememberInfiniteTransition(label = "eight_d_orbit")
        val animPhase by transition.animateFloat(
            initialValue = 0f,
            targetValue = (2.0 * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = periodMs, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "eight_d_phase",
        )
        animPhase
    } else {
        0f
    }

    Canvas(modifier = modifier) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val outerR = min(size.width, size.height) * 0.42f
        val ringRadii = listOf(outerR, outerR * 0.68f, outerR * 0.36f)
        val ringColor = if (enabled) Color(0x3DFFFFFF) else Color(0x1EFFFFFF)

        ringRadii.forEach { r ->
            drawCircle(
                color = ringColor,
                radius = r,
                center = center,
                style = Stroke(width = 1.5f),
            )
        }

        // Listener center dot
        drawCircle(
            color = if (enabled) Color(0xFFCCCCCC) else Color(0x55FFFFFF),
            radius = 5.5f,
            center = center,
        )

        // Orbiting spatial source dot
        val angle = when {
            reduceMotion -> -(PI / 2.0).toFloat()
            enabled -> phase - (PI / 3.0).toFloat()
            else -> -(PI / 3.0).toFloat()
        }
        val dotPos = Offset(
            x = center.x + outerR * cos(angle),
            y = center.y + outerR * sin(angle),
        )
        drawCircle(
            color = if (enabled) Color(0x33FFFFFF) else Color(0x18FFFFFF),
            radius = 15f,
            center = dotPos,
        )
        drawCircle(
            color = if (enabled) Color.White else Color(0xAAFFFFFF),
            radius = 7.5f,
            center = dotPos,
        )
    }
}
