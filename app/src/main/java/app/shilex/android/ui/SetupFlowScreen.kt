package app.shilex.android.ui

import android.Manifest
import android.app.Activity
import android.app.role.RoleManager
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import app.shilex.android.Branding
import app.shilex.android.assistant.AssistantViewModel
import app.shilex.android.assistant.Phase
import app.shilex.android.control.ControlService
import app.shilex.android.notify.NotificationWatch
import app.shilex.android.orb.FloatingOrb
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

private enum class SetupStep(val number: Int, val label: String) {
    Brain(1, "Brain"),
    Phone(2, "Phone"),
    Active(3, "Active"),
}

private data class PhonePermItem(
    val id: String,
    val title: String,
    val description: String,
    val permission: String?,
    val extraPermissions: List<String> = emptyList(),
    val icon: ImageVector,
    val zeroPermissionReady: Boolean = false,
)

private data class ActiveEnhancementItem(
    val id: String,
    val title: String,
    val description: String,
    val icon: ImageVector,
    val enabled: Boolean,
    val actionLabel: String,
    val onOpenSettings: () -> Unit,
)

private const val AI_STUDIO_KEY_URL = "https://aistudio.google.com/apikey"
private const val GEMINI_MODELS_URL = "https://generativelanguage.googleapis.com/v1beta/models"

private val setupHttpClient: OkHttpClient by lazy {
    OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build()
}

/**
 * 3-page Setup / Onboarding Flow (Gold & Obsidian theme):
 * - Step 1: Brain (Connect Gemini API Key)
 * - Step 2: Phone (10 Permission Cards with batch + single grant & ON_RESUME auto-refresh)
 * - Step 3: Active (5 System Enhancement Cards with ON_RESUME live status & Finish Setup)
 */
