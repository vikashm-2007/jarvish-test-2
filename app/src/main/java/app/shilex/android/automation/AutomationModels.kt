package app.shilex.android.automation

import org.json.JSONArray
import org.json.JSONObject

/** Supported sequential step types in the JARVIS Advanced Automation Engine. */
enum class AutomationStepType(val sensitiveByDefault: Boolean = false) {
    OPEN_APP(false),
    SET_VOLUME(false),
    MUTE(false),
    TORCH(false),
    MEDIA(false),
    BRIGHTNESS(false),
    OPEN_SETTINGS(false),
    SET_REMINDER(false),
    ACCESSIBILITY_ACTION(true),
    OPEN_CAMERA(false),
    CHECK_LOCATION(false),
    SPEAK(false),
    DELAY(false),
}

/** Single step in a multi-step routine. */
data class AutomationStep(
    val type: AutomationStepType,
    val target: String = "",
    val value: String = "",
    val requiresConfirmation: Boolean = type.sensitiveByDefault,
) {
    fun describe(): String = when (type) {
        AutomationStepType.OPEN_APP -> "Open $target"
        AutomationStepType.SET_VOLUME -> "Set volume to $value%"
        AutomationStepType.MUTE -> if (value.equals("false", true)) "Unmute phone" else "Mute phone"
        AutomationStepType.TORCH -> if (value.equals("true", true)) "Turn flashlight on" else "Turn flashlight off"
        AutomationStepType.MEDIA -> "Media ${value.ifBlank { target }}"
        AutomationStepType.BRIGHTNESS -> "Set brightness to $value%"
        AutomationStepType.OPEN_SETTINGS -> "Open ${target.ifBlank { "system" }} settings"
        AutomationStepType.SET_REMINDER -> "Set reminder: $target"
        AutomationStepType.ACCESSIBILITY_ACTION -> "UI action: $target ${value.trim()}".trim()
        AutomationStepType.OPEN_CAMERA -> "Open Camera Vision (${target.ifBlank { "ai" }})"
        AutomationStepType.CHECK_LOCATION -> "Check current GPS location"
        AutomationStepType.SPEAK -> "Announce: $value"
        AutomationStepType.DELAY -> "Wait ${value.ifBlank { "1000" }} ms"
    }

    fun toJson(): JSONObject = JSONObject()
        .put("type", type.name)
        .put("target", target)
        .put("value", value)
        .put("requiresConfirmation", requiresConfirmation)

    companion object {
        fun fromJson(obj: JSONObject): AutomationStep? {
            val parsedType = runCatching {
                AutomationStepType.valueOf(obj.optString("type").uppercase())
            }.getOrNull() ?: return null
            return AutomationStep(
                type = parsedType,
                target = obj.optString("target"),
                value = obj.optString("value"),
                requiresConfirmation = obj.optBoolean("requiresConfirmation", parsedType.sensitiveByDefault),
            )
        }
    }
}

/** User-defined or built-in multi-step routine. */
data class AutomationRoutine(
    val id: String,
    val name: String,
    val triggerPhrases: List<String>,
    val steps: List<AutomationStep>,
    val enabled: Boolean = true,
    val builtIn: Boolean = false,
) {
    fun toJson(): JSONObject = JSONObject()
        .put("id", id)
        .put("name", name)
        .put("triggerPhrases", JSONArray(triggerPhrases))
        .put("steps", JSONArray().apply { steps.forEach { put(it.toJson()) } })
        .put("enabled", enabled)
        .put("builtIn", builtIn)

    companion object {
        fun fromJson(obj: JSONObject): AutomationRoutine? {
            val id = obj.optString("id").takeIf { it.isNotBlank() } ?: return null
            val name = obj.optString("name").takeIf { it.isNotBlank() } ?: return null
            val triggersArr = obj.optJSONArray("triggerPhrases") ?: JSONArray()
            val triggers = buildList {
                for (i in 0 until triggersArr.length()) {
                    triggersArr.optString(i).takeIf { it.isNotBlank() }?.let(::add)
                }
            }
            val stepsArr = obj.optJSONArray("steps") ?: JSONArray()
            val steps = buildList {
                for (i in 0 until stepsArr.length()) {
                    stepsArr.optJSONObject(i)?.let(AutomationStep::fromJson)?.let(::add)
                }
            }
            if (steps.isEmpty()) return null
            return AutomationRoutine(
                id = id,
                name = name,
                triggerPhrases = triggers.ifEmpty { listOf(name.lowercase()) },
                steps = steps,
                enabled = obj.optBoolean("enabled", true),
                builtIn = obj.optBoolean("builtIn", false),
            )
        }
    }
}

enum class AutomationRunStatus {
    Completed,
    Stopped,
    Failed,
    CancelledByUser,
}

data class AutomationRunRecord(
    val routineId: String,
    val routineName: String,
    val startedAtMillis: Long,
    val completedSteps: Int,
    val totalSteps: Int,
    val status: AutomationRunStatus,
    val message: String,
) {
    fun toJson(): JSONObject = JSONObject()
        .put("routineId", routineId)
        .put("routineName", routineName)
        .put("startedAtMillis", startedAtMillis)
        .put("completedSteps", completedSteps)
        .put("totalSteps", totalSteps)
        .put("status", status.name)
        .put("message", message)

    companion object {
        fun fromJson(obj: JSONObject): AutomationRunRecord? {
            val id = obj.optString("routineId").takeIf { it.isNotBlank() } ?: return null
            val name = obj.optString("routineName").takeIf { it.isNotBlank() } ?: return null
            val status = runCatching {
                AutomationRunStatus.valueOf(obj.optString("status"))
            }.getOrDefault(AutomationRunStatus.Completed)
            return AutomationRunRecord(
                routineId = id,
                routineName = name,
                startedAtMillis = obj.optLong("startedAtMillis", 0L),
                completedSteps = obj.optInt("completedSteps", 0),
                totalSteps = obj.optInt("totalSteps", 0),
                status = status,
                message = obj.optString("message"),
            )
        }
    }
}

enum class EnginePhase {
    Idle,
    Running,
    WaitingConfirmation,
    Stopped,
}

data class AutomationEngineState(
    val phase: EnginePhase = EnginePhase.Idle,
    val activeRoutineName: String = "",
    val currentStepIndex: Int = 0,
    val totalSteps: Int = 0,
    val currentStepLabel: String = "",
    val lastMessage: String = "",
)
