package app.shilex.android.tools

import android.Manifest
import app.shilex.android.messaging.MessagingHub
import app.shilex.android.messaging.PrepareOutcome
import app.shilex.android.messaging.adapters.MessagingPlatform
import app.shilex.android.notify.Replies
import org.json.JSONObject

/** Voice and Gemini tools for Feature 5: Advanced Messaging Hub. */
object MessagingHubTools {
    fun all(): List<PhoneTool> = listOf(
        MessagingPrepareTool,
        MessagingSummaryTool,
        MessagingSuggestRepliesTool,
        MessagingCapabilitiesTool,
        MessagingTogglePlatformTool,
        MessagingAutoReplyTool,
    )

    private object MessagingPrepareTool : PhoneTool {
        override val name = "messaging_prepare"

        override fun declaration() = Schema.function(
            name,
            "Prepares a message for SMS, WhatsApp, Telegram, Instagram, Facebook Messenger, or Signal, and opens the app so the user can review and tap Send. Never sends silently.",
            Schema.string(
                "platform",
                "Target messaging platform.",
                required = true,
                choices = listOf("sms", "whatsapp", "telegram", "instagram", "messenger", "signal"),
            ),
            Schema.string("recipient", "Contact name, phone number, or @username."),
            Schema.string("message", "Message text to prepare.", required = true),
        )

        override suspend fun run(args: JSONObject, host: ToolHost): JSONObject {
            val platform = MessagingPlatform.fromName(args.text("platform"))
                ?: return Results.failed("unknown_platform", "Supported platforms: SMS, WhatsApp, Telegram, Instagram, Messenger, Signal.")
            val recipient = args.text("recipient")
            val body = args.text("message")
            if (body.isEmpty()) return Results.failed("empty_message", "Tell me what message to prepare.")

            val hub = MessagingHub(host.context)
            if (recipient.isNotEmpty() && !recipient.startsWith("@") && recipient.filter(Char::isDigit).length < 7 && !host.hasPermission(Manifest.permission.READ_CONTACTS)) {
                host.requestPermission(Manifest.permission.READ_CONTACTS)
                return Results.needsPermission("Contacts")
            }

            return when (val outcome = hub.prepareMessage(platform, recipient, body)) {
                is PrepareOutcome.Failed -> Results.failed("unavailable", outcome.reason)
                is PrepareOutcome.NeedsContactDisambiguation -> Results.ask(
                    "Several contacts match \"$recipient\". Which one?",
                    outcome.contacts.map { it.name },
                )
                is PrepareOutcome.Ready -> {
                    val prepared = outcome.prepared
                    // If a fresh notification quick-reply exists, offer JARVIS's existing voice-confirmed reply flow!
                    val replyId = prepared.quickReplyId
                    if (replyId != null) {
                        val readBack = Replies.prepare(replyId, body, System.currentTimeMillis())
                        if (readBack != null) {
                            return Results.done(
                                "$readBack Wait for the user's explicit yes, then call reply_send (or open ${platform.displayName}).",
                            )
                        }
                    }
                    val intent = prepared.intent
                        ?: return Results.failed("no_intent", "Could not open ${platform.displayName}.")
                    host.openApp(
                        intent = intent,
                        label = platform.displayName,
                        done = "Prepared your message for ${prepared.recipientName.ifBlank { platform.displayName }} in ${platform.displayName}. Review it and tap Send. ${prepared.note}",
                    )
                }
            }
        }
    }

    private object MessagingSummaryTool : PhoneTool {
        override val name = "messaging_summary"

        override fun declaration() = Schema.function(
            name,
            "Reads and summarizes recent messages from supported messaging apps (SMS, WhatsApp, Telegram, Instagram, Messenger, Signal) when Notification Access is enabled.",
            Schema.string(
                "platform",
                "Optional single platform filter.",
                choices = listOf("sms", "whatsapp", "telegram", "instagram", "messenger", "signal"),
            ),
        )

        override suspend fun run(args: JSONObject, host: ToolHost): JSONObject {
            val platform = args.text("platform").takeIf { it.isNotBlank() }?.let(MessagingPlatform::fromName)
            val summary = MessagingHub(host.context).summarizeRecentMessages(platform)
            return Results.done(summary)
        }
    }

    private object MessagingSuggestRepliesTool : PhoneTool {
        override val name = "messaging_suggest_replies"

        override fun declaration() = Schema.function(
            name,
            "Suggests short replies for the latest message from a contact or platform, or for provided message text.",
            Schema.string("platform", "Optional platform name."),
            Schema.string("sender", "Optional sender name."),
            Schema.string("message_text", "Optional message text to suggest replies for."),
        )

