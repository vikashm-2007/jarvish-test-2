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
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.shilex.android.assistant.AssistantPersona
import app.shilex.android.assistant.PersonaTransition
import app.shilex.android.assistant.Phase
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private const val FULL_TURN = (2.0 * PI).toFloat()

/**
 * Glowing screen-edge border lighting shown while RAFEL mode is active.
 * Reacts smoothly to IDLE, LISTENING, THINKING (Connecting), and live SPEAKING audio levels.
 */
@Composable
fun RafelEdgeLightingOverlay(
    phase: Phase,
    level: Float,
    modifier: Modifier = Modifier,
) {
    val infinite = rememberInfiniteTransition(label = "rafel_edge_glow")
    val sweep by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 5_200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "edge_sweep",
    )
    val voice by animateFloatAsState(
        targetValue = level.coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium),
        label = "edge_voice",
    )

    val intensity by animateFloatAsState(
        targetValue = when (phase) {
            Phase.Off -> 0.34f
            Phase.Listening -> 0.72f + 0.22f * voice
            Phase.Connecting -> 0.80f
            Phase.Speaking -> 0.75f + 0.25f * voice
        },
        animationSpec = tween(260),
        label = "edge_intensity",
    )

    Canvas(modifier = modifier) {
        if (size.width <= 4f || size.height <= 4f) return@Canvas
        val angle = sweep * FULL_TURN
        val cx = size.width * 0.5f + cos(angle) * size.width * 0.45f
        val cy = size.height * 0.5f + sin(angle) * size.height * 0.45f

        val gold = Color(0xFFFFCA58)
        val rose = Color(0xFFFF7EB6)
        val amber = Color(0xFFFF9E44)
        val radiusDp = 28.dp.toPx()

        val outerGlowWidth = (8.dp + 6.dp * intensity).toPx()
        val crispStrokeWidth = (2.2.dp + 1.4.dp * intensity).toPx()

        val edgeBrush = Brush.linearGradient(
            colors = listOf(
                gold.copy(alpha = 0.92f * intensity),
                rose.copy(alpha = 0.85f * intensity),
                amber.copy(alpha = 0.65f * intensity),
                gold.copy(alpha = 0.92f * intensity),
            ),
            start = Offset(cx, cy),
            end = Offset(size.width - cx, size.height - cy),
        )

        drawRoundRect(
            brush = edgeBrush,
            topLeft = Offset(outerGlowWidth * 0.25f, outerGlowWidth * 0.25f),
            size = Size(size.width - outerGlowWidth * 0.5f, size.height - outerGlowWidth * 0.5f),
            cornerRadius = CornerRadius(radiusDp, radiusDp),
            alpha = 0.26f * intensity,
            style = Stroke(width = outerGlowWidth),
        )

        drawRoundRect(
            brush = edgeBrush,
            topLeft = Offset(crispStrokeWidth * 0.5f, crispStrokeWidth * 0.5f),
            size = Size(size.width - crispStrokeWidth, size.height - crispStrokeWidth),
            cornerRadius = CornerRadius(radiusDp, radiusDp),
            alpha = 0.82f * intensity,
            style = Stroke(width = crispStrokeWidth),
        )
    }
}

/**
 * Full-screen ~2s cinematic intro transition played when switching between JARVIS and RAFEL.
 * Features shockwave energy rings, rotating sacred crest lines, radial light burst, and title reveal.
 */
