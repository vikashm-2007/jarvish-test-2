package app.shilex.android.camera

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import app.shilex.android.Branding
import app.shilex.android.local.ActivityLog
import app.shilex.android.local.LocalTurn
import app.shilex.android.ui.Accent
import app.shilex.android.ui.Muted
import app.shilex.android.ui.ShilexTheme
import kotlinx.coroutines.launch

/**
 * Dedicated host activity for Camera Vision so it integrates seamlessly with JARVIS
 * voice commands and tools without altering [app.shilex.android.MainActivity].
 */
class CameraVisionActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val initialMode = runCatching {
            VisionMode.valueOf(intent.getStringExtra(EXTRA_MODE).orEmpty())
        }.getOrDefault(VisionMode.AI_ANALYZE)
        val initialPrompt = intent.getStringExtra(EXTRA_PROMPT).orEmpty()
        val autoCapture = intent.getBooleanExtra(EXTRA_AUTO_CAPTURE, false)

        setContent {
            ShilexTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background,
                    contentColor = MaterialTheme.colorScheme.onBackground,
                ) {
                    CameraVisionScreen(
                        initialMode = initialMode,
                        initialPrompt = initialPrompt,
                        autoCapture = autoCapture,
                        onClose = { finish() },
                    )
                }
            }
        }
    }

    companion object {
        const val EXTRA_MODE = "vision_mode"
        const val EXTRA_PROMPT = "vision_prompt"
        const val EXTRA_AUTO_CAPTURE = "vision_auto_capture"

        fun intent(
            context: Context,
            mode: VisionMode = VisionMode.AI_ANALYZE,
            prompt: String = "",
            autoCapture: Boolean = false,
        ): Intent = Intent(context, CameraVisionActivity::class.java)
            .putExtra(EXTRA_MODE, mode.name)
            .putExtra(EXTRA_PROMPT, prompt)
            .putExtra(EXTRA_AUTO_CAPTURE, autoCapture)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
}

