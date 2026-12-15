package app.shilex.android.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlin.math.roundToInt

internal data class IphoneTabItem(
    val label: String,
    val tag: String,
    val activeIcon: ImageVector,
    val inactiveIcon: ImageVector,
)

/**
 * Apple iOS 26-inspired floating Liquid Glass tab bar:
 * - Prismatic top-lit frosted glass capsule with specular caustic rim & subtle bottom backdrop cushion
 * - Interactive horizontal drag-to-scrub glass lens (glide your finger across tabs just like iOS)
 * - Liquid stretch physics on the sliding glass bubble + radial active halo underneath
 * - Taptic-style haptic feedback and distinct SF-style filled / outlined icons
 */
@Composable
internal fun IphoneTabBar(
    items: List<IphoneTabItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val rafel = isRafel
    val dark = rafel || isSystemInDarkTheme()
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val barShape = RoundedCornerShape(31.dp)
    val pillShape = RoundedCornerShape(26.dp)

    val barBrush = when {
        rafel -> Brush.verticalGradient(listOf(Color(0xE01C1523), Color(0xEC0C0910)))
        dark -> Brush.verticalGradient(listOf(Color(0xD81B2236), Color(0xEA0C111C)))
        else -> Brush.verticalGradient(listOf(Color(0xF2FFFFFF), Color(0xE8EEF3FA)))
    }

    // Prismatic diagonal glass rim catching light from top-left to bottom-right
    val barBorderBrush = when {
        rafel -> Brush.linearGradient(
            colors = listOf(
                Color(0xFFFFCA58).copy(alpha = 0.52f),
                Color(0xFFFF7EB6).copy(alpha = 0.28f),
                Color.White.copy(alpha = 0.08f),
            ),
        )
        dark -> Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.46f),
                Color(0xFFCBB8FF).copy(alpha = 0.24f),
                Color(0xFF6EE7FF).copy(alpha = 0.20f),
                Color.White.copy(alpha = 0.08f),
            ),
        )
        else -> Brush.linearGradient(
            colors = listOf(
                Color.White,
                Color(0xFFDDE7F6),
                Color.Black.copy(alpha = 0.09f),
            ),
        )
    }

    val activePillBrush = when {
        rafel -> Brush.verticalGradient(
            listOf(
                Color(0xFFFFCA58).copy(alpha = 0.24f),
                Color(0x36FF7EB6),
                Color(0x22FFCA58),
            ),
        )
        dark -> Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = 0.22f),
                Color(0x36B69CFF),
                Color(0x2256E0FF),
            ),
        )
        else -> Brush.verticalGradient(
            listOf(
                Color.White,
                Color(0xFFF4F8FE),
            ),
        )
    }

    val activePillBorder = when {
        rafel -> Brush.verticalGradient(
            listOf(
                Color(0xFFFFE5A8).copy(alpha = 0.58f),
                Color(0xFFFFCA58).copy(alpha = 0.28f),
                Color(0xFFFF7EB6).copy(alpha = 0.20f),
            ),
        )
        dark -> Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = 0.56f),
                Color(0xFFB69CFF).copy(alpha = 0.24f),
                Color(0xFF6EE7FF).copy(alpha = 0.18f),
            ),
        )
        else -> Brush.verticalGradient(
            listOf(
                Color.White,
                Color.Black.copy(alpha = 0.08f),
            ),
        )
    }

    val activeTint = when {
        rafel -> Color(0xFFFFCA58)
        dark -> Color(0xFF7CE7FF)
        else -> Color(0xFF007AFF)
    }
    val inactiveTint = when {
        rafel -> Color(0xFFA89678)
        dark -> Color(0xFF909EB6)
        else -> Color(0xFF6B778C)
    }

    val bottomFadeBrush = Brush.verticalGradient(
        colors = if (dark) {
            listOf(Color.Transparent, Color(0x8A070A11))
        } else {
            listOf(Color.Transparent, Color(0x8AF0F4FA))
        },
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(bottomFadeBrush)
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        val count = items.size.coerceAtLeast(1)
        val clampedSelected = selectedIndex.coerceIn(0, count - 1)
        var isDragging by remember { mutableStateOf(false) }
        var dragIndexFloat by remember { mutableFloatStateOf(clampedSelected.toFloat()) }
        var lastHapticTab by remember { mutableIntStateOf(clampedSelected) }

        val targetFraction = if (isDragging) dragIndexFloat else clampedSelected.toFloat()
        val animatedFraction by animateFloatAsState(
            targetValue = targetFraction,
            animationSpec = if (isDragging) {
                spring(dampingRatio = 0.92f, stiffness = Spring.StiffnessHigh)
            } else {
                spring(dampingRatio = 0.70f, stiffness = Spring.StiffnessMediumLow)
            },
            label = "ios_liquid_tab_fraction",
        )

        // Liquid stretch factor increases mid-slide and settles to 0 when resting
        val slideVelocityStretch = abs(targetFraction - animatedFraction).coerceIn(0f, 1.2f)
        val highlightedIndex = if (isDragging) {
            animatedFraction.roundToInt().coerceIn(0, count - 1)
        } else {
            clampedSelected
        }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 412.dp)
                .height(62.dp)
                .shadow(
                    elevation = if (dark) 24.dp else 14.dp,
                    shape = barShape,
                    ambientColor = when {
                        rafel -> Color(0xFFFFCA58)
                        dark -> Color(0xFF7058F5)
                        else -> Color.Black.copy(alpha = 0.24f)
                    },
                    spotColor = when {
                        rafel -> Color(0xFFFF7EB6)
                        dark -> Color(0xFF4CD3EE)
                        else -> Color.Black.copy(alpha = 0.24f)
                    },
                )
                .clip(barShape)
                .background(barBrush)
                .drawBehind {
                    // Subtle upper frosted sheen across the glass capsule
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                Color.White.copy(alpha = if (dark) 0.13f else 0.65f),
                                Color.Transparent,
                            ),
                            startY = 0f,
                            endY = size.height * 0.42f,
                        ),
                        cornerRadius = CornerRadius(31.dp.toPx()),
                    )
                }
                .border(width = 1.dp, brush = barBorderBrush, shape = barShape)
                .padding(5.dp),
        ) {
            val innerWidthPx = with(density) { maxWidth.toPx() }
            val tabWidth = maxWidth / count
            val tabWidthPx = innerWidthPx / count

            val stretchExtraDp = (slideVelocityStretch * 12f).dp
            val verticalSquishDp = (slideVelocityStretch * 2.2f).dp
            val pillBaseOffsetPx = animatedFraction * tabWidthPx
            val pillCenterOffsetPx = (pillBaseOffsetPx - with(density) { stretchExtraDp.toPx() } / 2f)
                .coerceIn(0f, (innerWidthPx - tabWidthPx - with(density) { stretchExtraDp.toPx() }).coerceAtLeast(0f))

            // Interactive horizontal drag across the whole tab bar (iOS 26 Liquid Glass scrub)
            val dragModifier = Modifier.pointerInput(count, tabWidthPx) {
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        if (tabWidthPx > 0f) {
                            isDragging = true
                            val f = ((offset.x / tabWidthPx) - 0.5f).coerceIn(0f, (count - 1).toFloat())
                            dragIndexFloat = f
                            lastHapticTab = f.roundToInt().coerceIn(0, count - 1)
                        }
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        if (tabWidthPx > 0f) {
                            val f = ((change.position.x / tabWidthPx) - 0.5f).coerceIn(0f, (count - 1).toFloat())
                            dragIndexFloat = f
                            val hovered = f.roundToInt().coerceIn(0, count - 1)
                            if (hovered != lastHapticTab) {
                                lastHapticTab = hovered
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                        }
                    },
                    onDragEnd = {
                        val settled = dragIndexFloat.roundToInt().coerceIn(0, count - 1)
                        isDragging = false
                        if (settled != clampedSelected) {
                            onSelect(settled)
                        }
                    },
                    onDragCancel = {
                        isDragging = false
                    },
                )
            }

            Box(Modifier.fillMaxSize().then(dragModifier)) {
                // Soft luminous radial halo gliding underneath the Liquid Glass lens
                Box(
                    modifier = Modifier
                        .offset { IntOffset(pillBaseOffsetPx.roundToInt(), 0) }
                        .width(tabWidth)
                        .fillMaxHeight()
                        .drawBehind {
                            val center = Offset(size.width / 2f, size.height / 2f)
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = when {
                                        rafel -> listOf(
                                            Color(0x52FFCA58),
                                            Color(0x36FF7EB6),
                                            Color.Transparent,
                                        )
                                        dark -> listOf(
                                            Color(0x527CE7FF),
                                            Color(0x36B69CFF),
                                            Color.Transparent,
                                        )
                                        else -> listOf(
                                            Color(0x26007AFF),
                                            Color.Transparent,
                                        )
                                    },
                                    center = center,
                                    radius = size.width * 0.78f,
                                ),
                                center = center,
                                radius = size.width * 0.78f,
                            )
                        },
                )

                // Sliding iOS Liquid Glass Lens Pill (stretches fluidly mid-motion + zooms slightly while scrubbing)
                val dragLiftScale by animateFloatAsState(
                    targetValue = if (isDragging) 1.04f else 1f,
                    animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMedium),
                    label = "ios_lens_drag_lift",
                )
                Box(
                    modifier = Modifier
                        .offset { IntOffset(pillCenterOffsetPx.roundToInt(), 0) }
                        .width(tabWidth + stretchExtraDp)
                        .fillMaxHeight()
                        .padding(vertical = verticalSquishDp)
                        .graphicsLayer {
                            scaleX = dragLiftScale
                            scaleY = dragLiftScale
                        }
                        .then(
                            if (!dark) {
                                Modifier.shadow(
                                    elevation = 6.dp,
                                    shape = pillShape,
                                    ambientColor = Color.Black.copy(alpha = 0.14f),
                                    spotColor = Color(0xFF007AFF).copy(alpha = 0.16f),
                                )
                            } else {
                                Modifier
                            },
                        )
                        .clip(pillShape)
                        .background(activePillBrush)
                        .drawBehind {
                            // Top-lit glass lens inner crescent highlight
                            drawRoundRect(
                                brush = Brush.verticalGradient(
                                    colors = listOf(
                                        Color.White.copy(alpha = if (dark) 0.34f else 0.95f),
                                        Color.Transparent,
                                    ),
                                    startY = 0f,
                                    endY = size.height * 0.45f,
                                ),
                                topLeft = Offset(1.dp.toPx(), 1.dp.toPx()),
                                size = Size(size.width - 2.dp.toPx(), size.height - 2.dp.toPx()),
                                cornerRadius = CornerRadius(25.dp.toPx()),
                                style = Stroke(width = 1.1.dp.toPx()),
                            )
                        }
                        .border(width = 0.8.dp, brush = activePillBorder, shape = pillShape),
                )

                Row(
                    modifier = Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    items.forEachIndexed { index, item ->
                        val selected = index == highlightedIndex
                        val interactionSource = remember { MutableInteractionSource() }
                        val pressed by interactionSource.collectIsPressedAsState()

                        val tint by animateColorAsState(
                            targetValue = if (selected) activeTint else inactiveTint,
                            animationSpec = tween(180),
                            label = "tab_tint_$index",
                        )
                        val iconScale by animateFloatAsState(
                            targetValue = when {
                                pressed -> 0.86f
                                isDragging && selected -> 1.15f
                                selected -> 1.08f
                                else -> 0.95f
                            },
                            animationSpec = spring(dampingRatio = 0.54f, stiffness = Spring.StiffnessMedium),
                            label = "tab_scale_$index",
                        )
                        val contentLiftDp by animateFloatAsState(
                            targetValue = if (selected) -0.8f else 0f,
                            animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMedium),
                            label = "tab_lift_$index",
                        )
                        val pressScale by animateFloatAsState(
                            targetValue = if (pressed) 0.93f else 1f,
                            animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMedium),
                            label = "tab_press_$index",
                        )

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .minimumInteractiveComponentSize()
                                .graphicsLayer {
                                    scaleX = pressScale
                                    scaleY = pressScale
                                    translationY = contentLiftDp * density.density
                                }
                                .clip(pillShape)
                                .testTag(item.tag)
                                .clickable(
                                    interactionSource = interactionSource,
                                    indication = null,
                                    onClick = {
                                        if (index != clampedSelected) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                        onSelect(index)
                                    },
                                ),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Icon(
                                imageVector = if (selected) item.activeIcon else item.inactiveIcon,
                                contentDescription = item.label,
                                tint = tint,
                                modifier = Modifier
                                    .size(21.dp)
                                    .graphicsLayer {
                                        scaleX = iconScale
                                        scaleY = iconScale
                                    },
                            )
                            Text(
                                text = item.label,
                                color = if (selected) {
                                    if (dark) Color.White else activeTint
                                } else {
                                    tint
                                },
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.sp,
                                    lineHeight = 12.sp,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                    letterSpacing = (-0.2).sp,
                                ),
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(top = 2.dp, start = 2.dp, end = 2.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

internal object IphoneTabIcons {
    val HomeFilled: ImageVector by lazy {
        ImageVector.Builder("HomeFilled", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = SolidColor(Color.Black), pathFillType = PathFillType.EvenOdd) {
                moveTo(12f, 3.2f)
                curveTo(12.4f, 3.2f, 12.8f, 3.35f, 13.15f, 3.65f)
                lineTo(20.1f, 9.65f)
                curveTo(20.68f, 10.15f, 21f, 10.88f, 21f, 11.65f)
                verticalLineTo(19.2f)
                curveTo(21f, 20.42f, 20.02f, 21.4f, 18.8f, 21.4f)
                horizontalLineTo(15.2f)
                curveTo(14.54f, 21.4f, 14f, 20.86f, 14f, 20.2f)
                verticalLineTo(15.5f)
                curveTo(14f, 14.4f, 13.1f, 13.5f, 12f, 13.5f)
                curveTo(10.9f, 13.5f, 10f, 14.4f, 10f, 15.5f)
                verticalLineTo(20.2f)
                curveTo(10f, 20.86f, 9.46f, 21.4f, 8.8f, 21.4f)
                horizontalLineTo(5.2f)
                curveTo(3.98f, 21.4f, 3f, 20.42f, 3f, 19.2f)
                verticalLineTo(11.65f)
                curveTo(3f, 10.88f, 3.32f, 10.15f, 3.9f, 9.65f)
                lineTo(10.85f, 3.65f)
                curveTo(11.2f, 3.35f, 11.6f, 3.2f, 12f, 3.2f)
                close()
            }
        }.build()
    }

    val HomeOutline: ImageVector by lazy {
        ImageVector.Builder("HomeOutline", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.85f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(3.5f, 10.4f)
                lineTo(11.1f, 3.9f)
                curveTo(11.62f, 3.45f, 12.38f, 3.45f, 12.9f, 3.9f)
                lineTo(20.5f, 10.4f)
                verticalLineTo(18.8f)
                curveTo(20.5f, 19.9f, 19.6f, 20.8f, 18.5f, 20.8f)
                horizontalLineTo(14.8f)
                verticalLineTo(15.3f)
                curveTo(14.8f, 14.03f, 13.77f, 13f, 12.5f, 13f)
                horizontalLineTo(11.5f)
                curveTo(10.23f, 13f, 9.2f, 14.03f, 9.2f, 15.3f)
                verticalLineTo(20.8f)
                horizontalLineTo(5.5f)
                curveTo(4.4f, 20.8f, 3.5f, 19.9f, 3.5f, 18.8f)
                close()
            }
        }.build()
    }

    val SparklesFilled: ImageVector by lazy {
        ImageVector.Builder("SparklesFilled", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = SolidColor(Color.Black)) {
                moveTo(10.2f, 2.6f)
                curveTo(10.8f, 6.8f, 12.4f, 8.4f, 16.6f, 9f)
                curveTo(12.4f, 9.6f, 10.8f, 11.2f, 10.2f, 15.4f)
                curveTo(9.6f, 11.2f, 8f, 9.6f, 3.8f, 9f)
                curveTo(8f, 8.4f, 9.6f, 6.8f, 10.2f, 2.6f)
                close()
                moveTo(17.6f, 13.4f)
                curveTo(17.95f, 15.5f, 18.75f, 16.3f, 20.85f, 16.65f)
                curveTo(18.75f, 17f, 17.95f, 17.8f, 17.6f, 19.9f)
                curveTo(17.25f, 17.8f, 16.45f, 17f, 14.35f, 16.65f)
                curveTo(16.45f, 16.3f, 17.25f, 15.5f, 17.6f, 13.4f)
                close()
                moveTo(18.1f, 3.6f)
                curveTo(18.3f, 4.9f, 18.8f, 5.4f, 20.1f, 5.6f)
                curveTo(18.8f, 5.8f, 18.3f, 6.3f, 18.1f, 7.6f)
                curveTo(17.9f, 6.3f, 17.4f, 5.8f, 16.1f, 5.6f)
                curveTo(17.4f, 5.4f, 17.9f, 4.9f, 18.1f, 3.6f)
                close()
            }
        }.build()
    }

    val SparklesOutline: ImageVector by lazy {
        ImageVector.Builder("SparklesOutline", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(10.2f, 3.2f)
                curveTo(10.8f, 7f, 12.2f, 8.4f, 16f, 9f)
                curveTo(12.2f, 9.6f, 10.8f, 11f, 10.2f, 14.8f)
                curveTo(9.6f, 11f, 8.2f, 9.6f, 4.4f, 9f)
                curveTo(8.2f, 8.4f, 9.6f, 7f, 10.2f, 3.2f)
                close()
                moveTo(17.6f, 13.8f)
                curveTo(17.9f, 15.6f, 18.6f, 16.3f, 20.4f, 16.6f)
                curveTo(18.6f, 16.9f, 17.9f, 17.6f, 17.6f, 19.4f)
                curveTo(17.3f, 17.6f, 16.6f, 16.9f, 14.8f, 16.6f)
                curveTo(16.6f, 16.3f, 17.3f, 15.6f, 17.6f, 13.8f)
                close()
                moveTo(18.1f, 4.2f)
                curveTo(18.25f, 5.15f, 18.6f, 5.5f, 19.55f, 5.65f)
                curveTo(18.6f, 5.8f, 18.25f, 6.15f, 18.1f, 7.1f)
                curveTo(17.95f, 6.15f, 17.6f, 5.8f, 16.65f, 5.65f)
                curveTo(17.6f, 5.5f, 17.95f, 5.15f, 18.1f, 4.2f)
                close()
            }
        }.build()
    }

    val ActivityFilled: ImageVector by lazy {
        ImageVector.Builder("ActivityFilled", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = SolidColor(Color.Black), pathFillType = PathFillType.EvenOdd) {
                moveTo(12f, 2.8f)
                curveTo(17.08f, 2.8f, 21.2f, 6.92f, 21.2f, 12f)
                curveTo(21.2f, 17.08f, 17.08f, 21.2f, 12f, 21.2f)
                curveTo(6.92f, 21.2f, 2.8f, 17.08f, 2.8f, 12f)
                curveTo(2.8f, 6.92f, 6.92f, 2.8f, 12f, 2.8f)
                close()
                moveTo(12f, 6.9f)
                curveTo(12.52f, 6.9f, 12.95f, 7.33f, 12.95f, 7.85f)
                verticalLineTo(11.55f)
                lineTo(15.65f, 13.15f)
                curveTo(16.10f, 13.42f, 16.25f, 14.00f, 15.98f, 14.45f)
                curveTo(15.71f, 14.90f, 15.13f, 15.05f, 14.68f, 14.78f)
                lineTo(11.52f, 12.90f)
                curveTo(11.22f, 12.72f, 11.05f, 12.40f, 11.05f, 12.05f)
                verticalLineTo(7.85f)
                curveTo(11.05f, 7.33f, 11.48f, 6.9f, 12f, 6.9f)
                close()
            }
        }.build()
    }

    val ActivityOutline: ImageVector by lazy {
        ImageVector.Builder("ActivityOutline", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.85f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(12f, 3.6f)
                curveTo(16.64f, 3.6f, 20.4f, 7.36f, 20.4f, 12f)
                curveTo(20.4f, 16.64f, 16.64f, 20.4f, 12f, 20.4f)
                curveTo(7.36f, 20.4f, 3.6f, 16.64f, 3.6f, 12f)
                curveTo(3.6f, 7.36f, 7.36f, 3.6f, 12f, 3.6f)
                close()
                moveTo(12f, 7.6f)
                verticalLineTo(12f)
                lineTo(15.1f, 13.85f)
            }
        }.build()
    }

    val SettingsFilled: ImageVector by lazy {
        ImageVector.Builder("SettingsFilled", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = SolidColor(Color.Black), pathFillType = PathFillType.EvenOdd) {
                moveTo(19.43f, 12.98f)
                curveTo(19.47f, 12.66f, 19.5f, 12.34f, 19.5f, 12f)
                curveTo(19.5f, 11.66f, 19.47f, 11.34f, 19.43f, 11f)
                lineTo(21.54f, 9.37f)
                curveTo(21.73f, 9.22f, 21.78f, 8.95f, 21.66f, 8.73f)
                lineTo(19.66f, 5.27f)
                curveTo(19.54f, 5.05f, 19.27f, 4.97f, 19.05f, 5.05f)
                lineTo(16.56f, 6.05f)
                curveTo(16.04f, 5.66f, 15.48f, 5.32f, 14.87f, 5.07f)
                lineTo(14.49f, 2.42f)
                curveTo(14.46f, 2.18f, 14.25f, 2f, 14f, 2f)
                horizontalLineTo(10f)
                curveTo(9.75f, 2f, 9.54f, 2.18f, 9.51f, 2.42f)
                lineTo(9.13f, 5.07f)
                curveTo(8.52f, 5.32f, 7.96f, 5.66f, 7.44f, 6.05f)
                lineTo(4.95f, 5.05f)
                curveTo(4.72f, 4.96f, 4.46f, 5.05f, 4.34f, 5.27f)
                lineTo(2.34f, 8.73f)
                curveTo(2.21f, 8.95f, 2.27f, 9.22f, 2.46f, 9.37f)
                lineTo(4.57f, 11f)
                curveTo(4.53f, 11.34f, 4.5f, 11.67f, 4.5f, 12f)
                curveTo(4.5f, 12.33f, 4.53f, 12.66f, 4.57f, 12.98f)
                lineTo(2.46f, 14.63f)
                curveTo(2.27f, 14.78f, 2.22f, 15.05f, 2.34f, 15.27f)
                lineTo(4.34f, 18.73f)
                curveTo(4.46f, 18.95f, 4.73f, 19.03f, 4.95f, 18.95f)
                lineTo(7.44f, 17.95f)
                curveTo(7.96f, 18.34f, 8.52f, 18.68f, 9.13f, 18.93f)
                lineTo(9.51f, 21.58f)
                curveTo(9.54f, 21.82f, 9.75f, 22f, 10f, 22f)
                horizontalLineTo(14f)
                curveTo(14.25f, 22f, 14.46f, 21.82f, 14.49f, 21.58f)
                lineTo(14.87f, 18.93f)
                curveTo(15.48f, 18.68f, 16.04f, 18.34f, 16.56f, 17.95f)
                lineTo(19.05f, 18.95f)
                curveTo(19.28f, 19.04f, 19.54f, 18.95f, 19.66f, 18.73f)
                lineTo(21.66f, 15.27f)
                curveTo(21.78f, 15.05f, 21.73f, 14.78f, 21.54f, 14.63f)
                lineTo(19.43f, 12.98f)
                close()
                moveTo(12f, 15.4f)
                curveTo(10.12f, 15.4f, 8.6f, 13.88f, 8.6f, 12f)
                curveTo(8.6f, 10.12f, 10.12f, 8.6f, 12f, 8.6f)
                curveTo(13.88f, 8.6f, 15.4f, 10.12f, 15.4f, 12f)
                curveTo(15.4f, 13.88f, 13.88f, 15.4f, 12f, 15.4f)
                close()
            }
        }.build()
    }

    val SettingsOutline: ImageVector by lazy {
        ImageVector.Builder("SettingsOutline", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.75f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(18.54f, 12.86f)
                curveTo(18.58f, 12.58f, 18.60f, 12.30f, 18.60f, 12.00f)
                curveTo(18.60f, 11.70f, 18.58f, 11.42f, 18.54f, 11.12f)
                lineTo(20.40f, 9.69f)
                curveTo(20.56f, 9.55f, 20.61f, 9.32f, 20.50f, 9.12f)
                lineTo(18.74f, 6.08f)
                curveTo(18.64f, 5.88f, 18.40f, 5.81f, 18.20f, 5.88f)
                lineTo(16.01f, 6.76f)
                curveTo(15.56f, 6.42f, 15.06f, 6.12f, 14.53f, 5.90f)
                lineTo(14.19f, 3.57f)
                curveTo(14.16f, 3.36f, 13.98f, 3.20f, 13.76f, 3.20f)
                horizontalLineTo(10.24f)
                curveTo(10.02f, 3.20f, 9.84f, 3.36f, 9.81f, 3.57f)
                lineTo(9.47f, 5.90f)
                curveTo(8.94f, 6.12f, 8.44f, 6.42f, 7.99f, 6.76f)
                lineTo(5.80f, 5.88f)
                curveTo(5.59f, 5.80f, 5.36f, 5.88f, 5.26f, 6.08f)
                lineTo(3.50f, 9.12f)
                curveTo(3.38f, 9.32f, 3.44f, 9.55f, 3.60f, 9.69f)
                lineTo(5.46f, 11.12f)
                curveTo(5.43f, 11.42f, 5.40f, 11.71f, 5.40f, 12.00f)
                curveTo(5.40f, 12.29f, 5.43f, 12.58f, 5.46f, 12.86f)
                lineTo(3.60f, 14.31f)
                curveTo(3.44f, 14.45f, 3.39f, 14.68f, 3.50f, 14.88f)
                lineTo(5.26f, 17.92f)
                curveTo(5.36f, 18.12f, 5.60f, 18.19f, 5.80f, 18.12f)
                lineTo(7.99f, 17.24f)
                curveTo(8.44f, 17.58f, 8.94f, 17.88f, 9.47f, 18.10f)
                lineTo(9.81f, 20.43f)
                curveTo(9.84f, 20.64f, 10.02f, 20.80f, 10.24f, 20.80f)
                horizontalLineTo(13.76f)
                curveTo(13.98f, 20.80f, 14.16f, 20.64f, 14.19f, 20.43f)
                lineTo(14.53f, 18.10f)
                curveTo(15.06f, 17.88f, 15.56f, 17.58f, 16.01f, 17.24f)
                lineTo(18.20f, 18.12f)
                curveTo(18.41f, 18.20f, 18.64f, 18.12f, 18.74f, 17.92f)
                lineTo(20.50f, 14.88f)
                curveTo(20.61f, 14.68f, 20.56f, 14.45f, 20.40f, 14.31f)
                lineTo(18.54f, 12.86f)
                close()
                moveTo(12f, 9f)
                curveTo(13.66f, 9f, 15f, 10.34f, 15f, 12f)
                curveTo(15f, 13.66f, 13.66f, 15f, 12f, 15f)
                curveTo(10.34f, 15f, 9f, 13.66f, 9f, 12f)
                curveTo(9f, 10.34f, 10.34f, 9f, 12f, 9f)
                close()
            }
        }.build()
    }
}
