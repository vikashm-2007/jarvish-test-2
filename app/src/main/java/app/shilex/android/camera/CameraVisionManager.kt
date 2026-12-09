package app.shilex.android.camera

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.util.Base64
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import app.shilex.android.Diag
import app.shilex.android.data.KeyVault
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.label.ImageLabeling
import com.google.mlkit.vision.label.defaults.ImageLabelerOptions
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume

/** Supported camera vision analysis modes. */
enum class VisionMode(val title: String) {
    AI_ANALYZE("AI Vision"),
    OCR_TEXT("Text (OCR)"),
    OBJECT_DETECT("Objects"),
    QR_BARCODE("QR / Barcode"),
}

/** Result returned from any Camera Vision analysis operation. */
data class VisionResult(
    val mode: VisionMode,
    val summary: String,
    val details: List<String> = emptyList(),
    val error: String? = null,
)

/**
 * Manages CameraX lifecycle, lens switching, photo capture, on-device ML Kit analysis
 * (OCR text, image labeling / object recognition, QR & barcode scanning), and AI image
 * understanding using JARVIS's existing Gemini API key in [KeyVault].
 *
 * Camera is activated strictly on-demand while [CameraVisionScreen] is in the foreground.
 */
class CameraVisionManager(private val context: Context) : AutoCloseable {
    private val appContext = context.applicationContext
    private val cameraExecutor: ExecutorService = Executors.newSingleThreadExecutor { Thread(it, "jarvis-camera") }
    private val qrScanner = QrScanner()
    private val textRecognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    private val imageLabeler = ImageLabeling.getClient(
        ImageLabelerOptions.Builder().setConfidenceThreshold(0.55f).build(),
    )
    private val http = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(35, TimeUnit.SECONDS)
        .build()

    private var cameraProvider: ProcessCameraProvider? = null
    private var imageCapture: ImageCapture? = null
    private var imageAnalysis: ImageAnalysis? = null

