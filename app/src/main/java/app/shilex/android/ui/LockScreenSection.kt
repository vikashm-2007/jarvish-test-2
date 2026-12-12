package app.shilex.android.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import app.shilex.android.data.Settings

/** Lock screen rows reusable inside a connected card or standalone Section. */
@Composable
fun LockScreenRows(
    lockOnOverride: Boolean? = null,
    onLockChange: ((Boolean) -> Unit)? = null,
) {
    val context = LocalContext.current
    val settings = remember { Settings(context) }
    var localOn by remember { mutableStateOf(settings.lockScreenUse) }
    val on = lockOnOverride ?: localOn
    fun canCall() = ContextCompat.checkSelfPermission(context, Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED
    var calls by remember { mutableStateOf(canCall()) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { calls = it }
    SwitchRow(
        "Use on lock screen",
        "Allows time, weather, alarms, music, general questions & voice-confirmed calls while locked. Private data stays locked.",
        on,
    ) { checked ->
        if (onLockChange != null) {
            onLockChange(checked)
        } else {
            localOn = checked
            settings.lockScreenUse = checked
        }
    }
    SettingDivider()
    InfoRow(
        "Lock screen calling",
        if (calls) "Allowed. Voice-confirmed calls can start while locked." else "Needs Phone permission so confirmed calls can dial when locked.",
    ) {
        if (!calls) TextButton(onClick = { ask.launch(Manifest.permission.CALL_PHONE) }) { Text("Allow") }
    }
}

@Composable
fun LockScreenSection() {
    Section("Lock screen") {
        LockScreenRows()
    }
}
