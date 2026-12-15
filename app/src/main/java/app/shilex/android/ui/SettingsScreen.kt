package app.shilex.android.ui

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.shilex.android.Branding
import app.shilex.android.R
import app.shilex.android.assistant.AssistantViewModel
import app.shilex.android.control.ControlService
import app.shilex.android.data.Settings as AppSettings
import app.shilex.android.memory.MemoryStore
import app.shilex.android.messaging.MessagingHub
import app.shilex.android.notify.NotificationWatch
import app.shilex.android.orb.FloatingOrb

@Composable
fun SettingsScreen(assistant: AssistantViewModel) {
    val context = LocalContext.current
    val prefs = remember { AppSettings(context) }
    val state by assistant.state.collectAsStateWithLifecycle()
    val wakeOn by assistant.wakeWord.collectAsStateWithLifecycle()

    var localOn by remember { mutableStateOf(assistant.localCommands) }
    var networkOn by remember { mutableStateOf(assistant.networkSpeech) }
    var engine by remember { mutableStateOf(assistant.speechEngine) }
    var batteryExempt by remember { mutableStateOf(assistant.batteryExempt) }
    var handsFree by remember { mutableStateOf(assistant.handsFree) }
    var orbOn by remember { mutableStateOf(prefs.floatingOrb && FloatingOrb.allowed(context)) }
    var lockScreenOn by remember { mutableStateOf(prefs.lockScreenUse) }
    var notifyOn by remember { mutableStateOf(NotificationWatch.allowed(context)) }

    val memory = remember { MemoryStore(context) }
    var notesCount by remember { mutableStateOf(memory.notes().size) }

    val toggleOrb: (Boolean) -> Unit = { on ->
        prefs.floatingOrb = on
        orbOn = on && FloatingOrb.allowed(context)
        if (on && !FloatingOrb.allowed(context)) {
            context.startActivity(
                Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }
        FloatingOrb.sync(context)
    }

    LifecycleResumeEffect(Unit) {
        batteryExempt = assistant.batteryExempt
        engine = assistant.speechEngine
        orbOn = prefs.floatingOrb && FloatingOrb.allowed(context)
        lockScreenOn = prefs.lockScreenUse
        notifyOn = NotificationWatch.allowed(context)
        notesCount = memory.notes().size
        onPauseOrDispose { }
    }
    val open = { action: String -> context.startActivity(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Spacer(Modifier.height(4.dp))

        // Unique Futuristic Command Deck Hero + 2x2 Quick-Toggle Bento Grid
        SettingsCommandDeckHeader(
            hasKey = state.hasKey,
            wakeAvailable = assistant.wakeWordAvailable,
            wakeOn = wakeOn,
            onWakeToggle = { assistant.setWakeWord(it) },
            handsFree = handsFree,
            onHandsFreeToggle = {
                handsFree = it
                assistant.handsFree = it
            },
            orbOn = orbOn,
            onOrbToggle = toggleOrb,
            lockScreenOn = lockScreenOn,
            onLockToggle = {
                lockScreenOn = it
                prefs.lockScreenUse = it
            },
            onOpenKey = {
                if (state.hasKey) assistant.forgetKey()
                assistant.addingKey = true
            },
        )

        // 1. Assistant & AI (Expanded by default for quick access)
        GlassAccordionSection(
            title = "Assistant & AI",
            subtitle = "Gemini key, default app, language & interruptions",
            icon = SettingsIcons.Sparkle,
            iconTint = Color(0xFFB399FF),
            badge = if (state.hasKey) "Key Ready" else "Offline",
            badgeColor = if (state.hasKey) Color(0xFF4CD3EE) else Muted,
            initiallyExpanded = true,
        ) {
            if (state.hasKey) {
                InfoRow(
                    "Gemini API key",
                    "Encrypted with Android Keystore on this phone for complex questions & requests.",
                ) {
                    TextButton(onClick = {
                        assistant.forgetKey()
                        assistant.addingKey = true
                    }) { Text("Replace") }
                }
            } else {
                InfoRow(
                    "Gemini API key",
                    "Not added yet. Local phone commands work offline; add your key for Gemini.",
                ) {
                    TextButton(onClick = { assistant.addingKey = true }) { Text("Add") }
                }
            }
            SettingDivider()
            InfoRow("Default digital assistant", "Long-press power/Home or swipe a corner to launch ${Branding.ASSISTANT_NAME}.") {
                TextButton(onClick = { open(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS) }) { Text("Open") }
            }
            SettingDivider()
            LanguageRow(assistant.replyLanguage) { assistant.replyLanguage = it }
            SettingDivider()
            VoiceRow(
                current = assistant.voice,
                onChange = { assistant.voice = it },
                onPreview = assistant::speakSample,
            )
            SettingDivider()
            var sweetTone by remember { mutableStateOf(assistant.ttsSweetTone) }
            SwitchRow(
                "Sweet offline voice tone",
                "Uses a warm, gentle voice & pitch for quick on-phone replies.",
                sweetTone,
            ) {
                sweetTone = it
                assistant.ttsSweetTone = it
            }
            SettingDivider()
            var talkOn by remember { mutableStateOf(assistant.talkOver) }
            SwitchRow(
                "Talk over ${Branding.ASSISTANT_NAME}",
                "Interrupt while it speaks to ask something new right away.",
                talkOn,
            ) {
                talkOn = it
                assistant.talkOver = it
            }
            SettingDivider()
            var waveOn by remember { mutableStateOf(assistant.waveToStop) }
            SwitchRow(
                "Wave to interrupt",
                "Wave a hand above the top sensor to stop speech mid-sentence.",
                waveOn,
            ) {
                waveOn = it
                assistant.waveToStop = it
            }
        }

        // 2. Voice & Speech Engine
        GlassAccordionSection(
            title = "Voice & Speech Engine",
            subtitle = "Wake word, hands-free nav & speech recognition",
            icon = SettingsIcons.MicWave,
            iconTint = Color(0xFF4CD3EE),
            badge = shortEngineLabel(engine),
            badgeColor = Color(0xFF4CD3EE),
        ) {
            VoiceAndSpeechRows(
                assistant = assistant,
                wakeOn = wakeOn,
                localOn = localOn,
                onLocalChange = {
                    localOn = it
                    assistant.localCommands = it
                },
                networkOn = networkOn,
                onNetworkChange = {
                    networkOn = it
                    assistant.networkSpeech = it
                    engine = assistant.speechEngine
                },
                engineText = engineText(engine),
                handsFreeOverride = handsFree,
                onHandsFreeChange = {
                    handsFree = it
                    assistant.handsFree = it
                },
            )
        }

        // 3. Overlay & Lock Screen
        GlassAccordionSection(
            title = "Overlay & Lock Screen",
            subtitle = "Floating buddy bubble & locked-phone actions",
            icon = SettingsIcons.Display,
            iconTint = Color(0xFF7FA8FF),
            badge = if (orbOn || lockScreenOn) "Active" else "Off",
            badgeColor = if (orbOn || lockScreenOn) Color(0xFF7FA8FF) else Muted,
        ) {
            SwitchRow(
                "Floating buddy over apps",
                "Shows a small floating orb over other apps (tap to talk, double-tap to type).",
                orbOn,
                onChange = toggleOrb,
            )
            SettingDivider()
            LockScreenRows(
                lockOnOverride = lockScreenOn,
                onLockChange = {
                    lockScreenOn = it
                    prefs.lockScreenUse = it
                },
            )
        }

        // 4. Notifications & Messaging Hub
        GlassAccordionSection(
            title = "Notifications & Messaging",
            subtitle = "Missed alerts briefing, WhatsApp, Telegram & replies",
            icon = SettingsIcons.BellChat,
            iconTint = Color(0xFFFFB454),
            badge = if (notifyOn) "Synced" else "Off",
            badgeColor = if (notifyOn) Color(0xFFFFB454) else Muted,
        ) {
            BriefingRows()
            SettingDivider()
            MessagingHubRows()
        }

        // 5. Memory, Routines & Personalization
        GlassAccordionSection(
            title = "Memory & Personalization",
            subtitle = "Custom routines, habits & saved notes",
            icon = SettingsIcons.Memory,
            iconTint = Color(0xFFC59BFF),
            badge = "$notesCount Note${if (notesCount == 1) "" else "s"}",
            badgeColor = Color(0xFFC59BFF),
        ) {
            var learnOn by remember { mutableStateOf(assistant.learning) }
            var learned by remember { mutableStateOf(assistant.learnedSummary()) }
            RoutinesRows()
            SettingDivider()
            SwitchRow(
                "Learn from how I use ${Branding.ASSISTANT_NAME}",
                "On-device only: tracks preferred actions & custom phrases without uploading contacts.",
                learnOn,
            ) {
                learnOn = it
                assistant.learning = it
            }
            SettingDivider()
            InfoRow("Learned usage habits", learned) {
                TextButton(onClick = {
                    assistant.forgetLearned()
                    learned = assistant.learnedSummary()
                }) { Text("Forget") }
            }
            SettingDivider()
            InfoRow(
                "Saved notes",
                if (notesCount == 0) "No notes saved on this phone." else "$notesCount note(s) remembered on this phone only.",
            ) {
                if (notesCount > 0) TextButton(onClick = { memory.clearNotes().also { notesCount = 0 } }) { Text("Forget all") }
            }
        }

        // 6. Permissions & Privacy
        val controlOn = ControlService.instance != null
        GlassAccordionSection(
            title = "Permissions & Privacy",
            subtitle = "Accessibility control, battery & data boundary",
            icon = SettingsIcons.Shield,
            iconTint = Color(0xFF5EEAD4),
            badge = if (controlOn && batteryExempt) "Ready" else "Review",
            badgeColor = if (controlOn && batteryExempt) Color(0xFF5EEAD4) else Warning,
        ) {
            ControlCard(Modifier.padding(vertical = 8.dp), showWhenOn = true)
            SettingDivider()
            InfoRow(
                "Background running (Battery)",
                if (batteryExempt) "Allowed. Wake word won't be killed in standby." else "Allow Unrestricted battery so the wake word stays reliable.",
            ) {
                TextButton(onClick = { open(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS) }) { Text("Open") }
            }
            SettingDivider()
            UsageStatsRow(assistant)
            SettingDivider()
            ExpandableInfoRow(
                title = "What leaves this phone",
                summary = "Wake word & local commands stay offline; Gemini runs only when needed.",
                expandedText = "Wake word detection, local phone commands, routines, notes and voice navigation stay on this phone. " +
                    "Only requests the phone can't handle locally (plus your typed/spoken prompt, or screen text if you ask about it) " +
                    "are sent to Google's Gemini API using your own key. In standby, Gemini is disconnected.",
            )
        }

        SupportSection()

        // Signature Footer Capsule
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 2.dp, bottom = 14.dp),
            contentAlignment = Alignment.Center,
        ) {
            Pill(
                text = "${Branding.ASSISTANT_NAME} v${versionName(context)} · Built for Hands-Free Control",
                color = Muted,
                dot = false,
            )
        }
    }
}

