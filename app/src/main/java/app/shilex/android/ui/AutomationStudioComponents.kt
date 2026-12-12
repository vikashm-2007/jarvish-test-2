package app.shilex.android.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.shilex.android.Branding
import app.shilex.android.R
import app.shilex.android.automation.AutomationEngineState
import app.shilex.android.automation.AutomationRoutine
import app.shilex.android.camera.VisionMode

@Composable
internal fun AutomationDeckHeader(
    isRunning: Boolean,
    activeCount: Int,
    onLaunchVision: (VisionMode) -> Unit,
) {
    val dark = isSystemInDarkTheme()
    val deckShape = RoundedCornerShape(26.dp)
    val deckBg = if (dark) {
        Brush.linearGradient(listOf(Color(0xD8161E34), Color(0xC8101524)))
    } else {
        Brush.linearGradient(listOf(Color(0xF6FFFFFF), Color(0xECF1F5FC)))
    }
    val deckBorder = if (dark) {
        Brush.linearGradient(
            listOf(
                Color(0xFF4CD3EE).copy(alpha = 0.44f),
                Color(0xFFB399FF).copy(alpha = 0.34f),
                Color.White.copy(alpha = 0.08f),
            ),
        )
    } else {
        Brush.linearGradient(
            listOf(
                Color.White,
                Color(0xFF4CD3EE).copy(alpha = 0.38f),
                MaterialTheme.colorScheme.outlineVariant,
            ),
        )
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(deckShape)
            .background(deckBg)
            .drawBehind {
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(Color(0x384CD3EE), Color.Transparent),
                        center = Offset(size.width * 0.85f, 16.dp.toPx()),
                        radius = size.width * 0.65f,
                    ),
                    center = Offset(size.width * 0.85f, 16.dp.toPx()),
                    radius = size.width * 0.65f,
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(Color(0x30B399FF), Color.Transparent),
                        center = Offset(size.width * 0.14f, size.height * 0.88f),
                        radius = size.width * 0.55f,
                    ),
                    center = Offset(size.width * 0.14f, size.height * 0.88f),
                    radius = size.width * 0.55f,
                )
            }
            .border(1.dp, deckBorder, deckShape)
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
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(Brush.radialGradient(listOf(Color(0x554CD3EE), Color(0x28B399FF))))
                    .border(
                        1.2.dp,
                        Brush.linearGradient(listOf(Color(0xFF4CD3EE), Color(0xFFB399FF))),
                        CircleShape,
                    )
                    .padding(4.dp),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    painter = painterResource(R.drawable.img_jarvis_buddy_wave),
                    contentDescription = "${Branding.ASSISTANT_NAME} automations",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize(),
                )
            }

            Column(Modifier.weight(1f)) {
                Text(
                    "Automation Studio",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                )
                Text(
                    "Vision tools, smart workflows & voice triggers",
                    style = MaterialTheme.typography.bodySmall,
                    color = Muted,
                )
            }

            Pill(
                text = if (isRunning) "Running" else "$activeCount Active",
                color = if (isRunning) Color(0xFF4CD3EE) else Color(0xFFB399FF),
                dot = true,
            )
        }

        // 2x2 Smart Camera Vision Quick-Launch Bento Grid
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            VisionBentoTile(
                title = "AI Vision",
                subtitle = "Analyze scene",
                accent = Color(0xFFB399FF),
                icon = AutomationIcons.Sparkle,
                modifier = Modifier
                    .weight(1f)
                    .testTag("open_camera_vision_button"),
                onClick = { onLaunchVision(VisionMode.AI_ANALYZE) },
            )
            VisionBentoTile(
                title = "QR & Barcode",
                subtitle = "Instant scan",
                accent = Color(0xFF4CD3EE),
                icon = AutomationIcons.QrCode,
                modifier = Modifier.weight(1f),
                onClick = { onLaunchVision(VisionMode.QR_BARCODE) },
            )
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            VisionBentoTile(
                title = "Read Text",
                subtitle = "Live OCR",
                accent = Color(0xFF5EEAD4),
                icon = AutomationIcons.TextScan,
                modifier = Modifier.weight(1f),
                onClick = { onLaunchVision(VisionMode.OCR_TEXT) },
            )
            VisionBentoTile(
                title = "Object Detect",
                subtitle = "Identify items",
                accent = Color(0xFFFFB454),
                icon = AutomationIcons.CameraEye,
                modifier = Modifier.weight(1f),
                onClick = { onLaunchVision(VisionMode.OBJECT_DETECT) },
            )
        }
    }
}

