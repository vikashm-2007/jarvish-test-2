package app.shilex.android.messaging.adapters

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Telephony

/** Official SMS adapter using Android's standard smsto: intent (user always confirms Send). */
class SmsAdapter : MessagingAdapter {
    override val platform = MessagingPlatform.SMS
    override val packageNames = setOf(
        "com.google.android.apps.messaging",
        "com.samsung.android.messaging",
        "com.android.mms",
    )
    override val supportsDirectRecipientUri = true
    override val limitationNote = "Opens the default SMS app pre-filled; you tap Send to confirm."

    override fun isInstalled(context: Context): Boolean {
        val defaultSms = Telephony.Sms.getDefaultSmsPackage(context)
        if (!defaultSms.isNullOrBlank()) return true
        val probe = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:"))
        return probe.resolveActivity(context.packageManager) != null || super.isInstalled(context)
    }

    override fun buildComposeIntent(context: Context, recipientAddress: String, message: String): Intent {
        val cleanNumber = recipientAddress.trim()
        val uri = if (cleanNumber.isNotEmpty()) {
            Uri.parse("smsto:${Uri.encode(cleanNumber)}")
        } else {
            Uri.parse("smsto:")
        }
        return Intent(Intent.ACTION_SENDTO, uri).apply {
            if (message.isNotBlank()) putExtra("sms_body", message)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }
}
