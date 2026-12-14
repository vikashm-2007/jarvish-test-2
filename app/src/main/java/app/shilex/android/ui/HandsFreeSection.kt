package app.shilex.android.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import app.shilex.android.Branding
import app.shilex.android.assistant.AssistantViewModel
import app.shilex.android.wake.WakePhrase

/** Settings → Voice & Hands-Free rows (wake word, hands-free, local commands, speech engine, practice). */
@Composable
fun VoiceAndSpeechRows(
    assistant: AssistantViewModel,
    wakeOn: Boolean,
    localOn: Boolean,
    onLocalChange: (Boolean) -> Unit,
    networkOn: Boolean,
    onNetworkChange: (Boolean) -> Unit,
    engineText: String,
    handsFreeOverride: Boolean? = null,
    onHandsFreeChange: ((Boolean) -> Unit)? = null,
) {
    val context = LocalContext.current
    if (!assistant.wakeWordAvailable) {
        InfoRow("Wake word unavailable", "This build doesn't include the offline speech model.")
    } else {
        var localHandsFree by remember { mutableStateOf(assistant.handsFree) }
        val handsFree = handsFreeOverride ?: localHandsFree
        SwitchRow(
            "Wake word (\"${WakePhrase.PHRASE}\")",
            "Listens on this phone only; audio isn't sent until you say the wake phrase.",
            wakeOn,
        ) { assistant.setWakeWord(it) }
        if (assistant.voiceSamplesAvailable) {
            SettingDivider()
            VoiceSetupRow(
                saved = assistant.voiceSaved,
                onlyMyVoice = assistant.onlyMyVoice,
                strictMode = assistant.voiceLockStrict,
                onOnlyMyVoiceChange = { assistant.onlyMyVoice = it },
                onStrictChange = { assistant.voiceLockStrict = it },
                record = assistant::recordVoiceSample,
                onSave = assistant::saveVoice,
                onForget = assistant::forgetVoice,
            )
        }
        SettingDivider()
        SwitchRow(
            "Hands-free voice navigation",
            "Works across any app: show numbers, tap, scroll, go back/home in English & Hindi (needs Phone control below).",
            handsFree,
        ) { on ->
            if (onHandsFreeChange != null) {
                onHandsFreeChange(on)
            } else {
                localHandsFree = on
                assistant.handsFree = on
            }
        }
        SettingDivider()
        ListenTimeRow()
        SettingDivider()
    }
    SwitchRow(
        "Handle simple commands on phone",
        "Volume, music, flashlight, apps, time, timers & alarms run locally without Gemini.",
        localOn,
    ) { onLocalChange(it) }
    SettingDivider()
    SwitchRow(
        "Use phone speech service",
        "Better Hinglish accuracy using Google speech; turn off to keep local speech strictly offline. Active: $engineText",
        networkOn,
        enabled = localOn,
    ) { onNetworkChange(it) }
    if (assistant.wakeWordAvailable) {
        SettingDivider()
        InfoRow("Practice voice navigation", "Try show numbers, tap, back & cancel safely on sample controls.") {
            TextButton(onClick = { context.startActivity(Intent(context, PracticeActivity::class.java)) }) { Text("Practice") }
        }
        SettingDivider()
        ExpandableInfoRow(
            title = "Voice tips & lock screen info",
            summary = "How to pause mic, stop screen control, or unlock by voice.",
            expandedText = "Say \"Stop listening\" to pause, \"${Branding.ASSISTANT_NAME} band karo\" to exit screen control, " +
                "or \"Microphone off\" to stop all wake-word listening until re-enabled on Home. " +
                "To unlock a locked phone by voice, set up Google Voice Access.",
            actionLabel = "Get Voice Access",
            onAction = {
                runCatching {
                    context.startActivity(
                        Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$VOICE_ACCESS")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    )
                }
            },
        )
    }
}

@Composable
fun HandsFreeSection(assistant: AssistantViewModel, wakeOn: Boolean) {
    var localOn by remember { mutableStateOf(assistant.localCommands) }
    var networkOn by remember { mutableStateOf(assistant.networkSpeech) }
    Section("Voice & Speech") {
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
            },
            engineText = assistant.speechEngine ?: "None",
        )
    }
}

private const val VOICE_ACCESS = "com.google.android.apps.accessibility.voiceaccess"
