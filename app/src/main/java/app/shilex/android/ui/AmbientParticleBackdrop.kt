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
    val depth: Float, // 0.35f far -> 1.0f near
)

/**
 * Full-screen living particle & aurora atmosphere matching the JARVIS lavender buddy.
 * Multi-depth pastel-lavender, cyan, and pearl-white bokeh motes + twinkling star sparkles drift
 * organically behind every screen in the app and react live to JARVIS voice states.
 */
@Composable
fun AmbientParticleBackdrop(
    phase: Phase,
    level: Float,
    modifier: Modifier = Modifier,
    persona: app.shilex.android.assistant.AssistantPersona = LocalAssistantPersona.current,
) {
    val rafel = persona == app.shilex.android.assistant.AssistantPersona.Rafel
    val darkTheme = rafel || isSystemInDarkTheme()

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
            animation = tween(durationMillis = 30_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "bg_cycle",
    )

    val particles = remember {
        Array(42) { i ->
            val f = i.toFloat()
            val depth = 0.40f + ((i * 29) % 60) / 100f
            AmbientParticle(
                xFrac = ((i * 41 + 11) % 94) / 100f + 0.03f,
                yOffset = ((i * 59 + 17) % 100) / 100f,
                radiusDp = (2.0f + (i % 5) * 1.35f + if (i % 9 == 0) 4.2f else 0f) * depth,
                driftAmpX = (0.018f + (i % 4) * 0.011f) * depth,
                speedY = 1 + (i % 3),
                freqX = 1 + (i % 2),
                phase0 = (f * 1.618f) % FULL_TURN,
                colorSlot = i % 3,
                isStar = i % 4 == 0,
                depth = depth,
            )
        }
    }

    Canvas(modifier = modifier) {
        if (size.width <= 1f || size.height <= 1f) return@Canvas

        val tau = cycle * FULL_TURN
        val lavColor = if (rafel) {
            lerp(Color(0xFFFFCA58), Color(0xFFFFE59E), listenMix * 0.65f)
        } else {
            lerp(Color(0xFFB399FF), Color(0xFF4CD3EE), listenMix * 0.65f)
        }
        val cyanColor = if (rafel) {
            lerp(Color(0xFFFF7EB6), Color(0xFFFFCA58), listenMix * 0.55f)
        } else {
            lerp(Color(0xFF4CD3EE), Color(0xFF34D399), listenMix * 0.62f)
        }
        val warmColor = if (rafel) {
            lerp(Color(0xFFFFF1C9), Color(0xFFFF9E44), thinkMix * 0.72f)
        } else {
            lerp(Color(0xFFE8DFFF), Color(0xFFFFB454), thinkMix * 0.72f)
        }
        val energyBoost = 1f + 0.36f * maxOf(listenMix, speakMix) + 0.34f * voice * speakMix
        val baseAlphaScale = (if (darkTheme) 1f else 0.56f) * energyBoost

        // Soft drifting cosmic-aurora glow pools across top & bottom corners
        val mistAlpha = (if (darkTheme) 0.14f else 0.07f) * (1f + 0.35f * maxOf(listenMix, speakMix))
        val topFocus = Offset(
            size.width * (0.5f + 0.14f * sin(tau)),
            size.height * 0.28f,
        )
        drawCircle(
            brush = Brush.radialGradient(
                0.0f to lavColor.copy(alpha = mistAlpha),
                0.55f to lavColor.copy(alpha = mistAlpha * 0.35f),
                1.0f to Color.Transparent,
                center = topFocus,
                radius = size.maxDimension * 0.62f,
            ),
            radius = size.maxDimension * 0.62f,
            center = topFocus,
        )
        val bottomFocus = Offset(
            size.width * (0.28f + 0.20f * cos(tau)),
            size.height * 0.82f,
        )
        drawCircle(
            brush = Brush.radialGradient(
                0.0f to cyanColor.copy(alpha = mistAlpha * 0.65f),
                1.0f to Color.Transparent,
                center = bottomFocus,
                radius = size.maxDimension * 0.48f,
            ),
            radius = size.maxDimension * 0.48f,
            center = bottomFocus,
        )

        for (i in particles.indices) {
            val p = particles[i]
            val yProgress = (p.yOffset - cycle * p.speedY + 4f) % 1f
            val px = size.width * (p.xFrac + sin(tau * p.freqX + p.phase0) * p.driftAmpX)
            val py = size.height * yProgress

            val edgeFade = sin(yProgress * PI.toFloat()).coerceIn(0f, 1f)
            val twinkle = 0.52f + 0.48f * sin(tau * 4f + p.phase0 * 2f)
            val alpha = (0.38f * p.depth * edgeFade * twinkle * baseAlphaScale).coerceIn(0f, 0.78f)
            if (alpha <= 0.01f) continue

            val baseCol = when (p.colorSlot) {
                0 -> lavColor
                1 -> cyanColor
                else -> warmColor
            }
            val rPx = p.radiusDp * density * (1f + 0.16f * voice * speakMix)
            val pos = Offset(px, py)

            // Luminous bokeh halo
            drawCircle(
                brush = Brush.radialGradient(
                    0.0f to baseCol.copy(alpha = (alpha * 0.62f).coerceAtMost(0.70f)),
                    0.50f to baseCol.copy(alpha = (alpha * 0.22f).coerceAtMost(0.35f)),
                    1.0f to Color.Transparent,
                    center = pos,
                    radius = rPx * 3.1f,
                ),
                radius = rPx * 3.1f,
                center = pos,
            )

            if (p.isStar) {
                val starLen = rPx * (1.25f + 0.55f * twinkle)
                val stroke = (1.15f * density * p.depth).coerceAtLeast(1.4f)
                drawLine(
                    color = baseCol.copy(alpha = (alpha * 1.15f).coerceAtMost(0.85f)),
                    start = Offset(px - starLen, py),
                    end = Offset(px + starLen, py),
                    strokeWidth = stroke,
                    cap = StrokeCap.Round,
                )
                drawLine(
                    color = Color.White.copy(alpha = (alpha * 0.95f).coerceAtMost(0.85f)),
                    start = Offset(px, py - starLen),
                    end = Offset(px, py + starLen),
                    strokeWidth = stroke,
                    cap = StrokeCap.Round,
                )
            } else {
                drawCircle(
                    color = Color.White.copy(alpha = (alpha * 0.72f).coerceAtMost(0.68f)),
                    radius = rPx * 0.48f,
                    center = pos,
                )
            }
        }
    }
}
