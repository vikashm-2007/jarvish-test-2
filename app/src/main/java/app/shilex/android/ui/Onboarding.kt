package app.shilex.android.ui

import androidx.compose.runtime.Composable
import app.shilex.android.assistant.AssistantViewModel

/** Entry point kept for compatibility; delegates to the 3-step [SetupFlowScreen]. */
@Composable
fun Onboarding(assistant: AssistantViewModel, hasKey: Boolean, onFinished: () -> Unit) {
    SetupFlowScreen(
        assistant = assistant,
        hasKey = hasKey,
        onFinished = onFinished,
    )
}