@Composable
fun SetupFlowScreen(
    assistant: AssistantViewModel,
    hasKey: Boolean,
    onFinished: () -> Unit,
) {
    var currentStep by rememberSaveable { mutableIntStateOf(0) }
    val editingKeyOnly = assistant.onboarded && assistant.addingKey

    // Android Back on Step 2 / Step 3 returns to previous step
    BackHandler(enabled = currentStep > 0 && !editingKeyOnly) {
        currentStep = (currentStep - 1).coerceAtLeast(0)
    }

    SetupFlowTheme {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(SetupPalette.Background)
                .drawBehind {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                SetupPalette.Gold.copy(alpha = 0.11f),
                                Color(0xFF4F7BFF).copy(alpha = 0.05f),
                                Color.Transparent,
                            ),
                            center = Offset(size.width * 0.5f, size.height * 0.14f),
                            radius = size.width * 0.85f,
                        ),
                        radius = size.width * 0.85f,
                        center = Offset(size.width * 0.5f, size.height * 0.14f),
                    )
                },
        ) {
            AmbientParticleBackdrop(
                phase = Phase.Off,
                level = 0f,
                modifier = Modifier.fillMaxSize(),
            )
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .imePadding(),
            ) {
                // Fixed Top Header: Gold dot + [APP_NAME] SETUP + 3-Step Pill Indicator
                SetupFlowHeader(
                    currentStep = currentStep,
                    editingKeyOnly = editingKeyOnly,
                    onJumpToStep = { target ->
                        if (target < currentStep) {
                            currentStep = target
                        }
                    },
                )

                // Step Content
                AnimatedContent(
                    targetState = SetupStep.entries[currentStep.coerceIn(0, SetupStep.entries.lastIndex)],
                    transitionSpec = {
                        fadeIn(tween(220)) togetherWith fadeOut(tween(160))
                    },
                    label = "setup_step_switcher",
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                ) { step ->
                    when (step) {
                        SetupStep.Brain -> BrainSetupStep(
                            assistant = assistant,
                            hasKey = hasKey,
                            editingKeyOnly = editingKeyOnly,
                            onSavedAndContinue = {
                                if (editingKeyOnly) {
                                    onFinished()
                                } else {
                                    currentStep = SetupStep.Phone.ordinal
                                }
                            },
                            onSkip = {
                                if (editingKeyOnly) {
                                    assistant.addingKey = false
                                    onFinished()
                                } else {
                                    currentStep = SetupStep.Phone.ordinal
                                }
                            },
                        )

                        SetupStep.Phone -> PhonePermissionsStep(
                            onBack = { currentStep = SetupStep.Brain.ordinal },
                            onContinue = { currentStep = SetupStep.Active.ordinal },
                        )

                        SetupStep.Active -> ActiveSystemStep(
                            onBack = { currentStep = SetupStep.Phone.ordinal },
                            onFinishSetup = onFinished,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SetupFlowHeader(
    currentStep: Int,
    editingKeyOnly: Boolean,
    onJumpToStep: (Int) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(SetupPalette.Background.copy(alpha = 0.94f))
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
                        .background(SetupPalette.Gold, CircleShape),
                )
                Spacer(Modifier.width(9.dp))
                Text(
                    text = "${Branding.ASSISTANT_NAME.uppercase()} SETUP",
                    style = MaterialTheme.typography.titleSmall,
                    color = SetupPalette.Amber,
                    letterSpacing = 1.6.sp,
                )
            }
            Text(
                text = "STEP ${currentStep + 1} / 3",
                style = MaterialTheme.typography.labelMedium,
                color = SetupPalette.TextMuted,
            )
        }

        if (!editingKeyOnly) {
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SetupStep.entries.forEachIndexed { idx, step ->
                    val isCompleted = idx < currentStep
                    val isActive = idx == currentStep
                    val pillBorder by animateColorAsState(
                        targetValue = when {
                            isCompleted -> SetupPalette.SuccessGreen.copy(alpha = 0.55f)
                            isActive -> SetupPalette.Gold.copy(alpha = 0.75f)
                            else -> SetupPalette.GoldBorder
                        },
                        animationSpec = tween(220),
                        label = "pill_border",
                    )
                    val pillBg by animateColorAsState(
                        targetValue = when {
                            isCompleted -> SetupPalette.SuccessGreen.copy(alpha = 0.14f)
                            isActive -> SetupPalette.Gold.copy(alpha = 0.16f)
                            else -> SetupPalette.CardSurface
                        },
                        animationSpec = tween(220),
                        label = "pill_bg",
                    )

                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(50))
                            .background(pillBg, RoundedCornerShape(50))
                            .border(1.dp, pillBorder, RoundedCornerShape(50))
                            .clickable(enabled = isCompleted) { onJumpToStep(idx) }
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                            .testTag("step_pill_${step.number}"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(18.dp)
                                .background(
                                    when {
                                        isCompleted -> SetupPalette.SuccessGreen
                                        isActive -> SetupPalette.Gold
                                        else -> SetupPalette.TextMuted.copy(alpha = 0.25f)
                                    },
                                    CircleShape,
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (isCompleted) {
                                Icon(
                                    imageVector = Icons.Filled.Check,
                                    contentDescription = "Completed",
                                    tint = SetupPalette.OnGold,
                                    modifier = Modifier.size(12.dp),
                                )
                            } else {
                                Text(
                                    text = "${step.number}",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                    color = if (isActive) SetupPalette.OnGold else SetupPalette.TextSecondary,
                                )
                            }
                        }
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = step.label,
                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.5.sp),
                            color = when {
                                isCompleted -> SetupPalette.SuccessGreen
                                isActive -> SetupPalette.Amber
                                else -> SetupPalette.TextMuted
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

// ============================================================================
// STEP 1 — Brain (Connect Gemini API Key)
// ============================================================================
@Composable
private fun BrainSetupStep(
    assistant: AssistantViewModel,
    hasKey: Boolean,
    editingKeyOnly: Boolean,
    onSavedAndContinue: () -> Unit,
    onSkip: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var apiKey by rememberSaveable { mutableStateOf("") }
    var showKey by remember { mutableStateOf(false) }
    var testing by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var verified by remember { mutableStateOf(false) }
    var feedbackMessage by remember { mutableStateOf<String?>(null) }
    var feedbackIsError by remember { mutableStateOf(false) }

    // Alternates button label smoothly between "Free key lo" and "Get Free Key" every 2.5s
    var showHindiLabel by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(2_500L)
            showHindiLabel = !showHindiLabel
        }
    }

    val isConnected = hasKey || verified

    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = "Connect Gemini AI Brain",
                style = MaterialTheme.typography.headlineSmall,
                color = SetupPalette.TextPrimary,
                modifier = Modifier.padding(top = 4.dp),
            )

            // Compact 4-step Hinglish card ("FREE GEMINI KEY GUIDE")
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(SetupPalette.CardSurface)
                    .border(1.dp, SetupPalette.GoldBorder, RoundedCornerShape(18.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "FREE GEMINI KEY GUIDE",
                    style = MaterialTheme.typography.titleSmall,
                    color = SetupPalette.Gold,
                )
                HinglishGuideRow(1, "Neeche \"Free key lo\" dabao. Google AI Studio khulega.")
                HinglishGuideRow(2, "Apne Google account se sign in karo.")
                HinglishGuideRow(3, "\"Create API key\" dabao. Koi bhi project chuno. Phir \"Copy\" dabao.")
                HinglishGuideRow(4, "${Branding.ASSISTANT_NAME} me wapas aao aur \"Paste karo\" dabao.")
            }

            // Animated Outlined Button ("Free key lo" <-> "Get Free Key" every 2.5s) -> opens Chrome / browser
            OutlinedButton(
                onClick = { openInChromeOrBrowser(context, AI_STUDIO_KEY_URL) },
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.2.dp, SetupPalette.Gold.copy(alpha = 0.7f)),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = SetupPalette.Gold.copy(alpha = 0.08f),
                    contentColor = SetupPalette.Amber,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("get_free_key_button"),
            ) {
                Icon(
                    imageVector = OpenLinkGlyph,
                    contentDescription = null,
                    tint = SetupPalette.Gold,
                    modifier = Modifier.size(17.dp),
                )
                Spacer(Modifier.width(8.dp))
                AnimatedContent(
                    targetState = showHindiLabel,
                    transitionSpec = {
                        (fadeIn(tween(300)) + slideInVertically { it / 2 }) togetherWith
                            (fadeOut(tween(250)) + slideOutVertically { -it / 2 })
                    },
                    label = "free_key_label_toggle",
                ) { hindi ->
                    Text(
                        text = if (hindi) "Free key lo" else "Get Free Key",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = SetupPalette.Amber,
                    )
                }
            }

            // "AI Connection Status" Card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(SetupPalette.CardSurface)
                    .border(
                        width = 1.dp,
                        color = if (isConnected) SetupPalette.SuccessGreen.copy(alpha = 0.45f) else SetupPalette.GoldBorder,
                        shape = RoundedCornerShape(18.dp),
                    )
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Top row: AI Connection Status + Status Badge
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "AI Connection Status",
                        style = MaterialTheme.typography.titleMedium,
                        color = SetupPalette.TextPrimary,
                    )
                    StatusPillBadge(
                        text = if (isConnected) "Connected" else "Setup Required",
                        color = if (isConnected) SetupPalette.SuccessGreen else SetupPalette.Orange,
                    )
                }

                // Password-masked OutlinedTextField with visibility eye toggle
                OutlinedTextField(
                    value = apiKey,
                    onValueChange = {
                        apiKey = it
                        verified = false
                        feedbackMessage = null
                    },
                    label = { Text("Gemini API Key") },
                    placeholder = {
                        Text(
                            text = if (hasKey) "Saved key encrypted (enter new to replace)" else "AIzaSy...",
                            color = SetupPalette.TextMuted,
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(13.dp),
                    visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    trailingIcon = {
                        IconButton(
                            onClick = { showKey = !showKey },
                            modifier = Modifier.testTag("toggle_key_visibility_button"),
                        ) {
                            Icon(
                                imageVector = if (showKey) VisibilityOffEyeIcon else VisibilityEyeIcon,
                                contentDescription = if (showKey) "Hide API key" else "Show API key",
                                tint = SetupPalette.Amber,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = SetupPalette.InputFill,
                        unfocusedContainerColor = SetupPalette.InputFill,
                        focusedBorderColor = SetupPalette.Gold,
                        unfocusedBorderColor = SetupPalette.GoldBorder,
                        focusedLabelColor = SetupPalette.Amber,
                        unfocusedLabelColor = SetupPalette.TextSecondary,
                        cursorColor = SetupPalette.Gold,
                        focusedTextColor = SetupPalette.TextPrimary,
                        unfocusedTextColor = SetupPalette.TextPrimary,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("gemini_api_key_input"),
                )

                // Symmetrical 50/50 row: "Paste karo" | "Test Connection"
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = {
                            val clipboard = context.getSystemService(ClipboardManager::class.java)
                            val pasted = clipboard?.primaryClip?.getItemAt(0)
                                ?.coerceToText(context)?.toString()?.trim().orEmpty()
                            if (pasted.isNotEmpty()) {
                                apiKey = pasted
                                verified = false
                                feedbackMessage = null
                            } else {
                                feedbackMessage = "⚠️ Clipboard khali hai. Pehle key Copy karo."
                                feedbackIsError = true
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, SetupPalette.Gold.copy(alpha = 0.45f)),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = SetupPalette.InputFill,
                            contentColor = SetupPalette.Amber,
                        ),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("paste_api_key_button"),
                    ) {
                        Icon(
                            imageVector = PasteGlyph,
                            contentDescription = null,
                            tint = SetupPalette.Gold,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Paste karo",
                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                            maxLines = 1,
                        )
                    }

                    OutlinedButton(
                        enabled = !testing && !saving && apiKey.isNotBlank(),
                        onClick = {
                            val trimmed = apiKey.trim()
                            testing = true
                            feedbackMessage = null
                            scope.launch {
                                val result = verifyGeminiKeyLive(trimmed)
                                testing = false
                                if (result == null) {
                                    verified = true
                                    feedbackMessage = "✓ Verified — Gemini API connected!"
                                    feedbackIsError = false
                                } else {
                                    verified = false
                                    feedbackMessage = "⚠️ $result"
                                    feedbackIsError = true
                                }
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(
                            1.dp,
                            if (apiKey.isNotBlank()) SetupPalette.Gold.copy(alpha = 0.65f) else SetupPalette.GoldBorder,
                        ),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = SetupPalette.Gold.copy(alpha = 0.12f),
                            contentColor = SetupPalette.Amber,
                            disabledContentColor = SetupPalette.TextMuted,
                        ),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("test_connection_button"),
                    ) {
                        if (testing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = SetupPalette.Gold,
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Testing…", style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp), maxLines = 1)
                        } else {
                            Text(
                                text = "Test Connection",
                                style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                                maxLines = 1,
                            )
                        }
                    }
                }

                // Live Test / Save feedback banner
                feedbackMessage?.let { msg ->
                    val bannerColor = if (feedbackIsError) SetupPalette.Orange else SetupPalette.SuccessGreen
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(bannerColor.copy(alpha = 0.12f), RoundedCornerShape(10.dp))
                            .border(1.dp, bannerColor.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                    ) {
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                            color = bannerColor,
                        )
                    }
                }
            }

            if (!hasKey && !editingKeyOnly) {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    TextButton(
                        onClick = onSkip,
                        modifier = Modifier.testTag("skip_key_step_button"),
                    ) {
                        Text(
                            text = "Skip for now (offline mode)",
                            style = MaterialTheme.typography.labelMedium,
                            color = SetupPalette.TextMuted,
                        )
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
        }

        // Fixed Bottom Gold "Save & Continue" Button
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(SetupPalette.Background.copy(alpha = 0.96f))
                .padding(horizontal = 20.dp, vertical = 14.dp),
        ) {
            Button(
                enabled = !saving && !testing,
                onClick = {
                    val trimmed = apiKey.trim()
                    if (trimmed.isEmpty() && hasKey) {
                        onSavedAndContinue()
                        return@Button
                    }
                    if (trimmed.isEmpty()) {
                        feedbackMessage = "⚠️ Pehle Gemini API Key paste karo ya Skip dabao."
                        feedbackIsError = true
                        return@Button
                    }
                    saving = true
                    feedbackMessage = null
                    scope.launch {
                        val err = assistant.saveKey(trimmed)
                        saving = false
                        if (err == null) {
                            verified = true
                            feedbackMessage = "✓ Verified"
                            feedbackIsError = false
                            onSavedAndContinue()
                        } else {
                            verified = false
                            feedbackMessage = "⚠️ $err"
                            feedbackIsError = true
                        }
                    }
                },
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = SetupPalette.Gold,
                    contentColor = SetupPalette.OnGold,
                    disabledContainerColor = SetupPalette.Gold.copy(alpha = 0.35f),
                    disabledContentColor = SetupPalette.OnGold.copy(alpha = 0.6f),
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("save_and_continue_button"),
            ) {
                if (saving) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = SetupPalette.OnGold,
                    )
                    Spacer(Modifier.width(10.dp))
                    Text("Saving Key…", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                } else {
                    Text(
                        text = if (editingKeyOnly) "Save Key" else "Save & Continue",
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                    )
                    if (!editingKeyOnly) {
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
}

@Composable
private fun HinglishGuideRow(number: Int, text: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            modifier = Modifier
                .padding(top = 1.dp)
                .size(20.dp)
                .background(SetupPalette.Gold, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "$number",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                ),
                color = SetupPalette.OnGold,
            )
        }
        Spacer(Modifier.width(10.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = SetupPalette.TextPrimary,
        )
    }
}

// ============================================================================
// STEP 2 — Phone (Let [APP_NAME] Use Your Phone)
// ============================================================================
@Composable
private fun PhonePermissionsStep(
    onBack: () -> Unit,
    onContinue: () -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var refreshTick by remember { mutableIntStateOf(0) }
    val askedBefore = remember { mutableStateMapOf<String, Boolean>() }

    // ON_RESUME LifecycleEventObserver auto-refreshes all 10 permissions
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                refreshTick++
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia(),
    ) { /* Zero-permission Android Photo Picker ready */ }

    val permissionsList = remember {
        listOf(
            PhonePermItem(
                id = "microphone",
                title = "Microphone",
                description = "Listen to your voice commands and wake phrase.",
                permission = Manifest.permission.RECORD_AUDIO,
                icon = MicIcon,
            ),
            PhonePermItem(
                id = "notifications",
                title = "Notifications",
                description = "Show active listening status and reminder alerts.",
                permission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    Manifest.permission.POST_NOTIFICATIONS
                } else {
                    null
                },
                icon = Icons.Filled.Notifications,
                zeroPermissionReady = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU,
            ),
            PhonePermItem(
                id = "camera",
                title = "Camera",
                description = "Use Camera Vision, OCR text reading, and QR scanning.",
                permission = Manifest.permission.CAMERA,
                icon = CameraGlyph,
            ),
            PhonePermItem(
                id = "contacts",
                title = "Contacts",
                description = "Look up contacts when you ask to call or message someone.",
                permission = Manifest.permission.READ_CONTACTS,
                icon = Icons.Filled.Person,
            ),
            PhonePermItem(
                id = "sms",
                title = "SMS",
                description = "Prepare and confirm SMS via Android's built-in SMS composer.",
                permission = null,
                icon = SmsGlyph,
                zeroPermissionReady = true,
            ),
            PhonePermItem(
                id = "phone_calls",
                title = "Phone Calls",
                description = "Place confirmed voice calls and check active call state.",
                permission = Manifest.permission.CALL_PHONE,
                extraPermissions = listOf(Manifest.permission.READ_PHONE_STATE),
                icon = Icons.Filled.Call,
            ),
            PhonePermItem(
                id = "location",
                title = "Location",
                description = "Answer \"Where am I?\" and open your location in Maps.",
                permission = Manifest.permission.ACCESS_FINE_LOCATION,
                extraPermissions = listOf(Manifest.permission.ACCESS_COARSE_LOCATION),
                icon = Icons.Filled.LocationOn,
            ),
            PhonePermItem(
                id = "gallery",
                title = "Gallery / Photos",
                description = "Select photos securely using Android's zero-permission Photo Picker.",
                permission = null,
                icon = GalleryPhotoGlyph,
                zeroPermissionReady = true,
            ),
            PhonePermItem(
                id = "bluetooth",
                title = "Bluetooth",
                description = "Connect with Bluetooth earbuds and audio devices for voice replies.",
                permission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    Manifest.permission.BLUETOOTH_CONNECT
                } else {
                    null
                },
                icon = BluetoothGlyph,
                zeroPermissionReady = Build.VERSION.SDK_INT < Build.VERSION_CODES.S,
            ),
            PhonePermItem(
                id = "calendar",
                title = "Calendar",
                description = "Read today's events and upcoming schedule on request.",
                permission = Manifest.permission.READ_CALENDAR,
                icon = Icons.Filled.DateRange,
            ),
        )
    }

    var activeSingleId by remember { mutableStateOf<String?>(null) }

    val singlePermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) {
        activeSingleId?.let { askedBefore[it] = true }
        refreshTick++
    }

    val batchPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { results ->
        results.keys.forEach { perm ->
            permissionsList.firstOrNull { it.permission == perm || perm in it.extraPermissions }?.let {
                askedBefore[it.id] = true
            }
        }
        refreshTick++
    }

    fun isGranted(item: PhonePermItem): Boolean {
        val tick = refreshTick
        if (tick < 0) return false
        if (item.zeroPermissionReady || item.permission == null) return true
        if (item.id == "location") {
            return ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        }
        return ContextCompat.checkSelfPermission(context, item.permission) == PackageManager.PERMISSION_GRANTED
    }

    val pendingBatchPermissions = permissionsList
        .filter { !isGranted(it) && it.permission != null }
        .flatMap { listOfNotNull(it.permission) + it.extraPermissions }
        .distinct()

    Column(modifier = Modifier.fillMaxSize()) {
        // Heading + Privacy Subtitle + Batch Button
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = "Let ${Branding.ASSISTANT_NAME} Use Your Phone",
                style = MaterialTheme.typography.headlineSmall,
                color = SetupPalette.TextPrimary,
            )
            Text(
                text = "All permissions stay private on your device and are only used when you ask.",
                style = MaterialTheme.typography.bodyMedium,
                color = SetupPalette.TextSecondary,
            )
            if (pendingBatchPermissions.isNotEmpty()) {
                Spacer(Modifier.height(2.dp))
                OutlinedButton(
                    onClick = { batchPermLauncher.launch(pendingBatchPermissions.toTypedArray()) },
                    shape = RoundedCornerShape(13.dp),
                    border = BorderStroke(1.2.dp, SetupPalette.Gold.copy(alpha = 0.7f)),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = SetupPalette.Gold.copy(alpha = 0.12f),
                        contentColor = SetupPalette.Amber,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("allow_available_permissions_button"),
                ) {
                    Text(
                        text = "Allow available permissions",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = SetupPalette.Amber,
                    )
                }
            }
        }

        // Scrollable LazyColumn of 10 Permission Cards
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(permissionsList, key = { it.id }) { item ->
                val granted = isGranted(item)
                PermissionCardRow(
                    item = item,
                    granted = granted,
                    onGrantClick = {
                        if (item.id == "gallery") {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                            )
                            return@PermissionCardRow
                        }
                        val perm = item.permission
                        if (perm == null) {
                            openAppSettings(context)
                            return@PermissionCardRow
                        }
                        val activity = context.findActivity()
                        val permanentlyDenied = askedBefore[item.id] == true &&
                            activity != null &&
                            !ActivityCompat.shouldShowRequestPermissionRationale(activity, perm)
                        if (permanentlyDenied) {
                            openAppSettings(context)
                        } else {
                            activeSingleId = item.id
                            singlePermLauncher.launch(perm)
                        }
                    },
                )
            }
        }

        // Fixed Bottom Navigation Row: Back + Gold Continue
        BottomTwoButtonBar(
            leftLabel = "Back",
            rightLabel = "Continue",
            leftTestTag = "setup_step2_back_button",
            rightTestTag = "setup_step2_continue_button",
            onLeftClick = onBack,
            onRightClick = onContinue,
        )
    }
}

