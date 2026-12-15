package app.shilex.android.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.shilex.android.R
import app.shilex.android.local.ActivityLog
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class ActivityFilter(val label: String, val tag: String) {
    All("All", "activity_filter_all"),
    Local("On phone", "activity_filter_local"),
    Gemini("Gemini", "activity_filter_gemini"),
}

/** What the assistant did recently, newest first; kept in memory only. */
@Composable
fun ActivityScreen(entries: List<ActivityLog.Entry>, onClear: () -> Unit, quiet: Boolean = false) {
    var filter by rememberSaveable { mutableStateOf(ActivityFilter.All) }
    val localCount = remember(entries) { entries.count { it.local } }
    val geminiCount = entries.size - localCount
    val filtered = remember(entries, filter) {
        when (filter) {
            ActivityFilter.All -> entries
            ActivityFilter.Local -> entries.filter { it.local }
            ActivityFilter.Gemini -> entries.filter { !it.local }
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Spacer(Modifier.height(4.dp))

        ActivityHeaderCard(
            total = entries.size,
            localCount = localCount,
            geminiCount = geminiCount,
            onClear = onClear,
        )

        ActivityFilterRow(
            selected = filter,
            total = entries.size,
            localCount = localCount,
            geminiCount = geminiCount,
            onSelect = { filter = it },
        )

        if (filtered.isEmpty()) {
            ActivityEmptyStateCard(
                hasAnyEntries = entries.isNotEmpty(),
                filter = filter,
                modifier = Modifier.fillMaxWidth(),
            )
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 14.dp),
            ) {
                items(filtered, key = { "${it.at}_${it.what}_${it.result.hashCode()}" }) { entry ->
                    ActivityGlassCard(entry)
                }
            }
        }
    }
}

@Composable
private fun ActivityHeaderCard(
    total: Int,
    localCount: Int,
    geminiCount: Int,
    onClear: () -> Unit,
) {
    val rafel = isRafel
    val dark = rafel || isSystemInDarkTheme()
    val haptic = LocalHapticFeedback.current
    val shape = RoundedCornerShape(24.dp)
    val cardBg = when {
        rafel -> Color(0xC814101B)
        dark -> Color(0xC2121827)
        else -> Color(0xF0FFFFFF)
    }
    val borderBrush = when {
        rafel -> Brush.linearGradient(
            listOf(
                Color(0xFFFFCA58).copy(alpha = 0.45f),
                Color(0xFFFF7EB6).copy(alpha = 0.28f),
                Color.White.copy(alpha = 0.08f),
            ),
        )
        dark -> Brush.linearGradient(
            listOf(
                Color(0xFF4CD3EE).copy(alpha = 0.42f),
                Color(0xFFB399FF).copy(alpha = 0.28f),
                Color.White.copy(alpha = 0.08f),
            ),
        )
        else -> Brush.linearGradient(
            listOf(
                Color.White,
                Color(0xFF00708A).copy(alpha = 0.24f),
                MaterialTheme.colorScheme.outlineVariant,
            ),
        )
    }

    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(cardBg, shape)
            .drawBehind {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf((if (rafel) Color(0xFFFFCA58) else Color(0xFF4CD3EE)).copy(alpha = if (dark) 0.18f else 0.10f), Color.Transparent),
                        center = Offset(size.width * 0.14f, 0f),
                        radius = size.width * 0.65f,
                    ),
                    center = Offset(size.width * 0.14f, 0f),
                    radius = size.width * 0.65f,
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf((if (rafel) Color(0xFFFF7EB6) else Color(0xFFB399FF)).copy(alpha = if (dark) 0.14f else 0.08f), Color.Transparent),
                        center = Offset(size.width * 0.90f, size.height * 0.90f),
                        radius = size.width * 0.55f,
                    ),
                    center = Offset(size.width * 0.90f, size.height * 0.90f),
                    radius = size.width * 0.55f,
                )
            }
            .border(1.dp, borderBrush, shape)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .background(
                        Brush.linearGradient(
                            if (rafel) {
                                listOf(Color(0xFFFFCA58).copy(alpha = 0.28f), Color(0xFFFF7EB6).copy(alpha = 0.22f))
                            } else {
                                listOf(Color(0xFF4CD3EE).copy(alpha = 0.28f), Color(0xFFB399FF).copy(alpha = 0.22f))
                            },
                        ),
                        RoundedCornerShape(14.dp),
                    )
                    .border(1.dp, (if (rafel) Color(0xFFFFCA58) else Color(0xFF4CD3EE)).copy(alpha = 0.45f), RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = ActivityIcons.Timeline,
                    contentDescription = null,
                    tint = Accent,
                    modifier = Modifier.size(22.dp),
                )
            }

            Column(Modifier.weight(1f)) {
                Text(
                    "Activity Feed",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                )
                Text(
                    "What was done, not what was said · Cleared on exit",
                    style = MaterialTheme.typography.bodySmall,
                    color = Muted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            if (total > 0) {
                Box(
                    modifier = Modifier
                        .testTag("activity_clear_button")
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(50))
                        .background(MaterialTheme.colorScheme.error.copy(alpha = 0.14f))
                        .border(0.8.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.35f), RoundedCornerShape(50))
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onClear()
                        }
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        "Clear",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ActivityStatBadge("Total", total.toString(), Color(0xFFB399FF), Modifier.weight(1f))
            ActivityStatBadge("On phone", localCount.toString(), Color(0xFF4CD3EE), Modifier.weight(1f))
            ActivityStatBadge("Gemini", geminiCount.toString(), Warning, Modifier.weight(1f))
        }
    }
}

