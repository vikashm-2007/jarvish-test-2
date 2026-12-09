package app.shilex.android.phone

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.BatteryManager
import android.provider.CallLog
import android.provider.Settings
import androidx.core.content.ContextCompat
import app.shilex.android.Diag
import app.shilex.android.local.LocalActions
import app.shilex.android.local.LocalCommand
import app.shilex.android.local.LocalResult
import app.shilex.android.local.MediaKey
import app.shilex.android.tools.AppMatch
import app.shilex.android.tools.Contact
import app.shilex.android.tools.ContactsReader
import app.shilex.android.tools.InstalledApp
import kotlin.math.roundToInt

data class CallLogEntry(
    val name: String,
    val number: String,
    val type: String,
    val durationSeconds: Long,
    val timestampMillis: Long,
)

data class PhoneStatusSnapshot(
    val batteryPercent: Int,
    val isCharging: Boolean,
    val networkLabel: String,
    val volumePercent: Int,
    val ringerMode: String,
    val brightnessPercent: Int?,
    val flashlightAvailable: Boolean,
)

sealed interface PhoneActionResult {
    data class Success(val message: String, val data: Map<String, String> = emptyMap()) : PhoneActionResult
    data class ConfirmationRequired(val prompt: String) : PhoneActionResult
    data class PermissionRequired(val permission: String, val message: String, val settingsIntent: Intent? = null) : PhoneActionResult
    data class Failure(val message: String) : PhoneActionResult
}

/**
 * Central Phone Control module that extends JARVIS with structured contact lookup, confirmed
 * calling / dialer intents, call history (where permitted), device status, system settings
 * navigation, brightness control (where authorized), clipboard helper, and delegates volume,
 * torch, media, and app opening to existing JARVIS primitives without duplicating them.
 */
class PhoneControlManager(private val context: Context) {
    private val contactsReader = ContactsReader(context)
    private val localActions = LocalActions(context)
    val incomingCalls = IncomingCallManager(context)