@Composable
fun PersonaTransitionOverlay(
    transition: PersonaTransition?,
    onFinished: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (transition == null) return

    val progress = remember(transition.id) { Animatable(0f) }
    LaunchedEffect(transition.id) {
        progress.snapTo(0f)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 2_050, easing = FastOutSlowInEasing),
        )
        onFinished(transition.id)
    }

    val p = progress.value
    val enterAlpha = (p / 0.16f).coerceIn(0f, 1f)
    val exitAlpha = ((1f - p) / 0.20f).coerceIn(0f, 1f)
    val masterAlpha = minOf(enterAlpha, exitAlpha)

    val toRafel = transition.target == AssistantPersona.Rafel
    val primary = if (toRafel) Color(0xFFFFCA58) else Color(0xFF4CD3EE)
    val secondary = if (toRafel) Color(0xFFFF7EB6) else Color(0xFFB399FF)
    val spark = if (toRafel) Color(0xFFFFF1C9) else Color(0xFFE5FAFF)
    val title = if (toRafel) "RAFEL" else "JARVIS"
    val subtitle = if (toRafel) "Golden Companion · Online" else "Core System · Restored"

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("persona_transition_overlay")
            .graphicsLayer { alpha = masterAlpha }
            .background(Color(0xE806050B))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) { onFinished(transition.id) },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val c = Offset(size.width * 0.5f, size.height * 0.45f)
            val maxR = size.maxDimension * 0.65f

            // Ambient backdrop bloom
            drawCircle(
                brush = Brush.radialGradient(
                    0.0f to primary.copy(alpha = 0.34f),
                    0.45f to secondary.copy(alpha = 0.14f),
                    1.0f to Color.Transparent,
                    center = c,
                    radius = maxR * (0.55f + 0.45f * p),
                ),
                radius = maxR * (0.55f + 0.45f * p),
                center = c,
            )

            // Expanding dual shockwaves
            for (w in 0..1) {
                val wp = ((p * 1.45f) - w * 0.22f).coerceIn(0f, 1f)
                if (wp > 0f && wp < 1f) {
                    val rr = size.minDimension * (0.08f + wp * 0.85f)
                    drawCircle(
                        color = (if (w == 0) primary else secondary).copy(alpha = (1f - wp) * 0.72f),
                        radius = rr,
                        center = c,
                        style = Stroke(width = (5f - wp * 3.5f).dp.toPx()),
                    )
                }
            }

            // Rotating holographic crest rings
            val ringR = size.minDimension * 0.24f * (0.72f + 0.28f * sin(p * PI.toFloat()).coerceAtLeast(0.4f))
            rotate(degrees = p * 220f, pivot = c) {
                drawArc(
                    brush = Brush.sweepGradient(listOf(Color.Transparent, primary, spark, Color.Transparent), center = c),
                    startAngle = 0f,
                    sweepAngle = 260f,
                    useCenter = false,
                    topLeft = Offset(c.x - ringR, c.y - ringR),
                    size = Size(ringR * 2f, ringR * 2f),
                    style = Stroke(width = 3.2.dp.toPx(), cap = StrokeCap.Round),
                )
            }
            rotate(degrees = -p * 180f, pivot = c) {
                val innerR = ringR * 0.76f
                drawArc(
                    brush = Brush.sweepGradient(listOf(Color.Transparent, secondary, primary, Color.Transparent), center = c),
                    startAngle = 35f,
                    sweepAngle = 220f,
                    useCenter = false,
                    topLeft = Offset(c.x - innerR, c.y - innerR),
                    size = Size(innerR * 2f, innerR * 2f),
                    style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round),
                )
            }

            // Radial stardust burst rays
            for (i in 0 until 18) {
                val angle = (i / 18f) * FULL_TURN + p * 0.4f
                val dist = size.minDimension * (0.14f + p * (0.28f + (i % 3) * 0.08f))
                val len = size.minDimension * (0.04f + (1f - p) * 0.05f)
                val sx = c.x + cos(angle) * dist
                val sy = c.y + sin(angle) * dist
                drawLine(
                    color = (if (i % 2 == 0) spark else secondary).copy(alpha = (1f - p * 0.6f) * 0.75f),
                    start = Offset(sx, sy),
                    end = Offset(sx + cos(angle) * len, sy + sin(angle) * len),
                    strokeWidth = (if (i % 3 == 0) 2.4f else 1.4f).dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }
        }

        val textScale = 0.88f + 0.14f * ((p / 0.35f).coerceIn(0f, 1f))
        Column(
            modifier = Modifier
                .padding(top = 148.dp)
                .graphicsLayer {
                    scaleX = textScale
                    scaleY = textScale
                },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = title,
                color = spark,
                style = MaterialTheme.typography.displaySmall.copy(
                    fontSize = 36.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 7.sp,
                ),
            )
            Spacer(Modifier.height(10.dp))
            Box(
                modifier = Modifier
                    .background(primary.copy(alpha = 0.16f), RoundedCornerShape(50))
                    .border(0.9.dp, secondary.copy(alpha = 0.55f), RoundedCornerShape(50))
                    .padding(horizontal = 16.dp, vertical = 6.dp),
            ) {
                Text(
                    text = subtitle,
                    color = primary,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.8.sp,
                    ),
                )
            }
        }
    }
}
