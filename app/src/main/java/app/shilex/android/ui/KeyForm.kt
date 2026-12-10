package app.shilex.android.ui

import android.content.ClipboardManager
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

/** The user's own Gemini key, checked with Google before it's saved. */
@Composable
fun KeyForm(onSave: suspend (String) -> String?) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var key by remember { mutableStateOf("") }
    var checking by remember { mutableStateOf(false) }
    var problem by remember { mutableStateOf<String?>(null) }
    var verified by remember { mutableStateOf(false) }
    var showKey by remember { mutableStateOf(false) }
    var showGuide by remember { mutableStateOf(false) }

    val statusLabel = when {
        checking -> "TESTING"
        verified -> "VERIFIED"
        problem != null -> "FAILED"
        key.isNotBlank() -> "READY"
        else -> "NOT SET"
    }
    val statusColor = when {
        checking -> HudPalette.Amber
        verified -> HudPalette.Emerald
        problem != null -> HudPalette.Coral
        key.isNotBlank() -> HudPalette.Cyan
        else -> HudPalette.TextMuted
    }

    HudGlassCard(
        accent = statusColor,
        highlighted = key.isNotBlank() || verified || problem != null,
        cornerRadius = 22.dp,
        contentPadding = PaddingValues(18.dp),
    ) {
        // Header row: clean title + concise mono status pill (zero collisions)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f),
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .background(HudPalette.Cyan.copy(alpha = 0.12f), RoundedCornerShape(11.dp))
                        .border(1.dp, HudPalette.Cyan.copy(alpha = 0.28f), RoundedCornerShape(11.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Filled.Lock,
                        contentDescription = null,
                        tint = HudPalette.Cyan,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Spacer(Modifier.width(11.dp))
                Column {
                    Text(
                        text = "Gemini API Key",
                        style = MaterialTheme.typography.titleMedium,
                        color = HudPalette.TextPrimary,
                    )
                    Text(
                        text = "Encrypted in Android Keystore",
                        style = MaterialTheme.typography.bodySmall,
                        color = HudPalette.TextMuted,
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            HudStatusBadge(text = statusLabel, color = statusColor)
        }

        Spacer(Modifier.height(16.dp))

        // Sleek recessed API Key input
        OutlinedTextField(
            value = key,
            onValueChange = {
                key = it
                problem = null
                verified = false
            },
            placeholder = {
                Text(
                    "AIzaSy… paste your key here",
                    style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFont),
                    color = HudPalette.TextMuted,
                )
            },
            textStyle = MaterialTheme.typography.bodyMedium.copy(
                fontFamily = JetBrainsMonoFont,
                color = HudPalette.TextPrimary,
            ),
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            trailingIcon = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(end = 4.dp),
                ) {
                    TextButton(
                        onClick = { showKey = !showKey },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                    ) {
                        Text(
                            text = if (showKey) "HIDE" else "SHOW",
                            style = MaterialTheme.typography.labelMedium,
                            color = HudPalette.Cyan,
                        )
                    }
                    if (key.isNotEmpty()) {
                        IconButton(
                            onClick = {
                                key = ""
                                problem = null
                                verified = false
                            },
                            modifier = Modifier.size(32.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Clear key",
                                tint = HudPalette.TextSecondary,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
            },
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = HudPalette.InputRecessed,
                unfocusedContainerColor = HudPalette.InputRecessed,
                focusedBorderColor = HudPalette.Cyan.copy(alpha = 0.85f),
                unfocusedBorderColor = HudPalette.HairlineBright.copy(alpha = 0.7f),
                cursorColor = HudPalette.Cyan,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("gemini_api_key_input"),
        )

        Spacer(Modifier.height(10.dp))

        // Crisp 2-button utility bar: Paste Key | Get Free Key
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            UtilityChipButton(
                label = "Paste Key",
                icon = PasteGlyph,
                accent = HudPalette.Cyan,
                modifier = Modifier
                    .weight(1f)
                    .testTag("paste_api_key_button"),
                onClick = {
                    val clipboard = context.getSystemService(ClipboardManager::class.java)
                    val clipText = clipboard?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString()?.trim().orEmpty()
                    if (clipText.isNotEmpty()) {
                        key = clipText
                        problem = null
                        verified = false
                    } else {
                        problem = "Clipboard is empty. Copy your API key first."
                    }
                },
            )
            UtilityChipButton(
                label = "Get Free Key",
                icon = OpenLinkGlyph,
                accent = HudPalette.TextPrimary,
                modifier = Modifier
                    .weight(1f)
                    .testTag("get_api_key_button"),
                onClick = {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(KEY_PAGE)))
                },
            )
        }

        // Inline feedback banner (error or verified)
        problem?.let { err ->
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(HudPalette.Coral.copy(alpha = 0.11f), RoundedCornerShape(12.dp))
                    .border(1.dp, HudPalette.Coral.copy(alpha = 0.32f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Filled.Info,
                    contentDescription = null,
                    tint = HudPalette.Coral,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = err,
                    color = HudPalette.Coral,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }

        if (verified && problem == null) {
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(HudPalette.Emerald.copy(alpha = 0.11f), RoundedCornerShape(12.dp))
                    .border(1.dp, HudPalette.Emerald.copy(alpha = 0.34f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = null,
                    tint = HudPalette.Emerald,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Verified with Google Gemini & locked in Keystore.",
                    color = HudPalette.Emerald,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }

        Spacer(Modifier.height(14.dp))

        // Glowing Primary Action: Test Connection & Save Key
        HudPrimaryButton(
            enabled = !checking && key.isNotBlank(),
            onClick = {
                checking = true
                problem = null
                scope.launch {
                    val result = onSave(key.trim())
                    problem = result
                    verified = result == null
                    checking = false
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("test_connection_save_button"),
        ) {
            if (checking) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = Color(0xFF001F29),
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = "Verifying with Google…",
                    style = MaterialTheme.typography.labelLarge,
                    color = Color(0xFF001F29),
                    fontWeight = FontWeight.Bold,
                )
            } else {
                Text(
                    text = "Test Connection & Save",
                    style = MaterialTheme.typography.labelLarge,
                    color = if (key.isNotBlank()) Color(0xFF001F29) else HudPalette.TextMuted,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        // Sleek collapsible setup guide (keeps Page 1 airy & uncluttered)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(13.dp))
                .background(HudPalette.InputRecessed.copy(alpha = 0.72f))
                .border(1.dp, HudPalette.Hairline, RoundedCornerShape(13.dp)),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showGuide = !showGuide }
                    .padding(horizontal = 13.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "How to get a free Gemini API key",
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                    color = HudPalette.TextSecondary,
                )
                Icon(
                    imageVector = if (showGuide) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                    contentDescription = if (showGuide) "Hide instructions" else "Show instructions",
                    tint = HudPalette.Cyan,
                    modifier = Modifier.size(18.dp),
                )
            }
            AnimatedVisibility(visible = showGuide) {
                Column(
                    modifier = Modifier.padding(start = 13.dp, end = 13.dp, bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    GuideStep("1", "Tap Get Free Key to open Google AI Studio.")
                    GuideStep("2", "Create a free API key and copy it.")
                    GuideStep("3", "Return here, tap Paste Key, then Test Connection & Save.")
                }
            }
        }
    }
}

@Composable
private fun UtilityChipButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier = modifier
            .height(44.dp)
            .clip(shape)
            .background(HudPalette.GlassElevated.copy(alpha = 0.9f), shape)
            .border(1.dp, HudPalette.HairlineBright.copy(alpha = 0.65f), shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(15.dp),
        )
        Spacer(Modifier.width(7.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
            color = accent,
            maxLines = 1,
        )
    }
}

@Composable
private fun GuideStep(number: String, text: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(18.dp)
                .background(HudPalette.Cyan.copy(alpha = 0.14f), CircleShape)
                .border(1.dp, HudPalette.Cyan.copy(alpha = 0.35f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = number,
                style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                color = HudPalette.Cyan,
            )
        }
        Spacer(Modifier.width(9.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = HudPalette.TextSecondary,
        )
    }
}

private const val KEY_PAGE = "https://aistudio.google.com/apikey"
