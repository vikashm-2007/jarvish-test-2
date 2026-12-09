package app.shilex.android.phone

import android.Manifest
import android.app.Notification
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.telephony.PhoneStateListener
import android.telephony.TelephonyCallback
import android.telephony.TelephonyManager
import androidx.core.content.ContextCompat
import app.shilex.android.Diag
import app.shilex.android.notify.NotificationWatch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Current call state observed via Android Telephony APIs or active call notifications. */
enum class CallState {
    Idle,
    Ringing,
    OffHook,
    Unknown,
}

data class IncomingCallInfo(
    val state: CallState,
    val callerLabel: String,
    val source: String,
    val timestampMillis: Long = System.currentTimeMillis(),
)

/**
 * Observes incoming/active call state using official Telephony APIs (when READ_PHONE_STATE is
 * granted) and gracefully falls back to active call notifications via [NotificationWatch] when
 * notification access is enabled. Never starts hidden background services or reads call audio.
 */
class IncomingCallManager(private val context: Context) {
    private val telephony = context.getSystemService(TelephonyManager::class.java)
    private val _callInfo = MutableStateFlow(IncomingCallInfo(CallState.Idle, "", "none"))
    val callInfo: StateFlow<IncomingCallInfo> = _callInfo.asStateFlow()

    private var telephonyCallback: Any? = null
    @Suppress("DEPRECATION")
    private var legacyListener: PhoneStateListener? = null
    private var listening = false

    fun hasPhoneStatePermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_PHONE_STATE) ==
            PackageManager.PERMISSION_GRANTED

    /** Starts listening for call state transitions while permitted. */
    fun startListening(): Boolean {
        if (listening) return true
        if (!hasPhoneStatePermission() || telephony == null) return false

        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val callback = object : TelephonyCallback(), TelephonyCallback.CallStateListener {
                    override fun onCallStateChanged(state: Int) {
                        updateFromTelephonyState(state, "")
                    }
                }
                telephony.registerTelephonyCallback(context.mainExecutor, callback)
                telephonyCallback = callback
            } else {
                @Suppress("DEPRECATION")
                val listener = object : PhoneStateListener() {
                    @Deprecated("Deprecated in Java")
                    override fun onCallStateChanged(state: Int, phoneNumber: String?) {
                        updateFromTelephonyState(state, phoneNumber.orEmpty())
                    }
                }
                @Suppress("DEPRECATION")
                telephony.listen(listener, PhoneStateListener.LISTEN_CALL_STATE)
                legacyListener = listener
            }
            listening = true
            true
        }.onFailure {
            Diag.w("phone: failed to register call state listener (${it.javaClass.simpleName})")
        }.getOrDefault(false)
    }

    /** Stops telephony state observation and releases callbacks. */
    fun stopListening() {
        if (!listening || telephony == null) return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                (telephonyCallback as? TelephonyCallback)?.let {
                    telephony.unregisterTelephonyCallback(it)
                }
                telephonyCallback = null
            } else {
                @Suppress("DEPRECATION")
                legacyListener?.let { telephony.listen(it, PhoneStateListener.LISTEN_NONE) }
                legacyListener = null
            }
        }
        listening = false
    }

    /**
     * Reads current call status on demand. Combines telephony state (when permitted) with
     * notification caller info (when Notification Access is granted) so incoming caller names
     * can be reported respectfully on Android 10+ where READ_CALL_LOG restricts number access.
     */
    fun currentSnapshot(): IncomingCallInfo {
        val fromNotif = readFromCallNotification()
        val telephonyState = readCurrentTelephonyState()
        if (fromNotif != null && (telephonyState == CallState.Ringing || telephonyState == CallState.OffHook || telephonyState == CallState.Unknown)) {
            val state = if (telephonyState == CallState.Unknown) fromNotif.state else telephonyState
            return fromNotif.copy(state = state)
        }
        if (telephonyState != CallState.Unknown) {
            val existing = _callInfo.value
            val caller = existing.callerLabel.ifBlank { fromNotif?.callerLabel.orEmpty() }
            return IncomingCallInfo(
                state = telephonyState,
                callerLabel = if (telephonyState == CallState.Idle) "" else caller,
                source = "telephony",
            )
        }
        return fromNotif ?: _callInfo.value
    }

    private fun readCurrentTelephonyState(): CallState {
        if (!hasPhoneStatePermission() || telephony == null) return CallState.Unknown
        return runCatching {
            @Suppress("DEPRECATION")
            mapCallState(telephony.callState)
        }.getOrDefault(CallState.Unknown)
    }

    private fun updateFromTelephonyState(state: Int, number: String) {
        val mapped = mapCallState(state)
        val caller = number.ifBlank { readFromCallNotification()?.callerLabel.orEmpty() }
        _callInfo.value = IncomingCallInfo(
            state = mapped,
            callerLabel = if (mapped == CallState.Idle) "" else caller,
            source = "telephony",
        )
    }

    private fun readFromCallNotification(): IncomingCallInfo? {
        if (!NotificationWatch.allowed(context)) return null
        val recentCalls = NotificationWatch.since(System.currentTimeMillis() - CALL_WINDOW_MS)
            .filter { it.category == Notification.CATEGORY_CALL }
        val latest = recentCalls.lastOrNull()
        if (latest != null) {
            val label = latest.title.ifBlank { latest.text }.ifBlank { latest.app }
            return IncomingCallInfo(
                state = CallState.Ringing,
                callerLabel = label,
                source = "notification",
                timestampMillis = latest.atMillis,
            )
        }
        val activeCall = NotificationWatch.showing().firstOrNull { note ->
            val combined = "${note.title} ${note.text}".lowercase()
            "incoming call" in combined || "ongoing call" in combined || "calling" in combined
        } ?: return null
        val activeState = if ("incoming" in activeCall.text.lowercase()) CallState.Ringing else CallState.OffHook
        return IncomingCallInfo(
            state = activeState,
            callerLabel = activeCall.title.ifBlank { activeCall.app },
            source = "notification",
            timestampMillis = activeCall.atMillis,
        )
    }

    companion object {
        private const val CALL_WINDOW_MS = 90_000L

        fun mapCallState(telephonyState: Int): CallState = when (telephonyState) {
            TelephonyManager.CALL_STATE_IDLE -> CallState.Idle
            TelephonyManager.CALL_STATE_RINGING -> CallState.Ringing
            TelephonyManager.CALL_STATE_OFFHOOK -> CallState.OffHook
            else -> CallState.Unknown
        }
    }
}
