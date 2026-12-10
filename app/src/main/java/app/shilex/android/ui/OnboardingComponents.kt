package app.shilex.android.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.shilex.android.R
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

// ============================================================================
// Futuristic JARVIS Onboarding Palette & Typography
// ============================================================================
internal object HudPalette {
    val Void = Color(0xFF04070F)
    val DeepSpace = Color(0xFF070C18)
    val GlassBase = Color(0xFF0B1324)
    val GlassElevated = Color(0xFF101B31)
    val InputRecessed = Color(0xFF060A14)

    val Cyan = Color(0xFF38E4FF)
    val ElectricBlue = Color(0xFF3B82F6)
    val Emerald = Color(0xFF2EE59D)
    val Amber = Color(0xFFFFB547)
    val Coral = Color(0xFFFF6B7A)
    val Violet = Color(0xFF9B8AFB)

    val TextPrimary = Color(0xFFF1F5FA)
    val TextSecondary = Color(0xFF93A4BE)
    val TextMuted = Color(0xFF64748B)
    val Hairline = Color(0xFF1A2740)
    val HairlineBright = Color(0xFF284266)
}

internal val SpaceGroteskFont = FontFamily(
    Font(R.font.space_grotesk, FontWeight.Normal),
    Font(R.font.space_grotesk, FontWeight.Medium),
    Font(R.font.space_grotesk, FontWeight.SemiBold),
    Font(R.font.space_grotesk, FontWeight.Bold),
)

internal val JetBrainsMonoFont = FontFamily(
    Font(R.font.jetbrains_mono, FontWeight.Normal),
    Font(R.font.jetbrains_mono, FontWeight.Medium),
    Font(R.font.jetbrains_mono, FontWeight.SemiBold),
    Font(R.font.jetbrains_mono, FontWeight.Bold),
)

private val JarvisOnboardingDarkScheme = darkColorScheme(
    primary = HudPalette.Cyan,
    onPrimary = Color(0xFF001F29),
    primaryContainer = Color(0xFF0C2D3D),
    onPrimaryContainer = Color(0xFFC2F5FF),
    secondary = HudPalette.ElectricBlue,
    onSecondary = Color.White,
    tertiary = HudPalette.Amber,
    background = HudPalette.Void,
    onBackground = HudPalette.TextPrimary,
    surface = HudPalette.DeepSpace,
    onSurface = HudPalette.TextPrimary,
    surfaceVariant = HudPalette.GlassBase,
    onSurfaceVariant = HudPalette.TextSecondary,
    surfaceContainer = HudPalette.GlassElevated,
    outline = HudPalette.HairlineBright,
    outlineVariant = HudPalette.Hairline,
    error = HudPalette.Coral,
)

private val JarvisOnboardingTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = SpaceGroteskFont,
        fontSize = 30.sp,
        lineHeight = 36.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.6).sp,
    ),
    headlineSmall = TextStyle(
        fontFamily = SpaceGroteskFont,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.4).sp,
    ),
    titleLarge = TextStyle(
        fontFamily = SpaceGroteskFont,
        fontSize = 19.sp,
        lineHeight = 25.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.2).sp,
    ),
    titleMedium = TextStyle(
        fontFamily = SpaceGroteskFont,
        fontSize = 15.sp,
        lineHeight = 21.sp,
        fontWeight = FontWeight.SemiBold,
    ),
    titleSmall = TextStyle(
        fontFamily = JetBrainsMonoFont,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 1.0.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = SpaceGroteskFont,
        fontSize = 15.sp,
        lineHeight = 22.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = SpaceGroteskFont,
        fontSize = 13.5.sp,
        lineHeight = 19.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = SpaceGroteskFont,
        fontSize = 12.sp,
        lineHeight = 17.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = SpaceGroteskFont,
        fontSize = 14.sp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.SemiBold,
    ),
    labelMedium = TextStyle(
        fontFamily = JetBrainsMonoFont,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.4.sp,
    ),
)

/** Forces crisp futuristic dark theme across all onboarding widgets (even on Light-mode phones). */
@Composable
internal fun JarvisOnboardingTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = JarvisOnboardingDarkScheme,
        typography = JarvisOnboardingTypography,
        content = {
            Surface(
                color = HudPalette.Void,
                contentColor = HudPalette.TextPrimary,
                modifier = Modifier.fillMaxSize(),
                content = content,
            )
        },
    )
}

