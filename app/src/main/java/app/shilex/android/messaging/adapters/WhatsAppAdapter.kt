package app.shilex.android.messaging.adapters

import android.content.Context
import android.content.Intent
import android.net.Uri

/** WhatsApp adapter using official api.whatsapp.com/send deep links and ACTION_SEND fallback. */
class WhatsAppAdapter : MessagingAdapter {
    override val platform = MessagingPlatform.WHATSAPP
    override val packageNames = setOf("com.whatsapp", "com.whatsapp.w4b")
    override val supportsDirectRecipientUri = true
    override val limitationNote = "Opens WhatsApp with the message pre-filled; you tap Send, or reply via notification after confirmation."

    override fun buildComposeIntent(context: Context, recipientAddress: String, message: String): Intent? {
        val pkg = installedPackage(context) ?: return null
        val digits = recipientAddress.filter(Char::isDigit)
        if (digits.length >= 7) {
            val uri = Uri.parse("https://api.whatsapp.com/send").buildUpon()
                .appendQueryParameter("phone", digits)
                .apply { if (message.isNotBlank()) appendQueryParameter("text", message) }
                .build()
            return Intent(Intent.ACTION_VIEW, uri).apply {
                setPackage(pkg)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
        return Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, message)
            setPackage(pkg)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }
}
