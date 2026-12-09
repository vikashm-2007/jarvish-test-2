package app.shilex.android.tools

import app.shilex.android.automation.AutomationEngine
import app.shilex.android.automation.AutomationRoutine
import app.shilex.android.automation.AutomationStep
import app.shilex.android.automation.AutomationStepType
import app.shilex.android.automation.RoutineManager
import org.json.JSONObject

/** Voice and Gemini tools for Feature 4: Advanced Automation Engine. */
object AutomationTools {
    fun all(): List<PhoneTool> = listOf(
        AutomationRunTool,
        AutomationCreateTool,
        AutomationListTool,
        AutomationToggleTool,
        AutomationStopTool,
        AutomationHistoryTool,
    )

    private object AutomationRunTool : PhoneTool {
        override val name = "automation_run"

        override fun declaration() = Schema.function(
            name,
            "Runs a saved or built-in multi-step automation routine by name or trigger phrase (such as DJ Mode, Night Mode, or YouTube Music).",
            Schema.string("routine", "Routine name or trigger phrase, e.g. 'DJ Mode', 'Night Mode'.", required = true),
        )

        override suspend fun run(args: JSONObject, host: ToolHost): JSONObject {
            val query = args.text("routine")
            if (query.isEmpty()) return Results.failed("empty", "Tell me which routine to run.")
            val manager = RoutineManager(host.context)
            val routine = manager.findByTrigger(query)
                ?: return Results.failed(
                    "not_found",
                    "No automation routine called \"$query\". Available: ${manager.list().joinToString { it.name }}.",
                )
            val result = AutomationEngine.execute(host.context, routine)
            return Results.done(result.summary)
        }
    }

    private object AutomationCreateTool : PhoneTool {
        override val name = "automation_create"

        override fun declaration() = Schema.function(
            name,
            "Creates and saves a custom multi-step automation routine with a name and ordered actions.",
            Schema.string("name", "Short name of the routine, e.g. 'Workout Mode'.", required = true),
            Schema.strings(
                "steps",
                "Ordered step strings in format 'type:target:value', e.g. 'set_volume::80', 'open_app:Spotify:', 'media::play', 'brightness::30', 'mute::true', 'torch::false', 'open_settings:wifi:', 'set_reminder:Drink water:30'.",
            ),
            Schema.strings("triggers", "Optional trigger phrases that start this routine."),
        )

        override suspend fun run(args: JSONObject, host: ToolHost): JSONObject {
            val name = args.text("name")
            if (name.isEmpty()) return Results.failed("empty", "Give the routine a name.")
            val rawSteps = args.optJSONArray("steps")
            val steps = buildList {
                if (rawSteps != null) {
                    for (i in 0 until rawSteps.length()) {
                        parseStepSpec(rawSteps.optString(i))?.let(::add)
                    }
                }
            }
            if (steps.isEmpty()) {
                return Results.failed("no_steps", "Include at least one valid step like 'open_app:YouTube:' or 'set_volume::70'.")
            }
            val triggersArr = args.optJSONArray("triggers")
            val triggers = buildList {
                if (triggersArr != null) {
                    for (i in 0 until triggersArr.length()) {
                        triggersArr.optString(i).takeIf { it.isNotBlank() }?.let(::add)
                    }
                }
            }
            val saved = RoutineManager(host.context).saveRoutine(name, triggers, steps)
            return Results.done("Saved routine \"${saved.name}\" with ${saved.steps.size} steps.")
        }
    }

    private object AutomationListTool : PhoneTool {
        override val name = "automation_list"

        override fun declaration() = Schema.function(
            name,
            "Lists all configured advanced automation routines and whether each is enabled.",
        )

        override suspend fun run(args: JSONObject, host: ToolHost): JSONObject {
            val list = RoutineManager(host.context).list()
            val summary = list.joinToString("; ") { r ->
                "${r.name} (${if (r.enabled) "enabled" else "disabled"}, ${r.steps.size} steps)"
            }
            return Results.done("Routines: $summary")
        }
    }

    private object AutomationToggleTool : PhoneTool {
        override val name = "automation_toggle"

        override fun declaration() = Schema.function(
            name,
            "Enables or disables an advanced automation routine.",
            Schema.string("routine", "Routine name or id.", required = true),
            Schema.boolean("enabled", "True to enable, false to disable."),
        )

        override suspend fun run(args: JSONObject, host: ToolHost): JSONObject {
            val query = args.text("routine")
            val enabled = args.optBoolean("enabled", true)
            val updated = RoutineManager(host.context).setEnabled(query, enabled)
                ?: return Results.failed("not_found", "Could not find routine \"$query\".")
            return Results.done("${updated.name} is now ${if (updated.enabled) "enabled" else "disabled"}.")
        }
    }

    private object AutomationStopTool : PhoneTool {
        override val name = "automation_stop"

        override fun declaration() = Schema.function(
            name,
            "Stops any currently running automation routine immediately.",
        )

        override suspend fun run(args: JSONObject, host: ToolHost): JSONObject {
            val stopped = AutomationEngine.stopImmediately()
            return Results.done(
                if (stopped) "Stopped the running automation immediately." else "No automation is currently running.",
            )
        }
    }

    private object AutomationHistoryTool : PhoneTool {
        override val name = "automation_history"

        override fun declaration() = Schema.function(
            name,
            "Returns recent automation execution history.",
        )

        override suspend fun run(args: JSONObject, host: ToolHost): JSONObject {
            val history = RoutineManager(host.context).history()
            if (history.isEmpty()) return Results.done("No automations have been run yet.")
            val summary = history.take(6).joinToString("; ") { rec ->
                "${rec.routineName}: ${rec.status.name} (${rec.completedSteps}/${rec.totalSteps} steps)"
            }
            return Results.done("Automation history: $summary")
        }
    }

    fun parseStepSpec(spec: String): AutomationStep? {
        val parts = spec.split(":", limit = 3)
        val rawType = parts.getOrNull(0)?.trim()?.uppercase().orEmpty()
        val type = runCatching { AutomationStepType.valueOf(rawType) }.getOrNull() ?: return null
        val target = parts.getOrNull(1)?.trim().orEmpty()
        val value = parts.getOrNull(2)?.trim().orEmpty()
        return AutomationStep(type = type, target = target, value = value)
    }
}