    fun hasCameraPermission(): Boolean =
        ContextCompat.checkSelfPermission(appContext, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED

    /**
     * Binds CameraX [Preview], [ImageCapture], and optional live QR [ImageAnalysis]
     * to [lifecycleOwner] using front or back lens.
     */
    fun bindCamera(
        lifecycleOwner: LifecycleOwner,
        previewView: PreviewView,
        useFrontCamera: Boolean,
        enableLiveQr: Boolean,
        onLiveCodes: (List<ScannedCode>) -> Unit,
        onError: (String) -> Unit,
    ) {
        if (!hasCameraPermission()) {
            onError("Camera permission is required.")
            return
        }
        val future = ProcessCameraProvider.getInstance(appContext)
        future.addListener(
            {
                runCatching {
                    val provider = future.get()
                    cameraProvider = provider
                    val desired = if (useFrontCamera) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA
                    val selector = when {
                        provider.hasCamera(desired) -> desired
                        provider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA) -> CameraSelector.DEFAULT_BACK_CAMERA
                        provider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA) -> CameraSelector.DEFAULT_FRONT_CAMERA
                        else -> throw IllegalStateException("No camera available on this device.")
                    }

                    val preview = Preview.Builder().build().also {
                        it.surfaceProvider = previewView.surfaceProvider
                    }
                    val capture = ImageCapture.Builder()
                        .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                        .build()
                    imageCapture = capture

                    provider.unbindAll()
                    if (enableLiveQr) {
                        val analysis = ImageAnalysis.Builder()
                            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                            .build()
                        analysis.setAnalyzer(cameraExecutor, qrScanner.createAnalyzer(onLiveCodes))
                        imageAnalysis = analysis
                        provider.bindToLifecycle(lifecycleOwner, selector, preview, capture, analysis)
                    } else {
                        imageAnalysis = null
                        provider.bindToLifecycle(lifecycleOwner, selector, preview, capture)
                    }
                    Diag.i("camera: bound (front=$useFrontCamera, liveQr=$enableLiveQr)")
                }.onFailure { err ->
                    Diag.w("camera: bind failed (${err.javaClass.simpleName})")
                    onError("Could not start camera: ${err.message ?: err.javaClass.simpleName}")
                }
            },
            ContextCompat.getMainExecutor(appContext),
        )
    }

    /** Captures a single photo in memory and returns it as a properly rotated [Bitmap]. */
    suspend fun captureBitmap(): Result<Bitmap> = suspendCancellableCoroutine { cont ->
        val capture = imageCapture
        if (capture == null) {
            cont.resume(Result.failure(IllegalStateException("Camera is not ready yet.")))
            return@suspendCancellableCoroutine
        }
        capture.takePicture(
            cameraExecutor,
            object : ImageCapture.OnImageCapturedCallback() {
                override fun onCaptureSuccess(image: ImageProxy) {
                    val result = runCatching { imageProxyToBitmap(image) }
                    image.close()
                    if (cont.isActive) cont.resume(result)
                }

                override fun onError(exception: ImageCaptureException) {
                    Diag.w("camera: capture failed (${exception.imageCaptureError})")
                    if (cont.isActive) cont.resume(Result.failure(exception))
                }
            },
        )
    }

    /** Runs the selected [mode] on [bitmap] with an optional custom prompt for AI analysis. */
    suspend fun analyze(bitmap: Bitmap, mode: VisionMode, prompt: String = ""): VisionResult = when (mode) {
        VisionMode.OCR_TEXT -> recognizeText(bitmap)
        VisionMode.OBJECT_DETECT -> recognizeObjects(bitmap)
        VisionMode.QR_BARCODE -> scanCodes(bitmap)
        VisionMode.AI_ANALYZE -> analyzeWithGemini(bitmap, prompt)
    }

    /** Extracts text from [bitmap] on-device using ML Kit Text Recognition (OCR). */
    suspend fun recognizeText(bitmap: Bitmap): VisionResult = suspendCancellableCoroutine { cont ->
        val input = InputImage.fromBitmap(bitmap, 0)
        textRecognizer.process(input)
            .addOnSuccessListener { result ->
                val text = result.text.trim()
                val blocks = result.textBlocks.map { it.text.trim() }.filter { it.isNotEmpty() }
                val summary = if (text.isEmpty()) "No readable text found in the image." else text
                if (cont.isActive) cont.resume(VisionResult(VisionMode.OCR_TEXT, summary, blocks))
            }
            .addOnFailureListener { err ->
                if (cont.isActive) {
                    cont.resume(VisionResult(VisionMode.OCR_TEXT, "", error = "OCR failed: ${err.message ?: "unknown error"}"))
                }
            }
    }

    /** Detects objects/scenes in [bitmap] on-device using ML Kit Image Labeling. */
    suspend fun recognizeObjects(bitmap: Bitmap): VisionResult = suspendCancellableCoroutine { cont ->
        val input = InputImage.fromBitmap(bitmap, 0)
        imageLabeler.process(input)
            .addOnSuccessListener { labels ->
                val sorted = labels.sortedByDescending { it.confidence }
                if (sorted.isEmpty()) {
                    if (cont.isActive) cont.resume(VisionResult(VisionMode.OBJECT_DETECT, "No clear objects recognized."))
                } else {
                    val details = sorted.take(8).map { "${it.text} (${(it.confidence * 100).toInt()}%)" }
                    val topNames = sorted.take(4).joinToString(", ") { it.text }
                    if (cont.isActive) {
                        cont.resume(VisionResult(VisionMode.OBJECT_DETECT, "Detected: $topNames", details))
                    }
                }
            }
            .addOnFailureListener { err ->
                if (cont.isActive) {
                    cont.resume(VisionResult(VisionMode.OBJECT_DETECT, "", error = "Object recognition failed: ${err.message ?: "unknown error"}"))
                }
            }
    }

    /** Scans QR codes and barcodes from [bitmap] on-device using [QrScanner]. */
    suspend fun scanCodes(bitmap: Bitmap): VisionResult {
        val codes = qrScanner.scanBitmap(bitmap)
        if (codes.isEmpty()) {
            return VisionResult(VisionMode.QR_BARCODE, "No QR code or barcode detected.")
        }
        val details = codes.map { "${it.formatLabel} (${it.valueTypeLabel}): ${it.rawValue}" }
        val summary = if (codes.size == 1) codes.first().rawValue else "Found ${codes.size} codes."
        return VisionResult(VisionMode.QR_BARCODE, summary, details)
    }

    /**
     * Analyzes [bitmap] using JARVIS's existing Gemini API key from [KeyVault].
     * Falls back cleanly to on-device object + OCR summary when no Gemini API key is configured.
     */
    suspend fun analyzeWithGemini(bitmap: Bitmap, customPrompt: String = ""): VisionResult = withContext(Dispatchers.IO) {
        val key = KeyVault(appContext).read(KeyVault.GEMINI_KEY)
        if (key.isNullOrBlank()) {
            val objects = recognizeObjects(bitmap)
            val ocr = recognizeText(bitmap)
            val parts = buildList {
                if (objects.error == null && objects.details.isNotEmpty()) add("Objects: ${objects.details.take(4).joinToString(", ")}")
                if (ocr.error == null && !ocr.summary.startsWith("No readable text")) add("Text: ${ocr.summary.take(180)}")
            }
            val fallback = if (parts.isEmpty()) {
                "No Gemini API key saved. Add a key in Settings for full AI vision analysis."
            } else {
                "On-device summary (add Gemini key for deeper AI analysis):\n" + parts.joinToString("\n")
            }
            return@withContext VisionResult(VisionMode.AI_ANALYZE, fallback, parts)
        }

        val prompt = customPrompt.trim().ifEmpty {
            "Describe what is in this photo clearly in 2 to 4 concise sentences. Mention key objects and any readable text."
        }
        val scaled = scaleDown(bitmap, MAX_IMAGE_SIDE)
        val jpegBytes = ByteArrayOutputStream().use { out ->
            scaled.compress(Bitmap.CompressFormat.JPEG, 82, out)
            out.toByteArray()
        }
        val b64 = Base64.encodeToString(jpegBytes, Base64.NO_WRAP)
        val parts = JSONArray()
            .put(JSONObject().put("text", prompt))
            .put(
                JSONObject().put(
                    "inline_data",
                    JSONObject().put("mime_type", "image/jpeg").put("data", b64),
                ),
            )
        val body = JSONObject()
            .put("contents", JSONArray().put(JSONObject().put("role", "user").put("parts", parts)))
        val request = Request.Builder()
            .url("$GEMINI_ENDPOINT/$GEMINI_VISION_MODEL:generateContent")
            .header("x-goog-api-key", key)
            .post(body.toString().toRequestBody("application/json".toMediaType()))
            .build()

        runCatching {
            http.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext VisionResult(
                        VisionMode.AI_ANALYZE,
                        "",
                        error = "Gemini vision request failed (HTTP ${response.code}).",
                    )
                }
                val raw = response.body?.string().orEmpty()
                val text = extractGeminiText(raw)
                if (text.isBlank()) {
                    VisionResult(VisionMode.AI_ANALYZE, "Gemini returned no description for this image.")
                } else {
                    VisionResult(VisionMode.AI_ANALYZE, text)
                }
            }
        }.getOrElse { err ->
            Diag.w("camera: gemini vision failed (${err.javaClass.simpleName})")
            VisionResult(
                VisionMode.AI_ANALYZE,
                "",
                error = "Could not reach Gemini vision right now. Check internet connection.",
            )
        }
    }

    fun unbind() {
        runCatching { cameraProvider?.unbindAll() }
    }

    override fun close() {
        unbind()
        runCatching { qrScanner.close() }
        runCatching { textRecognizer.close() }
        runCatching { imageLabeler.close() }
        runCatching { cameraExecutor.shutdown() }
    }

    companion object {
        private const val GEMINI_ENDPOINT = "https://generativelanguage.googleapis.com/v1beta/models"
        private const val GEMINI_VISION_MODEL = "gemini-flash-latest"
        private const val MAX_IMAGE_SIDE = 1024

        private fun imageProxyToBitmap(image: ImageProxy): Bitmap {
            val buffer = image.planes[0].buffer
            val bytes = ByteArray(buffer.remaining())
            buffer.get(bytes)
            val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                ?: throw IllegalStateException("Failed to decode captured photo.")
            val degrees = image.imageInfo.rotationDegrees
            if (degrees == 0) return decoded
            val matrix = Matrix().apply { postRotate(degrees.toFloat()) }
            return Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
        }

        private fun scaleDown(bitmap: Bitmap, maxSide: Int): Bitmap {
            val longest = maxOf(bitmap.width, bitmap.height)
            if (longest <= maxSide) return bitmap
            val ratio = maxSide.toFloat() / longest.toFloat()
            return Bitmap.createScaledBitmap(
                bitmap,
                (bitmap.width * ratio).toInt().coerceAtLeast(1),
                (bitmap.height * ratio).toInt().coerceAtLeast(1),
                true,
            )
        }

        /** Pure parser for Gemini generateContent JSON responses; unit-tested. */
        internal fun extractGeminiText(json: String): String = runCatching {
            val candidates = JSONObject(json).optJSONArray("candidates") ?: return ""
            if (candidates.length() == 0) return ""
            val parts = candidates.getJSONObject(0).optJSONObject("content")?.optJSONArray("parts") ?: return ""
            (0 until parts.length())
                .mapNotNull { parts.optJSONObject(it)?.optString("text")?.takeIf(String::isNotBlank) }
                .joinToString("\n")
                .trim()
        }.getOrDefault("")
    }
}
