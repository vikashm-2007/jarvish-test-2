package app.shilex.android.tools

import android.Manifest
import app.shilex.android.phone.CallState
import app.shilex.android.phone.PhoneActionResult
import app.shilex.android.phone.PhoneControlManager
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Voice and Gemini tools for Feature 2: Phone Control. */
object PhoneControlTools {
    fun all(): List<PhoneTool> = listOf(
        ContactLookup,
        CallHistory,
        IncomingCallInfoTool,
        PhoneStatusTool,
        OpenSettingsTool,
        SetBrightnessTool,
        ClipboardTool,
    )

    private object ContactLookup : PhoneTool {
        override val name = "contact_lookup"

        override fun declaration() = Schema.function(
            name,
            "Looks up a person in the user's phone contacts and returns matching names and phone numbers.",
            Schema.string("query", "Contact name or partial name to search for.", required = true),
        )

        override suspend fun run(args: JSONObject, host: ToolHost): JSONObject {
            val query = args.text("query")
            if (query.isEmpty()) return Results.failed("empty", "Tell me which contact name to search for.")
            if (!host.hasPermission(Manifest.permission.READ_CONTACTS)) {
                host.requestPermission(Manifest.permission.READ_CONTACTS)
                return Results.needsPermission("Contacts")
            }
            val manager = PhoneControlManager(host.context)
            val matches = manager.lookupContact(query).getOrElse {
                return Results.failed("contacts_error", it.message ?: "Could not read contacts.")
            }
            if (matches.isEmpty()) return Results.done("No contact named \"$query\" was found.")
            val summary = matches.take(5).joinToString("; ") { c ->
                val nums = c.numbers.joinToString(", ") { "${it.label}: ${it.number}" }
                "${c.name} ($nums)"
            }
            return Results.done("Contacts found: $summary")
        }
    }

    private object CallHistory : PhoneTool {
        override val name = "call_history"

        override fun declaration() = Schema.function(
            name,
            "Reads recent phone call history (incoming, outgoing, missed) if call log permission is granted.",
            Schema.integer("limit", "Maximum number of recent calls to return (default 5)."),
        )

        override suspend fun run(args: JSONObject, host: ToolHost): JSONObject {
            if (!host.hasPermission(Manifest.permission.READ_CALL_LOG)) {
                host.requestPermission(Manifest.permission.READ_CALL_LOG)
                return Results.needsPermission("Call logs")
            }
            val limit = args.optInt("limit", 5).coerceIn(1, 15)
            val entries = PhoneControlManager(host.context).getRecentCallHistory(limit).getOrElse {
                return Results.failed("call_log_error", it.message ?: "Could not read call history.")
            }
            if (entries.isEmpty()) return Results.done("Call history is empty.")
            val fmt = SimpleDateFormat("d MMM h:mm a", Locale.ENGLISH)
            val lines = entries.joinToString("; ") { e ->
                val who = e.name.ifBlank { e.number.ifBlank { "Unknown" } }
                "$who (${e.type}, ${fmt.format(Date(e.timestampMillis))})"
            }
            return Results.done("Recent calls: $lines")
        }
    }

    private object IncomingCallInfoTool : PhoneTool {
        override val name = "incoming_call_info"

        override fun declaration() = Schema.function(
            name,
            "Checks current call state or incoming caller information where permitted by Android.",
        )

        override suspend fun run(args: JSONObject, host: ToolHost): JSONObject {
            val manager = PhoneControlManager(host.context)
            val info = manager.incomingCalls.currentSnapshot()
            val message = when (info.state) {
                CallState.Ringing -> if (info.callerLabel.isNotBlank()) {
                    "Incoming call from ${info.callerLabel}."
                } else {
                    "Your phone is ringing with an incoming call."
                }
                CallState.OffHook -> if (info.callerLabel.isNotBlank()) {
                    "Currently on a call with ${info.callerLabel}."
                } else {
                    "A phone call is currently active."
                }
                CallState.Idle -> "No incoming or active call right now."
                CallState.Unknown -> "Call state isn't available without Phone state or Notification access."
            }
            return Results.done(message)
        }
    }

