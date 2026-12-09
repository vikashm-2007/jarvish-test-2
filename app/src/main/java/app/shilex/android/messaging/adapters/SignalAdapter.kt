package app.shilex.android.messaging.adapters

import android.content.Context
import android.content.Intent

/**
 * Signal adapter using official Android ACTION_SEND / launch intents.
 * Signal prioritizes end-to-end privacy and provides no private automation send API.
 */
class SignalAdapter : MessagingAdapter {
    override val platform = MessagingPlatform.SIGNAL
    override val packageNames = setOf("org.thoughtcrime.securesms")
    override val supportsDirectRecipientUri = false
    override val limitationNote = "Signal has no third-party send API; JARVIS opens Signal with your draft text for you to choose the chat and tap Send."

    override fun buildComposeIntent(context: Context, recipientAddress: String, message: String): Intent? {
        val pkg = installedPackage(context) ?: return null
        if (message.isNotBlank()) {
            val share = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, message)
                setPackage(pkg)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (share.resolveActivity(context.packageManager) != null) return share
        }
        return context.packageManager.getLaunchIntentForPackage(pkg)?.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }
}