@Composable
private fun VisionBentoTile(
    title: String,
    subtitle: String,
    accent: Color,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val dark = isSystemInDarkTheme()
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.95f else 1f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMedium),
        label = "vision_bento_$title",
    )
    val bgColor by animateColorAsState(
        targetValue = if (dark) Color(0xA6161F33) else Color(0xFFF3F6FC),
        animationSpec = tween(200),
        label = "vision_bg_$title",
    )

    val tileShape = RoundedCornerShape(18.dp)
    Row(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(tileShape)
            .background(bgColor, tileShape)
            .drawBehind {
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(accent.copy(alpha = if (dark) 0.22f else 0.12f), Color.Transparent),
                        center = Offset(18.dp.toPx(), size.height * 0.5f),
                        radius = size.width * 0.65f,
                    ),
                    center = Offset(18.dp.toPx(), size.height * 0.5f),
                    radius = size.width * 0.65f,
                )
            }
            .border(0.9.dp, accent.copy(alpha = if (dark) 0.36f else 0.28f), tileShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                },
            )
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .background(accent.copy(alpha = 0.18f), RoundedCornerShape(10.dp))
                .border(0.75.dp, accent.copy(alpha = 0.40f), RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = accent,
                modifier = Modifier.size(17.dp),
            )
        }
        Column(Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
internal fun RunningEngineBanner(
    engineState: AutomationEngineState,
    onStop: () -> Unit,
) {
    val dark = isSystemInDarkTheme()
    val bannerShape = RoundedCornerShape(20.dp)
    val accent = Color(0xFF4CD3EE)
    val progress = if (engineState.totalSteps > 0) {
        (engineState.currentStepIndex.toFloat() / engineState.totalSteps.toFloat()).coerceIn(0.08f, 1f)
    } else {
        0.5f
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(bannerShape)
            .background(if (dark) Color(0xD0122238) else Color(0xFFEAF7FC))
            .border(1.dp, accent.copy(alpha = 0.55f), bannerShape)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    "Running: ${engineState.activeRoutineName}",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                )
                Text(
                    "Step ${engineState.currentStepIndex}/${engineState.totalSteps}: ${engineState.currentStepLabel}",
                    style = MaterialTheme.typography.bodySmall,
                    color = Muted,
                )
            }
            TextButton(
                onClick = onStop,
                modifier = Modifier.testTag("stop_automation_button"),
            ) {
                Text("Stop", color = Warning, fontWeight = FontWeight.SemiBold)
            }
        }
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(RoundedCornerShape(50)),
            color = accent,
            trackColor = accent.copy(alpha = 0.2f),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SmartRoutineCard(
    routine: AutomationRoutine,
    onToggle: (Boolean) -> Unit,
    onRun: () -> Unit,
) {
    val dark = isSystemInDarkTheme()
    val haptic = LocalHapticFeedback.current
    val accent = if (routine.enabled) Color(0xFF4CD3EE) else Muted
    val cardShape = RoundedCornerShape(18.dp)
    val cardBg = if (dark) {
        if (routine.enabled) Color(0x8A182238) else Color(0x55121826)
    } else {
        if (routine.enabled) Color(0xFFF6FAFF) else Color(0xFFF2F4F8)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp)
            .clip(cardShape)
            .background(cardBg, cardShape)
            .border(
                0.9.dp,
                if (routine.enabled) accent.copy(alpha = 0.34f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                cardShape,
            )
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    routine.name,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = if (routine.enabled) MaterialTheme.colorScheme.onSurface else Muted,
                )
                val trigger = routine.triggerPhrases.firstOrNull()
                if (!trigger.isNullOrBlank()) {
                    Text(
                        "Say \"$trigger\"",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (routine.enabled) Color(0xFFB399FF) else Muted,
                        modifier = Modifier.padding(top = 1.dp),
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            Switch(
                checked = routine.enabled,
                onCheckedChange = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onToggle(it)
                },
                modifier = Modifier.testTag("toggle_routine_${routine.id}"),
                colors = SwitchDefaults.colors(
                    checkedThumbColor = if (dark) Color(0xFF0A0E17) else Color.White,
                    checkedTrackColor = if (dark) Color(0xFF4CD3EE) else Color(0xFF007AFF),
                    uncheckedThumbColor = Muted,
                    uncheckedTrackColor = if (dark) Color(0xFF1A2234) else Color(0xFFE3E8F2),
                ),
            )
        }

        // Visual step chips
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            routine.steps.forEachIndexed { i, step ->
                Box(
                    modifier = Modifier
                        .background(
                            if (dark) Color(0x22FFFFFF) else Color(0xFFE9EFF8),
                            RoundedCornerShape(8.dp),
                        )
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                ) {
                    Text(
                        "${i + 1}. ${step.describe()}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (routine.enabled) MaterialTheme.colorScheme.onSurface else Muted,
                    )
                }
            }
        }

        if (routine.enabled) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                Row(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(50))
                        .background(
                            Brush.linearGradient(listOf(Color(0xFF4CD3EE), Color(0xFFB399FF))),
                        )
                        .testTag("run_routine_${routine.id}")
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onRun()
                        }
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = AutomationIcons.Play,
                        contentDescription = null,
                        tint = Color(0xFF090D16),
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        "Run Now",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = Color(0xFF090D16),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CreateVoiceRoutineDialog(
    onDismiss: () -> Unit,
    onSave: (name: String, steps: List<String>) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var customStep by remember { mutableStateOf("") }
    val presets = remember {
        listOf(
            "What's on today?",
            "Battery check",
            "Alarm at 6:30 AM",
            "Volume 30%",
            "Turn torch off",
            "Weather update",
        )
    }
    var selectedSteps by remember { mutableStateOf(listOf<String>()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Voice Routine") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Say the routine name anytime to run its steps automatically.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Muted,
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Routine trigger name (e.g. Night Mode)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text("Quick steps", style = MaterialTheme.typography.labelMedium, color = Muted)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    presets.forEach { preset ->
                        val active = preset in selectedSteps
                        FilterChip(
                            selected = active,
                            onClick = {
                                selectedSteps = if (active) selectedSteps - preset else selectedSteps + preset
                            },
                            label = { Text(preset, style = MaterialTheme.typography.labelSmall) },
                        )
                    }
                }
                OutlinedTextField(
                    value = customStep,
                    onValueChange = { customStep = it },
                    label = { Text("Extra step (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            val allSteps = (selectedSteps + listOfNotNull(customStep.trim().takeIf { it.isNotEmpty() })).distinct()
            TextButton(
                enabled = name.trim().isNotEmpty() && allSteps.isNotEmpty(),
                onClick = { onSave(name.trim(), allSteps) },
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

internal object AutomationIcons {
    val Sparkle: ImageVector by lazy {
        ImageVector.Builder("AutoSparkle", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = SolidColor(Color.Black)) {
                moveTo(12f, 3f)
                curveTo(12.6f, 8.2f, 14.2f, 9.8f, 19.4f, 10.4f)
                curveTo(14.2f, 11f, 12.6f, 12.6f, 12f, 17.8f)
                curveTo(11.4f, 12.6f, 9.8f, 11f, 4.6f, 10.4f)
                curveTo(9.8f, 9.8f, 11.4f, 8.2f, 12f, 3f)
                close()
                moveTo(18.5f, 15f)
                curveTo(18.7f, 16.9f, 19.3f, 17.5f, 21.2f, 17.7f)
                curveTo(19.3f, 17.9f, 18.7f, 18.5f, 18.5f, 20.4f)
                curveTo(18.3f, 18.5f, 17.7f, 17.9f, 15.8f, 17.7f)
                curveTo(17.7f, 17.5f, 18.3f, 16.9f, 18.5f, 15f)
                close()
            }
        }.build()
    }

    val Bolt: ImageVector by lazy {
        ImageVector.Builder("AutoBolt", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = SolidColor(Color.Black)) {
                moveTo(13.2f, 2.5f)
                lineTo(5.5f, 13.2f)
                horizontalLineTo(11.5f)
                lineTo(10.3f, 21.5f)
                lineTo(18.5f, 10.8f)
                horizontalLineTo(12.5f)
                close()
            }
        }.build()
    }

    val Play: ImageVector by lazy {
        ImageVector.Builder("AutoPlay", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = SolidColor(Color.Black)) {
                moveTo(7.5f, 5.2f)
                lineTo(18.5f, 12f)
                lineTo(7.5f, 18.8f)
                close()
            }
        }.build()
    }

    val Wave: ImageVector by lazy {
        ImageVector.Builder("AutoWave", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2.0f,
                strokeLineCap = StrokeCap.Round,
            ) {
                moveTo(4f, 12f); verticalLineTo(12.1f)
                moveTo(8f, 8f); verticalLineTo(16f)
                moveTo(12f, 5f); verticalLineTo(19f)
                moveTo(16f, 8.5f); verticalLineTo(15.5f)
                moveTo(20f, 11f); verticalLineTo(13f)
            }
        }.build()
    }

    val Chip: ImageVector by lazy {
        ImageVector.Builder("AutoChip", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(7f, 7f); horizontalLineTo(17f); verticalLineTo(17f); horizontalLineTo(7f); close()
                moveTo(10f, 3.5f); verticalLineTo(7f)
                moveTo(14f, 3.5f); verticalLineTo(7f)
                moveTo(10f, 17f); verticalLineTo(20.5f)
                moveTo(14f, 17f); verticalLineTo(20.5f)
                moveTo(3.5f, 10f); horizontalLineTo(7f)
                moveTo(3.5f, 14f); horizontalLineTo(7f)
                moveTo(17f, 10f); horizontalLineTo(20.5f)
                moveTo(17f, 14f); horizontalLineTo(20.5f)
            }
        }.build()
    }

    val CheckShield: ImageVector by lazy {
        ImageVector.Builder("AutoCheckShield", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(12f, 3.2f)
                lineTo(19f, 6.2f)
                verticalLineTo(11.6f)
                curveTo(19f, 16.2f, 15.9f, 19.7f, 12f, 21f)
                curveTo(8.1f, 19.7f, 5f, 16.2f, 5f, 11.6f)
                verticalLineTo(6.2f)
                close()
                moveTo(9.2f, 12.2f); lineTo(11.2f, 14.2f); lineTo(15f, 10.2f)
            }
        }.build()
    }

    val QrCode: ImageVector by lazy {
        ImageVector.Builder("AutoQr", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(4f, 4f); horizontalLineTo(10f); verticalLineTo(10f); horizontalLineTo(4f); close()
                moveTo(14f, 4f); horizontalLineTo(20f); verticalLineTo(10f); horizontalLineTo(14f); close()
                moveTo(4f, 14f); horizontalLineTo(10f); verticalLineTo(20f); horizontalLineTo(4f); close()
                moveTo(14f, 14f); horizontalLineTo(17f); verticalLineTo(17f)
                moveTo(20f, 14f); verticalLineTo(20f); horizontalLineTo(14f)
            }
        }.build()
    }

    val TextScan: ImageVector by lazy {
        ImageVector.Builder("AutoTextScan", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(4f, 7f); verticalLineTo(4f); horizontalLineTo(7f)
                moveTo(17f, 4f); horizontalLineTo(20f); verticalLineTo(7f)
                moveTo(4f, 17f); verticalLineTo(20f); horizontalLineTo(7f)
                moveTo(17f, 20f); horizontalLineTo(20f); verticalLineTo(17f)
                moveTo(8f, 9.5f); horizontalLineTo(16f)
                moveTo(8f, 14.5f); horizontalLineTo(14f)
            }
        }.build()
    }

    val CameraEye: ImageVector by lazy {
        ImageVector.Builder("AutoEye", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(3f, 12f)
                curveTo(5.5f, 7.2f, 8.8f, 5.5f, 12f, 5.5f)
                curveTo(15.2f, 5.5f, 18.5f, 7.2f, 21f, 12f)
                curveTo(18.5f, 16.8f, 15.2f, 18.5f, 12f, 18.5f)
                curveTo(8.8f, 18.5f, 5.5f, 16.8f, 3f, 12f)
                close()
                moveTo(12f, 9.2f)
                curveTo(13.55f, 9.2f, 14.8f, 10.45f, 14.8f, 12f)
                curveTo(14.8f, 13.55f, 13.55f, 14.8f, 12f, 14.8f)
                curveTo(10.45f, 14.8f, 9.2f, 13.55f, 9.2f, 12f)
                curveTo(9.2f, 10.45f, 10.45f, 9.2f, 12f, 9.2f)
                close()
            }
        }.build()
    }
}
