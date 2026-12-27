package com.nexus.assistant.ocr

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * On-device ML Kit Text Recognition (Latin script).
 * Note: Google ML Kit does not ship an official Arabic OCR model on Maven.
 * This limitation is transparently surfaced in the UI and README.
 */
object OcrEngine {

    const val ENGINE_LABEL = "ML Kit Latin On-Device"

    private val recognizer by lazy {
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    }

    suspend fun extractFromUri(context: Context, uri: Uri): Result<String> {
        return runCatching {
            val image = InputImage.fromFilePath(context, uri)
            processInputImage(image)
        }
    }

    suspend fun extractFromBitmap(bitmap: Bitmap, rotationDegrees: Int = 0): Result<String> {
        return runCatching {
            val image = InputImage.fromBitmap(bitmap, rotationDegrees)
            processInputImage(image)
        }
    }

    private suspend fun processInputImage(image: InputImage): String =
        suspendCancellableCoroutine { cont ->
            recognizer.process(image)
                .addOnSuccessListener { visionText ->
                    val paragraphs = visionText.textBlocks
                        .sortedBy { it.boundingBox?.top ?: 0 }
                        .joinToString("\n\n") { block ->
                            block.lines
                                .sortedBy { it.boundingBox?.top ?: 0 }
                                .joinToString("\n") { it.text }
                        }
                        .trim()
                    if (cont.isActive) cont.resume(paragraphs.ifBlank { visionText.text.trim() })
                }
                .addOnFailureListener { err ->
                    if (cont.isActive) cont.resumeWithException(err)
                }
        }
}
