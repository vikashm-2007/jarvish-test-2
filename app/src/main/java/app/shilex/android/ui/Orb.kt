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
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import app.shilex.android.R
import app.shilex.android.assistant.Phase
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

private const val TWO_PI = (2.0 * PI).toFloat()

private enum class BuddyIdleMood {
    CuriousSmile,
    HappyWave,
    LookAround,
    PeacefulRest,
    PlayfulWink,
    JoyfulLaugh,
}

private enum class BuddySpeakMood {
    CheerfulTalk,
    ExcitedWave,
    CuriousExplain,
    PlayfulWink,
    Empathetic,
}

private fun detectSpeakMood(hint: String?): BuddySpeakMood? {
    val text = hint?.trim()?.lowercase()?.takeIf { it.isNotEmpty() } ?: return null
    return when {
        listOf("sorry", "couldn't", "can't", "unable", "error", "failed", "problem", "wrong", "oops").any { text.contains(it) } ->
            BuddySpeakMood.Empathetic
        listOf("haha", "lol", "awesome", "great", "wonderful", "happy", "welcome", "done!", "perfect", "love", "yay", "nice!").any { text.contains(it) } ->
            BuddySpeakMood.ExcitedWave
        text.endsWith("?") || text.contains("hmm") || text.contains("would you like") ->
            BuddySpeakMood.CuriousExplain
        else -> null
    }
}

/**
 * JARVIS 3D pastel-lavender AI buddy:
 * - Two aligned 3D matte-clay poses (resting + joyful waving arm) with seamless pop transitions
 * - Big glossy Pixar eyes with internal lavender iris reflection, crisp catchlights, blinking,
 *   joyful ^ ^ squints, peaceful Zzz sleep lids, winks, conditional expressive eyebrows, and blush
 * - Floating heart & sparkle pops, live coral-tongue talking mouth, and squash-and-stretch bounce
 */
