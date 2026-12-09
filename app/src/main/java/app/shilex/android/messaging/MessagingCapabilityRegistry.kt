package app.shilex.android.messaging

import android.content.Context
import app.shilex.android.messaging.adapters.InstagramAdapter
import app.shilex.android.messaging.adapters.MessagingAdapter
import app.shilex.android.messaging.adapters.MessagingPlatform
import app.shilex.android.messaging.adapters.MessengerAdapter
import app.shilex.android.messaging.adapters.PlatformCapabilities
import app.shilex.android.messaging.adapters.SignalAdapter
import app.shilex.android.messaging.adapters.SmsAdapter
import app.shilex.android.messaging.adapters.TelegramAdapter
import app.shilex.android.messaging.adapters.WhatsAppAdapter
import app.shilex.android.notify.NotificationWatch

/**
 * Registry of all supported messaging adapters, live capability detection, and user-controlled
 * enable/disable switches per platform.
 */
class MessagingCapabilityRegistry(private val context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val adapters: Map<MessagingPlatform, MessagingAdapter> = listOf(
        SmsAdapter(),
        WhatsAppAdapter(),
        TelegramAdapter(),
        InstagramAdapter(),
        MessengerAdapter(),
        SignalAdapter(),
    ).associateBy { it.platform }

    fun adapter(platform: MessagingPlatform): MessagingAdapter = adapters.getValue(platform)

    fun allAdapters(): List<MessagingAdapter> = MessagingPlatform.entries.map { adapters.getValue(it) }

    fun platformForPackage(packageName: String): MessagingPlatform? =
        adapters.values.firstOrNull { packageName in it.packageNames }?.platform

    fun isEnabled(platform: MessagingPlatform): Boolean =
        prefs.getBoolean(keyFor(platform), true)

    fun setEnabled(platform: MessagingPlatform, enabled: Boolean) {
        prefs.edit().putBoolean(keyFor(platform), enabled).apply()
    }

    fun capabilitiesFor(platform: MessagingPlatform): PlatformCapabilities {
        val adapter = adapter(platform)
        val installed = adapter.isInstalled(context)
        val enabled = isEnabled(platform)
        val notifAccess = NotificationWatch.allowed(context)
        return PlatformCapabilities(
            platform = platform,
            installed = installed,
            enabled = enabled,
            canOpenComposeIntent = installed && enabled,
            supportsDirectRecipientUri = adapter.supportsDirectRecipientUri,
            supportsNotificationRead = installed && enabled && notifAccess,
            supportsNotificationQuickReply = installed && enabled && notifAccess,
            limitationNote = adapter.limitationNote,
        )
    }

    fun allCapabilities(): List<PlatformCapabilities> =
        MessagingPlatform.entries.map(::capabilitiesFor)

    private fun keyFor(platform: MessagingPlatform): String = "enabled_${platform.id}"

    companion object {
        private const val PREFS_NAME = "jarvis_messaging_hub"
    }
}
