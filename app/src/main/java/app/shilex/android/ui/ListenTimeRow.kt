package app.shilex.android.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.shilex.android.data.Settings
import app.shilex.android.local.ListenWindow

/** Settings → Voice & Hands-free: how long JARVIS keeps listening for the next command. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ListenTimeRow() {
    val settings = Settings(LocalContext.current)
    var seconds by remember { mutableIntStateOf(settings.listenSeconds) }
    Column(Modifier.padding(vertical = 10.dp)) {
        Text("Follow-up listening window", style = MaterialTheme.typography.titleMedium)
        Text(
            if (seconds == 0) {
                "Mic stays open after \"Hey Jarvis\" until you tell it to stop."
            } else {
                "Waits $seconds seconds between follow-up commands before returning to wake-word standby."
            },
            style = MaterialTheme.typography.bodySmall,
            color = Muted,
            modifier = Modifier.padding(top = 2.dp, bottom = 8.dp),
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ListenWindow.CHOICES.forEach { choice ->
                FilterChip(
                    selected = seconds == choice,
                    onClick = {
                        seconds = choice
                        settings.listenSeconds = choice
                    },
                    label = { Text(if (choice == 0) "Always" else "${choice}s") },
                )
            }
        }
    }
}