@Composable
fun Orb(
    phase: Phase,
    modifier: Modifier = Modifier,
    level: Float = 0f,
    emotionHint: String? = null,
) {
    val darkTheme = isSystemInDarkTheme()
    val bodyBitmap = ImageBitmap.imageResource(id = R.drawable.img_jarvis_buddy_body)
    val waveBitmap = ImageBitmap.imageResource(id = R.drawable.img_jarvis_buddy_wave)

    var idleMoodIdx by remember { mutableIntStateOf(0) }
    var speakMoodIdx by remember { mutableIntStateOf(0) }
    val blinkAnim = remember { Animatable(0f) }
    val popBounce = remember { Animatable(0f) }

    LaunchedEffect(phase) {
        popBounce.snapTo(-0.08f)
        popBounce.animateTo(
            targetValue = 0f,
            animationSpec = spring(dampingRatio = 0.42f, stiffness = Spring.StiffnessMediumLow),
        )
    }

    LaunchedEffect(phase) {
        while (true) {
            val waitMs = when (phase) {
                Phase.Off -> Random.nextLong(2100L, 4000L)
                Phase.Listening -> Random.nextLong(2700L, 4600L)
                Phase.Connecting -> Random.nextLong(1900L, 3200L)
                Phase.Speaking -> Random.nextLong(2000L, 3600L)
            }
            delay(waitMs)
            blinkAnim.animateTo(1f, tween(75, easing = FastOutSlowInEasing))
            blinkAnim.animateTo(0f, tween(110, easing = FastOutSlowInEasing))
            if ((phase == Phase.Off || phase == Phase.Speaking) && Random.nextFloat() < 0.28f) {
                delay(100L)
                blinkAnim.animateTo(1f, tween(68))
                blinkAnim.animateTo(0f, tween(95))
            }
        }
    }

    LaunchedEffect(phase) {
        if (phase != Phase.Off) {
            idleMoodIdx = 0
            return@LaunchedEffect
        }
        val sequence = listOf(
            BuddyIdleMood.CuriousSmile,
            BuddyIdleMood.HappyWave,
            BuddyIdleMood.LookAround,
            BuddyIdleMood.JoyfulLaugh,
            BuddyIdleMood.PeacefulRest,
            BuddyIdleMood.PlayfulWink,
        )
        var step = 0
        while (true) {
            idleMoodIdx = sequence[step % sequence.size].ordinal
            delay(if (step % 2 == 1) 2600L else 3200L)
            step++
        }
    }

    LaunchedEffect(phase) {
        if (phase != Phase.Speaking) {
            speakMoodIdx = 0
            return@LaunchedEffect
        }
        val sequence = listOf(
            BuddySpeakMood.CheerfulTalk,
            BuddySpeakMood.ExcitedWave,
            BuddySpeakMood.CuriousExplain,
            BuddySpeakMood.PlayfulWink,
        )
        var step = 0
        while (true) {
            speakMoodIdx = sequence[step % sequence.size].ordinal
            delay(Random.nextLong(1650L, 2400L))
            step++
        }
    }

    val idleMood = BuddyIdleMood.entries[idleMoodIdx]
    val speakMood = detectSpeakMood(emotionHint) ?: BuddySpeakMood.entries[speakMoodIdx]

    val infinite = rememberInfiniteTransition(label = "jarvis_buddy_clock")
    val cycle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 16_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "cycle",
    )
    val tau = cycle * TWO_PI

    val voice by animateFloatAsState(
        targetValue = level.coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = 0.48f, stiffness = Spring.StiffnessMedium),
        label = "orb_voice",
    )
    val speechCarrier = if (phase == Phase.Speaking) {
        (0.32f + 0.58f * abs(sin(tau * 15f) * cos(tau * 9f))).coerceIn(0.18f, 0.96f)
    } else {
        0f
    }
    val vocal = when (phase) {
        Phase.Speaking -> maxOf(voice, speechCarrier)
        Phase.Listening -> (0.15f + 0.85f * voice).coerceIn(0f, 1f)
        else -> 0f
    }

    val targetTilt = when (phase) {
        Phase.Off -> when (idleMood) {
            BuddyIdleMood.CuriousSmile -> -5f
            BuddyIdleMood.HappyWave -> 8f
            BuddyIdleMood.LookAround -> -8f
            BuddyIdleMood.PeacefulRest -> 4f
            BuddyIdleMood.PlayfulWink -> 8f
            BuddyIdleMood.JoyfulLaugh -> -6f
        }
        Phase.Listening -> -9f
        Phase.Connecting -> 8f
        Phase.Speaking -> when (speakMood) {
            BuddySpeakMood.ExcitedWave -> 7f + sin(tau * 8f) * 4f
            BuddySpeakMood.CuriousExplain -> -9f
            BuddySpeakMood.Empathetic -> -10f
            BuddySpeakMood.PlayfulWink -> 7f
            BuddySpeakMood.CheerfulTalk -> sin(tau * 6f) * 4.5f
        }
    }

    val targetGazeX = when (phase) {
        Phase.Off -> when (idleMood) {
            BuddyIdleMood.LookAround -> sin(tau * 2f) * 0.95f
            BuddyIdleMood.HappyWave -> 0.16f
            else -> 0f
        }
        Phase.Listening -> 0.14f
        Phase.Connecting -> 0.70f * cos(tau * 2f)
        Phase.Speaking -> when (speakMood) {
            BuddySpeakMood.CuriousExplain -> -0.58f
            BuddySpeakMood.Empathetic -> -0.25f
            else -> sin(tau * 3f) * 0.28f
        }
    }

    val targetGazeY = when (phase) {
        Phase.Off -> when (idleMood) {
            BuddyIdleMood.PeacefulRest -> 0.30f
            BuddyIdleMood.HappyWave, BuddyIdleMood.JoyfulLaugh -> -0.20f
            else -> 0f
        }
        Phase.Listening -> -0.16f
        Phase.Connecting -> -0.78f
        Phase.Speaking -> when (speakMood) {
            BuddySpeakMood.Empathetic -> 0.30f
            BuddySpeakMood.ExcitedWave -> -0.24f
            else -> -0.08f
        }
    }

    val targetSleepy = if (phase == Phase.Off && idleMood == BuddyIdleMood.PeacefulRest) 1f else 0f
    val targetWink = when {
        phase == Phase.Off && idleMood == BuddyIdleMood.PlayfulWink -> 1f
        phase == Phase.Speaking && speakMood == BuddySpeakMood.PlayfulWink -> 1f
        else -> 0f
    }
    val targetHappyEyes = when {
        phase == Phase.Off && idleMood == BuddyIdleMood.JoyfulLaugh -> 1f
        phase == Phase.Speaking && speakMood == BuddySpeakMood.ExcitedWave -> 0.85f
        else -> 0f
    }
    val targetWave = when {
        phase == Phase.Off && (idleMood == BuddyIdleMood.HappyWave || idleMood == BuddyIdleMood.JoyfulLaugh) -> 1f
        phase == Phase.Speaking && speakMood == BuddySpeakMood.ExcitedWave -> 1f
        else -> 0f
    }
    val targetBlush = when (phase) {
        Phase.Off -> when (idleMood) {
            BuddyIdleMood.HappyWave, BuddyIdleMood.PlayfulWink, BuddyIdleMood.PeacefulRest, BuddyIdleMood.JoyfulLaugh -> 0.92f
            else -> 0.48f
        }
        Phase.Listening -> 0.68f
        Phase.Connecting -> 0.22f
        Phase.Speaking -> if (speakMood == BuddySpeakMood.Empathetic) 0.30f else 0.92f
    }

    val tilt by animateFloatAsState(targetTilt, spring(0.65f, Spring.StiffnessLow), label = "tilt")
    val gazeX by animateFloatAsState(targetGazeX, spring(0.70f, Spring.StiffnessLow), label = "gazeX")
    val gazeY by animateFloatAsState(targetGazeY, spring(0.70f, Spring.StiffnessLow), label = "gazeY")
    val sleepy by animateFloatAsState(targetSleepy, tween(420), label = "sleepy")
    val wink by animateFloatAsState(targetWink, tween(280), label = "wink")
    val happyEyes by animateFloatAsState(targetHappyEyes, tween(300), label = "happyEyes")
    val wave by animateFloatAsState(targetWave, tween(240, easing = FastOutSlowInEasing), label = "wave")
    val thinkMix by animateFloatAsState(if (phase == Phase.Connecting) 1f else 0f, tween(340), label = "think")
    val listenMix by animateFloatAsState(if (phase == Phase.Listening) 1f else 0f, tween(340), label = "listen")
    val speakMix by animateFloatAsState(if (phase == Phase.Speaking) 1f else 0f, tween(240), label = "speak")
    val empatheticMix by animateFloatAsState(
        if (phase == Phase.Speaking && speakMood == BuddySpeakMood.Empathetic) 1f else 0f,
        tween(340),
        label = "empathetic",
    )
    val curiousExplainMix by animateFloatAsState(
        if (phase == Phase.Speaking && speakMood == BuddySpeakMood.CuriousExplain) 1f else 0f,
        tween(320),
        label = "curiousExplain",
    )
    val blush by animateFloatAsState(targetBlush, tween(360), label = "blush")

    val mouthPath = remember { Path() }
    val tongueClip = remember { Path() }
    val eyeArcPath = remember { Path() }
    val browPath = remember { Path() }
    val propPath = remember { Path() }

    Canvas(modifier = modifier) {
        val minDim = size.minDimension
        if (minDim <= 2f) return@Canvas

        val floatWave = sin(tau * 4f)
        val waveHop = -sin(wave * PI.toFloat()) * minDim * 0.022f
        val waveWiggle = sin(tau * 14f) * 2.8f * wave
        val hoverOffset = floatWave * minDim * 0.024f - speakMix * vocal * minDim * 0.016f + waveHop
        val pop = popBounce.value
        val stretchY = 1f + pop + 0.018f * floatWave + 0.042f * vocal * speakMix + 0.024f * listenMix
        val stretchX = 1f - pop * 0.6f - 0.010f * floatWave - 0.016f * vocal * speakMix + 0.024f * listenMix

        val side = minDim * 0.90f
        val halfSide = side * 0.5f
        val c = Offset(center.x, center.y - minDim * 0.025f + hoverOffset)

        val darkFeature = Color(0xFF281921)
        val browColor = Color(0xFF3E2634)
        val tonguePink = Color(0xFFFF7A8C)
        val blushPink = Color(0xFFFF88B5)
        val auraTint = when {
            listenMix > 0.3f -> lerp(Color(0xFFA98CFF), Color(0xFF4CD3EE), listenMix * 0.78f)
            thinkMix > 0.3f -> lerp(Color(0xFFA98CFF), Color(0xFFFFB454), thinkMix * 0.65f)
            empatheticMix > 0.3f -> Color(0xFF8E9CFF)
            else -> Color(0xFFB399FF)
        }

        // 1. Soft Ambient Rim Aura behind the buddy silhouette
        if (darkTheme) {
            val auraR = side * (0.60f + 0.06f * vocal)
            drawCircle(
                brush = Brush.radialGradient(
                    0.0f to auraTint.copy(alpha = 0.42f + 0.18f * speakMix + 0.22f * listenMix),
                    0.50f to auraTint.copy(alpha = 0.18f + 0.10f * vocal),
                    1.0f to Color.Transparent,
                    center = c,
                    radius = auraR,
                ),
                radius = auraR,
                center = c,
            )
        }

        // Voice-reactive soundwave ripples when Listening or Speaking
        if (vocal > 0.08f && (listenMix > 0.05f || speakMix > 0.05f)) {
            for (k in 0..1) {
                val rp = (cycle * 8f + k * 0.5f) % 1f
                val rippleR = side * (0.40f + rp * (0.14f + 0.05f * vocal))
                val rippleAlpha = (1f - rp) * (1f - rp) * (0.46f * vocal)
                drawCircle(
                    color = auraTint.copy(alpha = rippleAlpha),
                    radius = rippleR,
                    center = c,
                    style = Stroke(width = side * 0.008f * (1f - rp * 0.4f)),
                )
            }
        }

        // 2. Soft Ground Shadow + subtle purple reflection tint
        val shadowScale = 1f - (floatWave * 0.08f + abs(waveHop / minDim) * 0.5f)
        val shadowY = center.y + side * 0.405f
        val shadowW = side * 0.48f * shadowScale
        val shadowH = side * 0.092f * shadowScale
        drawOval(
            brush = Brush.radialGradient(
                0.0f to if (darkTheme) Color(0x552E1E55) else Color(0x2C3F2D66),
                0.65f to if (darkTheme) Color(0x22100B22) else Color(0x103F2D66),
                1.0f to Color.Transparent,
                center = Offset(center.x, shadowY),
                radius = shadowW * 0.55f,
            ),
            topLeft = Offset(center.x - shadowW * 0.5f, shadowY - shadowH * 0.5f),
            size = Size(shadowW, shadowH),
        )

        // 3. Whole-Character Transform (Crossfaded 3D Body Poses + Live Animated Face)
        rotate(degrees = tilt + waveWiggle, pivot = c) {
            scale(scaleX = stretchX, scaleY = stretchY, pivot = c) {
                val dstLeft = (c.x - halfSide).roundToInt()
                val dstTop = (c.y - halfSide).roundToInt()
                val dstDim = side.roundToInt()
                val dstOffset = IntOffset(dstLeft, dstTop)
                val dstSize = IntSize(dstDim, dstDim)

                val restAlpha = (1f - ((wave - 0.5f) * 2f).coerceIn(0f, 1f))
                if (restAlpha > 0.01f) {
                    drawImage(
                        image = bodyBitmap,
                        dstOffset = dstOffset,
                        dstSize = dstSize,
                        alpha = restAlpha,
                    )
                }
                if (wave > 0.01f) {
                    drawImage(
                        image = waveBitmap,
                        dstOffset = dstOffset,
                        dstSize = dstSize,
                        alpha = wave.coerceIn(0f, 1f),
                    )
                }

                // Calibrated Pixar kawaii face cluster
                val faceCenter = Offset(
                    c.x + gazeX * side * 0.048f,
                    c.y - side * 0.048f + gazeY * side * 0.036f,
                )
                val eyeSpacing = side * 0.122f * (1f - abs(gazeX) * 0.06f)
                val eyeRx = side * 0.054f
                val eyeRy = side * 0.066f
                val blink = blinkAnim.value

                // Rosy cheek blush
                if (blush > 0.04f) {
                    val blushY = faceCenter.y + side * 0.062f
                    val blushW = side * 0.078f
                    val blushH = side * 0.042f
                    for (sideDir in listOf(-1f, 1f)) {
                        val bx = faceCenter.x + sideDir * (eyeSpacing * 1.24f)
                        drawOval(
                            brush = Brush.radialGradient(
                                0.0f to blushPink.copy(alpha = 0.48f * blush),
                                1.0f to Color.Transparent,
                                center = Offset(bx, blushY),
                                radius = blushW * 0.72f,
                            ),
                            topLeft = Offset(bx - blushW * 0.5f, blushY - blushH * 0.5f),
                            size = Size(blushW, blushH),
                        )
                    }
                }

                val leftScale = (1f - gazeX * 0.08f).coerceIn(0.88f, 1.08f)
                val rightScale = (1f + gazeX * 0.08f).coerceIn(0.88f, 1.08f)

                // Conditional Expressive Eyebrows (only shown softly during Thinking / Empathetic / CuriousExplain)
                val browVisibility = maxOf(thinkMix, empatheticMix, curiousExplainMix).coerceIn(0f, 1f)
                if (browVisibility > 0.05f) {
                    val browOffsetY = eyeRy * 1.28f
                    val browTiltBase = empatheticMix * -18f
                    drawBuddyBrow(
                        path = browPath,
                        center = Offset(faceCenter.x - eyeSpacing, faceCenter.y - browOffsetY),
                        width = eyeRx * 1.25f * leftScale,
                        arch = 0.25f - empatheticMix * 0.15f,
                        angleDeg = browTiltBase + (thinkMix + curiousExplainMix) * -8f,
                        strokeW = side * 0.010f,
                        color = browColor.copy(alpha = 0.82f * browVisibility),
                    )
                    drawBuddyBrow(
                        path = browPath,
                        center = Offset(
                            faceCenter.x + eyeSpacing,
                            faceCenter.y - browOffsetY - (thinkMix + curiousExplainMix) * eyeRy * 0.22f,
                        ),
                        width = eyeRx * 1.25f * rightScale,
                        arch = 0.30f + (thinkMix + curiousExplainMix) * 0.38f,
                        angleDeg = -browTiltBase + (thinkMix + curiousExplainMix) * 10f,
                        strokeW = side * 0.010f,
                        color = browColor.copy(alpha = 0.82f * browVisibility),
                    )
                }

                // Left Eye
                drawBuddyEye(
                    arcPath = eyeArcPath,
                    center = Offset(faceCenter.x - eyeSpacing, faceCenter.y),
                    rx = eyeRx * leftScale,
                    ry = eyeRy * leftScale,
                    blink = blink,
                    sleepy = sleepy,
                    wink = 0f,
                    happyArc = happyEyes,
                    squint = thinkMix * 0.34f + empatheticMix * 0.24f,
                    excitedBoost = wave * 0.06f + speakMix * vocal * 0.05f,
                    darkColor = darkFeature,
                    gazeX = gazeX,
                    gazeY = gazeY,
                )

                // Right Eye
                drawBuddyEye(
                    arcPath = eyeArcPath,
                    center = Offset(faceCenter.x + eyeSpacing, faceCenter.y),
                    rx = eyeRx * rightScale,
                    ry = eyeRy * rightScale,
                    blink = blink,
                    sleepy = sleepy,
                    wink = wink,
                    happyArc = happyEyes,
                    squint = empatheticMix * 0.24f,
                    excitedBoost = wave * 0.06f + speakMix * vocal * 0.05f,
                    darkColor = darkFeature,
                    gazeX = gazeX,
                    gazeY = gazeY,
                )

                // Mouth: Voice-reactive coral-tongue D-mouth when Speaking / Waving, else sweet smile
                val mouthCenter = Offset(faceCenter.x, faceCenter.y + side * 0.044f)
                val happyOpen = maxOf(wave, happyEyes) * 0.88f
                val talkOpen = speakMix * (0.18f + 0.82f * vocal)
                val openMouthAmt = maxOf(talkOpen, happyOpen) * (1f - sleepy * 0.85f)

                if (openMouthAmt > 0.12f) {
                    val mw = side * (0.084f + 0.036f * openMouthAmt) * (1f - 0.24f * empatheticMix)
                    val mh = side * (0.026f + 0.056f * openMouthAmt) * (1f - 0.36f * empatheticMix)
                    val halfW = mw * 0.5f

                    mouthPath.rewind()
                    mouthPath.moveTo(mouthCenter.x - halfW, mouthCenter.y - mh * 0.15f)
                    mouthPath.quadraticTo(
                        mouthCenter.x,
                        mouthCenter.y + mh * 0.06f,
                        mouthCenter.x + halfW,
                        mouthCenter.y - mh * 0.15f,
                    )
                    mouthPath.quadraticTo(
                        mouthCenter.x,
                        mouthCenter.y + mh * 1.10f,
                        mouthCenter.x - halfW,
                        mouthCenter.y - mh * 0.15f,
                    )
                    mouthPath.close()

                    drawPath(path = mouthPath, color = darkFeature)
                    drawPath(
                        path = mouthPath,
                        color = darkFeature,
                        style = Stroke(width = side * 0.008f, join = StrokeJoin.Round, cap = StrokeCap.Round),
                    )

                    tongueClip.rewind()
                    tongueClip.addPath(mouthPath)
                    clipPath(tongueClip) {
                        drawOval(
                            color = tonguePink,
                            topLeft = Offset(mouthCenter.x - mw * 0.34f, mouthCenter.y + mh * 0.26f),
                            size = Size(mw * 0.68f, mh * 0.64f),
                        )
                        drawOval(
                            color = Color.White.copy(alpha = 0.28f),
                            topLeft = Offset(mouthCenter.x - mw * 0.16f, mouthCenter.y + mh * 0.34f),
                            size = Size(mw * 0.26f, mh * 0.18f),
                        )
                    }
                } else {
                    val sw = side * 0.044f
                    val drop = side * (0.028f * (1f - empatheticMix * 0.85f))
                    mouthPath.rewind()
                    mouthPath.moveTo(mouthCenter.x - sw, mouthCenter.y - drop * 0.25f)
                    mouthPath.quadraticTo(
                        mouthCenter.x,
                        mouthCenter.y + drop,
                        mouthCenter.x + sw,
                        mouthCenter.y - drop * 0.25f,
                    )
                    drawPath(
                        path = mouthPath,
                        color = darkFeature,
                        style = Stroke(width = side * 0.017f, cap = StrokeCap.Round),
                    )
                }

                // Joyful action motion lines + floating heart pop beside raised waving hand
                if (wave > 0.35f) {
                    val sparkPulse = 0.80f + 0.20f * sin(tau * 18f)
                    val sparkColor = Color(0xFFBBA6FF).copy(alpha = 0.92f * wave)
                    val p0 = Offset(c.x + side * 0.40f, c.y - side * 0.12f)
                    drawLine(
                        color = sparkColor,
                        start = Offset(p0.x, p0.y),
                        end = Offset(p0.x + side * 0.048f * sparkPulse, p0.y - side * 0.070f * sparkPulse),
                        strokeWidth = side * 0.015f,
                        cap = StrokeCap.Round,
                    )
                    drawLine(
                        color = sparkColor,
                        start = Offset(p0.x + side * 0.025f, p0.y + side * 0.036f),
                        end = Offset(p0.x + side * 0.088f * sparkPulse, p0.y + side * 0.008f * sparkPulse),
                        strokeWidth = side * 0.015f,
                        cap = StrokeCap.Round,
                    )
                }
            }
        }

        // Floating Mini Heart prop during Joyful / Wink / Excited moods
        val heartMix = maxOf(happyEyes, wink * 0.85f, wave * 0.75f).coerceIn(0f, 1f)
        if (heartMix > 0.35f) {
            val hProg = (cycle * 6f) % 1f
            val hAlpha = sin(hProg * PI.toFloat()).coerceIn(0f, 1f) * heartMix
            val hCenter = Offset(
                c.x - side * 0.34f - sin(tau * 6f) * side * 0.02f,
                c.y - side * (0.24f + hProg * 0.14f),
            )
            drawMiniHeart(
                path = propPath,
                center = hCenter,
                size = side * (0.042f + 0.014f * sin(hProg * PI.toFloat())),
                color = blushPink.copy(alpha = hAlpha.coerceIn(0f, 0.95f)),
            )
        }

        // Animated Floating "Zzz" during PeacefulRest
        if (sleepy > 0.35f) {
            for (zIdx in 0..2) {
                val zp = (cycle * 4f + zIdx * 0.33f) % 1f
                val zAlpha = sin(zp * PI.toFloat()).coerceIn(0f, 1f) * sleepy
                val zCenter = Offset(
                    c.x + side * (0.24f + zp * 0.14f),
                    c.y - side * (0.24f + zp * 0.20f),
                )
                drawSleepyZ(
                    path = propPath,
                    center = zCenter,
                    size = side * (0.028f + zp * 0.022f),
                    strokeW = side * 0.009f,
                    color = Color(0xFFD7C8FF).copy(alpha = zAlpha.coerceIn(0f, 0.95f)),
                )
            }
        }

        // Animated 3-dot thought bubble when Connecting
        if (thinkMix > 0.05f) {
            for (dIdx in 0..2) {
                val dotPhase = sin(tau * 10f - dIdx * 0.9f) * 0.5f + 0.5f
                val dotR = side * (0.011f + 0.007f * dotPhase)
                val dotPos = Offset(
                    c.x + side * (0.26f + dIdx * 0.055f),
                    c.y - side * (0.34f + 0.024f * dIdx) - dotPhase * side * 0.022f,
                )
                drawCircle(
                    color = Color(0xFFFFB454).copy(alpha = (0.45f + 0.55f * dotPhase) * thinkMix),
                    radius = dotR,
                    center = dotPos,
                )
            }
        }
    }
}