@Composable
private fun SettingsCommandDeckHeader(
    hasKey: Boolean,
    wakeAvailable: Boolean,
    wakeOn: Boolean,
    onWakeToggle: (Boolean) -> Unit,
    handsFree: Boolean,
    onHandsFreeToggle: (Boolean) -> Unit,
    orbOn: Boolean,
    onOrbToggle: (Boolean) -> Unit,
    lockScreenOn: Boolean,
    onLockToggle: (Boolean) -> Unit,
    onOpenKey: () -> Unit,
) {
    val rafel = isRafel
    val dark = rafel || isSystemInDarkTheme()
    val deckShape = RoundedCornerShape(26.dp)
    val deckBg = when {
        rafel -> Brush.linearGradient(listOf(Color(0xDC1C1624), Color(0xCE100D17)))
        dark -> Brush.linearGradient(listOf(Color(0xD8161E34), Color(0xC8101524)))
        else -> Brush.linearGradient(listOf(Color(0xF6FFFFFF), Color(0xECF1F5FC)))
    }
    val deckBorder = when {
        rafel -> Brush.linearGradient(
            listOf(
                Color(0xFFFFCA58).copy(alpha = 0.52f),
                Color(0xFFFF7EB6).copy(alpha = 0.30f),
                Color.White.copy(alpha = 0.08f),
            ),
        )
        dark -> Brush.linearGradient(
            listOf(
                Color(0xFFB399FF).copy(alpha = 0.45f),
                Color(0xFF4CD3EE).copy(alpha = 0.30f),
                Color.White.copy(alpha = 0.08f),
            ),
        )
        else -> Brush.linearGradient(
            listOf(
                Color.White,
                Color(0xFFCBB8FF).copy(alpha = 0.45f),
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
                        listOf(if (rafel) Color(0x3DFFCA58) else Color(0x3DB399FF), Color.Transparent),
                        center = Offset(size.width * 0.85f, 16.dp.toPx()),
                        radius = size.width * 0.65f,
                    ),
                    center = Offset(size.width * 0.85f, 16.dp.toPx()),
                    radius = size.width * 0.65f,
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(if (rafel) Color(0x28FF7EB6) else Color(0x284CD3EE), Color.Transparent),
                        center = Offset(size.width * 0.15f, size.height * 0.9f),
                        radius = size.width * 0.55f,
                    ),
                    center = Offset(size.width * 0.15f, size.height * 0.9f),
                    radius = size.width * 0.55f,
                )
            }
            .border(1.dp, deckBorder, deckShape)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Top Command Deck identity bar with Buddy Avatar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            if (rafel) listOf(Color(0x55FFCA58), Color(0x22FF7EB6)) else listOf(Color(0x55B399FF), Color(0x224CD3EE)),
                        ),
                    )
                    .border(
                        1.2.dp,
                        Brush.linearGradient(if (rafel) listOf(Color(0xFFFFCA58), Color(0xFFFF7EB6)) else listOf(Color(0xFFB399FF), Color(0xFF4CD3EE))),
                        CircleShape,
                    )
                    .padding(4.dp),
                contentAlignment = Alignment.Center,
            ) {
                if (rafel) {
                    RafelOrb(phase = app.shilex.android.assistant.Phase.Off, modifier = Modifier.fillMaxSize())
                } else {
                    Image(
                        painter = painterResource(R.drawable.img_jarvis_buddy_body),
                        contentDescription = "${Branding.ASSISTANT_NAME} avatar",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }

            Column(Modifier.weight(1f)) {
                Text(
                    "Command Deck",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                )
                Text(
                    "${if (rafel) "RAFEL" else Branding.ASSISTANT_NAME} control center",
                    style = MaterialTheme.typography.bodySmall,
                    color = Muted,
                )
            }

            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .clickable(onClick = onOpenKey)
                    .background((if (hasKey) Color(0xFF4CD3EE) else Warning).copy(alpha = 0.14f))
                    .border(
                        0.8.dp,
                        (if (hasKey) Color(0xFF4CD3EE) else Warning).copy(alpha = 0.42f),
                        RoundedCornerShape(50),
                    )
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(
                    Modifier
                        .size(7.dp)
                        .background(if (hasKey) Color(0xFF4CD3EE) else Warning, CircleShape),
                )
                Text(
                    if (hasKey) "Gemini On" else "Add Key",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (hasKey) Color(0xFF4CD3EE) else Warning,
                )
            }
        }

        // 2x2 Interactive Bento Quick-Toggle Matrix
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            BentoQuickTile(
                title = "Hey Jarvis",
                status = if (!wakeAvailable) "Unavailable" else if (wakeOn) "Listening" else "Paused",
                active = wakeAvailable && wakeOn,
                enabled = wakeAvailable,
                accent = Color(0xFF4CD3EE),
                icon = SettingsIcons.MicWave,
                modifier = Modifier.weight(1f),
                onClick = { onWakeToggle(!wakeOn) },
            )
            BentoQuickTile(
                title = "Hands-Free",
                status = if (handsFree) "Voice Nav On" else "Tap Mode",
                active = handsFree,
                enabled = wakeAvailable,
                accent = Color(0xFFB399FF),
                icon = SettingsIcons.Sparkle,
                modifier = Modifier.weight(1f),
                onClick = { onHandsFreeToggle(!handsFree) },
            )
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            BentoQuickTile(
                title = "Floating Buddy",
                status = if (orbOn) "Over Apps" else "In-App Only",
                active = orbOn,
                enabled = true,
                accent = Color(0xFF7FA8FF),
                icon = SettingsIcons.Display,
                modifier = Modifier.weight(1f),
                onClick = { onOrbToggle(!orbOn) },
            )
            BentoQuickTile(
                title = "Lock Screen",
                status = if (lockScreenOn) "Unlocked Tools" else "Protected",
                active = lockScreenOn,
                enabled = true,
                accent = Color(0xFF5EEAD4),
                icon = SettingsIcons.Shield,
                modifier = Modifier.weight(1f),
                onClick = { onLockToggle(!lockScreenOn) },
            )
        }
    }
}