@Composable
private fun PermissionCardRow(
    item: PhonePermItem,
    granted: Boolean,
    onGrantClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(SetupPalette.CardSurface)
            .border(
                width = 1.dp,
                color = if (granted) SetupPalette.SuccessGreen.copy(alpha = 0.35f) else SetupPalette.GoldBorder,
                shape = RoundedCornerShape(16.dp),
            )
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Circular Icon
        Box(
            modifier = Modifier
                .size(42.dp)
                .background(
                    if (granted) SetupPalette.SuccessGreen.copy(alpha = 0.14f) else SetupPalette.Gold.copy(alpha = 0.14f),
                    CircleShape,
                )
                .border(
                    1.dp,
                    if (granted) SetupPalette.SuccessGreen.copy(alpha = 0.4f) else SetupPalette.Gold.copy(alpha = 0.35f),
                    CircleShape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = item.icon,
                contentDescription = item.title,
                tint = if (granted) SetupPalette.SuccessGreen else SetupPalette.Amber,
                modifier = Modifier.size(20.dp),
            )
        }

        Spacer(Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = SetupPalette.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                StatusPillBadge(
                    text = if (granted) "Allowed" else "Pending",
                    color = if (granted) SetupPalette.SuccessGreen else SetupPalette.Orange,
                )
            }
            Spacer(Modifier.height(3.dp))
            Text(
                text = item.description,
                style = MaterialTheme.typography.bodySmall,
                color = SetupPalette.TextSecondary,
                maxLines = 2,
            )
        }

        Spacer(Modifier.width(10.dp))

        if (granted) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .background(SetupPalette.SuccessGreen.copy(alpha = 0.16f), CircleShape)
                    .border(1.dp, SetupPalette.SuccessGreen.copy(alpha = 0.5f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = "Allowed",
                    tint = SetupPalette.SuccessGreen,
                    modifier = Modifier.size(18.dp),
                )
            }
        } else {
            Button(
                onClick = onGrantClick,
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = SetupPalette.Gold,
                    contentColor = SetupPalette.OnGold,
                ),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                modifier = Modifier
                    .height(36.dp)
                    .testTag("grant_perm_${item.id}"),
            ) {
                Text("Grant", fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
            }
        }
    }
}

