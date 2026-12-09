package app.shilex.android.messaging.adapters

import android.content.Context
import android.content.Intent

/**
 * Instagram adapter using official Android share/launch intents.
 * Instagram does not offer a public Android intent to pre-fill a specific DM recipient.
 */
class InstagramAdapter : MessagingAdapter {
    override val platform = MessagingPlatform.INSTAGRAM
    override val packageNames = setOf("com.instagram.android")
    override val supportsDirectRecipientUri = false
    override val limitationNote = "Instagram has no public DM API; JARVIS opens Instagram or shares text, and supports notification reading/quick-reply when granted."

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
