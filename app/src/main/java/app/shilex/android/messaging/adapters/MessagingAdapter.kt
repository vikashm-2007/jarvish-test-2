package app.shilex.android.messaging.adapters

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager

/** Supported messaging platforms in JARVIS Messaging Hub. */
enum class MessagingPlatform(val id: String, val displayName: String, val aliases: Set<String>) {
    SMS("sms", "SMS", setOf("sms", "text", "messages", "message")),
    WHATSAPP("whatsapp", "WhatsApp", setOf("whatsapp", "wa", "whats app")),
    TELEGRAM("telegram", "Telegram", setOf("telegram", "tg")),
    INSTAGRAM("instagram", "Instagram", setOf("instagram", "insta", "ig")),
    MESSENGER("messenger", "Facebook Messenger", setOf("messenger", "facebook messenger", "fb messenger", "fb")),
    SIGNAL("signal", "Signal", setOf("signal"));

    companion object {
        fun fromName(raw: String): MessagingPlatform? {
            val q = raw.trim().lowercase()
            if (q.isEmpty()) return null
            return entries.firstOrNull { platform ->
                platform.id == q ||
                    platform.displayName.lowercase() == q ||
                    q in platform.aliases ||
                    platform.aliases.any { it.length >= 3 && it in q }
            }
        }
    }
}

/** Honest capability description for a messaging platform on this device. */
data class PlatformCapabilities(
    val platform: MessagingPlatform,
    val installed: Boolean,
    val enabled: Boolean,
    val canOpenComposeIntent: Boolean,
    val supportsDirectRecipientUri: Boolean,
    val supportsNotificationRead: Boolean,
    val supportsNotificationQuickReply: Boolean,
    val limitationNote: String,
)

/** A prepared draft message awaiting explicit user confirmation before opening/sending. */
data class PreparedMessage(
    val platform: MessagingPlatform,
    val recipientName: String,
    val recipientAddress: String,
    val body: String,
    val intent: Intent?,
    val quickReplyId: Int? = null,
    val note: String = "",
)

/**
 * Contract for each messaging platform adapter.
 * Uses only official Android intents, share sheets, and notification actions — never private APIs.
 */
interface MessagingAdapter {
    val platform: MessagingPlatform
    val packageNames: Set<String>
    val supportsDirectRecipientUri: Boolean
    val limitationNote: String

    fun isInstalled(context: Context): Boolean = packageNames.any { pkg ->
        runCatching {
            context.packageManager.getPackageInfo(pkg, PackageManager.GET_ACTIVITIES)
            true
        }.getOrDefault(false)
    }

    fun installedPackage(context: Context): String? = packageNames.firstOrNull { pkg ->
        runCatching {
            context.packageManager.getPackageInfo(pkg, 0)
            true
        }.getOrDefault(false)
    }

    /** Builds a standard Android Intent to open/compose a message without silently sending it. */
    fun buildComposeIntent(context: Context, recipientAddress: String, message: String): Intent?
}