// ============================================================================
// STEP 3 — Active (Keep [APP_NAME] Active)
// ============================================================================
@Composable
private fun ActiveSystemStep(
    onBack: () -> Unit,
    onFinishSetup: () -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var batteryExempt by remember { mutableStateOf(checkBatteryIgnored(context)) }
    var overlayAllowed by remember { mutableStateOf(FloatingOrb.allowed(context)) }
    var notificationAccess by remember { mutableStateOf(NotificationWatch.allowed(context)) }
    var accessibilityEnabled by remember { mutableStateOf(checkAccessibilityEnabled(context)) }
    var defaultAssistant by remember { mutableStateOf(checkDefaultAssistant(context)) }

    // ON_RESUME LifecycleEventObserver auto-refreshes all 5 system statuses
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                batteryExempt = checkBatteryIgnored(context)
                overlayAllowed = FloatingOrb.allowed(context)
                notificationAccess = NotificationWatch.allowed(context)
                accessibilityEnabled = checkAccessibilityEnabled(context)
                defaultAssistant = checkDefaultAssistant(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val enhancements = listOf(
        ActiveEnhancementItem(
            id = "battery",
            title = "Battery & Background Operation",
            description = "Prevent Android from stopping ${Branding.ASSISTANT_NAME} while running in the background.",
            icon = BoltGlyph,
            enabled = batteryExempt,
            actionLabel = if (batteryExempt) "Settings" else "Enable",
            onOpenSettings = {
                val direct = Intent(
                    Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                    Uri.parse("package:${context.packageName}"),
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                val fallback = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                runCatching { context.startActivity(direct) }
                    .onFailure { runCatching { context.startActivity(fallback) } }
            },
        ),
        ActiveEnhancementItem(
            id = "overlay",
            title = "Display Over Other Apps",
            description = "Allow the floating ${Branding.ASSISTANT_NAME} orb and voice controls to appear on top of other apps.",
            icon = LayersGlyph,
            enabled = overlayAllowed,
            actionLabel = if (overlayAllowed) "Settings" else "Enable",
            onOpenSettings = {
                context.startActivity(
                    Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:${context.packageName}"),
                    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            },
        ),
        ActiveEnhancementItem(
            id = "notification_access",
            title = "Notification Access",
            description = "Let ${Branding.ASSISTANT_NAME} summarize incoming messages and prepare quick replies.",
            icon = Icons.Filled.Notifications,
            enabled = notificationAccess,
            actionLabel = if (notificationAccess) "Settings" else "Enable",
            onOpenSettings = {
                context.startActivity(
                    Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            },
        ),
        ActiveEnhancementItem(
            id = "accessibility",
            title = "Accessibility Service",
            description = "Enable hands-free screen control, voice navigation, and automated routines.",
            icon = AccessibilityGlyph,
            enabled = accessibilityEnabled,
            actionLabel = if (accessibilityEnabled) "Settings" else "Enable",
            onOpenSettings = {
                context.startActivity(
                    Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            },
        ),
        ActiveEnhancementItem(
            id = "default_assistant",
            title = "Default Digital Assistant",
            description = "Launch ${Branding.ASSISTANT_NAME} anytime by long-pressing Home or swiping from a corner.",
            icon = Icons.Filled.Star,
            enabled = defaultAssistant,
            actionLabel = if (defaultAssistant) "Settings" else "Enable",
            onOpenSettings = {
                val voiceInput = Intent(Settings.ACTION_VOICE_INPUT_SETTINGS)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                val defaultApps = Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                runCatching { context.startActivity(voiceInput) }
                    .onFailure { runCatching { context.startActivity(defaultApps) } }
            },
        ),
    )

    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = "Keep ${Branding.ASSISTANT_NAME} Active",
                style = MaterialTheme.typography.headlineSmall,
                color = SetupPalette.TextPrimary,
            )
            Text(
                text = "Enable these system enhancements so ${Branding.ASSISTANT_NAME} stays responsive over every app.",
                style = MaterialTheme.typography.bodyMedium,
                color = SetupPalette.TextSecondary,
            )
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(enhancements, key = { it.id }) { item ->
                EnhancementCardRow(item = item)
            }
        }

        BottomTwoButtonBar(
            leftLabel = "Back",
            rightLabel = "Finish Setup",
            leftTestTag = "setup_step3_back_button",
            rightTestTag = "setup_finish_button",
            onLeftClick = onBack,
            onRightClick = onFinishSetup,
        )
    }
}

@Composable
private fun EnhancementCardRow(item: ActiveEnhancementItem) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(SetupPalette.CardSurface)
            .border(
                width = 1.dp,
                color = if (item.enabled) SetupPalette.SuccessGreen.copy(alpha = 0.4f) else SetupPalette.GoldBorder,
                shape = RoundedCornerShape(16.dp),
            )
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .background(
                    if (item.enabled) SetupPalette.SuccessGreen.copy(alpha = 0.14f) else SetupPalette.Gold.copy(alpha = 0.14f),
                    CircleShape,
                )
                .border(
                    1.dp,
                    if (item.enabled) SetupPalette.SuccessGreen.copy(alpha = 0.4f) else SetupPalette.Gold.copy(alpha = 0.35f),
                    CircleShape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = item.icon,
                contentDescription = item.title,
                tint = if (item.enabled) SetupPalette.SuccessGreen else SetupPalette.Amber,
                modifier = Modifier.size(20.dp),
            )
        }

        Spacer(Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = SetupPalette.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                StatusPillBadge(
                    text = if (item.enabled) "Active" else "Pending",
                    color = if (item.enabled) SetupPalette.SuccessGreen else SetupPalette.Orange,
                )
            }
            Spacer(Modifier.height(3.dp))
            Text(
                text = item.description,
                style = MaterialTheme.typography.bodySmall,
                color = SetupPalette.TextSecondary,
                maxLines = 2,
            )
        }

        Spacer(Modifier.width(10.dp))

        if (item.enabled) {
            OutlinedButton(
                onClick = item.onOpenSettings,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, SetupPalette.SuccessGreen.copy(alpha = 0.45f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = SetupPalette.SuccessGreen),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier
                    .height(36.dp)
                    .testTag("active_btn_${item.id}"),
            ) {
                Text(item.actionLabel, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
            }
        } else {
            Button(
                onClick = item.onOpenSettings,
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = SetupPalette.Gold,
                    contentColor = SetupPalette.OnGold,
                ),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                modifier = Modifier
                    .height(36.dp)
                    .testTag("active_btn_${item.id}"),
            ) {
                Text(item.actionLabel, fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
            }
        }
    }
}