/** Jetpack Compose Camera Vision screen with live preview, lens toggle, ML Kit and AI analysis. */
@Composable
fun CameraVisionScreen(
    initialMode: VisionMode = VisionMode.AI_ANALYZE,
    initialPrompt: String = "",
    autoCapture: Boolean = false,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val manager = remember { CameraVisionManager(context) }

    var hasPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED,
        )
    }
    var useFrontCamera by remember { mutableStateOf(false) }
    var mode by remember { mutableStateOf(initialMode) }
    var busy by remember { mutableStateOf(false) }
    var cameraError by remember { mutableStateOf<String?>(null) }
    var result by remember { mutableStateOf<VisionResult?>(null) }
    var liveCodes by remember { mutableStateOf<List<ScannedCode>>(emptyList()) }
    var previewView by remember { mutableStateOf<PreviewView?>(null) }
    var didAutoCapture by remember { mutableStateOf(false) }

    val askCamera = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasPermission = granted
        if (!granted) cameraError = "Camera permission is required to use Camera Vision."
    }

    DisposableEffect(Unit) {
        onDispose { manager.close() }
    }

    LaunchedEffect(Unit) {
        if (!hasPermission) askCamera.launch(Manifest.permission.CAMERA)
    }

    LaunchedEffect(hasPermission, useFrontCamera, mode, previewView) {
        val view = previewView ?: return@LaunchedEffect
        if (!hasPermission) return@LaunchedEffect
        cameraError = null
        val liveQr = mode == VisionMode.QR_BARCODE
        if (!liveQr) liveCodes = emptyList()
        manager.bindCamera(
            lifecycleOwner = lifecycleOwner,
            previewView = view,
            useFrontCamera = useFrontCamera,
            enableLiveQr = liveQr,
            onLiveCodes = { codes ->
                liveCodes = codes
                if (result == null || result?.mode == VisionMode.QR_BARCODE) {
                    val first = codes.firstOrNull()
                    if (first != null) {
                        result = VisionResult(
                            mode = VisionMode.QR_BARCODE,
                            summary = first.rawValue,
                            details = codes.map { "${it.formatLabel} (${it.valueTypeLabel}): ${it.rawValue}" },
                        )
                    }
                }
            },
            onError = { cameraError = it },
        )
    }

    val runCapture: () -> Unit = {
        if (!busy && hasPermission) {
            busy = true
            cameraError = null
            scope.launch {
                val captured = manager.captureBitmap()
                val analyzed = captured.fold(
                    onSuccess = { bmp -> manager.analyze(bmp, mode, initialPrompt) },
                    onFailure = { err ->
                        VisionResult(mode, "", error = "Could not capture photo: ${err.message ?: "unknown error"}")
                    },
                )
                result = analyzed
                busy = false
                val spoken = analyzed.error ?: analyzed.summary
                if (spoken.isNotBlank()) {
                    ActivityLog.add(ActivityLog.Entry("Camera: ${mode.title}", spoken.take(120), local = mode != VisionMode.AI_ANALYZE))
                }
            }
        }
    }

    LaunchedEffect(autoCapture, hasPermission, previewView) {
        if (autoCapture && !didAutoCapture && hasPermission && previewView != null) {
            didAutoCapture = true
            kotlinx.coroutines.delay(900L)
            runCapture()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column {
                Text("${Branding.ASSISTANT_NAME} Vision", style = MaterialTheme.typography.titleLarge)
                Text(
                    if (useFrontCamera) "Front camera" else "Back camera",
                    style = MaterialTheme.typography.bodySmall,
                    color = Muted,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { useFrontCamera = !useFrontCamera },
                    enabled = hasPermission,
                    modifier = Modifier.testTag("camera_switch_button"),
                ) { Text("Flip") }
                TextButton(
                    onClick = onClose,
                    modifier = Modifier.testTag("camera_close_button"),
                ) { Text("Close") }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            VisionMode.entries.forEach { m ->
                FilterChip(
                    selected = mode == m,
                    onClick = {
                        mode = m
                        result = null
                    },
                    label = { Text(m.title) },
                    modifier = Modifier.testTag("vision_mode_${m.name.lowercase()}"),
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(20.dp)),
            contentAlignment = Alignment.Center,
        ) {
            if (!hasPermission) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(24.dp),
                ) {
                    Text(
                        "Allow Camera permission to preview, scan QR/barcodes, read text, and analyze photos.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Muted,
                    )
                    Button(
                        onClick = { askCamera.launch(Manifest.permission.CAMERA) },
                        modifier = Modifier.testTag("camera_grant_permission_button"),
                    ) { Text("Allow Camera") }
                }
            } else {
                AndroidView(
                    factory = { ctx ->
                        PreviewView(ctx).apply {
                            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                            previewView = this
                        }
                    },
                    modifier = Modifier.fillMaxSize(),
                )
                if (busy) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.45f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(color = Accent)
                    }
                }
            }
        }

        cameraError?.let { err ->
            Text(err, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }

        result?.let { res ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceContainer, RoundedCornerShape(16.dp))
                    .padding(14.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    res.mode.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = Accent,
                )
                Text(
                    res.error ?: res.summary,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (res.error != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                )
                if (res.details.isNotEmpty() && res.error == null) {
                    res.details.take(5).forEach { line ->
                        Text("• $line", style = MaterialTheme.typography.bodySmall, color = Muted)
                    }
                }
                if (res.error == null && res.summary.isNotBlank()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = {
                            val cb = context.getSystemService(ClipboardManager::class.java)
                            cb?.setPrimaryClip(ClipData.newPlainText("JARVIS Vision", res.summary))
                        }) { Text("Copy") }
                        TextButton(onClick = {
                            LocalTurn.get(context).speak(res.summary.take(300))
                        }) { Text("Speak") }
                    }
                }
            }
        }

        if (mode == VisionMode.QR_BARCODE && liveCodes.isEmpty() && hasPermission) {
            Text(
                "Point the camera at any QR code or barcode for live scanning, or tap Scan.",
                style = MaterialTheme.typography.bodySmall,
                color = Muted,
            )
        }

        Button(
            onClick = runCapture,
            enabled = hasPermission && !busy,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("camera_capture_button"),
        ) {
            Text(
                when {
                    busy -> "Analyzing…"
                    mode == VisionMode.AI_ANALYZE -> "Capture & Analyze"
                    mode == VisionMode.OCR_TEXT -> "Capture & Read Text"
                    mode == VisionMode.OBJECT_DETECT -> "Identify Objects"
                    else -> "Scan QR / Barcode"
                },
            )
        }
    }
}
