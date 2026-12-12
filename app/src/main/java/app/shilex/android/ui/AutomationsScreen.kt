package app.shilex.android.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.shilex.android.automation.AutomationEngine
import app.shilex.android.automation.EnginePhase
import app.shilex.android.automation.RoutineManager
import app.shilex.android.camera.CameraVisionActivity
import app.shilex.android.camera.VisionMode
import app.shilex.android.memory.MemoryRules
import app.shilex.android.memory.MemoryStore
import app.shilex.android.memory.Routine
import app.shilex.android.wake.WakePhrase

private class Command(val title: String, val examples: String, val copyPhrase: String)

private val LOCAL = listOf(
    Command("Volume", "\"Volume 30 percent kar do\" · \"volume badhao\" · \"phone mute karo\"", "Volume 30 percent kar do"),
    Command("Music", "\"Music pause kar do\" · \"agla gaana\" · \"resume\"", "Music pause kar do"),
    Command("Flashlight", "\"Flashlight on karo\" · \"torch band karo\"", "Flashlight on karo"),
    Command("Open apps", "\"YouTube kholo\" · \"open Calendar\" · \"Camera chalu karo\"", "YouTube kholo"),
    Command("Time, date, battery", "\"Kitne baje hai?\" · \"aaj ki date\" · \"kitni battery hai\"", "Kitni battery hai?"),
    Command("Timers & alarms", "\"5 minute ka timer\" · \"subah 6:30 ka alarm\"", "5 minute ka timer"),
    Command("Stop", "\"Bas\" · \"stop\" · \"never mind\"", "Bas"),
)

private val TASKS = listOf(
    Command(
        "WhatsApp message",
        "\"WhatsApp Rahul ko bolo main 7 baje aaunga\" — prepares the message; you tap Send.",
        "WhatsApp Rahul ko bolo main 7 baje aaunga",
    ),
    Command(
        "Movie tickets",
        "\"Book 4 tickets for Pushpa tomorrow evening\" — opens your ticket app; you pick seats & pay.",
        "Book 4 tickets for Pushpa tomorrow evening",
    ),
    Command("Calls", "\"Call Mom\" — opens dialer with the contact ready; you tap Call.", "Call Mom"),
)

private val CLOUD = listOf(
    Command("Songs", "\"Play Kesariya on YouTube Music\"", "Play Kesariya on YouTube Music"),
    Command("Your screen", "\"What's on my screen?\" · \"reply to this\" (with phone control)", "What's on my screen?"),
    Command("Questions", "Weather, facts, translations, and explanations", "Aaj ka weather kaisa hai?"),
    Command("Reminders", "\"Remind me to call the bank at 5\"", "Remind me to call the bank at 5"),
)