/** Atmospheric backdrop with top-center cyan/blue radial aura and ultra-subtle HUD grid. */
internal fun Modifier.hudAtmosphere(): Modifier = this.drawBehind {
    drawRect(
        Brush.verticalGradient(
            colors = listOf(HudPalette.DeepSpace, HudPalette.Void, Color(0xFF03060C)),
        ),
    )
    // Primary top-center aura
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                HudPalette.Cyan.copy(alpha = 0.14f),
                HudPalette.ElectricBlue.copy(alpha = 0.06f),
                Color.Transparent,
            ),
            center = Offset(size.width * 0.5f, size.height * 0.14f),
            radius = size.width * 0.85f,
        ),
        radius = size.width * 0.85f,
        center = Offset(size.width * 0.5f, size.height * 0.14f),
    )
    // Secondary lower-right subtle ambient glow
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                HudPalette.Violet.copy(alpha = 0.07f),
                Color.Transparent,
            ),
            center = Offset(size.width * 0.92f, size.height * 0.72f),
            radius = size.width * 0.65f,
        ),
        radius = size.width * 0.65f,
        center = Offset(size.width * 0.92f, size.height * 0.72f),
    )
    // Subtle dot matrix for futuristic HUD depth
    val step = 28.dp.toPx()
    val dotRadius = 0.9.dp.toPx()
    val dotColor = HudPalette.Cyan.copy(alpha = 0.045f)
    var y = step * 0.5f
    while (y < size.height * 0.55f) {
        var x = step * 0.5f
        while (x < size.width) {
            drawCircle(color = dotColor, radius = dotRadius, center = Offset(x, y))
            x += step
        }
        y += step
    }
}

/** Frosted futuristic glass card with specular top-edge border sheen. */
@Composable
internal fun HudGlassCard(
    modifier: Modifier = Modifier,
    accent: Color = HudPalette.Cyan,
    highlighted: Boolean = false,
    cornerRadius: Dp = 20.dp,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(cornerRadius)
    val borderBrush = Brush.verticalGradient(
        colors = if (highlighted) {
            listOf(accent.copy(alpha = 0.55f), accent.copy(alpha = 0.16f))
        } else {
            listOf(HudPalette.HairlineBright.copy(alpha = 0.75f), HudPalette.Hairline.copy(alpha = 0.45f))
        },
    )
    val fillBrush = Brush.verticalGradient(
        colors = if (highlighted) {
            listOf(HudPalette.GlassElevated.copy(alpha = 0.94f), HudPalette.GlassBase.copy(alpha = 0.96f))
        } else {
            listOf(HudPalette.GlassBase.copy(alpha = 0.88f), Color(0xFF080E1B).copy(alpha = 0.94f))
        },
    )
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(fillBrush, shape)
            .border(width = 1.dp, brush = borderBrush, shape = shape)
            .padding(contentPadding),
        content = content,
    )
}

/** Crisp compact monospace status chip (never clips or wraps awkwardly). */
@Composable
internal fun HudStatusBadge(
    text: String,
    color: Color,
    modifier: Modifier = Modifier,
    showDot: Boolean = true,
) {
    Row(
        modifier = modifier
            .background(color.copy(alpha = 0.12f), RoundedCornerShape(50))
            .border(1.dp, color.copy(alpha = 0.34f), RoundedCornerShape(50))
            .padding(horizontal = 9.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        if (showDot) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .background(color, CircleShape),
            )
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = color,
            maxLines = 1,
        )
    }
}