@Composable
private fun BentoQuickTile(
    title: String,
    status: String,
    active: Boolean,
    enabled: Boolean,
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
        label = "bento_scale_$title",
    )
    val bgColor by animateColorAsState(
        targetValue = when {
            active && dark -> accent.copy(alpha = 0.18f)
            active && !dark -> accent.copy(alpha = 0.14f)
            dark -> Color(0x99192236)
            else -> Color(0xFFEFF3FA)
        },
        animationSpec = tween(220),
        label = "bento_bg_$title",
    )
    val borderColor by animateColorAsState(
        targetValue = if (active) accent.copy(alpha = 0.58f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f),
        animationSpec = tween(220),
        label = "bento_border_$title",
    )

    val tileShape = RoundedCornerShape(18.dp)
    Column(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = if (enabled) 1f else 0.55f
            }
            .clip(tileShape)
            .background(bgColor, tileShape)
            .drawBehind {
                if (active) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(accent.copy(alpha = 0.24f), Color.Transparent),
                            center = Offset(size.width * 0.22f, size.height * 0.25f),
                            radius = size.width * 0.85f,
                        ),
                        center = Offset(size.width * 0.22f, size.height * 0.25f),
                        radius = size.width * 0.85f,
                    )
                }
            }
            .border(1.dp, borderColor, tileShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                },
            )
            .padding(horizontal = 12.dp, vertical = 11.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .background(
                        if (active) accent.copy(alpha = 0.22f) else Muted.copy(alpha = 0.12f),
                        RoundedCornerShape(9.dp),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = if (active) accent else Muted,
                    modifier = Modifier.size(16.dp),
                )
            }
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .background(if (active) accent else Muted.copy(alpha = 0.35f), CircleShape),
            )
        }
        Column {
            Text(
                title,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                status,
                style = MaterialTheme.typography.bodySmall,
                color = if (active) accent else Muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun MessagingHubRows() {
    val context = LocalContext.current
    val hub = remember { MessagingHub(context) }
    var capabilities by remember { mutableStateOf(hub.registry.allCapabilities()) }
    var autoReplyOn by remember { mutableStateOf(hub.autoReply.isMasterEnabled()) }
    var expanded by remember { mutableStateOf(false) }

    LifecycleResumeEffect(Unit) {
        capabilities = hub.registry.allCapabilities()
        autoReplyOn = hub.autoReply.isMasterEnabled()
        onPauseOrDispose { }
    }

    val installedCount = capabilities.count { it.installed }
    val enabledCount = capabilities.count { it.installed && it.enabled }

    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable { expanded = !expanded }
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text("Messaging Hub", style = MaterialTheme.typography.titleMedium)
            Text(
                "$installedCount app(s) detected · $enabledCount active for voice replies.",
                style = MaterialTheme.typography.bodySmall,
                color = Muted,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
        TextButton(onClick = { expanded = !expanded }) {
            Text(if (expanded) "Hide" else "Manage")
        }
    }

    AnimatedVisibility(visible = expanded) {
        Column(Modifier.padding(bottom = 4.dp)) {
            capabilities.forEach { cap ->
                SettingDivider()
                val statusLabel = if (cap.installed) {
                    "Installed · ${cap.limitationNote}"
                } else {
                    "Not installed on this device."
                }
                SwitchRow(
                    title = cap.platform.displayName,
                    detail = statusLabel,
                    checked = cap.enabled,
                    enabled = cap.installed,
                ) { enabled ->
                    hub.registry.setEnabled(cap.platform, enabled)
                    capabilities = hub.registry.allCapabilities()
                }
            }
        }
    }

    SettingDivider()
    SwitchRow(
        title = "Auto-reply suggestions",
        detail = "Uses your reply templates to suggest answers—always asks before sending.",
        checked = autoReplyOn,
    ) { enabled ->
        hub.autoReply.setMasterEnabled(enabled)
        autoReplyOn = enabled
    }
}

private fun engineText(engine: String?) = when (engine) {
    "on-device" -> "On-device recogniser (offline)"
    "offline" -> "Vosk offline model"
    "network" -> "Phone speech service (online)"
    else -> "Gemini only"
}

private fun shortEngineLabel(engine: String?) = when (engine) {
    "on-device" -> "On-Device"
    "offline" -> "Vosk"
    "network" -> "Google"
    else -> "Local"
}

private fun versionName(context: android.content.Context): String =
    runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: "?"

private object SettingsIcons {
    val Sparkle: ImageVector by lazy {
        ImageVector.Builder("SettingsSparkle", 24.dp, 24.dp, 24f, 24f).apply {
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

    val MicWave: ImageVector by lazy {
        ImageVector.Builder("SettingsMic", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = SolidColor(Color.Black)) {
                moveTo(12f, 14f)
                curveTo(13.66f, 14f, 15f, 12.66f, 15f, 11f)
                verticalLineTo(5f)
                curveTo(15f, 3.34f, 13.66f, 2f, 12f, 2f)
                curveTo(10.34f, 2f, 9f, 3.34f, 9f, 5f)
                verticalLineTo(11f)
                curveTo(9f, 12.66f, 10.34f, 14f, 12f, 14f)
                close()
                moveTo(17.3f, 11f)
                curveTo(17.3f, 14f, 14.76f, 16.1f, 12f, 16.1f)
                curveTo(9.24f, 16.1f, 6.7f, 14f, 6.7f, 11f)
                horizontalLineTo(5f)
                curveTo(5f, 14.41f, 7.72f, 17.23f, 11f, 17.72f)
                verticalLineTo(21f)
                horizontalLineTo(13f)
                verticalLineTo(17.72f)
                curveTo(16.28f, 17.24f, 19f, 14.42f, 19f, 11f)
                close()
            }
        }.build()
    }

    val Display: ImageVector by lazy {
        ImageVector.Builder("SettingsDisplay", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(7f, 3.5f); horizontalLineTo(17f)
                curveTo(18.1f, 3.5f, 19f, 4.4f, 19f, 5.5f)
                verticalLineTo(18.5f)
                curveTo(19f, 19.6f, 18.1f, 20.5f, 17f, 20.5f)
                horizontalLineTo(7f)
                curveTo(5.9f, 20.5f, 5f, 19.6f, 5f, 18.5f)
                verticalLineTo(5.5f)
                curveTo(5f, 4.4f, 5.9f, 3.5f, 7f, 3.5f)
                close()
                moveTo(10.2f, 17.5f); horizontalLineTo(13.8f)
            }
        }.build()
    }

    val BellChat: ImageVector by lazy {
        ImageVector.Builder("SettingsBell", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(18f, 16f)
                verticalLineTo(10.5f)
                curveTo(18f, 7.19f, 15.31f, 4.5f, 12f, 4.5f)
                curveTo(8.69f, 4.5f, 6f, 7.19f, 6f, 10.5f)
                verticalLineTo(16f)
                lineTo(4.2f, 18f)
                horizontalLineTo(19.8f)
                close()
                moveTo(10.2f, 20.2f)
                curveTo(10.6f, 20.9f, 11.25f, 21.3f, 12f, 21.3f)
                curveTo(12.75f, 21.3f, 13.4f, 20.9f, 13.8f, 20.2f)
            }
        }.build()
    }

    val Memory: ImageVector by lazy {
        ImageVector.Builder("SettingsMemory", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(12f, 4f)
                curveTo(16.4f, 4f, 20f, 7.6f, 20f, 12f)
                curveTo(20f, 16.4f, 16.4f, 20f, 12f, 20f)
                curveTo(7.6f, 20f, 4f, 16.4f, 4f, 12f)
                curveTo(4f, 7.6f, 7.6f, 4f, 12f, 4f)
                close()
                moveTo(9f, 12f); lineTo(11f, 14f); lineTo(15.5f, 9.5f)
            }
        }.build()
    }

    val Shield: ImageVector by lazy {
        ImageVector.Builder("SettingsShield", 24.dp, 24.dp, 24f, 24f).apply {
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
            }
        }.build()
    }
}
