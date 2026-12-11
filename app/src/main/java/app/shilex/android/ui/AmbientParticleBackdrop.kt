package app.shilex.android.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.lerp
import app.shilex.android.assistant.Phase
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private const val FULL_TURN = (2.0 * PI).toFloat()

private class AmbientParticle(
    val xFrac: Float,
    val yOffset: Float,
    val radiusDp: Float,
    val driftAmpX: Float,
    val speedY: Int,
    val freqX: Int,
    val phase0: Float,
    val colorSlot: Int,
    val isStar: Boolean,
)

/**
 * Subtle full-app floating pastel-lavender & cyan bokeh atmosphere matching the JARVIS buddy.
 * Placed behind app screens so glowing motes drift naturally across every screen without hurting legibility.
 */
@Composable
fun AmbientParticleBackdrop(
    phase: Phase,
    level: Float,
    modifier: Modifier = Modifier,
) {
    val darkTheme = isSystemInDarkTheme()

    val listenMix by animateFloatAsState(if (phase == Phase.Listening) 1f else 0f, tween(420), label = "bg_listen")
    val thinkMix by animateFloatAsState(if (phase == Phase.Connecting) 1f else 0f, tween(380), label = "bg_think")
    val speakMix by animateFloatAsState(if (phase == Phase.Speaking) 1f else 0f, tween(320), label = "bg_speak")
    val voice by animateFloatAsState(
        targetValue = level.coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessLow),
        label = "bg_voice",
    )

    val infinite = rememberInfiniteTransition(label = "app_particle_loop")
    val cycle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 28_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "bg_cycle",
    )

    val particles = remember {
        Array(28) { i ->
            val f = i.toFloat()
            AmbientParticle(
                xFrac = ((i * 37 + 13) % 96) / 100f + 0.02f,
                yOffset = ((i * 53 + 7) % 100) / 100f,
                radiusDp = 2.5f + (i % 5) * 1.4f + if (i % 7 == 0) 4.5f else 0f,
                driftAmpX = 0.020f + (i % 4) * 0.010f,
                speedY = 1 + (i % 3),
                freqX = 1 + (i % 2),
                phase0 = (f * 1.618f) % FULL_TURN,
                colorSlot = i % 3,
                isStar = i % 4 == 0,
            )
        }
    }

    Canvas(modifier = modifier) {
        if (size.width <= 1f || size.height <= 1f) return@Canvas

        val tau = cycle * FULL_TURN
        val lavColor = lerp(Color(0xFFB399FF), Color(0xFF4CD3EE), listenMix * 0.65f)
        val cyanColor = lerp(Color(0xFF4CD3EE), Color(0xFF34D399), listenMix * 0.60f)
        val warmColor = lerp(Color(0xFFE5DCFF), Color(0xFFFFB454), thinkMix * 0.72f)
        val energyBoost = 1f + 0.35f * maxOf(listenMix, speakMix) + 0.30f * voice * speakMix
        val baseAlphaScale = (if (darkTheme) 1f else 0.55f) * energyBoost

        // Soft corner/top ambient aura mist
        val topGlowAlpha = (if (darkTheme) 0.10f else 0.07f) * (1f + 0.4f * maxOf(listenMix, speakMix))
        drawCircle(
            brush = Brush.radialGradient(
                0.0f to lavColor.copy(alpha = topGlowAlpha),
                1.0f to Color.Transparent,
                center = Offset(size.width * 0.5f, size.height * 0.32f),
                radius = size.maxDimension * 0.65f,
            ),
            radius = size.maxDimension * 0.65f,
            center = Offset(size.width * 0.5f, size.height * 0.32f),
        )

        for (i in particles.indices) {
            val p = particles[i]
            val yProgress = (p.yOffset - cycle * p.speedY + 4f) % 1f
            val px = size.width * (p.xFrac + sin(tau * p.freqX + p.phase0) * p.driftAmpX)
            val py = size.height * yProgress

            // Smooth vertical edge fade at top and bottom of screen
            val edgeFade = sin(yProgress * PI.toFloat()).coerceIn(0f, 1f)
            val twinkle = 0.55f + 0.45f * sin(tau * 4f + p.phase0 * 2f)
            val alpha = (0.28f * edgeFade * twinkle * baseAlphaScale).coerceIn(0f, 0.62f)
            if (alpha <= 0.01f) continue

            val baseCol = when (p.colorSlot) {
                0 -> lavColor
                1 -> cyanColor
                else -> warmColor
            }
            val rPx = p.radiusDp * density * (1f + 0.14f * voice * speakMix)
            val pos = Offset(px, py)

            // Soft bokeh glow halo
            drawCircle(
                brush = Brush.radialGradient(
                    0.0f to baseCol.copy(alpha = alpha * 0.52f),
                    0.55f to baseCol.copy(alpha = alpha * 0.18f),
                    1.0f to Color.Transparent,
                    center = pos,
                    radius = rPx * 2.8f,
                ),
                radius = rPx * 2.8f,
                center = pos,
            )

            if (p.isStar) {
                val starLen = rPx * (1.2f + 0.5f * twinkle)
                val stroke = (1.1f * density).coerceAtLeast(1.5f)
                drawLine(
                    color = baseCol.copy(alpha = (alpha * 1.15f).coerceAtMost(0.75f)),
                    start = Offset(px - starLen, py),
                    end = Offset(px + starLen, py),
                    strokeWidth = stroke,
                    cap = StrokeCap.Round,
                )
                drawLine(
                    color = Color.White.copy(alpha = (alpha * 0.95f).coerceAtMost(0.75f)),
                    start = Offset(px, py - starLen),
                    end = Offset(px, py + starLen),
                    strokeWidth = stroke,
                    cap = StrokeCap.Round,
                )
            } else {
                drawCircle(
                    color = baseCol.copy(alpha = (alpha * 0.90f).coerceAtMost(0.65f)),
                    radius = rPx * 0.65f,
                    center = pos,
                )
            }
        }
    }
}