/** Rotating holographic JARVIS radar rings framed behind the live Orb. */
@Composable
internal fun HudOrbStage(
    active: Boolean,
    modifier: Modifier = Modifier,
    orbContent: @Composable () -> Unit,
) {
    val transition = rememberInfiniteTransition(label = "hud_rings")
    val slowSpin by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(24_000, easing = LinearEasing), RepeatMode.Restart),
        label = "slow_spin",
    )
    val counterSpin by transition.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(tween(18_000, easing = LinearEasing), RepeatMode.Restart),
        label = "counter_spin",
    )
    val ringColor = if (active) HudPalette.Emerald else HudPalette.Cyan

    Box(
        modifier = modifier.size(196.dp),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val c = center
            val outerR = size.minDimension * 0.48f
            val midR = size.minDimension * 0.41f
            val innerR = size.minDimension * 0.35f

            // Ambient radial halo
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(ringColor.copy(alpha = 0.22f), Color.Transparent),
                    center = c,
                    radius = outerR * 1.12f,
                ),
                radius = outerR * 1.12f,
                center = c,
            )

            // Outer dashed telemetry ring
            rotate(slowSpin, pivot = c) {
                drawCircle(
                    color = ringColor.copy(alpha = 0.22f),
                    radius = outerR,
                    center = c,
                    style = Stroke(
                        width = 1.2.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f), 0f),
                    ),
                )
                // Two bright glowing sweep arcs
                drawArc(
                    brush = Brush.sweepGradient(
                        0.0f to Color.Transparent,
                        0.2f to ringColor.copy(alpha = 0.85f),
                        0.32f to Color.Transparent,
                    ),
                    startAngle = 0f,
                    sweepAngle = 110f,
                    useCenter = false,
                    topLeft = Offset(c.x - outerR, c.y - outerR),
                    size = Size(outerR * 2, outerR * 2),
                    style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round),
                )
                drawArc(
                    brush = Brush.sweepGradient(
                        0.5f to Color.Transparent,
                        0.7f to HudPalette.ElectricBlue.copy(alpha = 0.75f),
                        0.82f to Color.Transparent,
                    ),
                    startAngle = 180f,
                    sweepAngle = 100f,
                    useCenter = false,
                    topLeft = Offset(c.x - outerR, c.y - outerR),
                    size = Size(outerR * 2, outerR * 2),
                    style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round),
                )
            }

            // Counter-rotating mid compass ticks
            rotate(counterSpin, pivot = c) {
                for (i in 0 until 24) {
                    val deg = i * 15f
                    val rad = deg * PI.toFloat() / 180f
                    val tickLen = if (i % 6 == 0) 6.dp.toPx() else 3.dp.toPx()
                    val alpha = if (i % 6 == 0) 0.55f else 0.20f
                    val start = Offset(c.x + (midR - tickLen) * cos(rad), c.y + (midR - tickLen) * sin(rad))
                    val end = Offset(c.x + midR * cos(rad), c.y + midR * sin(rad))
                    drawLine(
                        color = ringColor.copy(alpha = alpha),
                        start = start,
                        end = end,
                        strokeWidth = 1.2.dp.toPx(),
                        cap = StrokeCap.Round,
                    )
                }
            }

            // Subtle inner framing ring
            drawCircle(
                color = ringColor.copy(alpha = 0.14f),
                radius = innerR,
                center = c,
                style = Stroke(width = 1.dp.toPx()),
            )
        }
        orbContent()
    }
}

/** Circular HUD Readiness Ring Gauge (used on Page 2 Permissions & Page 3 System Setup). */
@Composable
internal fun HudReadinessGauge(
    readyCount: Int,
    totalCount: Int,
    accent: Color = HudPalette.Cyan,
    modifier: Modifier = Modifier,
) {
    val targetFraction = if (totalCount > 0) (readyCount.toFloat() / totalCount.toFloat()).coerceIn(0f, 1f) else 0f
    val progress by animateFloatAsState(targetFraction, tween(500), label = "hud_gauge")
    val complete = totalCount > 0 && readyCount >= totalCount
    val ringAccent = if (complete) HudPalette.Emerald else accent

    Box(
        modifier = modifier.size(66.dp),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = 5.dp.toPx()
            val inset = strokePx / 2f + 2.dp.toPx()
            val arcSize = Size(size.width - inset * 2, size.height - inset * 2)
            val topLeft = Offset(inset, inset)

            // Track
            drawArc(
                color = HudPalette.HairlineBright.copy(alpha = 0.55f),
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round),
            )
            // Soft outer glow behind progress arc
            if (progress > 0f) {
                drawArc(
                    color = ringAccent.copy(alpha = 0.24f),
                    startAngle = -90f,
                    sweepAngle = 360f * progress,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx * 2.1f, cap = StrokeCap.Round),
                )
                drawArc(
                    brush = Brush.sweepGradient(
                        0f to ringAccent,
                        0.5f to HudPalette.ElectricBlue,
                        1f to ringAccent,
                    ),
                    startAngle = -90f,
                    sweepAngle = 360f * progress,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round),
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "$readyCount/$totalCount",
                style = MaterialTheme.typography.labelLarge.copy(
                    fontFamily = JetBrainsMonoFont,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                ),
                color = HudPalette.TextPrimary,
            )
            Text(
                text = if (complete) "READY" else "SET",
                style = MaterialTheme.typography.labelMedium.copy(fontSize = 9.sp, letterSpacing = 0.8.sp),
                color = ringAccent,
            )
        }
    }
}

