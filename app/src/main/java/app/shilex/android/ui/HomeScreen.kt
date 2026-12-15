package app.shilex.android.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import app.shilex.android.Branding
import app.shilex.android.assistant.Line
import app.shilex.android.assistant.Phase
import app.shilex.android.assistant.UiState
import app.shilex.android.learn.HabitKeys
import app.shilex.android.local.ActivityLog
import app.shilex.android.local.LocalCommand
import app.shilex.android.local.LocalPhase
import app.shilex.android.local.MediaKey
import app.shilex.android.task.Task
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.shilex.android.assistant.VoiceService
import app.shilex.android.wake.WakePhrase
import app.shilex.android.wake.WakeState
import app.shilex.android.wake.WakeWordModel

/** What the assistant is doing, in words and a colour, from the session and the local turn. */
private data class Status(val title: String, val hint: String, val badge: String, val orb: Phase, val live: Boolean)

private fun status(state: UiState, local: LocalPhase, wake: WakeState, session: Boolean, rafel: Boolean): Status {
    val activeName = if (rafel) "RAFEL" else Branding.ASSISTANT_NAME
    val wakePhrase = if (rafel) "Hey Rafel" else WakePhrase.PHRASE
    return when {
        local == LocalPhase.Listening -> Status("Listening", "Say a command. Simple ones run on this phone.", "On phone", Phase.Listening, true)
        local == LocalPhase.Doing -> Status("Working", "Doing it on this phone.", "On phone", Phase.Connecting, true)
        local == LocalPhase.Speaking -> Status("Speaking", "Answered on this phone.", "On phone", Phase.Speaking, true)
        state.phase == Phase.Connecting -> Status("Thinking", if (rafel) "Connecting to RAFEL…" else "Connecting to Gemini…", if (rafel) "RAFEL" else "Gemini", Phase.Connecting, true)
        state.phase == Phase.Listening -> Status("Listening", if (rafel) "Boliye Boss, main sun rahi hoon…" else "Talk any time, in your language.", if (rafel) "RAFEL" else "Gemini", Phase.Listening, true)
        state.phase == Phase.Speaking -> Status("Speaking", "Tap the orb to cut in.", if (rafel) "RAFEL" else "Gemini", Phase.Speaking, true)
        session && state.problem == null -> Status(
            "Active",
            "The screen stays on. Say \"$wakePhrase\" for the next command, or \"Jarvis off\" to finish.",
            "$activeName active",
            Phase.Off,
            false,
        )
        else -> Status(
            "Standby",
            // The real listener state, not the setting: the user must be able to trust "on".
            state.problem ?: when (wake) {
                WakeState.Listening -> if (rafel) "Boliye Boss, ya tap karke baat kariye." else "Say \"${WakePhrase.PHRASE}\", or tap the mic."
                WakeState.MicBusy -> "Another app is using the microphone, so \"${WakePhrase.PHRASE}\" can't be heard right now."
                WakeState.Starting -> "Starting to listen for \"${WakePhrase.PHRASE}\"…"
                WakeState.Off -> if (rafel) "Tap karke baat kariye Boss." else "Tap the mic to talk."
            },
            when (wake) {
                WakeState.Listening -> if (rafel) "RAFEL ready" else "Listening for \"${WakePhrase.PHRASE}\""
                WakeState.MicBusy -> "Mic busy"
                WakeState.Starting -> "Starting"
                WakeState.Off -> if (rafel) "RAFEL" else "Mic off"
            },
            Phase.Off,
            false,
        )
    }
}

