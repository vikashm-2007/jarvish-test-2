package app.shilex.android.messaging

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import app.shilex.android.Diag
import app.shilex.android.messaging.adapters.MessagingPlatform
import app.shilex.android.messaging.adapters.PreparedMessage
import app.shilex.android.notify.NotificationWatch
import app.shilex.android.notify.Replies
import app.shilex.android.tools.Contact
import app.shilex.android.tools.ContactsReader

data class IncomingMessageItem(
    val platform: MessagingPlatform,
    val appLabel: String,
    val sender: String,
    val text: String,
    val timestampMillis: Long,
    val isGroup: Boolean,
    val replyId: Int?,
)

sealed interface PrepareOutcome {
    data class Ready(val prepared: PreparedMessage) : PrepareOutcome
    data class NeedsContactDisambiguation(val contacts: List<Contact>) : PrepareOutcome
    data class Failed(val reason: String) : PrepareOutcome
}

/** Pure helpers for summarizing messages and suggesting polite replies (unit-tested). */
object MessagingTextHelper {
    fun summarize(messages: List<IncomingMessageItem>): String {
        if (messages.isEmpty()) return "No recent messages found in supported messaging apps."
        val grouped = messages.groupBy { it.platform }
        return grouped.entries.joinToString("\n") { (platform, list) ->
            val lines = list.takeLast(4).joinToString("; ") { item ->
                val who = item.sender.ifBlank { item.appLabel }
                val snippet = item.text.trim().take(90)
                "$who: $snippet"
            }
            "${platform.displayName} (${list.size}): $lines"
        }
    }

    fun suggestReplies(messageText: String): List<String> {
        val text = messageText.trim().lowercase()
        return when {
            text.isEmpty() -> listOf("Got it, thanks!", "I'll get back to you soon.", "Can we talk later?")
            "where" in text || "kaha" in text || "kahan" in text -> listOf(
                "On my way!",
                "Almost there, will reach in a few minutes.",
                "I'll call you in a minute.",
            )
            "call" in text || "phone" in text -> listOf(
                "Sure, calling you in a moment.",
                "I'm busy right now, can I call you back shortly?",
                "Please message me here for now.",
            )
            "?" in text || "kya" in text || "when" in text || "kab" in text -> listOf(
                "Yes, sounds good!",
                "Let me check and get back to you shortly.",
                "Sorry, I'm tied up right now — will update soon.",
            )
            "thanks" in text || "thank" in text || "shukriya" in text -> listOf(
                "You're welcome!",
                "Anytime!",
                "Happy to help.",
            )
            else -> listOf(
                "Okay, got it!",
                "Thanks for letting me know.",
                "I'll reply properly in a few minutes.",
            )
        }
    }
}

/**
 * Unified Messaging Hub supporting SMS, WhatsApp, Telegram, Instagram, Facebook Messenger, and Signal.
 * - Uses only Android intents, [NotificationWatch] (when user-granted), and [Replies] RemoteInput.
 * - Never pretends private third-party APIs exist.
 * - Never silently sends messages: always prepares a draft and requires user confirmation.
 */
class MessagingHub(private val context: Context) {
    val registry = MessagingCapabilityRegistry(context)
    val autoReply = AutoReplyManager(context)
    private val contactsReader = ContactsReader(context)

    fun hasNotificationAccess(): Boolean = NotificationWatch.allowed(context)