// ============================================================================
// Shared UI Helpers & System Checks
// ============================================================================
@Composable
private fun StatusPillBadge(text: String, color: Color) {
    Row(
        modifier = Modifier
            .background(color.copy(alpha = 0.14f), RoundedCornerShape(50))
            .border(1.dp, color.copy(alpha = 0.42f), RoundedCornerShape(50))
            .padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .background(color, CircleShape),
        )
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.sp),
            color = color,
            maxLines = 1,
        )
    }
}

@Composable
private fun BottomTwoButtonBar(
    leftLabel: String,
    rightLabel: String,
    leftTestTag: String,
    rightTestTag: String,
    onLeftClick: () -> Unit,
    onRightClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(SetupPalette.Background.copy(alpha = 0.96f))
            .padding(horizontal = 20.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OutlinedButton(
            onClick = onLeftClick,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, SetupPalette.GoldBorder),
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = SetupPalette.CardSurface,
                contentColor = SetupPalette.TextPrimary,
            ),
            modifier = Modifier
                .height(52.dp)
                .testTag(leftTestTag),
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = leftLabel,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(leftLabel, fontWeight = FontWeight.SemiBold)
        }

        Button(
            onClick = onRightClick,
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = SetupPalette.Gold,
                contentColor = SetupPalette.OnGold,
            ),
            modifier = Modifier
                .weight(1f)
                .height(52.dp)
                .testTag(rightTestTag),
        ) {
            Text(
                text = rightLabel,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
            )
            Spacer(Modifier.width(6.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

/** Live OkHttp verification against Gemini models endpoint using x-goog-api-key header. */
private suspend fun verifyGeminiKeyLive(apiKey: String): String? = withContext(Dispatchers.IO) {
    try {
        val request = Request.Builder()
            .url(GEMINI_MODELS_URL)
            .header("x-goog-api-key", apiKey)
            .get()
            .build()
        setupHttpClient.newCall(request).execute().use { response ->
            when {
                response.isSuccessful -> null
                response.code == 400 || response.code == 401 || response.code == 403 ->
                    "Invalid API key (HTTP ${response.code}). Check and paste again."
                response.code == 429 ->
                    "Rate limit reached (HTTP 429). Try again in a moment."
                else ->
                    "Connection failed (HTTP ${response.code})."
            }
        }
    } catch (e: Exception) {
        e.localizedMessage?.take(90) ?: "Network error. Check internet connection."
    }
}

/** Opens URL directly in Google Chrome, falling back cleanly to the default browser if absent. */
private fun openInChromeOrBrowser(context: Context, url: String) {
    val uri = Uri.parse(url)
    val chromeIntent = Intent(Intent.ACTION_VIEW, uri).apply {
        setPackage("com.android.chrome")
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    val fallbackIntent = Intent(Intent.ACTION_VIEW, uri).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(chromeIntent) }
        .onFailure { runCatching { context.startActivity(fallbackIntent) } }
}

private fun openAppSettings(context: Context) {
    context.startActivity(
        Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", context.packageName, null),
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
    )
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private fun checkBatteryIgnored(context: Context): Boolean = runCatching {
    context.getSystemService(PowerManager::class.java)
        ?.isIgnoringBatteryOptimizations(context.packageName) == true
}.getOrDefault(false)

private fun checkAccessibilityEnabled(context: Context): Boolean {
    if (ControlService.instance != null) return true
    val wanted = ComponentName(context, ControlService::class.java).flattenToString()
    val enabled = Settings.Secure.getString(
        context.contentResolver,
        Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
    ).orEmpty()
    return enabled.split(':').any { it.equals(wanted, ignoreCase = true) }
}

private fun checkDefaultAssistant(context: Context): Boolean = runCatching {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        val roleManager = context.getSystemService(RoleManager::class.java)
        if (roleManager != null && roleManager.isRoleAvailable(RoleManager.ROLE_ASSISTANT)) {
            return@runCatching roleManager.isRoleHeld(RoleManager.ROLE_ASSISTANT)
        }
    }
    val assistant = Settings.Secure.getString(context.contentResolver, "assistant").orEmpty()
    assistant.contains(context.packageName, ignoreCase = true)
}.getOrDefault(false)
