package app.shilex.android.messaging.adapters

import android.content.Context
import android.content.Intent

/**
 * Facebook Messenger adapter using official Android ACTION_SEND / launcher intents.
 * Messenger does not expose a third-party direct message sending API on Android.
 */
class MessengerAdapter : MessagingAdapter {
    override val platform = MessagingPlatform.MESSENGER
    override val packageNames = setOf("com.facebook.orca", "com.facebook.mlite")
    override val supportsDirectRecipientUri = false
    override val limitationNote = "Messenger has no third-party send API; JARVIS shares text to Messenger for you to confirm, or uses notification quick-reply."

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
