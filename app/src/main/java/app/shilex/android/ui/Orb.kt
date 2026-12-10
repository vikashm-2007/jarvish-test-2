package app.shilex.android.ui

import android.graphics.ImageDecoder
import android.graphics.drawable.AnimatedImageDrawable
import android.view.MotionEvent
import android.widget.ImageView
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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import app.shilex.android.R
import app.shilex.android.assistant.Phase

private val JarvisGold = Color(0xFFFFB300)
private val JarvisHotGold = Color(0xFFFFE57F)
private val JarvisAmber = Color(0xFFFF7A00)

/**
 * JARVIS's holographic golden sphere powered by the animated hologram asset ([R.drawable.jarvis_orb]),
 * layered with a voice-reactive solar aura and outer HUD sweep arc for [phase] and voice [level].
 */
@Composable
fun Orb(phase: Phase, modifier: Modifier = Modifier, level: Float = 0f) {
    val context = LocalContext.current
    val darkTheme = isSystemInDarkTheme()

    val drawable = remember(context) {
        runCatching {
            val source = ImageDecoder.createSource(context.resources, R.drawable.jarvis_orb)
            ImageDecoder.decodeDrawable(source)
        }.getOrNull()
    }

    DisposableEffect(drawable) {
        val anim = drawable as? AnimatedImageDrawable
        anim?.repeatCount = AnimatedImageDrawable.REPEAT_INFINITE
        anim?.start()
        onDispose { anim?.stop() }
    }

    val energy by animateFloatAsState(
        targetValue = when (phase) {
            Phase.Off -> 0.25f
            Phase.Connecting -> 0.7f
            Phase.Listening -> 0.78f
            Phase.Speaking -> 1.0f
        },
        animationSpec = tween(500),
        label = "jarvis_orb_energy",
    )
    val voice by animateFloatAsState(
        targetValue = level.coerceIn(0f, 1f),
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "jarvis_orb_voice",
    )

    val sweepAngle = if (phase == Phase.Connecting) {
        rememberInfiniteTransition(label = "jarvis_connecting").animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(tween(1800, easing = LinearEasing), RepeatMode.Restart),
            label = "sweep",
        ).value
    } else {
        0f
    }

    val reactiveScale = 1f + 0.03f * energy + 0.08f * voice

    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center,
    ) {
        // Soft atmospheric golden aura + light-mode contrast lens + thinking ring
        Canvas(modifier = Modifier.fillMaxSize()) {
            val c = center
            val radius = size.minDimension * 0.48f
            if (!darkTheme) {
                drawCircle(
                    brush = Brush.radialGradient(
                        0.0f to Color(0xFF100A04).copy(alpha = 0.94f),
                        0.76f to Color(0xFF0A0805).copy(alpha = 0.86f),
                        0.95f to JarvisAmber.copy(alpha = 0.24f),
                        1.0f to Color.Transparent,
                        center = c,
                        radius = radius * 1.02f,
                    ),
                    radius = radius * 1.02f,
                    center = c,
                )
            }

            drawCircle(
                brush = Brush.radialGradient(
                    0.0f to JarvisHotGold.copy(alpha = 0.20f + 0.16f * energy + 0.18f * voice),
                    0.48f to JarvisGold.copy(alpha = 0.14f + 0.12f * energy),
                    0.82f to JarvisAmber.copy(alpha = 0.06f + 0.06f * voice),
                    1.0f to Color.Transparent,
                    center = c,
                    radius = radius * 1.06f,
                ),
                radius = radius * 1.06f,
                center = c,
            )

            if (phase == Phase.Connecting) {
                val ringR = radius * 0.96f
                rotate(sweepAngle, pivot = c) {
                    drawArc(
                        brush = Brush.sweepGradient(
                            0.0f to Color.Transparent,
                            0.45f to JarvisGold.copy(alpha = 0.85f),
                            0.72f to JarvisHotGold,
                            1.0f to Color.Transparent,
                            center = c,
                        ),
                        startAngle = 0f,
                        sweepAngle = 150f,
                        useCenter = false,
                        topLeft = Offset(c.x - ringR, c.y - ringR),
                        size = Size(ringR * 2, ringR * 2),
                        style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round),
                    )
                }
            }
        }

        if (drawable != null) {
            AndroidView(
                factory = { ctx ->
                    ImageView(ctx).apply {
                        scaleType = ImageView.ScaleType.FIT_CENTER
                        isClickable = false
                        isFocusable = false
                        setOnTouchListener { _, _: MotionEvent -> false }
                        setImageDrawable(drawable)
                        (drawable as? AnimatedImageDrawable)?.apply {
                            repeatCount = AnimatedImageDrawable.REPEAT_INFINITE
                            start()
                        }
                    }
                },
                update = { view ->
                    if (view.drawable !== drawable) {
                        view.setImageDrawable(drawable)
                    }
                    (view.drawable as? AnimatedImageDrawable)?.let { anim ->
                        if (!anim.isRunning) anim.start()
                    }
                },
                modifier = Modifier
                    .fillMaxSize(0.92f)
                    .graphicsLayer {
                        scaleX = reactiveScale
                        scaleY = reactiveScale
                        alpha = 0.86f + 0.14f * energy
                    },
            )
        }
    }
}