@Composable
fun HomeScreen(
    state: UiState,
    localPhase: LocalPhase,
    level: Float,
    task: Task?,
    activity: List<ActivityLog.Entry>,
    wakeOn: Boolean,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onInterrupt: () -> Unit,
    onMicDenied: () -> Unit,
    onPermissionAnswered: (Boolean) -> Unit,
    onQuick: (LocalCommand) -> String,
    onSeeActivity: () -> Unit,
    favourites: List<LocalCommand> = emptyList(),
    voiceLocked: Boolean = false,
    onSwitchToJarvis: () -> Unit = {},
) {
    val context = LocalContext.current
    val rafel = isRafel
    val askMic = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) onStart() else onMicDenied()
    }
    // A tool needs Contacts or notifications: show Android's own Allow dialog.
    val askForTool = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission(), onPermissionAnswered)
    LaunchedEffect(state.permissionNeeded) {
        state.permissionNeeded?.let(askForTool::launch)
    }
    val startListening = {
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (granted) onStart() else askMic.launch(Manifest.permission.RECORD_AUDIO)
    }
    val wake by VoiceService.wakeState.collectAsStateWithLifecycle()
    val session by app.shilex.android.control.ControlSession.active.collectAsStateWithLifecycle()
    val now = status(state, localPhase, wake, session, rafel)
    val problem = state.problem != null && !now.live
    val assistantTitle = if (rafel) "RAFEL" else Branding.ASSISTANT_NAME

    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        Row(
            Modifier.fillMaxWidth().padding(top = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                assistantTitle,
                style = MaterialTheme.typography.titleLarge,
                color = if (rafel) Color(0xFFFFCA58) else MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.weight(1f),
            )
            if (rafel) {
                Box(
                    Modifier
                        .testTag("persona_back_to_jarvis")
                        .clip(RoundedCornerShape(50))
                        .background(Color(0xFF281F0C))
                        .border(0.8.dp, Color(0xFFFFCA58).copy(alpha = 0.55f), RoundedCornerShape(50))
                        .clickable(onClick = onSwitchToJarvis)
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                ) {
                    Text(
                        "JARVIS",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = Color(0xFFFFCA58),
                    )
                }
            }
            if (voiceLocked) Pill("Voice Lock", if (rafel) Color(0xFFFF7EB6) else Color(0xFFB399FF), dot = false)
            Pill(now.badge, if (now.live) Accent else Muted)
        }

        if (wake == WakeState.Off && !session && !rafel) MicOffCard()

        BoxWithConstraints(
            modifier = Modifier.fillMaxWidth().weight(1f),
            contentAlignment = Alignment.Center,
        ) {
            val orbSize = minOf(maxWidth, maxHeight, 288.dp)
            val emotionHint = remember(state.lines, state.problem) {
                state.lines.lastOrNull { !it.fromUser }?.text ?: state.problem
            }
            val orbModifier = Modifier
                .size(orbSize)
                .semantics { contentDescription = "$assistantTitle: ${now.title}" }
                .clickable(remember { MutableInteractionSource() }, indication = null) {
                    when (state.phase) {
                        Phase.Off -> if (localPhase == LocalPhase.Idle) startListening()
                        Phase.Speaking -> onInterrupt()
                        else -> Unit
                    }
                }
            if (rafel) {
                RafelOrb(
                    phase = now.orb,
                    level = level,
                    modifier = orbModifier,
                )
            } else {
                Orb(
                    phase = now.orb,
                    level = level,
                    emotionHint = emotionHint,
                    modifier = orbModifier,
                )
            }
        }

        AnimatedContent(now.title, label = "status") { title ->
            Text(title, style = MaterialTheme.typography.displaySmall, modifier = Modifier.fillMaxWidth())
        }
        Text(
            now.hint,
            style = MaterialTheme.typography.bodyMedium,
            color = if (problem) Warning else Muted,
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 16.dp),
        )

        // The task in progress, or one that just finished (2 minutes).
        val recentTask = task?.takeIf { now.live || System.currentTimeMillis() - it.at < TASK_SHOWN_MS }
        recentTask?.let { TaskCard(it, Modifier.padding(bottom = 12.dp)) }

        if (state.phase != Phase.Off && state.lines.isNotEmpty()) {
            Conversation(state.lines, Modifier.fillMaxWidth().weight(1f))
        } else {
            QuickActions(onQuick, favourites)
            Spacer(Modifier.height(16.dp))
            Recent(activity.take(2), onSeeActivity)
        }

        Row(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            val live = now.live
            TypeField(Modifier.weight(1f))
            FilledIconButton(
                onClick = { if (live) onStop() else startListening() },
                modifier = Modifier
                    .size(64.dp)
                    .border(
                        width = 1.5.dp,
                        brush = Brush.linearGradient(
                            colors = when {
                                rafel && live -> listOf(Color(0xFFFFCA58), Color(0xFFFF7EB6))
                                rafel -> listOf(Color(0xFFFFCA58).copy(alpha = 0.72f), Color(0xFFFF7EB6).copy(alpha = 0.65f))
                                live -> listOf(Color(0xFFB399FF), Color(0xFF4CD3EE))
                                else -> listOf(Color(0xFF4CD3EE).copy(alpha = 0.65f), Color(0xFFB399FF).copy(alpha = 0.65f))
                            },
                        ),
                        shape = RoundedCornerShape(50),
                    ),
                colors = if (live) {
                    IconButtonDefaults.filledIconButtonColors(containerColor = MaterialTheme.colorScheme.surfaceVariant, contentColor = MaterialTheme.colorScheme.onSurface)
                } else {
                    IconButtonDefaults.filledIconButtonColors()
                },
            ) {
                Icon(if (live) Icons.Filled.Close else MicIcon, contentDescription = if (live) "Stop" else "Talk", modifier = Modifier.size(30.dp))
            }
        }
    }
}

