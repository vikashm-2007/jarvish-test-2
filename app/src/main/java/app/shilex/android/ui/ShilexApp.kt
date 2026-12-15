package app.shilex.android.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.shilex.android.assistant.AssistantViewModel
import app.shilex.android.assistant.Phase
import app.shilex.android.assistant.UiState
import app.shilex.android.local.ActivityLog
import app.shilex.android.local.LocalPhase
import app.shilex.android.task.Task

private enum class Tab(val item: IphoneTabItem) {
    Home(IphoneTabItem("Home", "nav_tab_home", IphoneTabIcons.HomeFilled, IphoneTabIcons.HomeOutline)),
    Automations(IphoneTabItem("Automations", "nav_tab_automations", IphoneTabIcons.SparklesFilled, IphoneTabIcons.SparklesOutline)),
    Activity(IphoneTabItem("Activity", "nav_tab_activity", IphoneTabIcons.ActivityFilled, IphoneTabIcons.ActivityOutline)),
    Settings(IphoneTabItem("Settings", "nav_tab_settings", IphoneTabIcons.SettingsFilled, IphoneTabIcons.SettingsOutline)),
}

@Composable
fun ShilexApp(assistant: AssistantViewModel) {
    val state by assistant.state.collectAsStateWithLifecycle()
    val localPhase by assistant.localPhase.collectAsStateWithLifecycle()
    val activity by assistant.activity.collectAsStateWithLifecycle()
    val wakeWord by assistant.wakeWord.collectAsStateWithLifecycle()
    val level by assistant.level.collectAsStateWithLifecycle()
    val persona by assistant.persona.collectAsStateWithLifecycle()
    val transition by assistant.transition.collectAsStateWithLifecycle()
    val task by assistant.task.collectAsStateWithLifecycle()
    var onboarded by rememberSaveable { mutableStateOf(assistant.onboarded) }
    var tab by rememberSaveable { mutableIntStateOf(0) }

    val effectivePhase = when (localPhase) {
        LocalPhase.Listening -> Phase.Listening
        LocalPhase.Doing -> Phase.Connecting
        LocalPhase.Speaking -> Phase.Speaking
        LocalPhase.Idle -> state.phase
    }

    ShilexTheme(persona = persona) {
        Surface(color = MaterialTheme.colorScheme.background, contentColor = MaterialTheme.colorScheme.onBackground) {
            Box(Modifier.fillMaxSize()) {
                AmbientParticleBackdrop(
                    phase = effectivePhase,
                    level = level,
                    modifier = Modifier.fillMaxSize(),
                    persona = persona,
                )
                Content(assistant, state, localPhase, level, task, activity, wakeWord, onboarded, { onboarded = true }, tab) { tab = it }
                if (persona == app.shilex.android.assistant.AssistantPersona.Rafel && onboarded) {
                    RafelEdgeLightingOverlay(
                        phase = effectivePhase,
                        level = level,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                PersonaTransitionOverlay(
                    transition = transition,
                    onFinished = { assistant.dismissTransition(it) },
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}

@Composable
private fun Content(
    assistant: AssistantViewModel,
    state: UiState,
    localPhase: LocalPhase,
    level: Float,
    task: Task?,
    activity: List<ActivityLog.Entry>,
    wakeWord: Boolean,
    onboarded: Boolean,
    onOnboarded: () -> Unit,
    tab: Int,
    setTab: (Int) -> Unit,
) {
    // Show 3-step SetupFlowScreen until setup_completed = true (or when adding a key from Settings).
    if (!onboarded || (assistant.addingKey && !state.hasKey)) {
        Box(Modifier.fillMaxSize()) {
            SetupFlowScreen(assistant, state.hasKey) {
                assistant.onboarded = true
                assistant.addingKey = false
                onOnboarded()
            }
        }
        return
    }
    Scaffold(
        containerColor = Color.Transparent,
        bottomBar = {
            IphoneTabBar(
                items = remember { Tab.entries.map { it.item } },
                selectedIndex = tab,
                onSelect = setTab,
            )
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when (Tab.entries[tab]) {
                Tab.Home -> HomeScreen(
                    state = state,
                    localPhase = localPhase,
                    level = level,
                    task = task,
                    activity = activity,
                    wakeOn = assistant.wakeWordAvailable && wakeWord,
                    onStart = assistant::start,
                    onStop = assistant::stop,
                    onInterrupt = assistant::interrupt,
                    onMicDenied = assistant::micUnavailable,
                    onPermissionAnswered = assistant::permissionAnswered,
                    onQuick = assistant::quick,
                    onSeeActivity = { setTab(Tab.Activity.ordinal) },
                    favourites = remember(activity.size) { assistant.favourites() },
                    voiceLocked = assistant.onlyMyVoice && assistant.voiceSaved,
                    onSwitchToJarvis = { assistant.switchPersona(app.shilex.android.assistant.AssistantPersona.Jarvis) },
                )
                Tab.Automations -> AutomationsScreen()
                Tab.Activity -> ActivityScreen(
                    activity,
                    assistant::clearActivity,
                    quiet = state.phase == app.shilex.android.assistant.Phase.Off && localPhase == LocalPhase.Idle && task == null,
                )
                Tab.Settings -> SettingsScreen(assistant)
            }
        }
    }
}
