package app.shilex.android.ui

import android.Manifest
import android.app.role.RoleManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import app.shilex.android.Branding
import app.shilex.android.assistant.AssistantViewModel
import app.shilex.android.assistant.Phase
import app.shilex.android.control.ControlService
import app.shilex.android.notify.NotificationWatch
import app.shilex.android.orb.FloatingOrb
import app.shilex.android.wake.WakePhrase

/**
 * 3-page futuristic AI assistant setup flow inspired by JARVIS:
 * - Page 1: AI / Brain Setup (API key, connection test, paste, instructions, local vs cloud engine).
 * - Page 2: Phone Permissions (Microphone, Notifications, Camera, Contacts, Calls, Call Logs, Location, Calendar, Photo Picker, Network/Bluetooth).
 * - Page 3: Background & Assistant Setup (Battery optimization, Display over other apps, Notification access, Accessibility service, Default digital assistant, Wake word).
 */
private enum class SetupPage(val number: Int, val shortTitle: String, val headline: String, val subtitle: String) {
    Brain(
        number = 1,
        shortTitle = "AI Brain",
        headline = "AI & Neural Core Setup",
        subtitle = "Connect your Google Gemini API key for cloud intelligence, or use on-device local voice control.",
    ),
    Permissions(
        number = 2,
        shortTitle = "Permissions",
        headline = "Phone Permissions",
        subtitle = "Grant hardware and data access so ${Branding.ASSISTANT_NAME} can hear you, see with Camera Vision, and assist with calls & location.",
    ),
    Background(
        number = 3,
        shortTitle = "System & Assistant",
        headline = "Background & Assistant Setup",
        subtitle = "Configure system services for always-ready wake words, floating orb overlay, notification summaries, and screen control.",
    ),
}

private enum class PermStatus(val label: String, val color: Color) {
    Granted("Granted", Color(0xFF34D399)),
    Pending("Pending", Color(0xFFFFB454)),
    Denied("Denied", Color(0xFFFF6B6B)),
}

private data class RuntimePermSpec(
    val id: String,
    val title: String,
    val description: String,
    val permissions: List<String>,
    val icon: ImageVector,
    val accent: Color,
    val installTimeGranted: Boolean = false,
    val customActionLabel: String? = null,
)

@Composable
fun Onboarding(assistant: AssistantViewModel, hasKey: Boolean, onFinished: () -> Unit) {
    var pageIndex by rememberSaveable { mutableIntStateOf(0) }
    val currentPage = SetupPage.entries[pageIndex.coerceIn(0, SetupPage.entries.lastIndex)]

    // If opened from Settings -> "Add / Replace Key" after already onboarding, finish immediately once saved or skipped.
    val editingKeyOnly = assistant.onboarded && assistant.addingKey

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        Color(0xFF070B12),
                        Color(0xFF0A0E17),
                        Color(0xFF0D1320),
                    ),
                ),
            ),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top Futuristic Header + 3-Step Progress Bar
            SetupHeader(
                currentPage = currentPage,
                pageIndex = pageIndex,
                onSelectPage = { target -> pageIndex = target },
            )

            // Main Scrollable Page Body
            AnimatedContent(
                targetState = currentPage,
                transitionSpec = {
                    fadeIn(tween(240)) togetherWith fadeOut(tween(180))
                },
                label = "onboarding_page",
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) { page ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    when (page) {
                        SetupPage.Brain -> BrainSetupPage(
                            assistant = assistant,
                            hasKey = hasKey,
                            onKeySaved = {
                                if (editingKeyOnly) {
                                    onFinished()
                                }
                            },
                            onContinueWithoutKey = {
                                if (editingKeyOnly) {
                                    assistant.addingKey = false
                                    onFinished()
                                } else {
                                    pageIndex = SetupPage.Permissions.ordinal
                                }
                            },
                        )

                        SetupPage.Permissions -> PhonePermissionsPage()

                        SetupPage.Background -> BackgroundAssistantSetupPage(assistant = assistant)
                    }
                    Spacer(Modifier.height(12.dp))
                }
            }

            // Fixed Bottom Navigation Bar (never overlaps content, respects system navigation insets)
            BottomSetupBar(
                pageIndex = pageIndex,
                totalPages = SetupPage.entries.size,
                hasKey = hasKey,
                editingKeyOnly = editingKeyOnly,
                onBack = {
                    if (pageIndex > 0) pageIndex--
                },
                onNext = {
                    if (editingKeyOnly) {
                        onFinished()
                    } else if (pageIndex < SetupPage.entries.lastIndex) {
                        pageIndex++
                    } else {
                        onFinished()
                    }
                },
                onSkipAll = onFinished,
            )
        }
    }
}

