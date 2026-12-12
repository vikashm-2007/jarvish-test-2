package app.shilex.android.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/** A titled group of rows on an aurora-lit frosted glass card. */
@Composable
fun Section(
    title: String?,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    iconTint: Color = Accent,
    content: @Composable ColumnScope.() -> Unit,
) {
    val dark = isSystemInDarkTheme()
    val cardShape = RoundedCornerShape(22.dp)
    val cardBg = if (dark) Color(0xBC121827) else Color(0xECFFFFFF)
    val borderBrush = if (dark) {
        Brush.linearGradient(
            listOf(
                Color.White.copy(alpha = 0.22f),
                iconTint.copy(alpha = 0.22f),
                Color.White.copy(alpha = 0.05f),
            ),
        )
    } else {
        Brush.linearGradient(
            listOf(
                Color.White,
                iconTint.copy(alpha = 0.20f),
                MaterialTheme.colorScheme.outlineVariant,
            ),
        )
    }

    Column(modifier.fillMaxWidth()) {
        if (title != null) {
            Row(
                modifier = Modifier.padding(start = 6.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (icon != null) {
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .background(
                                Brush.linearGradient(
                                    listOf(iconTint.copy(alpha = 0.28f), iconTint.copy(alpha = 0.10f)),
                                ),
                                RoundedCornerShape(8.dp),
                            )
                            .border(0.75.dp, iconTint.copy(alpha = 0.35f), RoundedCornerShape(8.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = iconTint,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
                Text(
                    title.uppercase(),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = Muted,
                )
            }
        }
        Column(
            Modifier
                .fillMaxWidth()
                .clip(cardShape)
                .background(cardBg, cardShape)
                .drawBehind {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                iconTint.copy(alpha = if (dark) 0.13f else 0.08f),
                                Color.Transparent,
                            ),
                            center = Offset(size.width * 0.12f, 0f),
                            radius = size.width * 0.75f,
                        ),
                        center = Offset(size.width * 0.12f, 0f),
                        radius = size.width * 0.75f,
                    )
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(Color.White.copy(alpha = if (dark) 0.06f else 0.50f), Color.Transparent),
                            startY = 0f,
                            endY = 48.dp.toPx(),
                        ),
                        cornerRadius = CornerRadius(22.dp.toPx()),
                    )
                }
                .border(1.dp, borderBrush, cardShape)
                .padding(horizontal = 16.dp, vertical = 6.dp),
            content = content,
        )
    }
}

/**
 * Interactive futuristic glass accordion module for Settings:
 * displays a glowing squircle icon, title, subtitle, live status badge, and smoothly expands its controls.
 */
@Composable
fun GlassAccordionSection(
    title: String,
    subtitle: String,
    icon: ImageVector,
    iconTint: Color,
    badge: String? = null,
    badgeColor: Color = iconTint,
    initiallyExpanded: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val dark = isSystemInDarkTheme()
    val haptic = LocalHapticFeedback.current
    var expanded by rememberSaveable(title) { mutableStateOf(initiallyExpanded) }
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMedium),
        label = "accordion_chevron_$title",
    )

    val cardShape = RoundedCornerShape(24.dp)
    val cardBg = if (dark) {
        if (expanded) Color(0xCA141B2D) else Color(0xB4101624)
    } else {
        if (expanded) Color(0xF5FFFFFF) else Color(0xEAFFFFFF)
    }
    val borderBrush = if (dark) {
        Brush.linearGradient(
            listOf(
                if (expanded) iconTint.copy(alpha = 0.48f) else Color.White.copy(alpha = 0.20f),
                Color(0xFFB399FF).copy(alpha = if (expanded) 0.28f else 0.12f),
                Color.White.copy(alpha = 0.05f),
            ),
        )
    } else {
        Brush.linearGradient(
            listOf(
                Color.White,
                iconTint.copy(alpha = if (expanded) 0.35f else 0.16f),
                MaterialTheme.colorScheme.outlineVariant,
            ),
        )
    }

    Column(
        Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(cardBg, cardShape)
            .drawBehind {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            iconTint.copy(alpha = if (dark) (if (expanded) 0.20f else 0.12f) else 0.09f),
                            Color.Transparent,
                        ),
                        center = Offset(size.width * 0.10f, 18.dp.toPx()),
                        radius = size.width * 0.72f,
                    ),
                    center = Offset(size.width * 0.10f, 18.dp.toPx()),
                    radius = size.width * 0.72f,
                )
            }
            .border(1.dp, borderBrush, cardShape),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .clickable {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    expanded = !expanded
                }
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .background(
                        Brush.linearGradient(
                            listOf(iconTint.copy(alpha = 0.30f), iconTint.copy(alpha = 0.10f)),
                        ),
                        RoundedCornerShape(12.dp),
                    )
                    .border(0.9.dp, iconTint.copy(alpha = 0.42f), RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(20.dp),
                )
            }

            Column(Modifier.weight(1f)) {
                Text(
                    title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = Muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 1.dp),
                )
            }

            if (badge != null) {
                Pill(badge, badgeColor, dot = false)
            }

            Icon(
                imageVector = ChevronDownIcon,
                contentDescription = if (expanded) "Collapse $title" else "Expand $title",
                tint = Muted,
                modifier = Modifier
                    .size(18.dp)
                    .graphicsLayer { rotationZ = chevronRotation },
            )
        }

        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically(spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow)) + fadeIn(),
            exit = shrinkVertically(spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessMedium)) + fadeOut(),
        ) {
            Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 10.dp)) {
                HorizontalDivider(
                    color = iconTint.copy(alpha = 0.22f),
                    thickness = 0.9.dp,
                    modifier = Modifier.padding(bottom = 4.dp),
                )
                content()
            }
        }
    }
}