    private object PhoneStatusTool : PhoneTool {
        override val name = "phone_status"

        override fun declaration() = Schema.function(
            name,
            "Reports current phone status including battery, charging, network, volume, ringer mode, and screen brightness.",
        )

        override suspend fun run(args: JSONObject, host: ToolHost): JSONObject {
            val s = PhoneControlManager(host.context).getPhoneStatus()
            val charge = if (s.isCharging) "charging" else "not charging"
            val bright = s.brightnessPercent?.let { ", brightness $it%" }.orEmpty()
            return Results.done(
                "Battery ${s.batteryPercent}% ($charge), network ${s.networkLabel}, volume ${s.volumePercent}%, ringer ${s.ringerMode}$bright.",
            )
        }
    }

    private object OpenSettingsTool : PhoneTool {
        override val name = "open_settings"

        override fun declaration() = Schema.function(
            name,
            "Opens an Android system settings screen such as Wi-Fi, Bluetooth, Display, Sound, Battery, Location, Apps, or Accessibility.",
            Schema.string(
                "section",
                "Settings section to open.",
                choices = listOf("wifi", "bluetooth", "display", "sound", "battery", "location", "apps", "accessibility", "notifications", "security", "general"),
            ),
        )

        override suspend fun run(args: JSONObject, host: ToolHost): JSONObject {
            val section = args.text("section").ifBlank { "general" }
            val (action, label) = PhoneControlManager.resolveSettingsAction(section)
            val intent = android.content.Intent(action).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            return host.openApp(intent, "$label Settings", "Opened $label settings.")
        }
    }

    private object SetBrightnessTool : PhoneTool {
        override val name = "set_brightness"

        override fun declaration() = Schema.function(
            name,
            "Sets screen brightness percentage (0 to 100) when Modify System Settings permission is authorized.",
            Schema.integer("percent", "Brightness level from 0 to 100.", required = true),
        )

        override suspend fun run(args: JSONObject, host: ToolHost): JSONObject {
            val percent = args.optInt("percent", -1)
            if (percent !in 0..100) return Results.failed("bad_percent", "Provide a brightness percentage between 0 and 100.")
            return when (val res = PhoneControlManager(host.context).setBrightness(percent)) {
                is PhoneActionResult.Success -> Results.done(res.message)
                is PhoneActionResult.PermissionRequired -> {
                    res.settingsIntent?.let { host.openApp(it, "Modify System Settings", res.message) }
                        ?: Results.failed("permission", res.message)
                }
                is PhoneActionResult.Failure -> Results.failed("brightness_error", res.message)
                is PhoneActionResult.ConfirmationRequired -> Results.ask(res.prompt, listOf("Confirm", "Cancel"))
            }
        }
    }

    private object ClipboardTool : PhoneTool {
        override val name = "clipboard_action"

        override fun declaration() = Schema.function(
            name,
            "Copies text to the phone clipboard or reads current plain text from the clipboard.",
            Schema.string("action", "Either 'copy' or 'read'.", required = true, choices = listOf("copy", "read")),
            Schema.string("text", "Text to copy when action is 'copy'."),
        )

        override suspend fun run(args: JSONObject, host: ToolHost): JSONObject {
            val manager = PhoneControlManager(host.context)
            return when (args.text("action").lowercase()) {
                "copy" -> {
                    val text = args.text("text")
                    if (text.isEmpty()) return Results.failed("empty", "Provide text to copy to the clipboard.")
                    when (val res = manager.copyToClipboard("JARVIS", text)) {
                        is PhoneActionResult.Success -> Results.done(res.message)
                        is PhoneActionResult.Failure -> Results.failed("clipboard_error", res.message)
                        else -> Results.done("Copied.")
                    }
                }
                "read" -> {
                    when (val res = manager.readClipboard()) {
                        is PhoneActionResult.Success -> Results.done("Clipboard: ${res.message}")
                        is PhoneActionResult.Failure -> Results.failed("clipboard_error", res.message)
                        else -> Results.done("Clipboard is empty.")
                    }
                }
                else -> Results.failed("bad_action", "Use action 'copy' or 'read'.")
            }
        }
    }
}