/** Primary glowing cyan→electric-blue futuristic CTA button. */
@Composable
internal fun HudPrimaryButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    height: Dp = 52.dp,
    accentStart: Color = HudPalette.Cyan,
    accentEnd: Color = Color(0xFF22A7F0),
    content: @Composable () -> Unit,
) {
    val shape = RoundedCornerShape(15.dp)
    val bgBrush = if (enabled) {
        Brush.horizontalGradient(listOf(accentStart, accentEnd))
    } else {
        Brush.horizontalGradient(listOf(Color(0xFF172234), Color(0xFF131D2D)))
    }
    Box(
        modifier = modifier
            .height(height)
            .clip(shape)
            .background(bgBrush, shape)
            .border(
                width = 1.dp,
                color = if (enabled) Color.White.copy(alpha = 0.25f) else HudPalette.Hairline,
                shape = shape,
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 18.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            content()
        }
    }
}

/** Section header label in monospace HUD styling. */
@Composable
internal fun HudSectionLabel(
    title: String,
    trailing: String? = null,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 4.dp, bottom = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(12.dp)
                    .background(HudPalette.Cyan, RoundedCornerShape(2.dp)),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = title.uppercase(),
                style = MaterialTheme.typography.titleSmall,
                color = HudPalette.TextSecondary,
            )
        }
        if (trailing != null) {
            Text(
                text = trailing,
                style = MaterialTheme.typography.labelMedium,
                color = HudPalette.TextMuted,
            )
        }
    }
}

// ============================================================================
// Crisp Custom Vector Icons (zero dependency on material-icons-extended)
// ============================================================================

internal val CameraGlyph: ImageVector by lazy {
    ImageVector.Builder("CameraGlyph", 24.dp, 24.dp, 24f, 24f).apply {
        path(fill = SolidColor(Color.Black)) {
            moveTo(9f, 2f)
            lineTo(7.17f, 4f)
            lineTo(4f, 4f)
            curveToRelative(-1.1f, 0f, -2f, 0.9f, -2f, 2f)
            verticalLineToRelative(12f)
            curveToRelative(0f, 1.1f, 0.9f, 2f, 2f, 2f)
            horizontalLineToRelative(16f)
            curveToRelative(1.1f, 0f, 2f, -0.9f, 2f, -2f)
            lineTo(22f, 6f)
            curveToRelative(0f, -1.1f, -0.9f, -2f, -2f, -2f)
            horizontalLineToRelative(-3.17f)
            lineTo(15f, 2f)
            lineTo(9f, 2f)
            close()
            moveTo(12f, 17f)
            curveToRelative(-2.76f, 0f, -5f, -2.24f, -5f, -5f)
            reflectiveCurveToRelative(2.24f, -5f, 5f, -5f)
            reflectiveCurveToRelative(5f, 2.24f, 5f, 5f)
            reflectiveCurveToRelative(-2.24f, 5f, -5f, 5f)
            close()
        }
    }.build()
}

internal val BoltGlyph: ImageVector by lazy {
    ImageVector.Builder("BoltGlyph", 24.dp, 24.dp, 24f, 24f).apply {
        path(fill = SolidColor(Color.Black)) {
            moveTo(11f, 21f)
            horizontalLineToRelative(-1f)
            lineToRelative(1f, -7f)
            horizontalLineTo(7.5f)
            curveToRelative(-0.88f, 0f, -0.33f, -0.75f, -0.31f, -0.78f)
            lineTo(13f, 3f)
            horizontalLineToRelative(1f)
            lineToRelative(-1f, 7f)
            horizontalLineToRelative(3.5f)
            curveToRelative(0.49f, 0f, 0.56f, 0.33f, 0.47f, 0.51f)
            lineTo(11f, 21f)
            close()
        }
    }.build()
}

internal val LayersGlyph: ImageVector by lazy {
    ImageVector.Builder("LayersGlyph", 24.dp, 24.dp, 24f, 24f).apply {
        path(fill = SolidColor(Color.Black)) {
            moveTo(11.99f, 18.54f)
            lineToRelative(-7.37f, -5.73f)
            lineTo(3f, 14.07f)
            lineToRelative(9f, 7f)
            lineToRelative(9f, -7f)
            lineToRelative(-1.63f, -1.27f)
            lineToRelative(-7.38f, 5.74f)
            close()
            moveTo(12f, 16f)
            lineToRelative(7.36f, -5.73f)
            lineTo(21f, 9f)
            lineToRelative(-9f, -7f)
            lineToRelative(-9f, 7f)
            lineToRelative(1.63f, 1.27f)
            lineTo(12f, 16f)
            close()
        }
    }.build()
}