        override suspend fun run(args: JSONObject, host: ToolHost): JSONObject {
            val platform = args.text("platform").takeIf { it.isNotBlank() }?.let(MessagingPlatform::fromName)
            val sender = args.text("sender")
            val text = args.text("message_text")
            val (item, suggestions) = MessagingHub(host.context).suggestRepliesForLatest(platform, sender, text)
            val header = item?.let { "For ${it.sender} on ${it.platform.displayName}: " }.orEmpty()
            return Results.done("${header}Suggested replies: ${suggestions.joinToString(" | ")}")
        }
    }

    private object MessagingCapabilitiesTool : PhoneTool {
        override val name = "messaging_capabilities"

        override fun declaration() = Schema.function(
            name,
            "Checks which messaging apps are installed, enabled in Messaging Hub, and what actions are supported on this phone.",
        )

        override suspend fun run(args: JSONObject, host: ToolHost): JSONObject {
            val caps = MessagingHub(host.context).registry.allCapabilities()
            val lines = caps.joinToString("; ") { c ->
                val state = when {
                    !c.installed -> "not installed"
                    !c.enabled -> "installed, disabled"
                    else -> "ready (notif read: ${if (c.supportsNotificationRead) "on" else "off"})"
                }
                "${c.platform.displayName}: $state"
            }
            return Results.done("Messaging Hub status: $lines")
        }
    }

    private object MessagingTogglePlatformTool : PhoneTool {
        override val name = "messaging_toggle_platform"

        override fun declaration() = Schema.function(
            name,
            "Enables or disables a messaging platform inside JARVIS Messaging Hub.",
            Schema.string(
                "platform",
                "Messaging platform to enable or disable.",
                required = true,
                choices = listOf("sms", "whatsapp", "telegram", "instagram", "messenger", "signal"),
            ),
            Schema.boolean("enabled", "True to enable, false to disable."),
        )

        override suspend fun run(args: JSONObject, host: ToolHost): JSONObject {
            val platform = MessagingPlatform.fromName(args.text("platform"))
                ?: return Results.failed("unknown_platform", "Unknown messaging platform.")
            val enabled = args.optBoolean("enabled", true)
            MessagingHub(host.context).registry.setEnabled(platform, enabled)
            return Results.done("${platform.displayName} integration is now ${if (enabled) "enabled" else "disabled"}.")
        }
    }

    private object MessagingAutoReplyTool : PhoneTool {
        override val name = "messaging_auto_reply"

        override fun declaration() = Schema.function(
            name,
            "Manages optional user-configured auto-reply rules (list, add, or toggle master switch). Rules require user setup and never send secretly.",
            Schema.string("action", "Action to perform.", required = true, choices = listOf("list", "add", "enable", "disable")),
            Schema.string("platform", "Optional platform for the rule."),
            Schema.string("sender", "Optional sender name filter."),
            Schema.string("keyword", "Optional incoming message keyword filter."),
            Schema.string("reply", "Reply template when action is 'add'."),
        )

        override suspend fun run(args: JSONObject, host: ToolHost): JSONObject {
            val manager = MessagingHub(host.context).autoReply
            return when (args.text("action").lowercase()) {
                "enable" -> {
                    manager.setMasterEnabled(true)
                    Results.done("Auto-reply rules are now enabled (confirmation remains active for safety).")
                }
                "disable" -> {
                    manager.setMasterEnabled(false)
                    Results.done("Auto-reply rules are now disabled.")
                }
                "add" -> {
                    val reply = args.text("reply")
                    if (reply.isEmpty()) return Results.failed("empty_reply", "Provide the reply text for the auto-reply rule.")
                    val platform = args.text("platform").takeIf { it.isNotBlank() }?.let(MessagingPlatform::fromName)
                    val rule = manager.addRule(
                        platform = platform,
                        senderContains = args.text("sender"),
                        keywordContains = args.text("keyword"),
                        replyText = reply,
                        requireConfirmation = true,
                    )
                    Results.done("Added auto-reply rule (${rule.id}) with reply \"$reply\".")
                }
                else -> {
                    val rules = manager.listRules()
                    val master = if (manager.isMasterEnabled()) "ON" else "OFF"
                    if (rules.isEmpty()) {
                        Results.done("Auto-reply is $master with no rules configured.")
                    } else {
                        val desc = rules.joinToString("; ") { r ->
                            "${r.platform?.displayName ?: "Any"} (${r.senderContains.ifBlank { "anyone" }}): \"${r.replyText}\""
                        }
                        Results.done("Auto-reply is $master. Rules: $desc")
                    }
                }
            }
        }
    }
}