@Composable
private fun SetupHeader(
    currentPage: SetupPage,
    pageIndex: Int,
    onSelectPage: (Int) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFF0B101B).copy(alpha = 0.95f))
            .padding(horizontal = 20.dp, vertical = 14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .background(Color(0xFF4CD3EE), CircleShape),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "${Branding.ASSISTANT_NAME} SYSTEM SETUP",
                    style = MaterialTheme.typography.titleSmall,
                    color = Color(0xFF4CD3EE),
                    letterSpacing = 1.2.sp,
                )
            }
            Pill(
                text = "STEP ${currentPage.number} OF 3",
                color = Color(0xFF4CD3EE),
                dot = false,
            )
        }

        Spacer(Modifier.height(14.dp))

        // 3-Step Interactive Progress Indicator Pills
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SetupPage.entries.forEachIndexed { idx, step ->
                val isCurrent = idx == pageIndex
                val isCompleted = idx < pageIndex
                val stepColor = when {
                    isCurrent -> Color(0xFF4CD3EE)
                    isCompleted -> Color(0xFF34D399)
                    else -> Color(0xFF263042)
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            if (isCurrent) Color(0xFF132232) else Color(0xFF101622),
                        )
                        .border(
                            width = 1.dp,
                            color = if (isCurrent) Color(0xFF4CD3EE).copy(alpha = 0.6f) else Color(0xFF1F293A),
                            shape = RoundedCornerShape(12.dp),
                        )
                        .clickable { onSelectPage(idx) }
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(18.dp)
                                .background(stepColor.copy(alpha = 0.2f), CircleShape)
                                .border(1.dp, stepColor, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (isCompleted) {
                                Icon(
                                    imageVector = Icons.Filled.Check,
                                    contentDescription = null,
                                    tint = stepColor,
                                    modifier = Modifier.size(11.dp),
                                )
                            } else {
                                Text(
                                    text = "${step.number}",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isCurrent) Color(0xFF4CD3EE) else Color(0xFF8E9AAE),
                                )
                            }
                        }
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = step.shortTitle,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isCurrent) Color(0xFFE7ECF3) else Color(0xFF8E9AAE),
                            maxLines = 1,
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                            .background(stepColor, RoundedCornerShape(2.dp)),
                    )
                }
            }
        }

        Spacer(Modifier.height(14.dp))
        Text(
            text = currentPage.headline,
            style = MaterialTheme.typography.headlineSmall,
            color = Color(0xFFE7ECF3),
            fontWeight = FontWeight.Bold,
        )
        Text(
            text = currentPage.subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = Color(0xFF8E9AAE),
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}