@Composable
private fun ActivityStatBadge(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    val dark = isSystemInDarkTheme()
    Row(
        modifier
            .background(if (dark) Color(0xFF151E30) else Color(0xFFF3F6FB), RoundedCornerShape(14.dp))
            .border(0.8.dp, color.copy(alpha = 0.28f), RoundedCornerShape(14.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = Muted, maxLines = 1)
        Text(value, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = color)
    }
}

@Composable
private fun ActivityFilterRow(
    selected: ActivityFilter,
    total: Int,
    localCount: Int,
    geminiCount: Int,
    onSelect: (ActivityFilter) -> Unit,
) {
    val dark = isSystemInDarkTheme()
    val haptic = LocalHapticFeedback.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ActivityFilter.entries.forEach { option ->
            val isSelected = selected == option
            val count = when (option) {
                ActivityFilter.All -> total
                ActivityFilter.Local -> localCount
                ActivityFilter.Gemini -> geminiCount
            }
            val tint = when (option) {
                ActivityFilter.All -> Color(0xFFB399FF)
                ActivityFilter.Local -> Color(0xFF4CD3EE)
                ActivityFilter.Gemini -> Warning
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .testTag(option.tag)
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(50))
                    .background(
                        if (isSelected) tint.copy(alpha = if (dark) 0.22f else 0.14f)
                        else if (dark) Color(0xA6121827) else Color(0xE8FFFFFF),
                    )
                    .border(
                        width = if (isSelected) 1.dp else 0.75.dp,
                        color = if (isSelected) tint.copy(alpha = 0.65f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                        shape = RoundedCornerShape(50),
                    )
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelect(option)
                    }
                    .padding(horizontal = 10.dp, vertical = 9.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (count > 0) "${option.label} ($count)" else option.label,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                    ),
                    color = if (isSelected) tint else Muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun ActivityEmptyStateCard(
    hasAnyEntries: Boolean,
    filter: ActivityFilter,
    modifier: Modifier = Modifier,
) {
    val rafel = isRafel
    val dark = rafel || isSystemInDarkTheme()
    val shape = RoundedCornerShape(24.dp)
    val cardBg = when {
        rafel -> Color(0xC014101B)
        dark -> Color(0xB8121827)
        else -> Color(0xECFFFFFF)
    }
    val borderBrush = when {
        rafel -> Brush.linearGradient(listOf(Color(0xFFFFCA58).copy(alpha = 0.34f), Color(0xFFFF7EB6).copy(alpha = 0.24f), Color.White.copy(alpha = 0.05f)))
        dark -> Brush.linearGradient(listOf(Color.White.copy(alpha = 0.20f), Color(0xFFB399FF).copy(alpha = 0.24f), Color.White.copy(alpha = 0.05f)))
        else -> Brush.linearGradient(listOf(Color.White, Color(0xFF00708A).copy(alpha = 0.18f), MaterialTheme.colorScheme.outlineVariant))
    }

    Column(
        modifier
            .clip(shape)
            .background(cardBg, shape)
            .border(1.dp, borderBrush, shape)
            .padding(horizontal = 20.dp, vertical = 26.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .size(76.dp)
                .background(
                    Brush.radialGradient(
                        if (rafel) {
                            listOf(Color(0xFFFFCA58).copy(alpha = 0.28f), Color(0xFFFF7EB6).copy(alpha = 0.14f), Color.Transparent)
                        } else {
                            listOf(Color(0xFF4CD3EE).copy(alpha = 0.28f), Color(0xFFB399FF).copy(alpha = 0.14f), Color.Transparent)
                        },
                    ),
                    CircleShape,
                )
                .border(1.dp, (if (rafel) Color(0xFFFFCA58) else Color(0xFF4CD3EE)).copy(alpha = 0.35f), CircleShape)
                .padding(8.dp),
            contentAlignment = Alignment.Center,
        ) {
            if (rafel) {
                RafelOrb(phase = app.shilex.android.assistant.Phase.Off, modifier = Modifier.size(56.dp))
            } else {
                Image(
                    painter = painterResource(R.drawable.img_jarvis_buddy_body),
                    contentDescription = "JARVIS companion",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(56.dp),
                )
            }
        }

        Text(
            text = if (hasAnyEntries) "No ${filter.label.lowercase()} actions yet" else "Nothing logged yet",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            textAlign = TextAlign.Center,
        )

        Text(
            text = if (hasAnyEntries) {
                "Switch tabs above or run a new command to see ${filter.label.lowercase()} actions here."
            } else {
                "Say \"Hey Jarvis\" or tap a quick action on Home — every task and phone action shows up here."
            },
            style = MaterialTheme.typography.bodySmall,
            color = Muted,
            textAlign = TextAlign.Center,
        )

        if (!hasAnyEntries) {
            Row(
                modifier = Modifier.padding(top = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Pill("\"Torch on karo\"", Accent, dot = false)
                Pill("\"Kitni battery hai?\"", if (rafel) Color(0xFFFF7EB6) else Color(0xFFB399FF), dot = false)
            }
        }
    }
}

@Composable
private fun ActivityGlassCard(entry: ActivityLog.Entry) {
    val rafel = isRafel
    val dark = rafel || isSystemInDarkTheme()
    val tint = if (entry.local) Accent else Warning
    val shape = RoundedCornerShape(20.dp)
    val cardBg = when {
        rafel -> Color(0xC014101B)
        dark -> Color(0xB8121827)
        else -> Color(0xECFFFFFF)
    }
    val borderBrush = if (dark) {
        Brush.linearGradient(listOf(Color.White.copy(alpha = 0.18f), tint.copy(alpha = 0.24f), Color.White.copy(alpha = 0.05f)))
    } else {
        Brush.linearGradient(listOf(Color.White, tint.copy(alpha = 0.20f), MaterialTheme.colorScheme.outlineVariant))
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(cardBg, shape)
            .border(1.dp, borderBrush, shape)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .background(
                    Brush.linearGradient(listOf(tint.copy(alpha = 0.26f), tint.copy(alpha = 0.10f))),
                    RoundedCornerShape(11.dp),
                )
                .border(0.8.dp, tint.copy(alpha = 0.36f), RoundedCornerShape(11.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = if (entry.local) ActivityIcons.Bolt else ActivityIcons.Sparkle,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(18.dp),
            )
        }

        Column(Modifier.weight(1f)) {
            Text(
                entry.what,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (entry.result.isNotBlank()) {
                Text(
                    entry.result,
                    style = MaterialTheme.typography.bodySmall,
                    color = Muted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }

        Column(horizontalAlignment = Alignment.End) {
            Pill(if (entry.local) "On phone" else "Gemini", tint, dot = false)
            Text(
                SimpleDateFormat("h:mm a", Locale.ENGLISH).format(Date(entry.at)),
                style = MaterialTheme.typography.bodySmall,
                color = Muted,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}

@Composable
fun ActivityRow(entry: ActivityLog.Entry) {
    val tint = if (entry.local) Accent else Warning
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp, horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .background(tint, CircleShape),
        )
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(entry.what, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(entry.result, style = MaterialTheme.typography.bodySmall, color = Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.width(8.dp))
        Column(horizontalAlignment = Alignment.End) {
            Pill(if (entry.local) "On phone" else "Gemini", tint, dot = false)
            Text(
                SimpleDateFormat("h:mm a", Locale.ENGLISH).format(Date(entry.at)),
                style = MaterialTheme.typography.bodySmall,
                color = Muted,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}

private object ActivityIcons {
    val Timeline: ImageVector by lazy {
        ImageVector.Builder("Timeline", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2.0f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(12f, 6f)
                verticalLineTo(12f)
                lineTo(16f, 14f)
                moveTo(21f, 12f)
                curveTo(21f, 16.97f, 16.97f, 21f, 12f, 21f)
                curveTo(7.03f, 21f, 3f, 16.97f, 3f, 12f)
                curveTo(3f, 7.03f, 7.03f, 3f, 12f, 3f)
                curveTo(16.97f, 3f, 21f, 7.03f, 21f, 12f)
                close()
            }
        }.build()
    }

    val Bolt: ImageVector by lazy {
        ImageVector.Builder("ActivityBolt", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2.0f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(13f, 2f)
                lineTo(4f, 14f)
                horizontalLineTo(12f)
                lineTo(11f, 22f)
                lineTo(20f, 10f)
                horizontalLineTo(12f)
                close()
            }
        }.build()
    }

    val Sparkle: ImageVector by lazy {
        ImageVector.Builder("ActivitySparkle", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = SolidColor(Color.Black)) {
                moveTo(12f, 2f)
                lineTo(14.3f, 9.7f)
                lineTo(22f, 12f)
                lineTo(14.3f, 14.3f)
                lineTo(12f, 22f)
                lineTo(9.7f, 14.3f)
                lineTo(2f, 12f)
                lineTo(9.7f, 9.7f)
                close()
            }
        }.build()
    }
}
