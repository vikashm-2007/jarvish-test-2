package app.shilex.android.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import app.shilex.android.assistant.Phase
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

private const val TWO_PI = (2.0 * PI).toFloat()

private val RafelGold = Color(0xFFFFCA58)
private val RafelDeepGold = Color(0xFFC98718)
private val RafelChampagne = Color(0xFFFFF0C2)
private val RafelRose = Color(0xFFFF7EB6)
private val RafelObsidian = Color(0xFF140F1C)

/**
 * RAFEL's signature Dark & Gold cybernetic luxury orb:
 * Rotating golden filigree orbital rings, harmonic waveform aura, rose-gold heart shimmer,
 * and a luminous obsidian-gold jewel core that breathes and pulses cleanly with her voice.
 */
@Composable
fun RafelOrb(
    phase: Phase,
    modifier: Modifier = Modifier,
    level: Float = 0f,
) {
    val popBounce = remember { Animatable(0f) }
    LaunchedEffect(phase) {
        popBounce.snapTo(-0.07f)
        popBounce.animateTo(
            targetValue = 0f,
            animationSpec = spring(dampingRatio = 0.48f, stiffness = Spring.StiffnessMediumLow),
        )
    }

    val infinite = rememberInfiniteTransition(label = "rafel_orb_clock")
    val cycle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 18_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "rafel_cycle",
    )
    val tau = cycle * TWO_PI

    val voice by animateFloatAsState(
        targetValue = level.coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = 0.48f, stiffness = Spring.StiffnessMedium),
        label = "rafel_voice",
    )
    val speechCarrier = if (phase == Phase.Speaking) {
        (0.30f + 0.62f * abs(sin(tau * 16f) * cos(tau * 10f))).coerceIn(0.20f, 0.98f)
    } else {
        0f
    }
    val vocal = when (phase) {
        Phase.Speaking -> maxOf(voice, speechCarrier)
        Phase.Listening -> (0.18f + 0.82f * voice).coerceIn(0f, 1f)
        else -> 0f
    }

    val listenMix by animateFloatAsState(if (phase == Phase.Listening) 1f else 0f, tween(320), label = "r_listen")
    val thinkMix by animateFloatAsState(if (phase == Phase.Connecting) 1f else 0f, tween(320), label = "r_think")
    val speakMix by animateFloatAsState(if (phase == Phase.Speaking) 1f else 0f, tween(240), label = "r_speak")

    val wavePath = remember { Path() }

    Canvas(modifier = modifier) {
        val minDim = size.minDimension
        if (minDim <= 2f) return@Canvas

        val hover = sin(tau * 3f) * minDim * 0.018f
        val pop = 1f + popBounce.value + 0.045f * vocal * speakMix + 0.025f * listenMix
        val c = Offset(center.x, center.y + hover)
        val baseR = minDim * 0.27f * pop

        val primaryAura = when {
            speakMix > 0.3f -> lerp(RafelGold, RafelRose, 0.35f + 0.25f * sin(tau * 12f).let { it * 0.5f + 0.5f })
            listenMix > 0.3f -> lerp(RafelGold, RafelChampagne, listenMix * 0.45f)
            thinkMix > 0.3f -> lerp(RafelGold, Color(0xFFFF9E44), thinkMix * 0.6f)
            else -> RafelGold
        }

        // 1. Deep Ambient Golden Halo
        val haloR = minDim * (0.49f + 0.07f * vocal)
        drawCircle(
            brush = Brush.radialGradient(
                0.0f to primaryAura.copy(alpha = 0.34f + 0.20f * maxOf(speakMix, listenMix)),
                0.45f to RafelRose.copy(alpha = 0.14f + 0.12f * vocal),
                1.0f to Color.Transparent,
                center = c,
                radius = haloR,
            ),
            radius = haloR,
            center = c,
        )

        // 2. Voice-reactive soundwave ripples
        if (vocal > 0.06f && (listenMix > 0.05f || speakMix > 0.05f)) {
            for (k in 0..2) {
                val rp = (cycle * 7f + k / 3f) % 1f
                val rr = baseR * (1.12f + rp * (0.68f + 0.24f * vocal))
                val ra = (1f - rp) * (1f - rp) * (0.48f * vocal)
                drawCircle(
                    color = lerp(RafelGold, RafelRose, rp).copy(alpha = ra),
                    radius = rr,
                    center = c,
                    style = Stroke(width = minDim * 0.0065f * (1f - rp * 0.35f)),
                )
            }
        }

        // 3. Outer rotating golden cybernetic ring with jewel arcs
        val outerR = baseR * 1.42f
        rotate(degrees = cycle * 360f * (1f + thinkMix * 2.2f), pivot = c) {
            drawArc(
                brush = Brush.sweepGradient(
                    0.0f to Color.Transparent,
                    0.22f to RafelGold.copy(alpha = 0.85f),
                    0.42f to RafelChampagne,
                    0.56f to Color.Transparent,
                    0.78f to RafelRose.copy(alpha = 0.72f),
                    1.0f to Color.Transparent,
                    center = c,
                ),
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(c.x - outerR, c.y - outerR),
                size = Size(outerR * 2f, outerR * 2f),
                style = Stroke(width = minDim * 0.011f, cap = StrokeCap.Round),
            )
        }

        // 4. Counter-rotating tick crown ring
        val crownR = baseR * 1.24f
        rotate(degrees = -cycle * 360f * 1.5f, pivot = c) {
            for (i in 0 until 24) {
                val angle = (i / 24f) * TWO_PI
                val major = i % 3 == 0
                val inner = crownR * (if (major) 0.93f else 0.965f)
                val outer = crownR * (1.02f + 0.04f * vocal * abs(sin(angle * 3f + tau * 6f)))
                drawLine(
                    color = (if (major) RafelChampagne else RafelGold).copy(alpha = if (major) 0.78f else 0.36f),
                    start = Offset(c.x + cos(angle) * inner, c.y + sin(angle) * inner),
                    end = Offset(c.x + cos(angle) * outer, c.y + sin(angle) * outer),
                    strokeWidth = minDim * (if (major) 0.007f else 0.004f),
                    cap = StrokeCap.Round,
                )
            }
        }

        // 5. Harmonic organic waveform petal ring
        val waveR = baseR * 1.07f
        val waveAmp = baseR * (0.04f + 0.14f * vocal + 0.05f * listenMix)
        val steps = 72
        wavePath.rewind()
        for (i in 0..steps) {
            val a = (i.toFloat() / steps) * TWO_PI
            val modulation = sin(a * 5f + tau * 12f) * 0.55f + cos(a * 3f - tau * 9f) * 0.45f
            val r = waveR + waveAmp * modulation
            val x = c.x + cos(a) * r
            val y = c.y + sin(a) * r
            if (i == 0) wavePath.moveTo(x, y) else wavePath.lineTo(x, y)
        }
        wavePath.close()
        drawPath(
            path = wavePath,
            brush = Brush.sweepGradient(
                listOf(RafelGold, RafelRose, RafelChampagne, RafelGold),
                center = c,
            ),
            style = Stroke(width = minDim * 0.010f),
        )

        // 6. Obsidian-Gold Jewel Core Sphere
        drawCircle(
            brush = Brush.radialGradient(
                0.0f to RafelChampagne.copy(alpha = 0.95f),
                0.28f to primaryAura.copy(alpha = 0.88f),
                0.68f to RafelDeepGold.copy(alpha = 0.78f),
                0.92f to RafelObsidian,
                1.0f to Color(0xFF07050A),
                center = Offset(c.x - baseR * 0.18f, c.y - baseR * 0.20f),
                radius = baseR * 1.15f,
            ),
            radius = baseR,
            center = c,
        )

        // Inner warm core pulse
        val innerPulse = baseR * (0.34f + 0.12f * vocal + 0.06f * sin(tau * 8f))
        drawCircle(
            brush = Brush.radialGradient(
                0.0f to Color.White.copy(alpha = 0.92f),
                0.45f to RafelRose.copy(alpha = 0.45f + 0.25f * speakMix),
                1.0f to Color.Transparent,
                center = c,
                radius = innerPulse,
            ),
            radius = innerPulse,
            center = c,
        )

        // Specular crescent rim on top-left of jewel sphere
        drawArc(
            brush = Brush.linearGradient(
                listOf(Color.White.copy(alpha = 0.72f), Color.Transparent),
                start = Offset(c.x - baseR, c.y - baseR),
                end = Offset(c.x, c.y),
            ),
            startAngle = 200f,
            sweepAngle = 95f,
            useCenter = false,
            topLeft = Offset(c.x - baseR * 0.88f, c.y - baseR * 0.88f),
            size = Size(baseR * 1.76f, baseR * 1.76f),
            style = Stroke(width = minDim * 0.008f, cap = StrokeCap.Round),
        )

        // 7. Orbiting golden jewel sparks
        for (s in 0 until 4) {
            val angle = tau * (1.2f + s * 0.35f) + s * (TWO_PI / 4f)
            val orbitR = baseR * (1.52f + 0.08f * sin(tau * 6f + s))
            val sp = Offset(c.x + cos(angle) * orbitR, c.y + sin(angle) * orbitR)
            val sr = minDim * (0.011f + 0.005f * vocal)
            drawCircle(
                color = if (s % 2 == 0) RafelChampagne else RafelRose,
                radius = sr,
                center = sp,
            )
        }
    }
}
