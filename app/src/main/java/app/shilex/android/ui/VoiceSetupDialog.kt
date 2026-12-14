package app.shilex.android.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import app.shilex.android.wake.SpeakerBiometrics
import app.shilex.android.wake.VoiceSetup
import app.shilex.android.wake.WakePhrase
import kotlinx.coroutines.launch

/** "Teach my voice": five recordings of the wake phrase, kept only on this phone. */
@Composable
fun VoiceSetupDialog(
    record: suspend (speakNow: () -> Unit) -> VoiceSetup.Sample,
    onSave: (List<VoiceSetup.Sample.Ok>) -> Unit,
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val samples = remember { mutableStateListOf<VoiceSetup.Sample.Ok>() }
    var status by remember { mutableStateOf("Tap Record, wait for \"Say it now\", then say \"${WakePhrase.PHRASE}\" in your normal voice.") }
    var busy by remember { mutableStateOf(false) }
    val total = SpeakerBiometrics.REQUIRED_SAMPLES
    val done = samples.size >= total

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text("Voice Lock: Teach your voice") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Sample ${minOf(samples.size + 1, total)} of $total",
                    color = Accent,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    repeat(total) { index ->
                        val filled = index < samples.size
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(6.dp)
                                .clip(RoundedCornerShape(50))
                                .background(if (filled) Accent else MaterialTheme.colorScheme.outlineVariant)
                                .border(
                                    0.5.dp,
                                    if (filled) Color(0xFFB399FF).copy(alpha = 0.5f) else Color.Transparent,
                                    RoundedCornerShape(50),
                                ),
                        )
                    }
                }
                Text(status, style = MaterialTheme.typography.bodyMedium)
                Text(
                    "Stored privately on this phone as a voiceprint (MFCC + pitch), never sent anywhere. Anyone else's voice will be ignored.",
                    color = Muted,
                    fontSize = 12.sp,
                )
            }
        },
        confirmButton = {
            if (done) {
                Button(
                    modifier = Modifier.testTag("voice_setup_save_button"),
                    onClick = {
                        onSave(samples.toList())
                        onDismiss()
                    },
                ) { Text("Save & Lock") }
            } else {
                Button(
                    enabled = !busy,
                    modifier = Modifier.testTag("voice_setup_record_button"),
                    onClick = {
                        busy = true
                        status = "Get ready…"
                        scope.launch {
                            val sample = record { status = "Say \"${WakePhrase.PHRASE}\" now" }
                            busy = false
                            status = when (sample) {
                                is VoiceSetup.Sample.Ok -> {
                                    samples += sample
                                    if (samples.size >= total) {
                                        "Got all $total voice samples! Tap Save & Lock."
                                    } else {
                                        "Got sample ${samples.size}. Tap Record for the next one."
                                    }
                                }
                                is VoiceSetup.Sample.Problem -> sample.message
                            }
                        }
                    },
                ) { Text(if (busy) "Listening…" else "Record") }
            }
        },
        dismissButton = {
            TextButton(enabled = !busy, onClick = onDismiss) { Text("Cancel") }
        },
    )
}

/** Voice Lock controls: enroll/redo/forget voiceprint + Only my voice & strict toggles. */
@Composable
fun VoiceSetupRow(
    saved: Boolean,
    onlyMyVoice: Boolean,
    strictMode: Boolean,
    onOnlyMyVoiceChange: (Boolean) -> Unit,
    onStrictChange: (Boolean) -> Unit,
    record: suspend (speakNow: () -> Unit) -> VoiceSetup.Sample,
    onSave: (List<VoiceSetup.Sample.Ok>) -> Unit,
    onForget: () -> Unit,
) {
    val context = LocalContext.current
    var hasVoice by remember(saved) { mutableStateOf(saved) }
    var voiceOnly by remember(onlyMyVoice) { mutableStateOf(onlyMyVoice) }
    var strict by remember(strictMode) { mutableStateOf(strictMode) }
    var open by remember { mutableStateOf(false) }

    val askMic = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) open = true
    }
    val openEnrollment = {
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (granted) open = true else askMic.launch(Manifest.permission.RECORD_AUDIO)
    }

    SwitchRow(
        title = "Only my voice (Voice Lock)",
        detail = if (hasVoice) {
            "Reply only when JARVIS matches your voiceprint; ignore everyone else."
        } else {
            "Teach JARVIS your voice first so it ignores other people and TV noise."
        },
        checked = voiceOnly && hasVoice,
    ) { enable ->
        if (enable && !hasVoice) {
            openEnrollment()
        } else {
            voiceOnly = enable
            onOnlyMyVoiceChange(enable)
        }
    }

    Row(
        Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            if (hasVoice) "Your voiceprint is saved on this phone." else "Not locked to your voice yet.",
            color = Muted,
            fontSize = 13.sp,
            modifier = Modifier.weight(1f),
        )
        TextButton(
            modifier = Modifier.testTag("voice_setup_trigger_button"),
            onClick = openEnrollment,
        ) { Text(if (hasVoice) "Redo" else "Teach my voice", color = Accent) }
        if (hasVoice) {
            TextButton(
                modifier = Modifier.testTag("voice_setup_forget_button"),
                onClick = {
                    onForget()
                    hasVoice = false
                    voiceOnly = false
                },
            ) { Text("Forget", color = Muted) }
        }
    }

    if (voiceOnly && hasVoice) {
        SettingDivider()
        SwitchRow(
            title = "Strict speaker matching",
            detail = "Tighter pitch & timbre check to reject similar voices (speak clearly).",
            checked = strict,
        ) {
            strict = it
            onStrictChange(it)
        }
    }

    if (open) {
        VoiceSetupDialog(
            record = record,
            onSave = {
                onSave(it)
                hasVoice = true
                voiceOnly = true
            },
            onDismiss = { open = false },
        )
    }
}