/** One-tap phone actions; they run here, with no network. */
@Composable
private fun QuickActions(onQuick: (LocalCommand) -> String, favourites: List<LocalCommand>) {
    val rafel = isRafel
    val dark = rafel || isSystemInDarkTheme()
    val haptic = LocalHapticFeedback.current
    var torchOn by remember { mutableStateOf(false) }
    var answer by remember { mutableStateOf<String?>(null) }
    // Learned favourites first, topped up with the defaults.
    val learned = favourites.mapNotNull { command -> HabitKeys.key(command)?.let { HabitKeys.describe(it).replaceFirstChar(Char::uppercase) to { command } } }
    val defaults = listOf(
        (if (torchOn) "Torch off" else "Torch") to {
            torchOn = !torchOn
            LocalCommand.Torch(torchOn)
        },
        "Battery" to { LocalCommand.Battery },
        "Time" to { LocalCommand.Time },
        "Pause" to { LocalCommand.Media(MediaKey.Pause) },
    )
    val actions = (learned + defaults.filter { d -> learned.none { it.first.startsWith(d.first, ignoreCase = true) } }).take(4)
    val chipShape = RoundedCornerShape(14.dp)
    val chipBg = when {
        rafel -> Color(0xC018121E)
        dark -> Color(0xB8141B2D)
        else -> Color(0xECFFFFFF)
    }
    val chipBorder = when {
        rafel -> Brush.linearGradient(listOf(Color(0xFFFFCA58).copy(alpha = 0.42f), Color(0xFFFF7EB6).copy(alpha = 0.28f)))
        dark -> Brush.linearGradient(listOf(Color(0xFF4CD3EE).copy(alpha = 0.30f), Color(0xFFB399FF).copy(alpha = 0.24f)))
        else -> Brush.linearGradient(listOf(Color.White, Color(0xFF00708A).copy(alpha = 0.18f)))
    }

    Column {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            actions.forEach { (label, command) ->
                Box(
                    Modifier
                        .weight(1f)
                        .clip(chipShape)
                        .background(chipBg, chipShape)
                        .border(1.dp, chipBorder, chipShape)
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            answer = onQuick(command())
                        }
                        .padding(vertical = 13.dp, horizontal = 4.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        label,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                        maxLines = 1,
                    )
                }
            }
        }
        answer?.let {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp)
                    .background(
                        when {
                            rafel -> Color(0xB81D1622)
                            dark -> Color(0x99141C2E)
                            else -> Color(0xFFF0F6FA)
                        },
                        RoundedCornerShape(12.dp),
                    )
                    .border(0.75.dp, Accent.copy(alpha = 0.30f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 7.dp),
            ) {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
            }
        }
    }
}

