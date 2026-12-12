package app.shilex.android.ui

import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import app.shilex.android.data.Settings
import app.shilex.android.learn.RoutineKeys
import app.shilex.android.learn.Routines
import app.shilex.android.local.RoutineTalk

/** Settings → Memory & Personalization: learn routines, pause/enable, and forget saved shortcuts. */
@Composable
fun RoutinesRows() {
    val context = LocalContext.current
    val settings = remember { Settings(context) }
    val book = remember { Routines.get(context) }
    var learning by remember { mutableStateOf(settings.routinesLearning) }
    var on by remember { mutableStateOf(settings.routinesOn) }
    fun summary(): String {
        val r = book.routines().map { RoutineTalk.describe(it.app, it.action) }
        val p = book.aliases().map { "\"${it.key}\" = ${RoutineKeys.describe(it.value)}" }
        return (r + p).joinToString("; ").ifEmpty { "Nothing learned yet." }
    }
    var known by remember { mutableStateOf(summary()) }
    SwitchRow(
        "Learn my routines",
        "Spots command sequences on this phone and suggests shortcuts (asks before running).",
        learning,
    ) {
        learning = it
        settings.routinesLearning = it
    }
    SettingDivider()
    SwitchRow(
        "Use saved routines & phrases",
        "Pause your custom shortcuts anytime without deleting them.",
        on,
    ) {
        on = it
        settings.routinesOn = it
    }
    SettingDivider()
    InfoRow("Learned routines & phrases", known) {
        TextButton(onClick = {
            book.forgetAll()
            known = summary()
        }) { Text("Forget") }
    }
}
