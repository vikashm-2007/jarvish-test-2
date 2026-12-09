package app.shilex.android.automation

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import app.shilex.android.Diag
import app.shilex.android.camera.CameraVisionActivity
import app.shilex.android.camera.VisionMode
import app.shilex.android.control.ControlService
import app.shilex.android.local.MediaKey
import app.shilex.android.location.LocationManager
import app.shilex.android.location.LocationResult
import app.shilex.android.phone.PhoneActionResult
import app.shilex.android.phone.PhoneControlManager
import app.shilex.android.reminders.Reminders
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.LocalDateTime

data class AutomationExecutionResult(
    val status: AutomationRunStatus,
    val completedSteps: Int,
    val totalSteps: Int,
    val summary: String,
)

/**
 * Safe sequential multi-step automation engine integrated with existing JARVIS capabilities:
 * - Reuses existing [ControlService] (Accessibility) and [ControlService.overlay.confirm] — never
 *   duplicates AccessibilityService.
 * - Requires user confirmation for sensitive steps.
 * - Can be stopped immediately at any point via [stopImmediately].
 * - Records every run in [RoutineManager] history.
 */
object AutomationEngine {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val _state = MutableStateFlow(AutomationEngineState())
    val state: StateFlow<AutomationEngineState> = _state.asStateFlow()

    @Volatile
    private var activeJob: Job? = null

    fun isRunning(): Boolean = activeJob?.isActive == true

    /** Immediately halts any running automation routine and dismisses pending confirmation cards. */
    fun stopImmediately(): Boolean {
        val wasRunning = activeJob?.isActive == true
        activeJob?.cancel(CancellationException("Stopped by user"))
        activeJob = null
        ControlService.instance?.overlay?.cancelPending()
        if (wasRunning) {
            Diag.i("automation: stopped immediately by user")
            _state.value = _state.value.copy(
                phase = EnginePhase.Stopped,
                lastMessage = "Automation stopped immediately.",
            )
        }
        return wasRunning
    }

    /** Launches [routine] asynchronously and returns immediately (ideal for UI buttons / quick triggers). */
    fun startAsync(context: Context, routine: AutomationRoutine, preConfirmedSensitive: Boolean = false) {
        stopImmediately()
        val appContext = context.applicationContext
        activeJob = scope.launch {
            execute(appContext, routine, preConfirmedSensitive)
        }
    }

