package app.shilex.android.camera

import android.graphics.Bitmap
import androidx.annotation.OptIn
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.google.mlkit.vision.barcode.BarcodeScanner
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import kotlinx.coroutines.suspendCancellableCoroutine
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.resume

/** Represents a single scanned QR code or barcode. */
data class ScannedCode(
    val rawValue: String,
    val formatLabel: String,
    val valueTypeLabel: String,
)

/**
 * On-device QR code and barcode scanner powered by ML Kit BarcodeScanning.
 * Supports both one-shot bitmap scanning and live CameraX ImageAnalysis frames.
 */
class QrScanner : AutoCloseable {
    private val options = BarcodeScannerOptions.Builder()
        .setBarcodeFormats(Barcode.FORMAT_ALL_FORMATS)
        .build()

    private val scanner: BarcodeScanner = BarcodeScanning.getClient(options)

    /** Scans a captured [bitmap] for QR codes and barcodes. */
    suspend fun scanBitmap(bitmap: Bitmap): List<ScannedCode> = suspendCancellableCoroutine { cont ->
        val image = InputImage.fromBitmap(bitmap, 0)
        scanner.process(image)
            .addOnSuccessListener { list ->
                if (cont.isActive) cont.resume(list.mapNotNull(::toScannedCode))
            }
            .addOnFailureListener {
                if (cont.isActive) cont.resume(emptyList())
            }
    }

    /** Creates a CameraX [ImageAnalysis.Analyzer] that reports detected codes continuously. */
    fun createAnalyzer(onDetected: (List<ScannedCode>) -> Unit): ImageAnalysis.Analyzer =
        FrameAnalyzer(scanner, onDetected)

    override fun close() {
        runCatching { scanner.close() }
    }

    private class FrameAnalyzer(
        private val scanner: BarcodeScanner,
        private val onDetected: (List<ScannedCode>) -> Unit,
    ) : ImageAnalysis.Analyzer {
        private val busy = AtomicBoolean(false)

        @OptIn(ExperimentalGetImage::class)
        override fun analyze(imageProxy: ImageProxy) {
            val mediaImage = imageProxy.image
            if (mediaImage == null || !busy.compareAndSet(false, true)) {
                imageProxy.close()
                return
            }
            val input = InputImage.fromMediaImage(mediaImage, imageProxy.imageInfo.rotationDegrees)
            scanner.process(input)
                .addOnSuccessListener { barcodes ->
                    val found = barcodes.mapNotNull(::toScannedCode)
                    if (found.isNotEmpty()) onDetected(found)
                }
                .addOnCompleteListener {
                    busy.set(false)
                    imageProxy.close()
                }
        }
    }

    companion object {
        private fun toScannedCode(barcode: Barcode): ScannedCode? {
            val value = barcode.rawValue?.trim()?.takeIf { it.isNotEmpty() } ?: return null
            return ScannedCode(
                rawValue = value,
                formatLabel = formatName(barcode.format),
                valueTypeLabel = typeName(barcode.valueType),
            )
        }

        fun formatName(format: Int): String = when (format) {
            Barcode.FORMAT_QR_CODE -> "QR Code"
            Barcode.FORMAT_EAN_13 -> "EAN-13"
            Barcode.FORMAT_EAN_8 -> "EAN-8"
            Barcode.FORMAT_UPC_A -> "UPC-A"
            Barcode.FORMAT_UPC_E -> "UPC-E"
            Barcode.FORMAT_CODE_128 -> "Code 128"
            Barcode.FORMAT_CODE_39 -> "Code 39"
            Barcode.FORMAT_CODE_93 -> "Code 93"
            Barcode.FORMAT_PDF417 -> "PDF417"
            Barcode.FORMAT_DATA_MATRIX -> "Data Matrix"
            Barcode.FORMAT_AZTEC -> "Aztec"
            Barcode.FORMAT_ITF -> "ITF"
            else -> "Barcode"
        }

        fun typeName(type: Int): String = when (type) {
            Barcode.TYPE_URL -> "URL"
            Barcode.TYPE_WIFI -> "Wi-Fi"
            Barcode.TYPE_PHONE -> "Phone"
            Barcode.TYPE_EMAIL -> "Email"
            Barcode.TYPE_CONTACT_INFO -> "Contact"
            Barcode.TYPE_SMS -> "SMS"
            Barcode.TYPE_GEO -> "Location"
            Barcode.TYPE_PRODUCT -> "Product"
            Barcode.TYPE_ISBN -> "ISBN"
            else -> "Text"
        }
    }
}
