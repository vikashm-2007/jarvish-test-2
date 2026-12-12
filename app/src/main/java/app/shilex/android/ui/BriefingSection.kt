package app.shilex.android.ui

import android.content.Intent
import android.provider.Settings as AndroidSettings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import app.shilex.android.data.Settings
import app.shilex.android.notify.NotificationWatch

/** Notification access & briefing rows cleanly grouped together. */
@Composable
fun BriefingRows() {
    val context = LocalContext.current
    val settings = remember { Settings(context) }
    var on by remember { mutableStateOf(settings.briefingOn) }
    var access by remember { mutableStateOf(NotificationWatch.allowed(context)) }
    var apps by remember { mutableStateOf(settings.briefingApps) }
    var priority by remember { mutableStateOf(settings.briefingPriority) }
    LifecycleResumeEffect(Unit) {
        access = NotificationWatch.allowed(context)
        onPauseOrDispose { }
    }
    InfoRow(
        "Notification access (\"What did I miss?\")",
        if (access) "Allowed. Summaries stay in memory on this phone; OTP codes are hidden." else "Off. Turn on to summarize missed alerts and messages by voice.",
    ) {
        TextButton(onClick = {
            context.startActivity(Intent(AndroidSettings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }) { Text(if (access) "Change" else "Turn on") }
    }
    SettingDivider()
    SwitchRow(
        "Lock screen notification briefing",
        "Reads sender, time and visible preview from selected apps when asked, skipping bank & OTP alerts.",
        on,
    ) {
        on = it
        settings.briefingOn = it
    }
    val seen = (NotificationWatch.showing().map { it.packageName to it.app } + apps.map { it to it })
        .distinctBy { it.first }
        .filter { it.first != context.packageName }
    if (seen.isEmpty()) {
        Text(
            "Apps with active notifications appear here to include in briefings.",
            style = MaterialTheme.typography.bodySmall,
            color = Muted,
            modifier = Modifier.padding(bottom = 10.dp),
        )
    } else {
        seen.forEach { (pkg, name) ->
            Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = pkg in apps, onCheckedChange = { c ->
                        apps = if (c) apps + pkg else apps - pkg
                        settings.briefingApps = apps
                    })
                    Text(if (name == pkg) pkg.substringAfterLast('.') else name, style = MaterialTheme.typography.bodyMedium)
                }
                FilterChip(selected = pkg in priority, onClick = {
                    priority = if (pkg in priority) priority - pkg else priority + pkg
                    settings.briefingPriority = priority
                }, label = { Text("First") })
            }
        }
    }
}

@Composable
fun BriefingSection() {
    Section("Notification briefing") {
        BriefingRows()
    }
}