    /** Executes [routine] sequentially on the caller's coroutine while still supporting [stopImmediately]. */
    suspend fun execute(
        context: Context,
        routine: AutomationRoutine,
        preConfirmedSensitive: Boolean = false,
    ): AutomationExecutionResult {
        val appContext = context.applicationContext
        val routineManager = RoutineManager(appContext)
        if (!routine.enabled) {
            return AutomationExecutionResult(
                status = AutomationRunStatus.CancelledByUser,
                completedSteps = 0,
                totalSteps = routine.steps.size,
                summary = "${routine.name} is disabled. Enable it first to run.",
            )
        }
        val startedAt = System.currentTimeMillis()
        val phoneControl = PhoneControlManager(appContext)
        val locationManager = LocationManager(appContext)
        val reminders = Reminders(appContext)
        val notes = mutableListOf<String>()
        var completed = 0

        val job = scope.launch {
            try {
                routine.steps.forEachIndexed { index, step ->
                    _state.value = AutomationEngineState(
                        phase = EnginePhase.Running,
                        activeRoutineName = routine.name,
                        currentStepIndex = index + 1,
                        totalSteps = routine.steps.size,
                        currentStepLabel = step.describe(),
                    )

                    if (step.requiresConfirmation && !preConfirmedSensitive) {
                        val confirmed = requestConfirmation(step)
                        if (!confirmed) {
                            throw StepCancelledException("Step \"${step.describe()}\" was not confirmed.")
                        }
                    }

                    val stepNote = runStep(appContext, step, phoneControl, locationManager, reminders)
                    if (stepNote.isNotBlank()) notes += stepNote
                    completed++
                }
            } catch (cancel: StepCancelledException) {
                throw cancel
            }
        }
        activeJob = job

        return try {
            job.join()
            if (job.isCancelled) {
                val record = AutomationRunRecord(
                    routineId = routine.id,
                    routineName = routine.name,
                    startedAtMillis = startedAt,
                    completedSteps = completed,
                    totalSteps = routine.steps.size,
                    status = AutomationRunStatus.Stopped,
                    message = "Stopped after $completed of ${routine.steps.size} steps.",
                )
                routineManager.recordRun(record)
                _state.value = AutomationEngineState(EnginePhase.Stopped, routine.name, completed, routine.steps.size, "", record.message)
                AutomationExecutionResult(record.status, completed, routine.steps.size, record.message)
            } else {
                val summary = if (notes.isEmpty()) {
                    "Finished ${routine.name} ($completed steps)."
                } else {
                    "Finished ${routine.name}: ${notes.joinToString(" ")}"
                }
                val record = AutomationRunRecord(
                    routineId = routine.id,
                    routineName = routine.name,
                    startedAtMillis = startedAt,
                    completedSteps = completed,
                    totalSteps = routine.steps.size,
                    status = AutomationRunStatus.Completed,
                    message = summary,
                )
                routineManager.recordRun(record)
                _state.value = AutomationEngineState(EnginePhase.Idle, "", completed, routine.steps.size, "", summary)
                AutomationExecutionResult(record.status, completed, routine.steps.size, summary)
            }
        } catch (cancelled: StepCancelledException) {
            val record = AutomationRunRecord(
                routineId = routine.id,
                routineName = routine.name,
                startedAtMillis = startedAt,
                completedSteps = completed,
                totalSteps = routine.steps.size,
                status = AutomationRunStatus.CancelledByUser,
                message = cancelled.message ?: "Cancelled awaiting confirmation.",
            )
            routineManager.recordRun(record)
            _state.value = AutomationEngineState(EnginePhase.Idle, "", completed, routine.steps.size, "", record.message)
            AutomationExecutionResult(record.status, completed, routine.steps.size, record.message)
        } catch (ce: CancellationException) {
            val record = AutomationRunRecord(
                routineId = routine.id,
                routineName = routine.name,
                startedAtMillis = startedAt,
                completedSteps = completed,
                totalSteps = routine.steps.size,
                status = AutomationRunStatus.Stopped,
                message = "Stopped immediately after $completed of ${routine.steps.size} steps.",
            )
            routineManager.recordRun(record)
            _state.value = AutomationEngineState(EnginePhase.Stopped, routine.name, completed, routine.steps.size, "", record.message)
            AutomationExecutionResult(record.status, completed, routine.steps.size, record.message)
        } catch (error: Throwable) {
            Diag.w("automation: ${routine.name} failed (${error.javaClass.simpleName})")
            val msg = "Stopped on error: ${error.message ?: error.javaClass.simpleName}"
            val record = AutomationRunRecord(
                routineId = routine.id,
                routineName = routine.name,
                startedAtMillis = startedAt,
                completedSteps = completed,
                totalSteps = routine.steps.size,
                status = AutomationRunStatus.Failed,
                message = msg,
            )
            routineManager.recordRun(record)
            _state.value = AutomationEngineState(EnginePhase.Idle, "", completed, routine.steps.size, "", msg)
            AutomationExecutionResult(record.status, completed, routine.steps.size, msg)
        } finally {
            if (activeJob === job) activeJob = null
        }
    }

    private suspend fun requestConfirmation(step: AutomationStep): Boolean {
        _state.value = _state.value.copy(phase = EnginePhase.WaitingConfirmation)
        val control = ControlService.instance ?: return false
        return control.overlay.confirm("Automation step: ${step.describe()}")
    }