    fun hasContactsPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) ==
            PackageManager.PERMISSION_GRANTED

    /** Searches device contacts for recipient selection when READ_CONTACTS is granted. */
    fun selectContacts(query: String): List<Contact> {
        if (!hasContactsPermission()) return emptyList()
        return runCatching { contactsReader.search(query.trim()) }.getOrDefault(emptyList())
    }

    /**
     * Prepares a message draft for [platform] without sending it.
     * Resolves contact phone numbers (when applicable), checks for an active quick-reply
     * notification via [Replies], and builds the official platform compose Intent.
     */
    fun prepareMessage(
        platform: MessagingPlatform,
        recipientQuery: String,
        body: String,
    ): PrepareOutcome {
        val caps = registry.capabilitiesFor(platform)
        if (!caps.installed) {
            return PrepareOutcome.Failed("${platform.displayName} is not installed on this phone.")
        }
        if (!caps.enabled) {
            return PrepareOutcome.Failed("${platform.displayName} integration is disabled in JARVIS Messaging Hub.")
        }

        val adapter = registry.adapter(platform)
        val cleanRecipient = recipientQuery.trim()
        var resolvedName = cleanRecipient
        var resolvedAddress = cleanRecipient

        // Look up contact phone number when recipient looks like a name (not digits or @handle).
        val looksLikeNumber = cleanRecipient.filter(Char::isDigit).length >= 7
        val looksLikeHandle = cleanRecipient.startsWith("@")
        if (cleanRecipient.isNotEmpty() && !looksLikeNumber && !looksLikeHandle && hasContactsPermission()) {
            val matches = selectContacts(cleanRecipient)
            if (matches.size > 1) {
                return PrepareOutcome.NeedsContactDisambiguation(matches.take(5))
            }
            matches.singleOrNull()?.let { contact ->
                resolvedName = contact.name
                resolvedAddress = contact.numbers.firstOrNull()?.number ?: cleanRecipient
            }
        }

        val quickReplyId = if (cleanRecipient.isNotEmpty() && hasNotificationAccess()) {
            Replies.idFor(resolvedName, adapter.packageNames, System.currentTimeMillis())
        } else {
            null
        }

        val intent = adapter.buildComposeIntent(context, resolvedAddress, body.trim())
        val note = buildString {
            append(caps.limitationNote)
            if (quickReplyId != null) {
                append(" A live notification reply is also available after your confirmation.")
            }
        }

        return PrepareOutcome.Ready(
            PreparedMessage(
                platform = platform,
                recipientName = resolvedName,
                recipientAddress = resolvedAddress,
                body = body.trim(),
                intent = intent,
                quickReplyId = quickReplyId,
                note = note,
            ),
        )
    }

    /** Opens the messaging app with the prepared draft ONLY when [userConfirmed] is true. */
    fun openPreparedApp(prepared: PreparedMessage, userConfirmed: Boolean): Boolean {
        if (!userConfirmed) return false
        val intent = prepared.intent ?: return false
        return runCatching {
            context.startActivity(intent)
        }.onFailure {
            Diag.w("messaging: failed to open ${prepared.platform.displayName} (${it.javaClass.simpleName})")
        }.isSuccess
    }

    /**
     * Reads recent messages from enabled platforms via [NotificationWatch] (only when the user has
     * explicitly granted Notification Access).
     */
    fun readRecentMessages(
        platformFilter: MessagingPlatform? = null,
        windowHours: Int = 6,
    ): List<IncomingMessageItem> {
        if (!hasNotificationAccess()) return emptyList()
        val sinceMillis = System.currentTimeMillis() - windowHours.coerceIn(1, 24) * 3_600_000L
        return NotificationWatch.since(sinceMillis).mapNotNull { seen ->
            val platform = registry.platformForPackage(seen.packageName) ?: return@mapNotNull null
            if (!registry.isEnabled(platform)) return@mapNotNull null
            if (platformFilter != null && platform != platformFilter) return@mapNotNull null
            if (seen.text.isBlank()) return@mapNotNull null
            IncomingMessageItem(
                platform = platform,
                appLabel = seen.app,
                sender = seen.title,
                text = seen.text,
                timestampMillis = seen.atMillis,
                isGroup = seen.group,
                replyId = seen.replyId,
            )
        }
    }

    fun summarizeRecentMessages(platformFilter: MessagingPlatform? = null): String {
        if (!hasNotificationAccess()) {
            return "Notification access is off. Enable JARVIS notification access in Settings to read and summarize messages."
        }
        val items = readRecentMessages(platformFilter)
        return MessagingTextHelper.summarize(items)
    }

    fun suggestRepliesForLatest(
        platformFilter: MessagingPlatform? = null,
        senderFilter: String = "",
        customMessageText: String = "",
    ): Pair<IncomingMessageItem?, List<String>> {
        if (customMessageText.isNotBlank()) {
            return null to MessagingTextHelper.suggestReplies(customMessageText)
        }
        val items = readRecentMessages(platformFilter)
        val matched = if (senderFilter.isNotBlank()) {
            val needle = senderFilter.trim().lowercase()
            items.lastOrNull { needle in it.sender.lowercase() }
        } else {
            items.lastOrNull()
        }
        val autoRule = matched?.let { autoReply.findMatchingRule(it.platform, it.sender, it.text) }
        val baseSuggestions = MessagingTextHelper.suggestReplies(matched?.text.orEmpty())
        val combined = if (autoRule != null) {
            (listOf(autoRule.replyText) + baseSuggestions).distinct()
        } else {
            baseSuggestions
        }
        return matched to combined
    }
}