// ============================================================================
// PAGE 1 – AI / Brain Setup
// ============================================================================
@Composable
private fun BrainSetupPage(
    assistant: AssistantViewModel,
    hasKey: Boolean,
    onKeySaved: () -> Unit,
    onContinueWithoutKey: () -> Unit,
) {
    // Hero Orb & AI Brain Status Card
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.linearGradient(
                    listOf(Color(0xFF101C2E), Color(0xFF0C121D)),
                ),
                RoundedCornerShape(22.dp),
            )
            .border(1.dp, Color(0xFF4CD3EE).copy(alpha = 0.28f), RoundedCornerShape(22.dp))
            .padding(18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text(
                    text = "${Branding.ASSISTANT_NAME} CORE ENGINE",
                    style = MaterialTheme.typography.titleSmall,
                    color = Color(0xFF4CD3EE),
                )
                Text(
                    text = if (hasKey) "Cloud + On-Device Hybrid Ready" else "On-Device Core Ready · Cloud Key Optional",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF8E9AAE),
                )
            }
            Pill(
                text = if (hasKey) "Online" else "Standby",
                color = if (hasKey) Color(0xFF34D399) else Color(0xFFFFB454),
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp),
            contentAlignment = Alignment.Center,
        ) {
            Orb(
                phase = if (hasKey) Phase.Speaking else Phase.Listening,
                modifier = Modifier.size(136.dp),
            )
        }

        Text(
            text = "Speak naturally in English, Hindi, or Hinglish. Say \"${WakePhrase.PHRASE}\" anytime.",
            style = MaterialTheme.typography.bodySmall,
            color = Color(0xFFC5D0E0),
        )
    }

    // API Key Input / Saved Status Section
    if (hasKey) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF101926), RoundedCornerShape(20.dp))
                .border(1.dp, Color(0xFF34D399).copy(alpha = 0.45f), RoundedCornerShape(20.dp))
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .background(Color(0xFF34D399).copy(alpha = 0.16f), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = null,
                            tint = Color(0xFF34D399),
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Gemini API Key Connected",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color(0xFFE7ECF3),
                        )
                        Text(
                            text = "Verified with Google & encrypted in Android Keystore.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF8E9AAE),
                        )
                    }
                }
                Pill("Connected", Color(0xFF34D399))
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                TextButton(
                    onClick = { assistant.forgetKey() },
                    modifier = Modifier.testTag("replace_saved_key_button"),
                ) {
                    Text("Replace API Key", color = Color(0xFF4CD3EE))
                }
            }
        }
    } else {
        KeyForm(
            onSave = { key ->
                assistant.saveKey(key).also { err ->
                    if (err == null) onKeySaved()
                }
            },
        )
        TextButton(
            onClick = onContinueWithoutKey,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("continue_without_key_button"),
        ) {
            Text(
                "Continue without a key (offline phone commands & hands-free only)",
                color = Color(0xFF8E9AAE),
                style = MaterialTheme.typography.labelLarge,
            )
        }
    }

    // Architecture Summary: Local vs Cloud Intelligence Cards
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFF111723), RoundedCornerShape(18.dp))
            .border(1.dp, Color(0xFF1F2836), RoundedCornerShape(18.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = "HYBRID INTELLIGENCE ARCHITECTURE",
            style = MaterialTheme.typography.labelMedium,
            color = Color(0xFF4CD3EE),
            fontWeight = FontWeight.SemiBold,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("On-Device Reflexes", style = MaterialTheme.typography.titleMedium, color = Color(0xFFE7ECF3))
                Text(
                    "Volume, music, flashlight, opening apps, battery, time, timers, alarms, QR scanner, and voice navigation run 100% offline.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF8E9AAE),
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
            Spacer(Modifier.width(10.dp))
            Pill("Local", Color(0xFF4CD3EE))
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(Color(0xFF1F2836)),
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Gemini Cloud Brain", style = MaterialTheme.typography.titleMedium, color = Color(0xFFE7ECF3))
                Text(
                    "Open-ended conversations, Camera Vision AI photo analysis, messaging summaries, smart replies, and complex multi-step tasks.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF8E9AAE),
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
            Spacer(Modifier.width(10.dp))
            Pill("Gemini", Color(0xFFFFB454))
        }
    }
}

// ============================================================================
// PAGE 2 – Phone Permissions
// ============================================================================
@Composable
private fun PhonePermissionsPage() {
    val context = LocalContext.current
    var refreshTick by remember { mutableIntStateOf(0) }
    val requestedThisSession = remember { mutableStateMapOf<String, Boolean>() }

    // Visual media picker launcher for zero-permission Android Photo Picker verification
    val photoPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia(),
    ) { /* Zero-permission system photo picker verified */ }

    val permissionSpecs = remember {
        buildList {
            add(
                RuntimePermSpec(
                    id = "microphone",
                    title = "Microphone & Voice Input",
                    description = "Required to hear \"${WakePhrase.PHRASE}\" and your voice commands. Wake word audio stays on-device.",
                    permissions = listOf(Manifest.permission.RECORD_AUDIO),
                    icon = MicIcon,
                    accent = Color(0xFF4CD3EE),
                ),
            )
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(
                    RuntimePermSpec(
                        id = "notifications",
                        title = "Notifications & Reminders",
                        description = "Shows active voice listening status, reminder alerts, and background app-launch prompts.",
                        permissions = listOf(Manifest.permission.POST_NOTIFICATIONS),
                        icon = Icons.Filled.Notifications,
                        accent = Color(0xFFFFB454),
                    ),
                )
            }
            add(
                RuntimePermSpec(
                    id = "camera",
                    title = "Camera Vision & QR Scanner",
                    description = "Used strictly on-demand for live Camera Vision, AI photo analysis, OCR text reading, and QR scanning.",
                    permissions = listOf(Manifest.permission.CAMERA),
                    icon = CameraGlyph,
                    accent = Color(0xFF8B7CF6),
                ),
            )
            add(
                RuntimePermSpec(
                    id = "contacts",
                    title = "Contacts Lookup",
                    description = "Finds contact names and numbers when you say \"Call Mom\" or \"WhatsApp Rahul\". Never uploaded.",
                    permissions = listOf(Manifest.permission.READ_CONTACTS),
                    icon = Icons.Filled.Person,
                    accent = Color(0xFF34D399),
                ),
            )
            add(
                RuntimePermSpec(
                    id = "calls",
                    title = "Phone Calls & Telephony State",
                    description = "Places user-confirmed calls and checks active/incoming call status so JARVIS pauses when you're on a call.",
                    permissions = listOf(Manifest.permission.CALL_PHONE, Manifest.permission.READ_PHONE_STATE),
                    icon = Icons.Filled.Call,
                    accent = Color(0xFF4F7BFF),
                ),
            )
            add(
                RuntimePermSpec(
                    id = "call_log",
                    title = "Call History",
                    description = "Lets you ask about recent incoming, outgoing, and missed calls on your phone.",
                    permissions = listOf(Manifest.permission.READ_CALL_LOG),
                    icon = Icons.Filled.Phone,
                    accent = Color(0xFFE879C6),
                ),
            )
            add(
                RuntimePermSpec(
                    id = "location",
                    title = "GPS Location (Foreground Only)",
                    description = "Answers \"Where am I?\" and opens Google Maps at your location. Never tracks you in the background.",
                    permissions = listOf(
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION,
                    ),
                    icon = Icons.Filled.LocationOn,
                    accent = Color(0xFF38BDF8),
                ),
            )
            add(
                RuntimePermSpec(
                    id = "calendar",
                    title = "Calendar Events",
                    description = "Reads today's schedule when you ask \"What's on my calendar today?\".",
                    permissions = listOf(Manifest.permission.READ_CALENDAR),
                    icon = Icons.Filled.DateRange,
                    accent = Color(0xFFF59E0B),
                ),
            )
            add(
                RuntimePermSpec(
                    id = "gallery_picker",
                    title = "Gallery & Photo Picker",
                    description = "Uses Android's secure zero-permission Photo Picker so you choose only specific photos to analyze.",
                    permissions = emptyList(),
                    icon = Icons.Filled.Star,
                    accent = Color(0xFF34D399),
                    installTimeGranted = true,
                    customActionLabel = "System Picker Ready",
                ),
            )
            add(
                RuntimePermSpec(
                    id = "bluetooth_audio",
                    title = "Bluetooth & Audio Routing",
                    description = "Routes JARVIS speech through connected headphones/earbuds and adjusts media volume.",
                    permissions = listOf(Manifest.permission.MODIFY_AUDIO_SETTINGS),
                    icon = Icons.Filled.Settings,
                    accent = Color(0xFF4CD3EE),
                    installTimeGranted = true,
                ),
            )
        }
    }

    var activeSpecId by remember { mutableStateOf<String?>(null) }

    val singleGroupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { results ->
        activeSpecId?.let { requestedThisSession[it] = true }
        results.keys.forEach { perm ->
            permissionSpecs.firstOrNull { perm in it.permissions }?.let { spec ->
                requestedThisSession[spec.id] = true
            }
        }
        refreshTick++
    }

    val batchLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { results ->
        results.keys.forEach { perm ->
            permissionSpecs.firstOrNull { perm in it.permissions }?.let { spec ->
                requestedThisSession[spec.id] = true
            }
        }
        refreshTick++
    }

    LifecycleResumeEffect(Unit) {
        refreshTick++
        onPauseOrDispose { }
    }

    fun statusOf(spec: RuntimePermSpec): PermStatus {
        // Read refreshTick so Compose recomposes when permissions change
        val tick = refreshTick
        if (tick < 0) return PermStatus.Pending
        if (spec.installTimeGranted || spec.permissions.isEmpty()) return PermStatus.Granted
        val allGranted = spec.permissions.all { perm ->
            ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED
        }
        // For location, either fine or coarse counts as granted
        if (spec.id == "location") {
            val anyLocation = spec.permissions.any { perm ->
                ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED
            }
            if (anyLocation) return PermStatus.Granted
        }
        if (allGranted) return PermStatus.Granted
        return if (requestedThisSession[spec.id] == true) PermStatus.Denied else PermStatus.Pending
    }

    val grantedCount = permissionSpecs.count { statusOf(it) == PermStatus.Granted }
    val missingRuntimePerms = permissionSpecs
        .filter { statusOf(it) != PermStatus.Granted && it.permissions.isNotEmpty() }
        .flatMap { it.permissions }
        .distinct()

    // Summary & "Allow Available Permissions" Action Card
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.horizontalGradient(
                    listOf(Color(0xFF132235), Color(0xFF101827)),
                ),
                RoundedCornerShape(20.dp),
            )
            .border(1.dp, Color(0xFF4CD3EE).copy(alpha = 0.35f), RoundedCornerShape(20.dp))
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Permission Readiness",
                    style = MaterialTheme.typography.titleMedium,
                    color = Color(0xFFE7ECF3),
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "$grantedCount of ${permissionSpecs.size} capabilities ready",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF8E9AAE),
                )
            }
            Pill(
                text = if (missingRuntimePerms.isEmpty()) "All Granted" else "${missingRuntimePerms.size} Pending",
                color = if (missingRuntimePerms.isEmpty()) Color(0xFF34D399) else Color(0xFF4CD3EE),
            )
        }

        if (missingRuntimePerms.isNotEmpty()) {
            Button(
                onClick = {
                    batchLauncher.launch(missingRuntimePerms.toTypedArray())
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF4CD3EE),
                    contentColor = Color(0xFF00222B),
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("allow_all_permissions_button"),
            ) {
                Text(
                    text = "Allow Available Permissions",
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp,
                )
            }
        }
    }

    // Individual Permission Cards
    permissionSpecs.forEach { spec ->
        val status = statusOf(spec)
        PermissionItemCard(
            spec = spec,
            status = status,
            onRequest = {
                if (spec.id == "gallery_picker") {
                    photoPickerLauncher.launch(
                        androidx.activity.result.PickVisualMediaRequest(
                            ActivityResultContracts.PickVisualMedia.ImageOnly,
                        ),
                    )
                } else if (status == PermStatus.Denied) {
                    // If previously denied in session, offer either re-request or App Info settings
                    activeSpecId = spec.id
                    singleGroupLauncher.launch(spec.permissions.toTypedArray())
                } else if (spec.permissions.isNotEmpty()) {
                    activeSpecId = spec.id
                    singleGroupLauncher.launch(spec.permissions.toTypedArray())
                }
            },
            onOpenAppSettings = {
                context.startActivity(
                    Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.fromParts("package", context.packageName, null),
                    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            },
        )
    }
}