    private suspend fun runStep(
        context: Context,
        step: AutomationStep,
        phoneControl: PhoneControlManager,
        locationManager: LocationManager,
        reminders: Reminders,
    ): String = when (step.type) {
        AutomationStepType.OPEN_APP -> {
            when (val res = phoneControl.openApplication(step.target)) {
                is PhoneActionResult.Success -> res.message
                is PhoneActionResult.Failure -> throw IllegalStateException(res.message)
                else -> ""
            }
        }
        AutomationStepType.SET_VOLUME -> {
            val pct = step.value.toIntOrNull() ?: 50
            phoneControl.setVolume(pct).reply
        }
        AutomationStepType.MUTE -> {
            val muteOn = !step.value.equals("false", ignoreCase = true)
            phoneControl.setMute(muteOn).reply
        }
        AutomationStepType.TORCH -> {
            val on = step.value.equals("true", ignoreCase = true) || step.value.equals("on", ignoreCase = true)
            phoneControl.setFlashlight(on).reply
        }
        AutomationStepType.MEDIA -> {
            val key = when (step.value.ifBlank { step.target }.lowercase()) {
                "pause", "stop" -> MediaKey.Pause
                "next", "skip" -> MediaKey.Next
                "previous", "prev", "back" -> MediaKey.Previous
                else -> MediaKey.Play
            }
            phoneControl.controlMedia(key).reply
        }
        AutomationStepType.BRIGHTNESS -> {
            val pct = step.value.toIntOrNull() ?: 50
            when (val res = phoneControl.setBrightness(pct)) {
                is PhoneActionResult.Success -> res.message
                is PhoneActionResult.PermissionRequired -> res.message
                is PhoneActionResult.Failure -> res.message
                is PhoneActionResult.ConfirmationRequired -> res.prompt
            }
        }
        AutomationStepType.OPEN_SETTINGS -> {
            when (val res = phoneControl.openSystemSettings(step.target)) {
                is PhoneActionResult.Success -> res.message
                is PhoneActionResult.Failure -> throw IllegalStateException(res.message)
                else -> ""
            }
        }
        AutomationStepType.SET_REMINDER -> {
            val minutes = step.value.toLongOrNull()?.coerceIn(1L, 1440L) ?: 15L
            val label = step.target.ifBlank { "Routine reminder" }
            reminders.add(label, LocalDateTime.now().plusMinutes(minutes))
            "Reminder set for $label in $minutes minutes."
        }
        AutomationStepType.ACCESSIBILITY_ACTION -> {
            runAccessibilityStep(step)
        }
        AutomationStepType.OPEN_CAMERA -> {
            val mode = when (step.target.lowercase()) {
                "qr", "barcode" -> VisionMode.QR_BARCODE
                "ocr", "text" -> VisionMode.OCR_TEXT
                "object", "objects" -> VisionMode.OBJECT_DETECT
                else -> VisionMode.AI_ANALYZE
            }
            val intent = Intent(context, CameraVisionActivity::class.java)
                .putExtra(CameraVisionActivity.EXTRA_MODE, mode.name)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            "Opened Camera Vision."
        }
        AutomationStepType.CHECK_LOCATION -> {
            when (val res = locationManager.getCurrentLocation(forceRefresh = false)) {
                is LocationResult.Success -> res.snapshot.formatSpoken()
                is LocationResult.PermissionMissing -> res.message
                is LocationResult.Unavailable -> res.message
            }
        }
        AutomationStepType.SPEAK -> step.value.ifBlank { step.target }
        AutomationStepType.DELAY -> {
            val ms = (step.value.toLongOrNull() ?: 1000L).coerceIn(100L, 10_000L)
            delay(ms)
            ""
        }
    }

    /** Executes safe UI navigation/tap actions through JARVIS's existing [ControlService]. */
    private suspend fun runAccessibilityStep(step: AutomationStep): String {
        val control = ControlService.instance
            ?: throw IllegalStateException("Accessibility phone control is not enabled.")
        control.overlay.showActive()
        return when (step.target.lowercase()) {
            "back" -> {
                control.globalAction(AccessibilityService.GLOBAL_ACTION_BACK)
                "Pressed Back."
            }
            "home" -> {
                control.globalAction(AccessibilityService.GLOBAL_ACTION_HOME)
                "Went Home."
            }
            "scroll_down" -> {
                control.scroll(down = true)
                "Scrolled down."
            }
            "scroll_up" -> {
                control.scroll(down = false)
                "Scrolled up."
            }
            "tap" -> {
                val needle = step.value.trim().lowercase()
                if (needle.isEmpty()) return ""
                val node = control.findFirst { n ->
                    needle in control.labelOf(n).lowercase()
                } ?: throw IllegalStateException("Could not find \"$needle\" on screen.")
                val key = control.approvalKey(node)
                val approval = control.overlay.approve("Tap ${control.labelOf(node)}", key)
                    ?: throw StepCancelledException("Tap on \"${control.labelOf(node)}\" was cancelled.")
                if (control.click(node, approval)) "Tapped ${control.labelOf(node)}." else "Tap was blocked by ActionGate."
            }
            else -> ""
        }
    }

    private class StepCancelledException(message: String) : Exception(message)
}
