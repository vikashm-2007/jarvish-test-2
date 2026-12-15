package app.shilex.android.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp

data class VoiceOption(val id: String, val tagline: String)

private val GEMINI_VOICES = listOf(
    VoiceOption("Puck", "Playful & lively (JARVIS default)"),
    VoiceOption("Aoede", "Warm, sweet & expressive (RAFEL voice)"),
    VoiceOption("Leda", "Soft, youthful & gentle"),
    VoiceOption("Kore", "Clear, calm & pleasant"),
    VoiceOption("Zephyr", "Bright & friendly"),
    VoiceOption("Charon", "Deep & steady"),
)

/** Settings row: chooses the Gemini Live speaking voice (applies from the next voice session). */
@Composable
fun VoiceRow(current: String, onChange: (String) -> Unit, onPreview: () -> Unit) {
    var open by remember { mutableStateOf(false) }
    var value by remember(current) { mutableStateOf(current) }
    val active = GEMINI_VOICES.firstOrNull { it.id == value } ?: GEMINI_VOICES.first()

    InfoRow(
        "Assistant voice",
        "${active.tagline}. Applies from the next voice chat.",
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            TextButton(
                modifier = Modifier.testTag("voice_preview_button"),
                onClick = onPreview,
            ) { Text("Test") }
            Box {
                TextButton(
                    modifier = Modifier.testTag("voice_picker_button"),
                    onClick = { open = true },
                ) { Text(active.id) }
                DropdownMenu(
                    expanded = open,
                    onDismissRequest = { open = false },
                    modifier = Modifier.heightIn(max = 360.dp),
                ) {
                    GEMINI_VOICES.forEach { option ->
                        DropdownMenuItem(
                            text = {
                                Column {
                                    Text(option.id)
                                    Text(option.tagline, color = Muted)
                                }
                            },
                            onClick = {
                                value = option.id
                                onChange(option.id)
                                open = false
                            },
                        )
                    }
                }
            }
        }
    }
}
