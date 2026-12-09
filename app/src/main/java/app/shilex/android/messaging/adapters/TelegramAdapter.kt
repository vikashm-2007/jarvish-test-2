package app.shilex.android.messaging.adapters

import android.content.Context
import android.content.Intent
import android.net.Uri

/** Telegram adapter using official tg:/t.me intents and Android ACTION_SEND share intent. */
class TelegramAdapter : MessagingAdapter {
    override val platform = MessagingPlatform.TELEGRAM
    override val packageNames = setOf(
        "org.telegram.messenger",
        "org.telegram.messenger.web",
        "org.thunderdog.challegram",
    )
    override val supportsDirectRecipientUri = true
    override val limitationNote = "Opens Telegram share or username link; you choose the chat and tap Send."

    override fun buildComposeIntent(context: Context, recipientAddress: String, message: String): Intent? {
        val pkg = installedPackage(context) ?: return null
        val cleaned = recipientAddress.trim()
        // If recipient looks like a Telegram @username, open the chat directly via official t.me link.
        if (cleaned.startsWith("@") && cleaned.length > 2) {
            val handle = cleaned.removePrefix("@")
            val uri = Uri.parse("https://t.me/$handle").buildUpon()
                .apply { if (message.isNotBlank()) appendQueryParameter("text", message) }
                .build()
            return Intent(Intent.ACTION_VIEW, uri).apply {
                setPackage(pkg)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
        if (message.isNotBlank()) {
            return Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, message)
                setPackage(pkg)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
        return context.packageManager.getLaunchIntentForPackage(pkg)?.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }
}