/** Automation Studio: Smart Vision Bento Launchpad, Interactive Routines, Routine Builder & Command Directory. */
@Composable
fun AutomationsScreen() {
    val context = LocalContext.current
    val manager = remember { RoutineManager(context) }
    val store = remember { MemoryStore(context) }

    var advancedRoutines by remember { mutableStateOf(manager.list()) }
    var recentRuns by remember { mutableStateOf(manager.history().take(3)) }
    var routines by remember { mutableStateOf(store.routines()) }
    var showCreateDialog by remember { mutableStateOf(false) }
    val engineState by AutomationEngine.state.collectAsStateWithLifecycle()

    LifecycleResumeEffect(Unit) {
        advancedRoutines = manager.list()
        recentRuns = manager.history().take(3)
        routines = store.routines()
        onPauseOrDispose { }
    }

    val openVision: (VisionMode) -> Unit = { mode ->
        context.startActivity(
            Intent(context, CameraVisionActivity::class.java)
                .putExtra(CameraVisionActivity.EXTRA_MODE, mode.name)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }

    val isRunning = engineState.phase == EnginePhase.Running || engineState.phase == EnginePhase.WaitingConfirmation

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Spacer(Modifier.height(4.dp))

        // Hero Bento Card: Automation Studio + 2x2 Vision Launchpad
        AutomationDeckHeader(
            isRunning = isRunning,
            activeCount = advancedRoutines.count { it.enabled },
            onLaunchVision = openVision,
        )

        // Live Running Engine Banner with progress bar
        if (isRunning) {
            RunningEngineBanner(
                engineState = engineState,
                onStop = { AutomationEngine.stopImmediately() },
            )
        }

        // 1. Smart Multi-Step Workflows (Rich Cards + Switches + Glowing Run Pills)
        val enabledSmart = advancedRoutines.count { it.enabled }
        GlassAccordionSection(
            title = "Smart Workflows",
            subtitle = "Multi-step modules, visual steps & one-tap run",
            icon = AutomationIcons.Bolt,
            iconTint = Color(0xFF4CD3EE),
            badge = "$enabledSmart Active",
            badgeColor = Color(0xFF4CD3EE),
            initiallyExpanded = true,
        ) {
            Column(Modifier.padding(top = 6.dp)) {
                advancedRoutines.forEach { routine ->
                    SmartRoutineCard(
                        routine = routine,
                        onToggle = { checked ->
                            manager.setEnabled(routine.id, checked)
                            advancedRoutines = manager.list()
                        },
                        onRun = {
                            AutomationEngine.startAsync(context, routine)
                            recentRuns = manager.history().take(3)
                        },
                    )
                }
                if (recentRuns.isNotEmpty()) {
                    SettingDivider()
                    Text(
                        "RECENT RUNS",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = Muted,
                        modifier = Modifier.padding(top = 10.dp, bottom = 4.dp),
                    )
                    recentRuns.forEachIndexed { idx, run ->
                        if (idx > 0) SettingDivider()
                        InfoRow(run.routineName, run.message) {
                            Pill(
                                text = run.status.name.lowercase().replaceFirstChar(Char::uppercase),
                                color = if (run.status.name.equals("SUCCEEDED", true) || run.status.name.equals("COMPLETED", true)) {
                                    Color(0xFF5EEAD4)
                                } else {
                                    Warning
                                },
                                dot = false,
                            )
                        }
                    }
                }
            }
        }

        // 2. Voice Routines + In-App Routine Builder
        GlassAccordionSection(
            title = "Voice Routines",
            subtitle = "Say a routine name or tap + New Routine to build one",
            icon = AutomationIcons.Wave,
            iconTint = Color(0xFFC59BFF),
            badge = "${routines.size} Saved",
            badgeColor = Color(0xFFC59BFF),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    "Speak a routine name to trigger all its steps.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Muted,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = { showCreateDialog = true }) {
                    Text("+ New Routine", color = Color(0xFF4CD3EE), fontWeight = FontWeight.SemiBold)
                }
            }
            routines.forEach { r ->
                SettingDivider()
                InfoRow(r.name, r.steps.joinToString(" · ")) {
                    if (r !== MemoryRules.GOOD_MORNING) {
                        TextButton(onClick = {
                            store.deleteRoutine(r.name)
                            routines = store.routines()
                        }) {
                            Text("Delete")
                        }
                    }
                }
            }
        }

        // 3. On-Device Offline Commands (tap any row to copy phrase)
        GlassAccordionSection(
            title = "On-Device Commands",
            subtitle = "Instant offline actions · tap any item to copy phrase",
            icon = AutomationIcons.Chip,
            iconTint = Color(0xFF5EEAD4),
            badge = "${LOCAL.size} Local",
            badgeColor = Color(0xFF5EEAD4),
        ) {
            CommandList(context, LOCAL)
        }

        // 4. Guided Tasks (With Your Confirmation)
        GlassAccordionSection(
            title = "Tasks With Your OK",
            subtitle = "Planned by AI; you confirm before sending or paying",
            icon = AutomationIcons.CheckShield,
            iconTint = Color(0xFFFFB454),
            badge = "${TASKS.size} Safe",
            badgeColor = Color(0xFFFFB454),
        ) {
            CommandList(context, TASKS)
        }

        // 5. Gemini Cloud Capabilities
        GlassAccordionSection(
            title = "With Gemini AI",
            subtitle = "Music search, screen Q&A, smart reminders & answers",
            icon = AutomationIcons.Sparkle,
            iconTint = Color(0xFFB399FF),
            badge = "${CLOUD.size} Cloud",
            badgeColor = Color(0xFFB399FF),
        ) {
            CommandList(context, CLOUD)
        }

        // Footer Prompt Pill
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 2.dp, bottom = 14.dp),
            contentAlignment = Alignment.Center,
        ) {
            Pill(
                text = "Say \"${WakePhrase.PHRASE}\" · English, Hindi & Hinglish",
                color = Muted,
                dot = false,
            )
        }
    }

    if (showCreateDialog) {
        CreateVoiceRoutineDialog(
            onDismiss = { showCreateDialog = false },
            onSave = { name, steps ->
                store.saveRoutine(Routine(name, steps))
                routines = store.routines()
                showCreateDialog = false
            },
        )
    }
}

@Composable
private fun CommandList(context: Context, commands: List<Command>) {
    commands.forEachIndexed { idx, cmd ->
        if (idx > 0) SettingDivider()
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .clickable {
                    context.getSystemService(ClipboardManager::class.java)
                        ?.setPrimaryClip(ClipData.newPlainText("JARVIS command", cmd.copyPhrase))
                    Toast.makeText(context, "Copied: \"${cmd.copyPhrase}\"", Toast.LENGTH_SHORT).show()
                },
        ) {
            InfoRow(cmd.title, cmd.examples) {
                Text("Copy", style = MaterialTheme.typography.labelSmall, color = Accent)
            }
        }
    }
}