private fun DrawScope.drawMiniHeart(
    path: Path,
    center: Offset,
    size: Float,
    color: Color,
) {
    path.rewind()
    val w = size * 0.55f
    val h = size * 0.52f
    path.moveTo(center.x, center.y + h * 0.85f)
    path.cubicTo(
        center.x - w * 1.4f, center.y + h * 0.1f,
        center.x - w * 1.1f, center.y - h * 0.95f,
        center.x, center.y - h * 0.30f,
    )
    path.cubicTo(
        center.x + w * 1.1f, center.y - h * 0.95f,
        center.x + w * 1.4f, center.y + h * 0.1f,
        center.x, center.y + h * 0.85f,
    )
    path.close()
    drawPath(path = path, color = color)
}

private fun DrawScope.drawSleepyZ(
    path: Path,
    center: Offset,
    size: Float,
    strokeW: Float,
    color: Color,
) {
    path.rewind()
    val hw = size * 0.45f
    val hh = size * 0.5f
    path.moveTo(center.x - hw, center.y - hh)
    path.lineTo(center.x + hw, center.y - hh)
    path.lineTo(center.x - hw, center.y + hh)
    path.lineTo(center.x + hw, center.y + hh)
    drawPath(
        path = path,
        color = color,
        style = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round),
    )
}