/** Subtle separator between adjacent rows inside a Settings or Automations card. */
@Composable
fun SettingDivider() {
    HorizontalDivider(
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
        thickness = 0.75.dp,
    )
}

/** One setting: a title, a plain-language explanation and a signature lavender-cyan switch. */
@Composable
fun SwitchRow(title: String, detail: String, checked: Boolean, enabled: Boolean = true, onChange: (Boolean) -> Unit) {
    val dark = isSystemInDarkTheme()
    val haptic = LocalHapticFeedback.current
    Row(
        Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = enabled) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onChange(!checked)
            }
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                color = if (enabled) MaterialTheme.colorScheme.onSurface else Muted,
            )
            Text(detail, style = MaterialTheme.typography.bodySmall, color = Muted, modifier = Modifier.padding(top = 2.dp))
        }
        Spacer(Modifier.width(12.dp))
        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onChange(it)
            },
            colors = SwitchDefaults.colors(
                checkedThumbColor = if (dark) Color(0xFF0A0E17) else Color.White,
                checkedTrackColor = if (dark) Color(0xFF6FE7FF) else Color(0xFF007AFF),
                checkedBorderColor = Color(0xFFB399FF).copy(alpha = 0.65f),
                uncheckedThumbColor = Muted,
                uncheckedTrackColor = if (dark) Color(0xFF1A2234) else Color(0xFFE3E8F2),
                uncheckedBorderColor = MaterialTheme.colorScheme.outline,
            ),
        )
    }
}

/** A row of text with an optional trailing control. */
@Composable
fun InfoRow(title: String, detail: String, trailing: @Composable (() -> Unit)? = null) {
    Row(
        Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(detail, style = MaterialTheme.typography.bodySmall, color = Muted, modifier = Modifier.padding(top = 2.dp))
        }
        if (trailing != null) {
            Spacer(Modifier.width(12.dp))
            trailing()
        }
    }
}

/** A compact row whose long guidance stays neatly tucked away until tapped. */
@Composable
fun ExpandableInfoRow(
    title: String,
    summary: String,
    expandedText: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    var expanded by remember { mutableStateOf(false) }
    Column(
        Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(12.dp))
            .clickable { expanded = !expanded }
            .padding(vertical = 10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(summary, style = MaterialTheme.typography.bodySmall, color = Muted, modifier = Modifier.padding(top = 2.dp))
            }
            Spacer(Modifier.width(8.dp))
            TextButton(onClick = { expanded = !expanded }) {
                Text(if (expanded) "Less" else "Details")
            }
        }
        AnimatedVisibility(visible = expanded) {
            Column(Modifier.padding(top = 6.dp)) {
                Text(expandedText, style = MaterialTheme.typography.bodySmall, color = Muted)
                if (actionLabel != null && onAction != null) {
                    TextButton(onClick = onAction, modifier = Modifier.padding(top = 2.dp)) {
                        Text(actionLabel)
                    }
                }
            }
        }
    }
}

/** A small rounded label, e.g. "Standby" or "On phone". */
@Composable
fun Pill(text: String, color: Color, modifier: Modifier = Modifier, dot: Boolean = true) {
    Row(
        modifier
            .background(color.copy(alpha = 0.14f), RoundedCornerShape(50))
            .border(0.6.dp, color.copy(alpha = 0.30f), RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (dot) Box(Modifier.size(6.dp).background(color, CircleShape))
        Text(text, style = MaterialTheme.typography.labelMedium, color = color, maxLines = 1)
    }
}

private val ChevronDownIcon: ImageVector by lazy {
    ImageVector.Builder("ChevronDown", 24.dp, 24.dp, 24f, 24f).apply {
        path(
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 2.1f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ) {
            moveTo(6.5f, 9.5f)
            lineTo(12f, 15f)
            lineTo(17.5f, 9.5f)
        }
    }.build()
}

/** Material's microphone glyph (not in the core icon set). */
val MicIcon: ImageVector by lazy {
    ImageVector.Builder("Mic", 24.dp, 24.dp, 24f, 24f).apply {
        path(fill = SolidColor(Color.Black)) {
            moveTo(12f, 14f)
            curveToRelative(1.66f, 0f, 2.99f, -1.34f, 2.99f, -3f)
            lineTo(15f, 5f)
            curveToRelative(0f, -1.66f, -1.34f, -3f, -3f, -3f)
            reflectiveCurveTo(9f, 3.34f, 9f, 5f)
            verticalLineToRelative(6f)
            curveToRelative(0f, 1.66f, 1.34f, 3f, 3f, 3f)
            close()
            moveTo(17.3f, 11f)
            curveToRelative(0f, 3f, -2.54f, 5.1f, -5.3f, 5.1f)
            reflectiveCurveTo(6.7f, 14f, 6.7f, 11f)
            lineTo(5f, 11f)
            curveToRelative(0f, 3.41f, 2.72f, 6.23f, 6f, 6.72f)
            lineTo(11f, 21f)
            horizontalLineToRelative(2f)
            verticalLineToRelative(-3.28f)
            curveToRelative(3.28f, -0.48f, 6f, -3.3f, 6f, -6.72f)
            horizontalLineToRelative(-1.7f)
            close()
        }
    }.build()
}
