package com.mtgscanner.recognition

import android.graphics.Bitmap
import android.os.SystemClock
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.mtgscanner.match.OcrLine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.coroutines.suspendCoroutine

/**
 * Wraps ML Kit Text Recognition (bundled, on-device). The client is created once and kept
 * in memory for the process lifetime, as the brief requires; the ML Kit model itself loads
 * lazily on the first frame and is reused from then on.
 */
class Recognizer {

    private val client: TextRecognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)

    /** True once a frame has completed, so the scan screen can show "model ready". */
    @Volatile
    var warmedUp: Boolean = false
        private set

    /**
     * Recognize text in a bitmap. Returns lines with positions normalized to 0..1 of the
     * image height. Runs ML Kit off the main thread (ML Kit uses its own executor).
     */
    suspend fun recognize(bitmap: Bitmap): OcrFrame {
        val t0 = SystemClock.elapsedRealtimeNanos()
        val text = process(InputImage.fromBitmap(bitmap, 0))
        val ms = (SystemClock.elapsedRealtimeNanos() - t0) / 1_000_000.0
        warmedUp = true
        val h = bitmap.height.toFloat()
        val w = bitmap.width.toFloat()
        val lines = text.textBlocks.flatMap { block ->
            block.lines.mapNotNull { line ->
                val box = line.boundingBox ?: return@mapNotNull null
                OcrLine(
                    text = line.text,
                    top = box.top / h,
                    bottom = box.bottom / h,
                    height = box.height() / h,
                    left = box.left / w,
                    right = box.right / w,
                )
            }
        }
        return OcrFrame(lines = lines, ocrMillis = ms)
    }

    private suspend fun process(input: InputImage) = suspendCoroutine { cont ->
        client.process(input)
            .addOnSuccessListener { cont.resume(it) }
            .addOnFailureListener { cont.resumeWithException(it) }
    }

    fun close() = client.close()
}

data class OcrFrame(val lines: List<OcrLine>, val ocrMillis: Double)