private fun DrawScope.drawBuddyBrow(
    path: Path,
    center: Offset,
    width: Float,
    arch: Float,
    angleDeg: Float,
    strokeW: Float,
    color: Color,
) {
    path.rewind()
    val hw = width * 0.5f
    val lift = width * 0.28f * arch
    path.moveTo(center.x - hw, center.y + lift * 0.25f)
    path.quadraticTo(center.x, center.y - lift, center.x + hw, center.y + lift * 0.25f)
    rotate(degrees = angleDeg, pivot = center) {
        drawPath(
            path = path,
            color = color,
            style = Stroke(width = strokeW, cap = StrokeCap.Round),
        )
    }
}

private fun DrawScope.drawBuddyEye(
    arcPath: Path,
    center: Offset,
    rx: Float,
    ry: Float,
    blink: Float,
    sleepy: Float,
    wink: Float,
    happyArc: Float,
    squint: Float,
    excitedBoost: Float,
    darkColor: Color,
    gazeX: Float,
    gazeY: Float,
) {
    val closedAmt = maxOf(blink, sleepy, wink, happyArc).coerceIn(0f, 1f)
    if (closedAmt > 0.55f) {
        arcPath.rewind()
        val span = rx * 1.02f
        val isUpward = happyArc > 0.55f || wink > 0.5f
        val bend = if (isUpward) -ry * 0.44f else ry * 0.34f
        arcPath.moveTo(center.x - span, center.y + bend * 0.12f)
        arcPath.quadraticTo(center.x, center.y + bend, center.x + span, center.y + bend * 0.12f)
        drawPath(
            path = arcPath,
            color = darkColor,
            style = Stroke(width = rx * 0.34f, cap = StrokeCap.Round),
        )
        return
    }

    val openScale = ((1f - closedAmt * 1.4f) * (1f - squint * 0.45f) * (1f + excitedBoost)).coerceIn(0.18f, 1.18f)
    val curRx = rx * (1f - abs(gazeX) * 0.10f)
    val curRy = ry * openScale

    drawOval(
        brush = Brush.radialGradient(
            0.0f to Color(0xFF47313B),
            0.58f to darkColor,
            1.0f to Color(0xFF180E14),
            center = Offset(center.x + curRx * 0.22f, center.y - curRy * 0.24f),
            radius = maxOf(curRx, curRy) * 1.3f,
        ),
        topLeft = Offset(center.x - curRx, center.y - curRy),
        size = Size(curRx * 2f, curRy * 2f),
    )

    if (openScale > 0.45f) {
        drawOval(
            brush = Brush.radialGradient(
                0.0f to Color(0x558B6EC9),
                1.0f to Color.Transparent,
                center = Offset(center.x - curRx * 0.22f, center.y + curRy * 0.46f),
                radius = curRx * 0.65f,
            ),
            topLeft = Offset(center.x - curRx * 0.72f, center.y + curRy * 0.15f),
            size = Size(curRx * 1.05f, curRy * 0.62f),
        )
    }

    if (openScale > 0.35f) {
        val glintR = curRx * (0.33f + excitedBoost * 0.12f)
        val glintPos = Offset(
            center.x + curRx * 0.32f + gazeX * curRx * 0.14f,
            center.y - curRy * 0.32f + gazeY * curRy * 0.12f,
        )
        drawCircle(color = Color.White, radius = glintR, center = glintPos)

        if (openScale > 0.80f) {
            drawCircle(
                color = Color.White.copy(alpha = 0.76f),
                radius = glintR * 0.34f,
                center = Offset(center.x - curRx * 0.34f, center.y + curRy * 0.34f),
            )
        }
    }
}