@Composable
private fun Recent(entries: List<ActivityLog.Entry>, onSeeAll: () -> Unit) {
    val rafel = isRafel
    val dark = rafel || isSystemInDarkTheme()
    val cardShape = RoundedCornerShape(22.dp)
    val cardBg = when {
        rafel -> Color(0xC014101B)
        dark -> Color(0xB8121827)
        else -> Color(0xECFFFFFF)
    }
    val borderBrush = when {
        rafel -> Brush.linearGradient(listOf(Color(0xFFFFCA58).copy(alpha = 0.34f), Color(0xFFFF7EB6).copy(alpha = 0.22f), Color.White.copy(alpha = 0.05f)))
        dark -> Brush.linearGradient(listOf(Color.White.copy(alpha = 0.18f), Color(0xFFB399FF).copy(alpha = 0.20f), Color.White.copy(alpha = 0.05f)))
        else -> Brush.linearGradient(listOf(Color.White, Color(0xFF00708A).copy(alpha = 0.16f), MaterialTheme.colorScheme.outlineVariant))
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(cardBg, cardShape)
            .border(1.dp, borderBrush, cardShape)
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "RECENT",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = Muted,
                modifier = Modifier.weight(1f).padding(start = 2.dp),
            )
            TextButton(onClick = onSeeAll) { Text("See all") }
        }
        if (entries.isEmpty()) {
            Text(
                "Nothing yet. What you ask shows up here.",
                style = MaterialTheme.typography.bodySmall,
                color = Muted,
                modifier = Modifier.padding(start = 2.dp, bottom = 6.dp),
            )
        } else {
            entries.forEachIndexed { idx, entry ->
                if (idx > 0) SettingDivider()
                ActivityRow(entry)
            }
        }
    }
}

@Composable
private fun Conversation(lines: List<Line>, modifier: Modifier) {
    val rafel = isRafel
    val dark = rafel || isSystemInDarkTheme()
    val list = rememberLazyListState()
    LaunchedEffect(lines.size, lines.lastOrNull()?.text) {
        if (lines.isNotEmpty()) list.animateScrollToItem(lines.lastIndex)
    }
    LazyColumn(modifier, state = list, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(lines, key = { it.id }) { line ->
            val shape = RoundedCornerShape(18.dp)
            val bubbleBg = if (line.fromUser) {
                Brush.linearGradient(
                    when {
                        rafel -> listOf(Color(0xFFFFCA58), Color(0xFFFF9E44))
                        dark -> listOf(Color(0xFF4CD3EE), Color(0xFF7B8BFF))
                        else -> listOf(Color(0xFF00708A), Color(0xFF2D5FD6))
                    },
                )
            } else {
                Brush.linearGradient(
                    when {
                        rafel -> listOf(Color(0xD41B1524), Color(0xC623192C))
                        dark -> listOf(Color(0xC8141C2E), Color(0xB8182236))
                        else -> listOf(Color(0xF5FFFFFF), Color(0xEEF2F6FB))
                    },
                )
            }
            val borderColor = when {
                line.fromUser -> Color.Transparent
                rafel -> Color(0xFFFFCA58).copy(alpha = 0.34f)
                else -> Color(0xFFB399FF).copy(alpha = 0.25f)
            }
            Box(Modifier.fillMaxWidth(), contentAlignment = if (line.fromUser) Alignment.CenterEnd else Alignment.CenterStart) {
                Text(
                    line.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (line.fromUser) {
                        when {
                            rafel -> Color(0xFF211400)
                            dark -> Color(0xFF04131B)
                            else -> Color.White
                        }
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    modifier = Modifier
                        .clip(shape)
                        .background(bubbleBg, shape)
                        .border(0.8.dp, borderColor, shape)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                )
            }
        }
    }
}

private const val TASK_SHOWN_MS = 2 * 60_000L
