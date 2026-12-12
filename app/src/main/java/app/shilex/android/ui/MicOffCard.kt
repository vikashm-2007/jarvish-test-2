package app.shilex.android.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.shilex.android.Branding
import app.shilex.android.assistant.VoiceService
import app.shilex.android.data.Settings
import app.shilex.android.wake.WakeEngine
import app.shilex.android.wake.WakePhrase

/**
 * After "Microphone off" nothing of JARVIS records, and voice can't turn it back on. This large
 * button (also reachable with Android's own Voice Access or Switch Access) is the way back.
 */
@Composable
fun MicOffCard() {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    var settings by remember { mutableStateOf(Settings(context)) }
    if (!WakeEngine.available(context) || settings.handsFree || settings.wakeWord) return

    val dark = isSystemInDarkTheme()
    val shape = RoundedCornerShape(22.dp)
    val cardBg = if (dark) Color(0xBC181624) else Color(0xF2FFFDF9)
    val warnColor = Warning
    val borderBrush = if (dark) {
        Brush.linearGradient(
            listOf(
                warnColor.copy(alpha = 0.45f),
                Color(0xFFB399FF).copy(alpha = 0.24f),
                Color.White.copy(alpha = 0.08f),
            ),
        )
    } else {
        Brush.linearGradient(
            listOf(
                Color.White,
                warnColor.copy(alpha = 0.30f),
                MaterialTheme.colorScheme.outlineVariant,
            ),
        )
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp)
            .clip(shape)
            .background(cardBg, shape)
            .drawBehind {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(warnColor.copy(alpha = if (dark) 0.16f else 0.09f), Color.Transparent),
                        center = Offset(size.width * 0.15f, 0f),
                        radius = size.width * 0.72f,
                    ),
                    center = Offset(size.width * 0.15f, 0f),
                    radius = size.width * 0.72f,
                )
            }
            .border(1.dp, borderBrush, shape)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .background(
                        Brush.linearGradient(listOf(warnColor.copy(alpha = 0.28f), warnColor.copy(alpha = 0.10f))),
                        RoundedCornerShape(12.dp),
                    )
                    .border(0.8.dp, warnColor.copy(alpha = 0.40f), RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = MicIcon,
                    contentDescription = null,
                    tint = warnColor,
                    modifier = Modifier.size(20.dp),
                )
            }
            Column(Modifier.weight(1f)) {
                Text(
                    "Microphone is off",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                )
                Text(
                    "${Branding.ASSISTANT_NAME} isn't listening for \"${WakePhrase.PHRASE}\".",
                    style = MaterialTheme.typography.bodySmall,
                    color = Muted,
                )
            }
        }
        Button(
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                settings.handsFree = true
                VoiceService.start(context)
                settings = Settings(context)
            },
            shape = RoundedCornerShape(50),
            colors = ButtonDefaults.buttonColors(
                containerColor = Accent,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 50.dp)
                .testTag("mic_turn_on_button"),
        ) {
            Text("Turn listening on", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold))
        }
    }
}
