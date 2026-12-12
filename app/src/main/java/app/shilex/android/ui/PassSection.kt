package app.shilex.android.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import app.shilex.android.assistant.AssistantViewModel

/** Opt-in usage-statistics switch reusable inside Privacy & Permissions or standalone. */
@Composable
fun UsageStatsRow(assistant: AssistantViewModel) {
    var consent by remember { mutableStateOf(assistant.analyticsConsent) }
    SwitchRow(
        "Share anonymous usage counts",
        "Off until enabled. Logs only command categories, success & duration—never your voice, contacts, messages or keys.",
        consent == true,
    ) {
        consent = it
        assistant.analyticsConsent = it
    }
}

@Composable
fun PassSection(assistant: AssistantViewModel) {
    Section("Usage statistics") {
        UsageStatsRow(assistant)
    }
}
