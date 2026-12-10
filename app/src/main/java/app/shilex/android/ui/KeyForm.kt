package app.shilex.android.ui

import android.content.ClipboardManager
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.Brush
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

    val statusLabel = when {
        checking -> "Verifying Connection…"
        verified -> "Connected & Encrypted"
        problem != null -> "Connection Failed"
        key.isNotBlank() -> "Key Entered · Ready to Test"
        else -> "Not Configured"
    }
    val statusColor = when {
        checking -> Color(0xFFFFB454)
        verified -> Color(0xFF34D399)
        problem != null -> Color(0xFFFF6B6B)
        key.isNotBlank() -> Color(0xFF4CD3EE)
        else -> Color(0xFF8E9AAE)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF131B29), Color(0xFF0E1420)),
                ),
                RoundedCornerShape(20.dp),
            )
            .border(1.dp, statusColor.copy(alpha = 0.35f), RoundedCornerShape(20.dp))
            .padding(18.dp),
    ) {
        // Header + live connection status indicator pill
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .background(Color(0xFF4CD3EE).copy(alpha = 0.14f), RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Filled.Lock,
                        contentDescription = null,
                        tint = Color(0xFF4CD3EE),
                        modifier = Modifier.size(18.dp),
                    )
                }
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(
                        text = "AI Neural Core Key",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color(0xFFE7ECF3),
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "AES-256 Android Keystore Vault",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF8E9AAE),
                    )
                }
            }
            Row(
                modifier = Modifier
                    .background(statusColor.copy(alpha = 0.14f), RoundedCornerShape(50))
                    .border(1.dp, statusColor.copy(alpha = 0.4f), RoundedCornerShape(50))
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .background(statusColor, CircleShape),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = statusLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = statusColor,
                )
            }
        }

        Spacer(Modifier.height(14.dp))

        // API Key Input Field
        OutlinedTextField(
            value = key,
            onValueChange = {
                key = it
                problem = null
                verified = false
            },
            label = { Text("Gemini API key (AIza…)") },
            placeholder = { Text("Paste your Google AI Studio API key") },
            singleLine = true,
            visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            trailingIcon = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(
                        onClick = { showKey = !showKey },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                    ) {
                        Text(
                            if (showKey) "Hide" else "Show",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color(0xFF4CD3EE),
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
                                tint = Color(0xFF8E9AAE),
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
            },
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Color(0xFF4CD3EE),
                unfocusedBorderColor = Color(0xFF2A3445),
                focusedLabelColor = Color(0xFF4CD3EE),
                unfocusedLabelColor = Color(0xFF8E9AAE),
                cursorColor = Color(0xFF4CD3EE),
                focusedTextColor = Color(0xFFE7ECF3),
                unfocusedTextColor = Color(0xFFE7ECF3),
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("gemini_api_key_input"),
        )

        Spacer(Modifier.height(10.dp))

        // Action row: Paste API key button + Get a key at Google AI Studio button
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FilledTonalButton(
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
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = Color(0xFF1A2536),
                    contentColor = Color(0xFF4CD3EE),
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(44.dp)
                    .testTag("paste_api_key_button"),
            ) {
                Text("Paste API Key", style = MaterialTheme.typography.labelLarge)
            }

            OutlinedButton(
                onClick = {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(KEY_PAGE)))
                },
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFE7ECF3)),
                modifier = Modifier
                    .weight(1f)
                    .height(44.dp)
                    .testTag("get_api_key_button"),
            ) {
                Text("Get Key in Studio", style = MaterialTheme.typography.labelLarge)
            }
        }

        // Error or Verified status banner
        problem?.let { err ->
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFFFF6B6B).copy(alpha = 0.12f), RoundedCornerShape(12.dp))
                    .border(1.dp, Color(0xFFFF6B6B).copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Filled.Info,
                    contentDescription = null,
                    tint = Color(0xFFFF8A80),
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = err,
                    color = Color(0xFFFF8A80),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }

        if (verified && problem == null) {
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF34D399).copy(alpha = 0.12f), RoundedCornerShape(12.dp))
                    .border(1.dp, Color(0xFF34D399).copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = null,
                    tint = Color(0xFF34D399),
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Connection verified with Google Gemini and encrypted in your Keystore.",
                    color = Color(0xFF34D399),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }

        Spacer(Modifier.height(14.dp))

        // Test Connection & Save button (connected to original onSave action)
        Button(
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
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFF4CD3EE),
                contentColor = Color(0xFF00222B),
                disabledContainerColor = Color(0xFF1F2A3C),
                disabledContentColor = Color(0xFF647287),
            ),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("test_connection_save_button"),
        ) {
            if (checking) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = Color(0xFF00222B),
                )
                Spacer(Modifier.width(10.dp))
                Text("Testing Connection with Google…", fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
            } else {
                Text("Test Connection & Save Key", fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
            }
        }

        Spacer(Modifier.height(14.dp))

        // Setup instructions box
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF0A0E15).copy(alpha = 0.7f), RoundedCornerShape(14.dp))
                .border(1.dp, Color(0xFF1F2836), RoundedCornerShape(14.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = "QUICK SETUP INSTRUCTIONS",
                style = MaterialTheme.typography.labelMedium,
                color = Color(0xFF4CD3EE),
                fontWeight = FontWeight.SemiBold,
            )
            InstructionLine("1", "Tap \"Get Key in Studio\" to open Google AI Studio (aistudio.google.com/apikey).")
            InstructionLine("2", "Create a free Gemini API key and copy it to your clipboard.")
            InstructionLine("3", "Tap \"Paste API Key\" above, then \"Test Connection & Save Key\".")
            Text(
                text = "Your key stays encrypted on this device only. Offline voice commands and local phone control work even without a key.",
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFF8E9AAE),
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}

@Composable
private fun InstructionLine(number: String, text: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            modifier = Modifier
                .padding(top = 2.dp)
                .size(18.dp)
                .background(Color(0xFF4CD3EE).copy(alpha = 0.16f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = number,
                style = MaterialTheme.typography.labelMedium,
                color = Color(0xFF4CD3EE),
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
            )
        }
        Spacer(Modifier.width(8.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = Color(0xFFC5D0E0),
        )
    }
}

private const val KEY_PAGE = "https://aistudio.google.com/apikey"
