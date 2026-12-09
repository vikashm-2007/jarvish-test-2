package app.shilex.android.tools

import android.Manifest
import android.content.Intent
import app.shilex.android.camera.CameraVisionActivity
import app.shilex.android.camera.VisionMode
import org.json.JSONObject

/** Voice and Gemini tools for Feature 1: Camera Vision (CameraX + ML Kit + existing AI backend). */
object CameraTools {
    fun all(): List<PhoneTool> = listOf(CameraOpen, CameraScanQr, CameraAnalyze)

    private object CameraOpen : PhoneTool {
        override val name = "camera_open"

        override fun declaration() = Schema.function(
            name,
            "Opens JARVIS Camera Vision for live preview, photo capture, AI image analysis, OCR text reading, object recognition, or QR/barcode scanning.",
            Schema.string(
                "mode",
                "Vision mode to open in.",
                choices = listOf("ai", "ocr", "objects", "qr"),
            ),
            Schema.string("prompt", "Optional question about what the camera sees."),
        )

        override suspend fun run(args: JSONObject, host: ToolHost): JSONObject {
            if (!host.hasPermission(Manifest.permission.CAMERA)) {
                host.requestPermission(Manifest.permission.CAMERA)
                return Results.needsPermission("Camera")
            }
            val mode = parseMode(args.text("mode"))
            val prompt = args.text("prompt")
            val intent = buildIntent(host, mode, prompt)
            return host.openApp(
                intent = intent,
                label = "Camera Vision",
                done = "Opened Camera Vision in ${mode.title} mode.",
            )
        }
    }

    private object CameraScanQr : PhoneTool {
        override val name = "camera_scan_qr"

        override fun declaration() = Schema.function(
            name,
            "Opens JARVIS Camera Vision directly in live QR code and barcode scanning mode.",
        )

        override suspend fun run(args: JSONObject, host: ToolHost): JSONObject {
            if (!host.hasPermission(Manifest.permission.CAMERA)) {
                host.requestPermission(Manifest.permission.CAMERA)
                return Results.needsPermission("Camera")
            }
            val intent = buildIntent(host, VisionMode.QR_BARCODE, "")
            return host.openApp(
                intent = intent,
                label = "QR Scanner",
                done = "Opened the QR and barcode scanner. Point the camera at a code.",
            )
        }
    }

    private object CameraAnalyze : PhoneTool {
        override val name = "camera_analyze"

        override fun declaration() = Schema.function(
            name,
            "Opens Camera Vision to capture and analyze what is in front of the camera using AI Vision, OCR text recognition, or object detection.",
            Schema.string("question", "What the user wants to know about the photo or scene.", required = true),
            Schema.string("mode", "Analysis mode.", choices = listOf("ai", "ocr", "objects")),
        )

        override suspend fun run(args: JSONObject, host: ToolHost): JSONObject {
            if (!host.hasPermission(Manifest.permission.CAMERA)) {
                host.requestPermission(Manifest.permission.CAMERA)
                return Results.needsPermission("Camera")
            }
            val question = args.text("question")
            val mode = when (args.text("mode").lowercase()) {
                "ocr" -> VisionMode.OCR_TEXT
                "objects" -> VisionMode.OBJECT_DETECT
                else -> VisionMode.AI_ANALYZE
            }
            val intent = buildIntent(host, mode, question)
            return host.openApp(
                intent = intent,
                label = "Camera Vision",
                done = "Opened Camera Vision. Tap Capture & Analyze when the scene is in frame.",
            )
        }
    }

    private fun parseMode(raw: String): VisionMode = when (raw.trim().lowercase()) {
        "ocr", "text" -> VisionMode.OCR_TEXT
        "objects", "object" -> VisionMode.OBJECT_DETECT
        "qr", "barcode" -> VisionMode.QR_BARCODE
        else -> VisionMode.AI_ANALYZE
    }

    private fun buildIntent(host: ToolHost, mode: VisionMode, prompt: String): Intent =
        Intent(host.context, CameraVisionActivity::class.java).apply {
            putExtra(CameraVisionActivity.EXTRA_MODE, mode.name)
            if (prompt.isNotBlank()) putExtra(CameraVisionActivity.EXTRA_PROMPT, prompt)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
}