@Composable
private fun PermissionItemCard(
    spec: RuntimePermSpec,
    status: PermStatus,
    onRequest: () -> Unit,
    onOpenAppSettings: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFF111723), RoundedCornerShape(18.dp))
            .border(
                width = 1.dp,
                color = if (status == PermStatus.Granted) Color(0xFF34D399).copy(alpha = 0.35f) else Color(0xFF1F2836),
                shape = RoundedCornerShape(18.dp),
            )
            .padding(16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .background(spec.accent.copy(alpha = 0.14f), RoundedCornerShape(12.dp))
                    .border(1.dp, spec.accent.copy(alpha = 0.35f), RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = spec.icon,
                    contentDescription = null,
                    tint = spec.accent,
                    modifier = Modifier.size(21.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = spec.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = Color(0xFFE7ECF3),
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(8.dp))
                    Pill(
                        text = status.label,
                        color = status.color,
                    )
                }
                Text(
                    text = spec.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF8E9AAE),
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }

        if (status != PermStatus.Granted) {
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (status == PermStatus.Denied) {
                    TextButton(
                        onClick = onOpenAppSettings,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        Text("Open App Settings", color = Color(0xFF8E9AAE), style = MaterialTheme.typography.labelMedium)
                    }
                    Spacer(Modifier.width(8.dp))
                }
                FilledTonalButton(
                    onClick = onRequest,
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = spec.accent.copy(alpha = 0.18f),
                        contentColor = spec.accent,
                    ),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    modifier = Modifier.testTag("perm_button_${spec.id}"),
                ) {
                    Text(
                        text = if (status == PermStatus.Denied) "Retry Allow" else "Allow ${spec.title.substringBefore(" ")}",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}

// ============================================================================
// PAGE 3 – Background & Assistant Setup
// ============================================================================
@Composable
private fun BackgroundAssistantSetupPage(assistant: AssistantViewModel) {
    val context = LocalContext.current
    var batteryExempt by remember { mutableStateOf(isBatteryOptimizationIgnored(context)) }
    var overlayAllowed by remember { mutableStateOf(FloatingOrb.allowed(context)) }
    var notificationAccess by remember { mutableStateOf(NotificationWatch.allowed(context)) }
    var accessibilityOn by remember { mutableStateOf(isAccessibilityControlEnabled(context)) }
    var defaultAssistantHeld by remember { mutableStateOf(isDefaultAssistantRoleHeld(context)) }
    var wakeOn by remember { mutableStateOf(assistant.wakeWordOn) }
    var micGranted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED,
        )
    }

    LifecycleResumeEffect(Unit) {
        batteryExempt = isBatteryOptimizationIgnored(context)
        overlayAllowed = FloatingOrb.allowed(context)
        notificationAccess = NotificationWatch.allowed(context)
        accessibilityOn = isAccessibilityControlEnabled(context)
        defaultAssistantHeld = isDefaultAssistantRoleHeld(context)
        wakeOn = assistant.wakeWordOn
        micGranted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        onPauseOrDispose { }
    }

    // 1. Battery Optimization Card
    SystemServiceSetupCard(
        title = "Battery Optimization (Unrestricted)",
        subtitle = if (batteryExempt) {
            "Unrestricted background running is active. Android won't kill the wake word listener."
        } else {
            "Prevents Samsung/Xiaomi/Android battery savers from stopping the \"${WakePhrase.PHRASE}\" background service."
        },
        statusLabel = if (batteryExempt) "Active" else "Recommended",
        statusColor = if (batteryExempt) Color(0xFF34D399) else Color(0xFFFFB454),
        accent = Color(0xFF34D399),
        actionLabel = if (batteryExempt) "Configure" else "Allow Background",
        testTag = "setup_battery_optimization_button",
        onAction = {
            val direct = Intent(
                Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                Uri.parse("package:${context.packageName}"),
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val fallback = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { context.startActivity(direct) }
                .onFailure { runCatching { context.startActivity(fallback) } }
        },
    )

    // 2. Display Over Other Apps (Floating JARVIS Orb)
    SystemServiceSetupCard(
        title = "Display Over Other Apps (Floating Orb)",
        subtitle = if (overlayAllowed) {
            "Overlay permission granted. You can use the floating ${Branding.ASSISTANT_NAME} orb over any app."
        } else {
            "Allows the floating ${Branding.ASSISTANT_NAME} orb and voice-navigation numbers to appear over other apps."
        },
        statusLabel = if (overlayAllowed) "Granted" else "Pending",
        statusColor = if (overlayAllowed) Color(0xFF34D399) else Color(0xFFFFB454),
        accent = Color(0xFF4CD3EE),
        actionLabel = if (overlayAllowed) "Manage Overlay" else "Enable Overlay",
        testTag = "setup_overlay_permission_button",
        onAction = {
            context.startActivity(
                Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:${context.packageName}"),
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        },
    )

    // 3. Notification Access (Messaging Hub & "What did I miss?")
    SystemServiceSetupCard(
        title = "Notification Access (Messaging Hub)",
        subtitle = if (notificationAccess) {
            "Connected. ${Branding.ASSISTANT_NAME} can summarize incoming messages and prepare voice-confirmed replies."
        } else {
            "Lets ${Branding.ASSISTANT_NAME} answer \"What did I miss?\" and summarize WhatsApp, Telegram, SMS, and Signal notifications in memory."
        },
        statusLabel = if (notificationAccess) "Connected" else "Off",
        statusColor = if (notificationAccess) Color(0xFF34D399) else Color(0xFFFFB454),
        accent = Color(0xFF8B7CF6),
        actionLabel = if (notificationAccess) "Manage Access" else "Turn On Access",
        testTag = "setup_notification_access_button",
        onAction = {
            context.startActivity(
                Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        },
    )

    // 4. Accessibility Service (Phone Control) — preserves prominent disclosure & restricted settings button
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFF111723), RoundedCornerShape(18.dp))
            .border(
                width = 1.dp,
                color = if (accessibilityOn) Color(0xFF34D399).copy(alpha = 0.4f) else Color(0xFF4CD3EE).copy(alpha = 0.3f),
                shape = RoundedCornerShape(18.dp),
            )
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Accessibility Service (Phone Control)",
                style = MaterialTheme.typography.titleMedium,
                color = Color(0xFFE7ECF3),
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            Pill(
                text = if (accessibilityOn) "Enabled" else "Optional",
                color = if (accessibilityOn) Color(0xFF34D399) else Color(0xFF4CD3EE),
            )
        }
        ControlCard(showWhenOn = true)
    }

    // 5. Default Digital Assistant
    SystemServiceSetupCard(
        title = "Default Digital Assistant",
        subtitle = "Launch ${Branding.ASSISTANT_NAME} from anywhere by long-pressing the Home/Power button or swiping from a bottom corner.",
        statusLabel = if (defaultAssistantHeld) "Default Set" else "Optional",
        statusColor = if (defaultAssistantHeld) Color(0xFF34D399) else Color(0xFF4CD3EE),
        accent = Color(0xFFFFB454),
        actionLabel = "Set Default Assistant",
        testTag = "setup_default_assistant_button",
        onAction = {
            context.startActivity(
                Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        },
    )

    // 6. Hands-Free Wake Word ("Hey Jarvis") + Voice Profile calibration
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFF111723), RoundedCornerShape(18.dp))
            .border(1.dp, Color(0xFF1F2836), RoundedCornerShape(18.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Hands-Free Wake Word (\"${WakePhrase.PHRASE}\")",
                    style = MaterialTheme.typography.titleMedium,
                    color = Color(0xFFE7ECF3),
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = if (assistant.wakeWordAvailable && micGranted) {
                        "Listens 100% offline on this phone. Nothing is sent until you say the wake phrase."
                    } else if (assistant.wakeWordAvailable) {
                        "Allow Microphone on Step 2 to enable hands-free wake word detection."
                    } else {
                        "Offline wake word model not bundled in this build."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF8E9AAE),
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
            Switch(
                checked = wakeOn && micGranted,
                enabled = assistant.wakeWordAvailable && micGranted,
                onCheckedChange = { enabled ->
                    wakeOn = enabled
                    assistant.setWakeWord(enabled)
                },
            )
        }
        if (assistant.wakeWordAvailable && micGranted && assistant.voiceSamplesAvailable) {
            VoiceSetupRow(
                saved = assistant.voiceSaved,
                record = assistant::recordVoiceSample,
                onSave = assistant::saveVoice,
                onForget = assistant::forgetVoice,
            )
        }
    }
}

