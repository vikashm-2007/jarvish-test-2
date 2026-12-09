package app.shilex.android.automation

import android.content.Context
import org.json.JSONArray
import java.util.UUID

/**
 * Pure matching logic for finding an automation routine from a spoken phrase (English/Hindi/Hinglish).
 * Kept stateless so it can be unit-tested cleanly.
 */
object RoutineMatcher {
    fun find(spoken: String, routines: List<AutomationRoutine>): AutomationRoutine? {
        val cleaned = normalise(spoken)
        if (cleaned.isEmpty()) return null

        // Exact routine name or trigger phrase match first.
        routines.firstOrNull { r ->
            normalise(r.name) == cleaned || r.triggerPhrases.any { normalise(it) == cleaned }
        }?.let { return it }

        // Phrase contained inside the spoken command (longest trigger wins).
        return routines
            .flatMap { r -> (listOf(r.name) + r.triggerPhrases).map { normalise(it) to r } }
            .filter { (phrase, _) -> phrase.length >= 3 && (phrase in cleaned || cleaned in phrase) }
            .maxByOrNull { (phrase, _) -> phrase.length }
            ?.second
    }

    fun normalise(text: String): String = text
        .lowercase()
        .replace(Regex("[^\\p{L}\\p{N}\\s]"), " ")
        .replace(Regex("\\s+"), " ")
        .trim()
}

/**
 * Persists user-defined routines, built-in routines (DJ Mode, Night Mode, YouTube Music),
 * enable/disable flags, and execution history in its own SharedPreferences without replacing
 * JARVIS's existing [app.shilex.android.memory.MemoryStore] or [app.shilex.android.learn.Routines].
 */
class RoutineManager(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun list(): List<AutomationRoutine> {
        val raw = prefs.getString(KEY_ROUTINES, null)
        if (raw.isNullOrBlank()) {
            val defaults = defaultRoutines()
            persistRoutines(defaults)
            return defaults
        }
        val parsed = runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    arr.optJSONObject(i)?.let(AutomationRoutine::fromJson)?.let(::add)
                }
            }
        }.getOrDefault(emptyList())
        return parsed.ifEmpty { defaultRoutines().also(::persistRoutines) }
    }

    fun findById(id: String): AutomationRoutine? = list().firstOrNull { it.id == id }

    fun findByTrigger(spoken: String): AutomationRoutine? = RoutineMatcher.find(spoken, list())

    fun saveRoutine(
        name: String,
        triggerPhrases: List<String>,
        steps: List<AutomationStep>,
        enabled: Boolean = true,
        existingId: String? = null,
    ): AutomationRoutine {
        val cleanName = name.trim()
        val id = existingId ?: "custom_${UUID.randomUUID().toString().take(8)}"
        val triggers = triggerPhrases.map { it.trim().lowercase() }.filter { it.isNotEmpty() }.distinct()
            .ifEmpty { listOf(cleanName.lowercase()) }
        val routine = AutomationRoutine(
            id = id,
            name = cleanName,
            triggerPhrases = triggers,
            steps = steps,
            enabled = enabled,
            builtIn = false,
        )
        val current = list().filterNot { it.id == id || it.name.equals(cleanName, ignoreCase = true) }
        persistRoutines(current + routine)
        return routine
    }

    fun setEnabled(idOrName: String, enabled: Boolean): AutomationRoutine? {
        val all = list()
        val target = all.firstOrNull {
            it.id == idOrName || it.name.equals(idOrName.trim(), ignoreCase = true)
        } ?: RoutineMatcher.find(idOrName, all) ?: return null
        val updated = target.copy(enabled = enabled)
        persistRoutines(all.map { if (it.id == target.id) updated else it })
        return updated
    }

    fun deleteRoutine(id: String): Boolean {
        val all = list()
        val target = all.firstOrNull { it.id == id } ?: return false
        if (target.builtIn) return false
        persistRoutines(all.filterNot { it.id == id })
        return true
    }

    fun history(): List<AutomationRunRecord> {
        val raw = prefs.getString(KEY_HISTORY, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    arr.optJSONObject(i)?.let(AutomationRunRecord::fromJson)?.let(::add)
                }
            }
        }.getOrDefault(emptyList())
    }

    fun recordRun(record: AutomationRunRecord) {
        val updated = (listOf(record) + history()).take(MAX_HISTORY)
        val arr = JSONArray().apply { updated.forEach { put(it.toJson()) } }
        prefs.edit().putString(KEY_HISTORY, arr.toString()).apply()
    }

    fun clearHistory() {
        prefs.edit().remove(KEY_HISTORY).apply()
    }

    private fun persistRoutines(routines: List<AutomationRoutine>) {
        val arr = JSONArray().apply { routines.forEach { put(it.toJson()) } }
        prefs.edit().putString(KEY_ROUTINES, arr.toString()).apply()
    }

    companion object {
        private const val PREFS_NAME = "jarvis_advanced_automations"
        private const val KEY_ROUTINES = "routines_v1"
        private const val KEY_HISTORY = "history_v1"
        private const val MAX_HISTORY = 30

        fun defaultRoutines(): List<AutomationRoutine> = listOf(
            AutomationRoutine(
                id = "builtin_dj_mode",
                name = "DJ Mode",
                triggerPhrases = listOf("dj mode", "dj routine", "party mode", "dj mode start", "dj routine chalao"),
                steps = listOf(
                    AutomationStep(AutomationStepType.MUTE, value = "false"),
                    AutomationStep(AutomationStepType.SET_VOLUME, value = "80"),
                    AutomationStep(AutomationStepType.OPEN_APP, target = "YouTube"),
                    AutomationStep(AutomationStepType.DELAY, value = "1200"),
                    AutomationStep(AutomationStepType.MEDIA, value = "play"),
                ),
                enabled = true,
                builtIn = true,
            ),
            AutomationRoutine(
                id = "builtin_night_mode",
                name = "Night Mode",
                triggerPhrases = listOf("night mode", "night routine", "sleep mode", "good night routine", "night mode start"),
                steps = listOf(
                    AutomationStep(AutomationStepType.TORCH, value = "false"),
                    AutomationStep(AutomationStepType.MUTE, value = "true"),
                    AutomationStep(AutomationStepType.BRIGHTNESS, value = "15"),
                ),
                enabled = true,
                builtIn = true,
            ),
            AutomationRoutine(
                id = "builtin_youtube_music",
                name = "YouTube Music",
                triggerPhrases = listOf("youtube kholo aur music chalao", "open youtube and play music", "youtube music routine"),
                steps = listOf(
                    AutomationStep(AutomationStepType.OPEN_APP, target = "YouTube"),
                    AutomationStep(AutomationStepType.DELAY, value = "1400"),
                    AutomationStep(AutomationStepType.MEDIA, value = "play"),
                ),
                enabled = true,
                builtIn = true,
            ),
        )
    }
}