internal val ShieldGlyph: ImageVector by lazy {
    ImageVector.Builder("ShieldGlyph", 24.dp, 24.dp, 24f, 24f).apply {
        path(fill = SolidColor(Color.Black)) {
            moveTo(12f, 1f)
            lineTo(3f, 5f)
            verticalLineToRelative(6f)
            curveToRelative(0f, 5.55f, 3.84f, 10.74f, 9f, 12f)
            curveToRelative(5.16f, -1.26f, 9f, -6.45f, 9f, -12f)
            verticalLineTo(5f)
            lineToRelative(-9f, -4f)
            close()
            moveTo(10f, 17f)
            lineToRelative(-4f, -4f)
            lineToRelative(1.41f, -1.41f)
            lineTo(10f, 14.17f)
            lineToRelative(6.59f, -6.59f)
            lineTo(18f, 9f)
            lineToRelative(-8f, 8f)
            close()
        }
    }.build()
}

internal val PasteGlyph: ImageVector by lazy {
    ImageVector.Builder("PasteGlyph", 24.dp, 24.dp, 24f, 24f).apply {
        path(fill = SolidColor(Color.Black)) {
            moveTo(19f, 2f)
            horizontalLineToRelative(-4.18f)
            curveTo(14.4f, 0.84f, 13.3f, 0f, 12f, 0f)
            curveToRelative(-1.3f, 0f, -2.4f, 0.84f, -2.82f, 2f)
            horizontalLineTo(5f)
            curveToRelative(-1.1f, 0f, -2f, 0.9f, -2f, 2f)
            verticalLineToRelative(16f)
            curveToRelative(0f, 1.1f, 0.9f, 2f, 2f, 2f)
            horizontalLineToRelative(14f)
            curveToRelative(1.1f, 0f, 2f, -0.9f, 2f, -2f)
            verticalLineTo(4f)
            curveToRelative(0f, -1.1f, -0.9f, -2f, -2f, -2f)
            close()
            moveTo(12f, 2f)
            curveToRelative(0.55f, 0f, 1f, 0.45f, 1f, 1f)
            reflectiveCurveToRelative(-0.45f, 1f, -1f, 1f)
            reflectiveCurveToRelative(-1f, -0.45f, -1f, -1f)
            reflectiveCurveToRelative(0.45f, -1f, 1f, -1f)
            close()
            moveTo(19f, 20f)
            horizontalLineTo(5f)
            verticalLineTo(4f)
            horizontalLineToRelative(2f)
            verticalLineToRelative(3f)
            horizontalLineToRelative(10f)
            verticalLineTo(4f)
            horizontalLineToRelative(2f)
            verticalLineToRelative(16f)
            close()
        }
    }.build()
}

internal val OpenLinkGlyph: ImageVector by lazy {
    ImageVector.Builder("OpenLinkGlyph", 24.dp, 24.dp, 24f, 24f).apply {
        path(fill = SolidColor(Color.Black)) {
            moveTo(19f, 19f)
            horizontalLineTo(5f)
            verticalLineTo(5f)
            horizontalLineToRelative(7f)
            verticalLineTo(3f)
            horizontalLineTo(5f)
            curveToRelative(-1.11f, 0f, -2f, 0.9f, -2f, 2f)
            verticalLineToRelative(14f)
            curveToRelative(0f, 1.1f, 0.89f, 2f, 2f, 2f)
            horizontalLineToRelative(14f)
            curveToRelative(1.1f, 0f, 2f, -0.9f, 2f, -2f)
            verticalLineToRelative(-7f)
            horizontalLineToRelative(-2f)
            verticalLineToRelative(7f)
            close()
            moveTo(14f, 3f)
            verticalLineToRelative(2f)
            horizontalLineToRelative(3.59f)
            lineToRelative(-9.83f, 9.83f)
            lineToRelative(1.41f, 1.41f)
            lineTo(19f, 6.41f)
            verticalLineTo(10f)
            horizontalLineToRelative(2f)
            verticalLineTo(3f)
            horizontalLineToRelative(-7f)
            close()
        }
    }.build()
}