@Composable
private fun SystemServiceSetupCard(
    title: String,
    subtitle: String,
    statusLabel: String,
    statusColor: Color,
    accent: Color,
    actionLabel: String,
    testTag: String,
    onAction: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFF111723), RoundedCornerShape(18.dp))
            .border(1.dp, Color(0xFF1F2836), RoundedCornerShape(18.dp))
            .padding(16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = Color(0xFFE7ECF3),
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            Pill(text = statusLabel, color = statusColor)
        }
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = Color(0xFF8E9AAE),
            modifier = Modifier.padding(top = 4.dp, bottom = 12.dp),
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
        ) {
            FilledTonalButton(
                onClick = onAction,
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = accent.copy(alpha = 0.16f),
                    contentColor = accent,
                ),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.testTag(testTag),
            ) {
                Text(actionLabel, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun BottomSetupBar(
    pageIndex: Int,
    totalPages: Int,
    hasKey: Boolean,
    editingKeyOnly: Boolean,
    onBack: () -> Unit,
    onNext: () -> Unit,
    onSkipAll: () -> Unit,
) {
    val isLastPage = pageIndex == totalPages - 1 || editingKeyOnly
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFF0B101B))
            .border(1.dp, Color(0xFF1B2434))
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (pageIndex > 0 && !editingKeyOnly) {
                OutlinedButton(
                    onClick = onBack,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFE7ECF3)),
                    modifier = Modifier
                        .height(50.dp)
                        .testTag("onboarding_back_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Back", fontWeight = FontWeight.Medium)
                }
            } else if (!isLastPage) {
                TextButton(
                    onClick = onSkipAll,
                    modifier = Modifier
                        .height(50.dp)
                        .testTag("onboarding_skip_button"),
                ) {
                    Text("Skip Setup", color = Color(0xFF8E9AAE))
                }
            }

            Button(
                onClick = onNext,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF4CD3EE),
                    contentColor = Color(0xFF00222B),
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(50.dp)
                    .testTag("onboarding_next_button"),
            ) {
                Text(
                    text = when {
                        editingKeyOnly -> "Done"
                        isLastPage -> "Launch ${Branding.ASSISTANT_NAME}"
                        pageIndex == 0 && !hasKey -> "Next: Phone Permissions"
                        else -> "Continue"
                    },
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp,
                )
                if (!isLastPage) {
                    Spacer(Modifier.width(8.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

private fun isBatteryOptimizationIgnored(context: Context): Boolean = runCatching {
    context.getSystemService(PowerManager::class.java)
        ?.isIgnoringBatteryOptimizations(context.packageName) == true
}.getOrDefault(false)

private fun isAccessibilityControlEnabled(context: Context): Boolean {
    if (ControlService.instance != null) return true
    val wanted = ComponentName(context, ControlService::class.java).flattenToString()
    val enabled = Settings.Secure.getString(
        context.contentResolver,
        Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
    ).orEmpty()
    return enabled.split(':').any { it.equals(wanted, ignoreCase = true) }
}

private fun isDefaultAssistantRoleHeld(context: Context): Boolean = runCatching {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        val roleManager = context.getSystemService(RoleManager::class.java)
        if (roleManager != null && roleManager.isRoleAvailable(RoleManager.ROLE_ASSISTANT)) {
            return@runCatching roleManager.isRoleHeld(RoleManager.ROLE_ASSISTANT)
        }
    }
    val assistant = Settings.Secure.getString(context.contentResolver, "assistant").orEmpty()
    assistant.contains(context.packageName, ignoreCase = true)
}.getOrDefault(false)

/** Camera vector glyph so we don't depend on material-icons-extended. */
private val CameraGlyph: ImageVector by lazy {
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