    fun hasContactsPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) ==
            PackageManager.PERMISSION_GRANTED

    fun hasCallPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.CALL_PHONE) ==
            PackageManager.PERMISSION_GRANTED

    fun hasCallLogPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALL_LOG) ==
            PackageManager.PERMISSION_GRANTED

    fun canWriteSettings(): Boolean = Settings.System.canWrite(context)

    /** Searches device contacts using the existing [ContactsReader] when READ_CONTACTS is granted. */
    fun searchContacts(query: String): Result<List<Contact>> {
        if (!hasContactsPermission()) {
            return Result.failure(SecurityException("Contacts permission (READ_CONTACTS) is not granted."))
        }
        return runCatching { contactsReader.search(query.trim()) }
    }

    /** Looks up a single contact by name and returns matches. */
    fun lookupContact(query: String): Result<List<Contact>> = searchContacts(query)

    /** Opens the Android dialer pre-filled with [number] (no CALL_PHONE permission required). */
    fun openDialer(number: String): PhoneActionResult {
        val cleaned = number.trim()
        val intent = if (cleaned.isEmpty()) {
            Intent(Intent.ACTION_DIAL)
        } else {
            Intent(Intent.ACTION_DIAL, Uri.parse("tel:${Uri.encode(cleaned)}"))
        }
        return if (startActivitySafely(intent)) {
            PhoneActionResult.Success(
                if (cleaned.isEmpty()) "Opened the phone dialer." else "Opened dialer with $cleaned.",
            )
        } else {
            PhoneActionResult.Failure("Could not open the phone dialer.")
        }
    }

    /**
     * Places a direct phone call ONLY when [userConfirmed] is explicitly true and CALL_PHONE is
     * granted. Otherwise requires confirmation or safely falls back to the dialer.
     */
    fun makeCall(number: String, displayName: String = "", userConfirmed: Boolean): PhoneActionResult {
        val cleaned = number.trim()
        if (cleaned.isEmpty()) return PhoneActionResult.Failure("No phone number provided.")
        val targetLabel = displayName.ifBlank { cleaned }
        if (!userConfirmed) {
            return PhoneActionResult.ConfirmationRequired("Confirm calling $targetLabel ($cleaned)?")
        }
        if (!hasCallPermission()) {
            return openDialer(cleaned).let {
                if (it is PhoneActionResult.Success) {
                    PhoneActionResult.Success(
                        "Direct call permission isn't granted, so I opened the dialer for $targetLabel.",
                    )
                } else {
                    it
                }
            }
        }
        val intent = Intent(Intent.ACTION_CALL, Uri.parse("tel:${Uri.encode(cleaned)}"))
        return if (startActivitySafely(intent)) {
            PhoneActionResult.Success("Calling $targetLabel.")
        } else {
            PhoneActionResult.Failure("Could not start the call to $targetLabel.")
        }
    }

    /** Reads recent call history ONLY when READ_CALL_LOG is granted. */
    fun getRecentCallHistory(limit: Int = 8): Result<List<CallLogEntry>> {
        if (!hasCallLogPermission()) {
            return Result.failure(SecurityException("Call log permission (READ_CALL_LOG) is not granted."))
        }
        val capped = limit.coerceIn(1, 25)
        return runCatching {
            val entries = mutableListOf<CallLogEntry>()
            val projection = arrayOf(
                CallLog.Calls.CACHED_NAME,
                CallLog.Calls.NUMBER,
                CallLog.Calls.TYPE,
                CallLog.Calls.DURATION,
                CallLog.Calls.DATE,
            )
            context.contentResolver.query(
                CallLog.Calls.CONTENT_URI,
                projection,
                null,
                null,
                "${CallLog.Calls.DATE} DESC",
            )?.use { cursor ->
                while (cursor.moveToNext() && entries.size < capped) {
                    val name = cursor.getString(0).orEmpty()
                    val number = cursor.getString(1).orEmpty()
                    val type = mapCallLogType(cursor.getInt(2))
                    val duration = cursor.getLong(3)
                    val date = cursor.getLong(4)
                    entries += CallLogEntry(name, number, type, duration, date)
                }
            }
            entries
        }
    }

    /** Returns a snapshot of current device telemetry using standard Android system services. */
    fun getPhoneStatus(): PhoneStatusSnapshot {
        val battery = context.getSystemService(BatteryManager::class.java)
        val batteryPct = runCatching {
            battery?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: -1
        }.getOrDefault(-1)
        val charging = runCatching { battery?.isCharging == true }.getOrDefault(false)

        val audio = context.getSystemService(AudioManager::class.java)
        val volumePct = if (audio != null) {
            val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
            (audio.getStreamVolume(AudioManager.STREAM_MUSIC) * 100f / max).roundToInt()
        } else {
            0
        }
        val ringerMode = when (audio?.ringerMode) {
            AudioManager.RINGER_MODE_SILENT -> "Silent"
            AudioManager.RINGER_MODE_VIBRATE -> "Vibrate"
            AudioManager.RINGER_MODE_NORMAL -> "Normal"
            else -> "Unknown"
        }

        val brightnessPct = runCatching {
            val raw = Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS)
            ((raw.coerceIn(0, 255) / 255f) * 100f).roundToInt()
        }.getOrNull()

        val connectivity = context.getSystemService(ConnectivityManager::class.java)
        val caps = connectivity?.getNetworkCapabilities(connectivity.activeNetwork)
        val networkLabel = when {
            caps == null -> "Offline"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Mobile data"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
            else -> "Connected"
        }

        val camera = context.getSystemService(CameraManager::class.java)
        val hasFlash = runCatching {
            camera?.cameraIdList?.any { id ->
                camera.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            } == true
        }.getOrDefault(false)

        return PhoneStatusSnapshot(
            batteryPercent = batteryPct,
            isCharging = charging,
            networkLabel = networkLabel,
            volumePercent = volumePct,
            ringerMode = ringerMode,
            brightnessPercent = brightnessPct,
            flashlightAvailable = hasFlash,
        )
    }

    /** Launches an installed application by matching its launcher label via existing [AppMatch]. */
    fun openApplication(name: String): PhoneActionResult {
        val pm = context.packageManager
        val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val installed = pm.queryIntentActivities(launcher, 0).map {
            InstalledApp(it.loadLabel(pm).toString(), it.activityInfo.packageName)
        }
        val matches = AppMatch.find(name, installed)
        if (matches.isEmpty()) return PhoneActionResult.Failure("No installed app matching \"$name\" was found.")
        val target = matches.first()
        val intent = pm.getLaunchIntentForPackage(target.packageName)
            ?: return PhoneActionResult.Failure("${target.label} cannot be launched directly.")
        return if (startActivitySafely(intent)) {
            PhoneActionResult.Success("Opened ${target.label}.")
        } else {
            PhoneActionResult.Failure("Failed to open ${target.label}.")
        }
    }

    /** Opens an official Android system settings screen by section name. */
    fun openSystemSettings(section: String): PhoneActionResult {
        val (action, label) = resolveSettingsAction(section)
        val intent = Intent(action)
        return if (startActivitySafely(intent)) {
            PhoneActionResult.Success("Opened $label settings.")
        } else {
            val fallback = Intent(Settings.ACTION_SETTINGS)
            if (startActivitySafely(fallback)) {
                PhoneActionResult.Success("Opened system settings.")
            } else {
                PhoneActionResult.Failure("Could not open $label settings.")
            }
        }
    }

    /** Flashlight control via existing [LocalActions]. */
    fun setFlashlight(on: Boolean): LocalResult = localActions.run(LocalCommand.Torch(on))

    /** Media volume control via existing [LocalActions]. */
    fun setVolume(percent: Int): LocalResult = localActions.run(LocalCommand.SetVolume(percent.coerceIn(0, 100)))

    fun adjustVolume(up: Boolean): LocalResult = localActions.run(LocalCommand.StepVolume(up))

    fun setMute(on: Boolean): LocalResult = localActions.run(LocalCommand.Mute(on))

    /** Media playback transport control via existing [LocalActions]. */
    fun controlMedia(key: MediaKey): LocalResult = localActions.run(LocalCommand.Media(key))

    /**
     * Adjusts screen brightness (0..100%) ONLY when Android's WRITE_SETTINGS permission has been
     * granted by the user. Otherwise returns an intent to the system permission toggle.
     */
    fun setBrightness(percent: Int): PhoneActionResult {
        val clamped = percent.coerceIn(0, 100)
        if (!canWriteSettings()) {
            val intent = Intent(
                Settings.ACTION_MANAGE_WRITE_SETTINGS,
                Uri.parse("package:${context.packageName}"),
            )
            return PhoneActionResult.PermissionRequired(
                permission = Manifest.permission.WRITE_SETTINGS,
                message = "Allow Modify System Settings for JARVIS to adjust screen brightness.",
                settingsIntent = intent,
            )
        }
        return runCatching {
            val value = ((clamped / 100f) * 255f).roundToInt().coerceIn(1, 255)
            Settings.System.putInt(
                context.contentResolver,
                Settings.System.SCREEN_BRIGHTNESS_MODE,
                Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL,
            )
            Settings.System.putInt(
                context.contentResolver,
                Settings.System.SCREEN_BRIGHTNESS,
                value,
            )
            PhoneActionResult.Success("Screen brightness set to $clamped percent.")
        }.getOrElse {
            PhoneActionResult.Failure("Could not update screen brightness: ${it.message}")
        }
    }

    /** Copies [text] to the Android system clipboard. */
    fun copyToClipboard(label: String, text: String): PhoneActionResult {
        val clipboard = context.getSystemService(ClipboardManager::class.java)
            ?: return PhoneActionResult.Failure("Clipboard service is unavailable.")
        clipboard.setPrimaryClip(ClipData.newPlainText(label.ifBlank { "JARVIS" }, text))
        return PhoneActionResult.Success("Copied to clipboard.")
    }

    /** Reads plain text from the clipboard (respects Android 10+ background clipboard restrictions). */
    fun readClipboard(): PhoneActionResult {
        val clipboard = context.getSystemService(ClipboardManager::class.java)
            ?: return PhoneActionResult.Failure("Clipboard service is unavailable.")
        if (!clipboard.hasPrimaryClip()) {
            return PhoneActionResult.Success("Clipboard is empty.", mapOf("text" to ""))
        }
        val text = clipboard.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
        return if (text.isBlank()) {
            PhoneActionResult.Success("Clipboard has no readable text right now.", mapOf("text" to ""))
        } else {
            PhoneActionResult.Success(text, mapOf("text" to text))
        }
    }

    private fun startActivitySafely(intent: Intent): Boolean = runCatching {
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }.onFailure {
        Diag.w("phone: failed to launch ${intent.action} (${it.javaClass.simpleName})")
    }.isSuccess

    companion object {
        fun mapCallLogType(type: Int): String = when (type) {
            CallLog.Calls.INCOMING_TYPE -> "incoming"
            CallLog.Calls.OUTGOING_TYPE -> "outgoing"
            CallLog.Calls.MISSED_TYPE -> "missed"
            CallLog.Calls.REJECTED_TYPE -> "rejected"
            CallLog.Calls.BLOCKED_TYPE -> "blocked"
            else -> "other"
        }

        fun resolveSettingsAction(section: String): Pair<String, String> {
            return when (section.trim().lowercase()) {
                "wifi", "wi-fi", "internet" -> Settings.ACTION_WIFI_SETTINGS to "Wi-Fi"
                "bluetooth", "bt" -> Settings.ACTION_BLUETOOTH_SETTINGS to "Bluetooth"
                "display", "brightness", "screen" -> Settings.ACTION_DISPLAY_SETTINGS to "Display"
                "sound", "volume", "audio" -> Settings.ACTION_SOUND_SETTINGS to "Sound"
                "battery", "power" -> Settings.ACTION_BATTERY_SAVER_SETTINGS to "Battery"
                "location", "gps" -> Settings.ACTION_LOCATION_SOURCE_SETTINGS to "Location"
                "apps", "applications" -> Settings.ACTION_APPLICATION_SETTINGS to "Apps"
                "accessibility" -> Settings.ACTION_ACCESSIBILITY_SETTINGS to "Accessibility"
                "notifications", "notification" -> Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS to "Notification Access"
                "security", "privacy" -> Settings.ACTION_SECURITY_SETTINGS to "Security"
                "airplane", "flight" -> Settings.ACTION_AIRPLANE_MODE_SETTINGS to "Airplane mode"
                else -> Settings.ACTION_SETTINGS to "System"
            }
        }
    }
}
